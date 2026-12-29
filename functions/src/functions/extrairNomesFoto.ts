import {
  onCall,
  CallableRequest,
  HttpsError,
} from "firebase-functions/v2/https";

import { defineSecret } from "firebase-functions/params";
import { db } from "../shared/admin";

import { exigirAuth } from "../shared/helpers";
import { getUserPlanLevel } from "./debitoPay";

/**
 * ============================================================
 * GEMINI API KEYS
 * ============================================================
 *
 * Cada chave deve pertencer a um projeto Google Cloud diferente.
 *
 * NÃO coloque as chaves diretamente neste arquivo.
 * Elas ficam no Firebase Secret Manager.
 */

const KEY_3 = defineSecret("GEMINI_API_KEY_3");
const KEY_4 = defineSecret("GEMINI_API_KEY_4");
const KEY_5 = defineSecret("GEMINI_API_KEY_5");
const KEY_6 = defineSecret("GEMINI_API_KEY_6");
const KEY_7 = defineSecret("GEMINI_API_KEY_7");
const KEY_8 = defineSecret("GEMINI_API_KEY_8");

const GEMINI_KEYS = [
  { numero: 3, secret: KEY_3 },
  { numero: 4, secret: KEY_4 },
  { numero: 5, secret: KEY_5 },
  { numero: 6, secret: KEY_6 },
  { numero: 7, secret: KEY_7 },
  { numero: 8, secret: KEY_8 },
];

/**
 * ============================================================
 * CONFIGURAÇÃO
 * ============================================================
 */

const GEMINI_MODEL = "gemini-3-flash-preview";

/**
 * Intervalo mínimo entre requisições da mesma chave.
 */
const INTERVALO_CHAVE_MS = 60_000;
const COOLDOWN_429_PADRAO_MS = 60_000;
const ESTADO_CHAVES_DOC = "_controleInterno/geminiExtrairNomesFoto";

/**
 * Quantas tentativas máximas serão feitas.
 *
 * No máximo uma tentativa por projeto.
 */
const MAX_TENTATIVAS = GEMINI_KEYS.length;

/**
 * ============================================================
 * AGENDA COMPARTILHADA DAS CHAVES
 * ============================================================
 *
 * IMPORTANTE:
 *
 * O Firestore coordena todas as instâncias da Cloud Function.
 * Cada transação reserva atomicamente a próxima chave livre e
 * marca o próximo horário em que ela poderá ser usada.
 */
type ReservaChave = { keyIndex: number; esperarMs: 0 } | { keyIndex: null; esperarMs: number };

async function reservarProximaChave(): Promise<ReservaChave> {
  const doc = db.doc(ESTADO_CHAVES_DOC);

  return db.runTransaction(async (tx): Promise<ReservaChave> => {
    const snapshot = await tx.get(doc);
    const estado = snapshot.data() ?? {};
    const agora = Date.now();
    let escolhida: number | null = null;
    let menorDisponibilidade = Number.POSITIVE_INFINITY;

    for (let index = 0; index < GEMINI_KEYS.length; index++) {
      const numero = GEMINI_KEYS[index].numero;
      const disponivelEm = Number(estado[`key${numero}DisponivelEm`] ?? 0);

      if (disponivelEm <= agora) {
        escolhida = index;
        break;
      }
      menorDisponibilidade = Math.min(menorDisponibilidade, disponivelEm);
    }

    if (escolhida === null) {
      return {
        keyIndex: null,
        esperarMs: Math.max(250, menorDisponibilidade - agora),
      };
    }

    tx.set(doc, {
      [`key${GEMINI_KEYS[escolhida].numero}DisponivelEm`]: agora + INTERVALO_CHAVE_MS,
      atualizadoEm: agora,
    }, { merge: true });

    return { keyIndex: escolhida, esperarMs: 0 };
  });
}

async function adiarChave(index: number, ms: number): Promise<void> {
  const doc = db.doc(ESTADO_CHAVES_DOC);
  await db.runTransaction(async (tx) => {
    const snapshot = await tx.get(doc);
    const estado = snapshot.data() ?? {};
    const campo = `key${GEMINI_KEYS[index].numero}DisponivelEm`;
    const atual = Number(estado[campo] ?? 0);
    tx.set(doc, {
      [campo]: Math.max(atual, Date.now() + ms),
      atualizadoEm: Date.now(),
    }, { merge: true });
  });
}

function retryAfterMs(response: Response): number {
  const valor = response.headers.get("retry-after");
  if (valor) {
    const segundos = Number(valor);
    if (Number.isFinite(segundos) && segundos > 0) return segundos * 1000;
    const data = Date.parse(valor);
    if (Number.isFinite(data)) return Math.max(0, data - Date.now());
  }
  return COOLDOWN_429_PADRAO_MS;
}

