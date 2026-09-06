import * as functions from "firebase-functions";
import { defineSecret } from "firebase-functions/params";

// A chave vive só aqui no servidor — nunca no APK.
// Configurar com: firebase functions:secrets:set GEMINI_API_KEY
const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY_1");

const GEMINI_MODEL = "gemini-3-flash-preview";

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

Responde APENAS com um JSON válido, sem explicações, sem markdown, neste formato exacto:
{"nomes":[{"nome":"João Silva","genero":"H"},{"nome":"Fátima Mussa","genero":"M"}]}
`.trim();

interface ExtrairNomesFotoRequest {
  base64Image: string;
}

interface ExtrairNomesFotoResponse {
  texto: string;
}

export const extrairNomesFoto = functions
  .runWith({
    secrets: [GEMINI_API_KEY],
    timeoutSeconds: 60,
    memory: "512MB",
  })
  .https.onCall(
    async (
      data: ExtrairNomesFotoRequest,
      context
    ): Promise<ExtrairNomesFotoResponse> => {
      // Exige utilizador autenticado — impede uso anónimo/abusivo da tua quota
      if (!context.auth) {
        throw new functions.https.HttpsError(
          "unauthenticated",
          "É necessário iniciar sessão para usar esta funcionalidade."
        );
      }

      const base64Image = data?.base64Image;
      if (!base64Image || typeof base64Image !== "string") {
        throw new functions.https.HttpsError(
          "invalid-argument",
          "Imagem em falta ou inválida."
        );
      }

      const apiKey = GEMINI_API_KEY.value();
      const url = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent?key=${apiKey}`;

      const requestBody = {
        contents: [
          {
            parts: [
              { text: PROMPT },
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

      let response: Response;
      try {
        response = await fetch(url, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(requestBody),
        });
      } catch (e) {
        throw new functions.https.HttpsError(
          "unavailable",
          "Falha de ligação ao serviço de reconhecimento."
        );
      }

      if (!response.ok) {
        const status = response.status;
        // Mapeia para códigos que o teu traduzirErro() no Kotlin já reconhece (503, 429, 401/403)
        if (status === 503) {
          throw new functions.https.HttpsError("unavailable", "HTTP_503");
        }
        if (status === 429) {
          throw new functions.https.HttpsError(
            "resource-exhausted",
            "HTTP_429"
          );
        }
        throw new functions.https.HttpsError("internal", `HTTP_${status}`);
      }

      const json = await response.json();

      const texto: string | undefined =
        json?.candidates?.[0]?.content?.parts?.[0]?.text;

      if (!texto) {
        throw new functions.https.HttpsError(
          "internal",
          "Resposta vazia do modelo."
        );
      }

      // Devolve o texto bruto — o parsing (limpar ```json, extrair "nomes",
      // isProvavelmenteNome, deduplicação) continua no Kotlin tal como hoje.
      return { texto };
    }
  );
