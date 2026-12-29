import {
  onCall,
  CallableRequest,
  HttpsError,
} from "firebase-functions/v2/https";

import { defineSecret } from "firebase-functions/params";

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

const KEY_1 = defineSecret("GEMINI_API_KEY_1");
const KEY_2 = defineSecret("GEMINI_API_KEY_2");
const KEY_3 = defineSecret("GEMINI_API_KEY_3");
const KEY_4 = defineSecret("GEMINI_API_KEY_4");
const KEY_5 = defineSecret("GEMINI_API_KEY_5");
const KEY_6 = defineSecret("GEMINI_API_KEY_6");
const KEY_7 = defineSecret("GEMINI_API_KEY_7");
const KEY_8 = defineSecret("GEMINI_API_KEY_8");

const GEMINI_KEYS = [
  KEY_1,
  KEY_2,
  KEY_3,
  KEY_4,
  KEY_5,
  KEY_6,
  KEY_7,
  KEY_8,
];

/**
 * ============================================================
 * CONFIGURAÇÃO
 * ============================================================
 */

const GEMINI_MODEL = "gemini-3-flash-preview";

/**
 * Tempo durante o qual um projeto que respondeu 429
 * será temporariamente evitado.
 *
 * 60 segundos.
 */
const COOLDOWN_MS = 60_000;

/**
 * Quantas tentativas máximas serão feitas.
 *
 * No máximo uma tentativa por projeto.
 */
const MAX_TENTATIVAS = GEMINI_KEYS.length;

/**
 * ============================================================
 * ESTADO LOCAL DA INSTÂNCIA
 * ============================================================
 *
 * IMPORTANTE:
 *
 * Cloud Functions Gen 2 pode possuir várias instâncias.
 * Portanto este estado NÃO é global para toda a aplicação.
 *
 * Ele serve apenas para melhorar a distribuição dentro
 * de cada instância.
 */

let nextKeyIndex = 0;

const cooldownUntil: number[] = GEMINI_KEYS.map(() => 0);

/**
 * Obtém o próximo projeto de forma round-robin,
 * ignorando temporariamente projetos em cooldown.
 */
function obterProximaChave(): number | null {
  const agora = Date.now();

  for (let offset = 0; offset < GEMINI_KEYS.length; offset++) {
    const index =
      (nextKeyIndex + offset) % GEMINI_KEYS.length;

    if (cooldownUntil[index] <= agora) {
      nextKeyIndex = (index + 1) % GEMINI_KEYS.length;
      return index;
    }
  }

  return null;
}

/**
 * Coloca um projeto em cooldown depois de um 429.
 */
function colocarEmCooldown(index: number): void {
  cooldownUntil[index] = Date.now() + COOLDOWN_MS;

  console.warn(
    `⏸️ Projeto ${index + 1}/8 entrou em cooldown por ` +
    `${COOLDOWN_MS / 1000}s.`
  );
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
    secrets: GEMINI_KEYS,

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

      const keyIndex = obterProximaChave();

      /**
       * Todos os projetos estão temporariamente
       * indisponíveis.
       *
       * Nesse caso esperamos um pouco antes de desistir.
       */

      if (keyIndex === null) {
        console.warn(
          "⏳ Todas as chaves estão temporariamente " +
          "em cooldown."
        );

        throw new HttpsError(
          "resource-exhausted",
          "O serviço de reconhecimento está temporariamente ocupado. Tente novamente em alguns segundos."
        );
      }

      tentativas++;

      const secret = GEMINI_KEYS[keyIndex];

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
          `❌ Erro ao obter GEMINI_API_KEY_${keyIndex + 1}.`
        );

        continue;
      }

      if (!apiKey) {

        console.error(
          `❌ GEMINI_API_KEY_${keyIndex + 1} está vazia.`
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
        `— projeto ${keyIndex + 1}/8`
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
          `❌ Falha de rede no projeto ${keyIndex + 1}.`,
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
            `no projeto ${keyIndex + 1}.`,
            error
          );

          continue;
        }

        const texto =
          json?.candidates?.[0]?.content?.parts?.[0]?.text;

        if (!texto) {

          console.error(
            `❌ Gemini retornou resposta vazia ` +
            `no projeto ${keyIndex + 1}.`
          );

          continue;
        }

        console.log(
          `✅ Gemini respondeu com sucesso ` +
          `usando projeto ${keyIndex + 1}/8.`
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
        `— projeto ${keyIndex + 1}/8`,
        errorBody.substring(0, 1000)
      );

      /**
       * ------------------------------------------------------
       * RATE LIMIT
       * ------------------------------------------------------
       */

      if (response.status === 429) {

        houve429 = true;

        colocarEmCooldown(keyIndex);

        console.warn(
          `⚠️ Projeto ${keyIndex + 1}/8 atingiu ` +
          `limite. Tentando outro projeto.`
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
          `projeto ${keyIndex + 1}/8.`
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
          `no projeto ${keyIndex + 1}/8.`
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

