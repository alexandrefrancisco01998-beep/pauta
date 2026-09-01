import { onCall, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import * as logger from "firebase-functions/logger";
import { initializeApp } from "firebase-admin/app";
import { getDatabase } from "firebase-admin/database";

import { exigirAuth } from "../shared/helpers";

// ── Inicialização do Firebase Admin ──────────────────────────────────
initializeApp();

const rtdb = getDatabase();

// ── Secret ────────────────────────────────────────────────────────────
const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY_1");

// ── Endpoint Gemini ──────────────────────────────────────────────────
const GEMINI_URL =
  "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=";

const LIMITE_DIARIO = 20;

export interface NomeGenero {
  nome: string;
  genero: "H" | "M" | "";
}

// ── Verificação PRO ──────────────────────────────────────────────────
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

// ── Controlo de limite diário no Realtime Database ───────────────────
async function verificarERegistarUso(uid: string): Promise<boolean> {
  const hoje = new Date().toISOString().slice(0, 10);

  const ref = rtdb.ref(`uso_ocr_diario/${uid}`);

  const resultado = await ref.transaction(
    (
      atual: { data: string; usos: number } | null
    ): { data: string; usos: number } | undefined => {
      // Primeiro uso do dia
      if (!atual || atual.data !== hoje) {
        return {
          data: hoje,
          usos: 1,
        };
      }

      // Limite diário atingido
      if (atual.usos >= LIMITE_DIARIO) {
        return undefined;
      }

      // Incrementa o contador
      return {
        data: hoje,
        usos: atual.usos + 1,
      };
    }
  );

  return resultado.committed;
}

// ── Gemini: OCR + Identificação de Género ─────────────────────────────
async function extrairNomesEGeneros(
  base64Image: string,
  apiKey: string
): Promise<NomeGenero[]> {
  const prompt = `
Esta imagem contém uma lista de alunos numa tabela manuscrita moçambicana.

Instruções:
1. Extrai os nomes completos dos alunos.
2. Determina o género de cada aluno:
   - "H" para masculino
   - "M" para feminino
   - "" caso não tenhas certeza.
3. Tem em conta nomes típicos moçambicanos.
   Exemplos:
   - Custódio, Cremildo -> H
   - Deolinda, Florência -> M
4. Ignora números de ordem, notas, valores numéricos e cabeçalhos
   como "Nome", "N°", "ACS".

Responde APENAS em JSON válido, sem explicações e sem blocos markdown.

Formato exato:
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

  const body = {
    contents: [
      {
        parts: [
          {
            text: prompt,
          },
          {
            inline_data: {
              mime_type: "image/jpeg",
              data: base64Image,
            },
          },
        ],
      },
    ],
    generationConfig: {
      temperature: 0.1,
      maxOutputTokens: 8192,
      responseMimeType: "application/json",
    },
  };

  const res = await fetch(`${GEMINI_URL}${apiKey}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(body),
  });

  if (!res.ok) {
    throw new HttpsError(
      "unavailable",
      `Gemini HTTP_${res.status}`
    );
  }

  const json = (await res.json()) as any;

  const rawText: string =
    json?.candidates?.[0]?.content?.parts?.[0]?.text ?? "";

  try {
    const parsed = JSON.parse(rawText) as {
      alunos: {
        nome: string;
        genero?: string;
      }[];
    };

    if (!Array.isArray(parsed.alunos)) {
      return [];
    }

    const resultado: NomeGenero[] = [];
    const nomesVistos = new Set<string>();

    for (const item of parsed.alunos) {
      const nomeLimpo = item.nome?.trim();

      if (!nomeLimpo || !isProvavelmenteNome(nomeLimpo)) {
        continue;
      }

      const nomeChave = nomeLimpo.toLowerCase();

      // Evita nomes duplicados
      if (nomesVistos.has(nomeChave)) {
        continue;
      }

      nomesVistos.add(nomeChave);

      const gen = item.genero?.toUpperCase();

      resultado.push({
        nome: nomeLimpo,
        genero:
          gen === "H" || gen === "M"
            ? gen
            : "",
      });
    }

    return resultado;
  } catch (e) {
    logger.error(
      "Falha ao fazer parse da resposta do Gemini",
      e,
      rawText
    );

    return [];
  }
}

// ── Validação básica de nome ─────────────────────────────────────────
function isProvavelmenteNome(linha: string): boolean {
  if (linha.length < 3 || linha.length > 80) {
    return false;
  }

  // Ignora linhas constituídas apenas por números/pontuação
  if (/^[\d\s.,]+$/.test(linha)) {
    return false;
  }

  // Ignora caracteres suspeitos
  if (/.*[@#%&*=].*/.test(linha)) {
    return false;
  }

  // Ignora sequências longas de números
  if (/.*\d{4,}.*/.test(linha)) {
    return false;
  }

  const palavras = linha
    .split(" ")
    .filter((p) => p.length > 1);

  const comMaiuscula = palavras.filter(
    (p) => /^[A-ZÀ-Ú]/.test(p)
  ).length;

  return palavras.length > 0 && comMaiuscula >= 1;
}

// ── Cloud Function Callable ──────────────────────────────────────────
export const extrairNomesFoto = onCall(
  {
    region: "us-central1",

    // Disponibiliza o Secret para esta função
    secrets: [GEMINI_API_KEY],

    timeoutSeconds: 45,
    memory: "512MiB",
  },

  async (request) => {
    // ── Autenticação ────────────────────────────────────────────────
    exigirAuth(request.auth);

    const uid = request.auth!.uid;

    // ── Validação da imagem ─────────────────────────────────────────
    const base64Image =
      request.data?.base64Image as string | undefined;

    if (!base64Image || typeof base64Image !== "string") {
      throw new HttpsError(
        "invalid-argument",
        "Imagem em falta."
      );
    }

    // ── Verificação PRO ─────────────────────────────────────────────
    const isPro = await verificarPro(uid);

    if (!isPro) {
      throw new HttpsError(
        "permission-denied",
        "Esta funcionalidade está disponível apenas para utilizadores PRO."
      );
    }

    // ── Limite diário ───────────────────────────────────────────────
    const podeUsar = await verificarERegistarUso(uid);

    if (!podeUsar) {
      throw new HttpsError(
        "resource-exhausted",
        "Atingiste o limite de análises por hoje. Volta amanhã."
      );
    }

    // ── Processamento Gemini ────────────────────────────────────────
    try {
      const nomes = await extrairNomesEGeneros(
        base64Image,
        GEMINI_API_KEY.value()
      );

      return {
        nomes,
      };
    } catch (e: any) {
      logger.error(
        "Erro em extrairNomesFoto",
        e
      );

      if (e instanceof HttpsError) {
        throw e;
      }

      throw new HttpsError(
        "internal",
        "Falha ao processar a imagem. Tenta novamente."
      );
    }
  }
);

