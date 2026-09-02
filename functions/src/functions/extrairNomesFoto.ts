import { onCall, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import * as logger from "firebase-functions/logger";
import { getDatabase } from "firebase-admin/database";
import { GoogleGenAI } from "@google/genai";

import { exigirAuth } from "../shared/helpers";

// ─────────────────────────────────────────────────────────────────────
// Realtime Database
// ─────────────────────────────────────────────────────────────────────

const rtdb = getDatabase();

// ─────────────────────────────────────────────────────────────────────
// Secret
// ─────────────────────────────────────────────────────────────────────

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY_1");

// ─────────────────────────────────────────────────────────────────────
// Gemini
// ─────────────────────────────────────────────────────────────────────

// Ordem de tentativa: se o primeiro modelo falhar por não estar
// disponível (404) ou sobrecarregado (503), tenta o seguinte.
// Isto evita que a funcionalidade fique bloqueada quando a Google
// descontinua/renomeia um modelo específico.
const GEMINI_MODELOS_FALLBACK = [
  "gemini-2.5-flash",
  "gemini-flash-latest",
  "gemini-2.5-flash-lite",
];

const LIMITE_DIARIO = 20;

// ─────────────────────────────────────────────────────────────────────
// Modelo
// ─────────────────────────────────────────────────────────────────────

export interface NomeGenero {
  nome: string;
  genero: "H" | "M" | "";
}

// ─────────────────────────────────────────────────────────────────────
// Verificar PRO
// ─────────────────────────────────────────────────────────────────────

async function verificarPro(uid: string): Promise<boolean> {
  const snap = await rtdb.ref(`pagantes_professores/${uid}`).get();

  if (!snap.exists()) {
    return false;
  }

  const isPro = snap.child("pro").val() === true;
  const expiraEmStr = snap.child("expira_em").val() as string | null;

  if (!isPro || !expiraEmStr) {
    return false;
  }

  const expiraEm = new Date(expiraEmStr);

  if (isNaN(expiraEm.getTime())) {
    return false;
  }

  return expiraEm.getTime() > Date.now();
}

// ─────────────────────────────────────────────────────────────────────
// Limite diário
// ─────────────────────────────────────────────────────────────────────

async function verificarERegistarUso(uid: string): Promise<boolean> {
  const hoje = new Date().toISOString().slice(0, 10);
  const ref = rtdb.ref(`uso_ocr_diario/${uid}`);

  const resultado = await ref.transaction(
    (
      atual: { data: string; usos: number } | null
    ): { data: string; usos: number } | undefined => {
      if (!atual || atual.data !== hoje) {
        return { data: hoje, usos: 1 };
      }

      if (typeof atual.usos !== "number" || atual.usos >= LIMITE_DIARIO) {
        return undefined;
      }

      return { data: hoje, usos: atual.usos + 1 };
    }
  );

  return resultado.committed;
}

// ─────────────────────────────────────────────────────────────────────
// Normalização
// ─────────────────────────────────────────────────────────────────────

function normalizarNome(nome: string): string {
  return nome
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/\s+/g, " ")
    .trim();
}

// ─────────────────────────────────────────────────────────────────────
// Validação de nome
// ─────────────────────────────────────────────────────────────────────