/**
 * Verifica se o status HTTP é recuperável
 * através de outra chave/projeto.
 */

/**
 * ============================================================
 * PROMPT
 * ============================================================
 */

const PROMPT = `
Esta imagem contém uma lista de alunos moçambicanos numa tabela manuscrita.
Extrai os nomes completos dos alunos e determina o género de cada um.

Regras de extracção:
- Não incluas números de ordem (01, 02, 03...)
- Não incluas notas nem valores numéricos
- Não incluas cabeçalhos como "Nome", "N°", "ACS"
- Junta o primeiro nome e o apelido mesmo que estejam separados por espaço largo

Regras de género:
- Usa "H" para masculino e "M" para feminino
- Considera nomes moçambicanos comuns como Custódio, Cremildo, Salomão (H)
  e Deolinda, Florência, Inocência (M)
- Se não tiveres a certeza do género, usa ""

Responde APENAS com um JSON válido, sem explicações, sem markdown,
neste formato exacto:

{"nomes":[{"nome":"João Silva","genero":"H"},{"nome":"Fátima Mussa","genero":"M"}]}
`.trim();

/**
 * ============================================================
 * TIPOS
 * ============================================================
 */

interface ExtrairNomesFotoRequest {
  base64Image: string;
}

interface ExtrairNomesFotoResponse {
  texto: string;
}

/**
 * ============================================================
 * FUNÇÃO
 * ============================================================
 */