function isProvavelmenteNome(linha: string): boolean {
  if (linha.length < 3 || linha.length > 80) {
    return false;
  }

  if (/^[\d\s.,]+$/.test(linha)) {
    return false;
  }

  if (/[@#%&*=<>]/.test(linha)) {
    return false;
  }

  if (/\d{4,}/.test(linha)) {
    return false;
  }

  if (!/[A-Za-zÀ-ÿ]/.test(linha)) {
    return false;
  }

  return true;
}

// ─────────────────────────────────────────────────────────────────────
// Prompt
// ─────────────────────────────────────────────────────────────────────

const PROMPT_EXTRACAO = `
Esta imagem contém uma lista de alunos numa tabela
manuscrita moçambicana.

Tarefa:

1. Identifica todos os nomes completos dos alunos.
2. Determina o género de cada aluno:
   - "H" para masculino
   - "M" para feminino
   - "" se não houver confiança suficiente
3. Considera nomes comuns em Moçambique.
4. Não inventes nomes.
5. Mantém a grafia observada na imagem sempre que possível.
6. Ignora:
   - números de ordem
   - notas
   - classificações
   - valores numéricos
   - cabeçalhos
   - "Nome"
   - "N°"
   - "ACS"
   - outras informações que não sejam nomes de alunos.

Exemplos:
Custódio -> H
Cremildo -> H
Deolinda -> M
Florência -> M

Responde SOMENTE com JSON válido.

Formato:

{
  "alunos": [
    {
      "nome": "João Silva",
      "genero": "H"
    },
    {
      "nome": "Fátima Mussa",
      "genero": "M"
    }
  ]
}
`.trim();

// ─────────────────────────────────────────────────────────────────────
// Chamada ao Gemini (com fallback de modelos via SDK oficial)
// ─────────────────────────────────────────────────────────────────────

function erroIndicaTrocarModelo(e: any): boolean {
  const status = e?.status ?? e?.code;
  const msg = String(e?.message ?? "");

  return (
    status === 404 ||
    status === 503 ||
    /not found/i.test(msg) ||
    /NOT_FOUND/i.test(msg) ||
    /overloaded|unavailable/i.test(msg)
  );
}

async function extrairNomesEGeneros(
  base64Image: string,
  apiKey: string
): Promise<NomeGenero[]> {
  if (!apiKey || !apiKey.trim()) {
    logger.error("GEMINI_API_KEY_1 está vazia.");

    throw new HttpsError(
      "failed-precondition",
      "A chave da API Gemini não está configurada."
    );
  }

  logger.info("Chave Gemini recebida", {
    tamanho: apiKey.length,
  });

  const cleanBase64 = base64Image
    .replace(/^data:image\/\w+;base64,/, "")
    .trim();

  const ai = new GoogleGenAI({ apiKey });

  let rawText = "";
  let modeloUsado = "";
  let ultimoErro: any = null;

  for (const modelo of GEMINI_MODELOS_FALLBACK) {
    try {
      logger.info(`A tentar modelo ${modelo}`);

      const response = await ai.models.generateContent({
        model: modelo,
        contents: [
          {
            role: "user",
            parts: [
              { text: PROMPT_EXTRACAO },
              {
                inlineData: {
                  mimeType: "image/jpeg",
                  data: cleanBase64,
                },
              },
            ],
          },
        ],
        config: {
          responseMimeType: "application/json",
          maxOutputTokens: 8192,
        },
      });

      rawText = response.text ?? "";
      modeloUsado = modelo;

      logger.info(`Modelo ${modelo} respondeu com sucesso`, {
        tamanho: rawText.length,
      });

      break;
    } catch (e: any) {
      ultimoErro = e;

      logger.error(`Falha no modelo ${modelo}`, {
        status: e?.status ?? e?.code,
        message: e?.message,
      });

      if (erroIndicaTrocarModelo(e)) {
        continue;
      }

      // Erro que não se resolve trocando de modelo (ex: quota, auth)
      throw e;
    }
  }

  if (!modeloUsado) {
    logger.error("Todos os modelos de fallback falharam", {
      erro: ultimoErro?.message,
    });

    throw ultimoErro ?? new Error("Nenhum modelo Gemini disponível.");
  }

  if (!rawText.trim()) {
    logger.error("Gemini respondeu sem texto", { modelo: modeloUsado });
    return [];
  }

  // ───────────────────────────────────────────────────────────────
  // Parse
  // ───────────────────────────────────────────────────────────────

  try {
    const parsed = JSON.parse(rawText) as {
      alunos?: { nome?: string; genero?: string }[];
    };

    if (!Array.isArray(parsed.alunos)) {
      return [];
    }

    const resultado: NomeGenero[] = [];
    const nomesVistos = new Set<string>();

    for (const item of parsed.alunos) {
      if (!item || typeof item.nome !== "string") {
        continue;
      }

      const nomeLimpo = item.nome.trim();

      if (!nomeLimpo || !isProvavelmenteNome(nomeLimpo)) {
        continue;
      }

      const nomeChave = normalizarNome(nomeLimpo);

      if (nomesVistos.has(nomeChave)) {
        continue;
      }

      nomesVistos.add(nomeChave);

      const genero =
        typeof item.genero === "string"
          ? item.genero.trim().toUpperCase()
          : "";

      resultado.push({
        nome: nomeLimpo,
        genero: genero === "H" || genero === "M" ? genero : "",
      });
    }

    return resultado;
  } catch (e) {
    logger.error("Falha ao fazer parse da resposta do Gemini", {
      erro: e,
      resposta: rawText,
    });

    return [];
  }
}

// ─────────────────────────────────────────────────────────────────────
// Cloud Function
// ─────────────────────────────────────────────────────────────────────

export const extrairNomesFoto = onCall(
  {
    region: "us-central1",
    secrets: [GEMINI_API_KEY],
    timeoutSeconds: 120,
    memory: "512MiB",
  },

  async (request) => {
    logger.info("extrairNomesFoto iniciada");

    // ─────────────────────────────────────────────────────────────
    // Autenticação
    // ─────────────────────────────────────────────────────────────

    exigirAuth(request.auth);

    const uid = request.auth!.uid;

    logger.info("Utilizador autenticado", { uid });

    // ─────────────────────────────────────────────────────────────
    // Imagem
    // ─────────────────────────────────────────────────────────────

    const base64Image = request.data?.base64Image as string | undefined;

    if (!base64Image || typeof base64Image !== "string") {
      throw new HttpsError("invalid-argument", "Imagem em falta.");
    }

    if (base64Image.length < 100) {
      throw new HttpsError("invalid-argument", "Imagem inválida.");
    }

    logger.info("Imagem recebida", { tamanhoBase64: base64Image.length });

    // ─────────────────────────────────────────────────────────────
    // PRO
    // ─────────────────────────────────────────────────────────────

    const isPro = await verificarPro(uid);

    logger.info("Resultado PRO", { isPro });

    if (!isPro) {
      throw new HttpsError(
        "permission-denied",
        "Esta funcionalidade está disponível apenas para utilizadores PRO."
      );
    }

    // ─────────────────────────────────────────────────────────────
    // Limite diário
    // ─────────────────────────────────────────────────────────────

    const podeUsar = await verificarERegistarUso(uid);

    if (!podeUsar) {
      throw new HttpsError(
        "resource-exhausted",
        "Atingiste o limite de análises por hoje. Volta amanhã."
      );
    }

    // ─────────────────────────────────────────────────────────────
    // Gemini
    // ─────────────────────────────────────────────────────────────

    try {
      logger.info("Iniciando processamento Gemini");

      const nomes = await extrairNomesEGeneros(
        base64Image,
        GEMINI_API_KEY.value()
      );

      logger.info("Processamento concluído", { quantidade: nomes.length });

      return { nomes };
    } catch (e: any) {
      logger.error("Erro em extrairNomesFoto", {
        erro: e,
        message: e?.message,
        code: e?.code,
        status: e?.status,
      });

      if (e instanceof HttpsError) {
        throw e;
      }

      const status = e?.status ?? e?.code;

      if (status === 429) {
        throw new HttpsError(
          "resource-exhausted",
          "Limite da API Gemini atingido. Tenta novamente mais tarde."
        );
      }

      if (status === 503 || status === 404) {
        throw new HttpsError(
          "unavailable",
          "O serviço de reconhecimento está temporariamente indisponível."
        );
      }

      throw new HttpsError(
        "internal",
        "Falha ao processar a imagem. Tenta novamente."
      );
    }
  }
);