export const extrairNomesFoto = onCall(
  {
    secrets: GEMINI_KEYS.map(({ secret }) => secret),

    timeoutSeconds: 120,

    memory: "512MiB",

    /**
     * Limita a quantidade de instâncias simultâneas.
     */
    maxInstances: 20,
  },

  async (
    request: CallableRequest<ExtrairNomesFotoRequest>
  ): Promise<ExtrairNomesFotoResponse> => {

    /**
     * --------------------------------------------------------
     * AUTENTICAÇÃO
     * --------------------------------------------------------
     */

    exigirAuth(request.auth);

    const uid = request.auth!.uid;
    const planLevel = await getUserPlanLevel(uid);
    if (planLevel < 1) {
      throw new HttpsError(
        "permission-denied",
        "A importação de alunos por foto (IA) requer pelo menos o plano Individual."
      );
    }

    /**
     * --------------------------------------------------------
     * VALIDAR IMAGEM
     * --------------------------------------------------------
     */

    const base64Image = request.data?.base64Image;

    if (
      !base64Image ||
      typeof base64Image !== "string"
    ) {
      throw new HttpsError(
        "invalid-argument",
        "Imagem em falta ou inválida."
      );
    }

    /**
     * --------------------------------------------------------
     * CORPO DA REQUISIÇÃO
     * --------------------------------------------------------
     */

    const requestBody = {
      contents: [
        {
          parts: [
            {
              text: PROMPT,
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

        response_mime_type: "application/json",
      },
    };

    /**
     * --------------------------------------------------------
     * CONTROLE DAS TENTATIVAS
     * --------------------------------------------------------
     */

    let tentativas = 0;

    let ultimoStatus = 500;

    let houve429 = false;

    console.log(
      "🔎 Iniciando processamento de imagem com Gemini."
    );

    /**
     * --------------------------------------------------------
     * LOOP DE FALLBACK
     * --------------------------------------------------------
     */

    while (tentativas < MAX_TENTATIVAS) {

      let reserva = await reservarProximaChave();
      while (reserva.keyIndex === null) {
        console.log(
          `⏳ Todas as chaves estão no intervalo de uso. ` +
          `Aguardando ${Math.ceil(reserva.esperarMs / 1000)}s pela próxima.`
        );
        await new Promise((resolve) => setTimeout(resolve, reserva.esperarMs));
        reserva = await reservarProximaChave();
      }

      const keyIndex = reserva.keyIndex;

      tentativas++;

      const { numero: numeroChave, secret } = GEMINI_KEYS[keyIndex];

      let apiKey: string;

      /**
       * ------------------------------------------------------
       * OBTER SECRET
       * ------------------------------------------------------
       */

      try {
        apiKey = secret.value();
      } catch (error) {

        console.error(
          `❌ Erro ao obter GEMINI_API_KEY_${numeroChave}.`
        );

        continue;
      }

      if (!apiKey) {

        console.error(
          `❌ GEMINI_API_KEY_${numeroChave} está vazia.`
        );

        continue;
      }

      /**
       * ------------------------------------------------------
       * URL
       * ------------------------------------------------------
       */

      const url =
        `https://generativelanguage.googleapis.com/v1beta/models/` +
        `${GEMINI_MODEL}:generateContent?key=${apiKey}`;

      console.log(
        `🤖 Gemini tentativa ${tentativas}/${MAX_TENTATIVAS} ` +
        `— projeto ${numeroChave}/8`
      );

      /**
       * ------------------------------------------------------
       * CHAMADA GEMINI
       * ------------------------------------------------------
       */

      let response: Response;

      try {

        response = await fetch(url, {
          method: "POST",

          headers: {
            "Content-Type": "application/json",
          },

          body: JSON.stringify(requestBody),
        });

      } catch (error) {

        /**
         * Erro de rede.
         *
         * Não colocamos a chave em cooldown porque
         * o problema pode não ser do projeto.
         */

        console.error(
          `❌ Falha de rede no projeto ${numeroChave}.`,
          error
        );

        continue;
      }

      ultimoStatus = response.status;

      /**
       * ------------------------------------------------------
       * SUCESSO
       * ------------------------------------------------------
       */

      if (response.ok) {

        let json: any;

        try {

          json = await response.json();

        } catch (error) {

          console.error(
            `❌ Gemini retornou JSON inválido ` +
            `no projeto ${numeroChave}.`,
            error
          );

          continue;
        }

        const texto =
          json?.candidates?.[0]?.content?.parts?.[0]?.text;

        if (!texto) {

          console.error(
            `❌ Gemini retornou resposta vazia ` +
            `no projeto ${numeroChave}.`
          );

          continue;
        }

        console.log(
          `✅ Gemini respondeu com sucesso ` +
          `usando projeto ${numeroChave}/8.`
        );

        return {
          texto,
        };
      }

      /**
       * ------------------------------------------------------
       * ERRO
       * ------------------------------------------------------
       */

      let errorBody = "";

      try {

        errorBody = await response.text();

      } catch {
        errorBody = "";
      }

      console.error(
        `❌ Gemini HTTP ${response.status} ` +
        `— projeto ${numeroChave}/8`,
        errorBody.substring(0, 1000)
      );

      /**
       * ------------------------------------------------------
       * RATE LIMIT
       * ------------------------------------------------------
       */

      if (response.status === 429) {

        houve429 = true;

        const cooldownMs = retryAfterMs(response);
        await adiarChave(keyIndex, cooldownMs);

        console.warn(
          `⚠️ Projeto ${numeroChave}/8 atingiu ` +
          `limite. Em pausa por ${Math.ceil(cooldownMs / 1000)}s; tentando outro projeto.`
        );

        continue;
      }

      /**
       * ------------------------------------------------------
       * AUTORIZAÇÃO
       * ------------------------------------------------------
       */

      if (
        response.status === 401 ||
        response.status === 403
      ) {

        console.warn(
          `⚠️ Credencial/permissão inválida no ` +
          `projeto ${numeroChave}/8.`
        );

        continue;
      }

      /**
       * ------------------------------------------------------
       * ERROS TEMPORÁRIOS DO GEMINI
       * ------------------------------------------------------
       */

      if (
        response.status === 500 ||
        response.status === 502 ||
        response.status === 503 ||
        response.status === 504
      ) {

        console.warn(
          `⚠️ Gemini temporariamente indisponível ` +
          `no projeto ${numeroChave}/8.`
        );

        continue;
      }

      /**
       * ------------------------------------------------------
       * ERRO DEFINITIVO
       * ------------------------------------------------------
       */

      throw new HttpsError(
        "internal",
        `Gemini HTTP_${response.status}`
      );
    }

    /**
     * --------------------------------------------------------
     * TODAS AS TENTATIVAS FALHARAM
     * --------------------------------------------------------
     */

    console.error(
      `❌ Todas as ${GEMINI_KEYS.length} chaves Gemini ` +
      `falharam. Último status: ${ultimoStatus}.`
    );

    /**
     * Se tivemos 429, damos uma mensagem específica.
     */

    if (houve429) {

      throw new HttpsError(
        "resource-exhausted",
        "As quotas Gemini estão temporariamente ocupadas. Tente novamente em alguns segundos."
      );
    }

    /**
     * Problemas de credenciais.
     */

    if (
      ultimoStatus === 401 ||
      ultimoStatus === 403
    ) {

      throw new HttpsError(
        "permission-denied",
        "As credenciais Gemini configuradas não estão autorizadas."
      );
    }

    /**
     * Outros erros temporários.
     */

    throw new HttpsError(
      "unavailable",
      "O serviço de reconhecimento está temporariamente indisponível. Tente novamente."
    );
  }
);

