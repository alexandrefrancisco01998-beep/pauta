
import { createHash } from "crypto";
import {
  onCall,
  CallableRequest,
  HttpsError,
} from "firebase-functions/v2/https";

import { defineSecret } from "firebase-functions/params";

import { exigirAuth } from "../shared/helpers";
import { getUserPlanLevel } from "./debitoPay";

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

const GEMINI_MODEL = "gemini-3.5-flash-lite";
const COOLDOWN_MS = 60_000;
const REQUEST_TIMEOUT_MS = 45_000;
const MAX_FALLBACK_KEYS = GEMINI_KEYS.length;
const MAX_BASE64_CHARS = 6_000_000;

const cooldownUntil: number[] = GEMINI_KEYS.map(() => 0);

function indiceBasePorUid(uid: string): number {
  let hash = 2166136261;
  for (let i = 0; i < uid.length; i++) {
    hash ^= uid.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  return (hash >>> 0) % GEMINI_KEYS.length;
}

function fingerprintChave(apiKey: string): string {
  return createHash("sha256").update(apiKey).digest("hex").slice(0, 8);
}

function obterProximaChave(
  uid: string,
  tentados: Set<number>
): number | null {
  const agora = Date.now();
  const baseIndex = indiceBasePorUid(uid);

  for (let offset = 0; offset < GEMINI_KEYS.length; offset++) {
    const index = (baseIndex + offset) % GEMINI_KEYS.length;
    if (tentados.has(index)) continue;

    if (cooldownUntil[index] <= agora) {
      return index;
    }
  }

  return null;
}

function colocarEmCooldown(index: number, fp?: string): void {
  cooldownUntil[index] = Date.now() + COOLDOWN_MS;
  console.warn(
    `Projeto ${index + 1}/${GEMINI_KEYS.length} (fp=${fp ?? "n/a"}) em cooldown por ${COOLDOWN_MS / 1000}s.`
  );
}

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
- Se não tiveres a certeza do género, usa "N"
`.trim();

const RESPONSE_SCHEMA = {
  type: "OBJECT",
  properties: {
    nomes: {
      type: "ARRAY",
      items: {
        type: "OBJECT",
        properties: {
          nome: { type: "STRING" },
          genero: { type: "STRING", enum: ["H", "M", "N"] },
        },
        required: ["nome", "genero"],
      },
    },
  },
  required: ["nomes"],
};

interface ExtrairNomesFotoRequest {
  base64Image: string;
}

interface AlunoExtraido {
  nome: string;
  genero: "H" | "M" | "";
}

interface ExtrairNomesFotoResponse {
  texto: string;
  nomes: AlunoExtraido[];
}

function normalizarImagemBase64(raw: string): {
  mimeType: string;
  data: string;
} {
  const trimmed = raw.trim();
  const dataUrlMatch =
    /^data:(image\/(?:jpeg|jpg|png|webp));base64,([A-Za-z0-9+/=\s]+)$/i.exec(
      trimmed
    );

  if (dataUrlMatch) {
    const mime =
      dataUrlMatch[1].toLowerCase() === "image/jpg"
        ? "image/jpeg"
        : dataUrlMatch[1].toLowerCase();
    return {
      mimeType: mime,
      data: dataUrlMatch[2].replace(/\s+/g, ""),
    };
  }

  return {
    mimeType: "image/jpeg",
    data: trimmed.replace(/\s+/g, ""),
  };
}

function validarEFormatarJson(rawText: string): AlunoExtraido[] {
  const parsed = JSON.parse(rawText) as { nomes?: unknown };
  if (!parsed || !Array.isArray(parsed.nomes)) {
    throw new Error("Estrutura JSON inesperada: campo 'nomes' ausente.");
  }

  const resultado: AlunoExtraido[] = [];
  for (const item of parsed.nomes) {
    if (!item || typeof item !== "object") continue;
    const obj = item as Record<string, unknown>;
    const nome = typeof obj.nome === "string" ? obj.nome.trim() : "";
    if (!nome) continue;

    const generoRaw = typeof obj.genero === "string" ? obj.genero.trim() : "";
    const genero: "H" | "M" | "" =
      generoRaw === "H" || generoRaw === "M" ? generoRaw : "";

    resultado.push({ nome, genero });
  }

  return resultado;
}

function isTimeoutOuRede(error: unknown): {
  isTimeout: boolean;
  message: string;
} {
  const err = error as {
    name?: string;
    message?: string;
    cause?: { code?: string };
  };
  const msg =
    `${err?.name ?? ""} ${err?.message ?? ""} ${err?.cause?.code ?? ""}`.toLowerCase();
  const isTimeout =
    err?.name === "TimeoutError" ||
    err?.name === "AbortError" ||
    msg.includes("timeout") ||
    msg.includes("timed out");
  return {
    isTimeout,
    message: err?.message || "Falha de comunicação com o Gemini.",
  };
}

export const extrairNomesFoto = onCall(
  {
    secrets: GEMINI_KEYS,
    timeoutSeconds: 120,
    memory: "512MiB",
    maxInstances: 20,
  },
  async (
    request: CallableRequest<ExtrairNomesFotoRequest>
  ): Promise<ExtrairNomesFotoResponse> => {
    exigirAuth(request.auth);

    const uid = request.auth!.uid;
    const planLevel = await getUserPlanLevel(uid);
    if (planLevel < 1) {
      throw new HttpsError(
        "permission-denied",
        "A importação de alunos por foto (IA) requer pelo menos o plano Individual."
      );
    }

    const base64Image = request.data?.base64Image;
    if (!base64Image || typeof base64Image !== "string") {
      throw new HttpsError(
        "invalid-argument",
        "Imagem em falta ou inválida. Tire nova foto ou escolha da galeria."
      );
    }

    const { mimeType, data: cleanBase64 } = normalizarImagemBase64(base64Image);
    if (!cleanBase64) {
      throw new HttpsError(
        "invalid-argument",
        "O conteúdo da imagem está vazio após normalização."
      );
    }
    if (cleanBase64.length > MAX_BASE64_CHARS) {
      throw new HttpsError(
        "invalid-argument",
        "Imagem muito grande para envio (limite aproximado de 4,5 MB). Aproxime ou reduza o enquadramento."
      );
    }

    const requestBody = {
      contents: [
        {
          role: "user",
          parts: [
            { text: PROMPT },
            {
              inline_data: {
                mime_type: mimeType,
                data: cleanBase64,
              },
            },
          ],
        },
      ],
      generationConfig: {
        maxOutputTokens: 8192,
        response_mime_type: "application/json",
        response_schema: RESPONSE_SCHEMA,
        thinkingConfig: { thinkingLevel: "minimal" },
      },
    };

    const baseIndex = indiceBasePorUid(uid);
    const tentados = new Set<number>();
    let tentativas = 0;
    let ultimoStatus: number | null = null;
    let houve429 = false;
    let houveErroSecret = false;
    let houveTimeout = false;
    let houveErroRede = false;
    let houveRespostaInvalida = false;
    let houveRespostaVazia = false;

    const url =
      `https://generativelanguage.googleapis.com/v1beta/models/` +
      `${GEMINI_MODEL}:generateContent`;

    while (tentativas < MAX_FALLBACK_KEYS) {
      const keyIndex = obterProximaChave(uid, tentados);
      if (keyIndex === null) {
        if (tentativas === 0) {
          throw new HttpsError(
            "resource-exhausted",
            "Todas as chaves Gemini estão temporariamente em pausa por limite de uso. Aguarde cerca de 1 minuto e tente novamente."
          );
        }
        break;
      }

      tentados.add(keyIndex);
      tentativas++;

      let apiKey: string;
      try {
        apiKey = GEMINI_KEYS[keyIndex].value();
      } catch (error) {
        houveErroSecret = true;
        console.error(
          `Erro ao ler GEMINI_API_KEY_${keyIndex + 1} do Secret Manager (uid=${uid}).`,
          error
        );
        continue;
      }

      if (!apiKey) {
        houveErroSecret = true;
        console.error(
          `GEMINI_API_KEY_${keyIndex + 1} está vazia (uid=${uid}).`
        );
        continue;
      }

      const fp = fingerprintChave(apiKey);
      const isPrimaryKey = keyIndex === baseIndex;

      let response: Response;
      try {
        response = await fetch(url, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "x-goog-api-key": apiKey,
          },
          body: JSON.stringify(requestBody),
          signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
        });
      } catch (error) {
        const info = isTimeoutOuRede(error);
        if (info.isTimeout) {
          houveTimeout = true;
        } else {
          houveErroRede = true;
        }
        console.error(
          `Falha de rede/timeout no projeto ${keyIndex + 1}/${GEMINI_KEYS.length} (fp=${fp}, primary=${isPrimaryKey}, timeout=${info.isTimeout}).`,
          info.message
        );
        continue;
      }

      ultimoStatus = response.status;

      if (response.ok) {
        let json: any;
        try {
          json = await response.json();
        } catch (error) {
          houveRespostaInvalida = true;
          console.error(
            `JSON HTTP inválido no projeto ${keyIndex + 1} (fp=${fp}, primary=${isPrimaryKey}).`,
            error
          );
          continue;
        }

        const texto: string | undefined =
          json?.candidates?.[0]?.content?.parts?.[0]?.text;

        if (!texto) {
          houveRespostaVazia = true;
          console.error(
            `Resposta vazia do Gemini no projeto ${keyIndex + 1} (fp=${fp}, primary=${isPrimaryKey}).`
          );
          continue;
        }

        try {
          const nomes = validarEFormatarJson(texto);
          if (!isPrimaryKey) {
            console.warn(
              `Fallback usado: uid=${uid} base=${baseIndex + 1} -> chave=${keyIndex + 1} (fp=${fp}).`
            );
          }
          return {
            texto: JSON.stringify({ nomes }),
            nomes,
          };
        } catch (error) {
          houveRespostaInvalida = true;
          console.error(
            `Saída JSON inválida do Gemini no projeto ${keyIndex + 1} (fp=${fp}).`,
            error
          );
          continue;
        }
      }

      const errorBody = await response.text().catch(() => "");
      console.error(
        `Gemini HTTP ${response.status} — projeto ${keyIndex + 1}/${GEMINI_KEYS.length} (fp=${fp}, primary=${isPrimaryKey})`,
        errorBody.substring(0, 500)
      );

      if (response.status === 429) {
        houve429 = true;
        colocarEmCooldown(keyIndex, fp);
        continue;
      }

      if (response.status === 401 || response.status === 403) {
        colocarEmCooldown(keyIndex, fp);
        continue;
      }

      if (
        response.status === 500 ||
        response.status === 502 ||
        response.status === 503 ||
        response.status === 504
      ) {
        continue;
      }

      throw new HttpsError(
        "failed-precondition",
        `O Gemini recusou o pedido (HTTP ${response.status}). Verifique o modelo ${GEMINI_MODEL} ou o formato da imagem.`
      );
    }

    if (houve429) {
      throw new HttpsError(
        "resource-exhausted",
        "Limite de requisições (HTTP 429) atingido nas chaves Gemini testadas. Aguarde 1 minuto e tente novamente."
      );
    }

    if (ultimoStatus === 401) {
      throw new HttpsError(
        "unauthenticated",
        "Chave Gemini não autorizada (HTTP 401). Se acabou de criar uma auth key, aguarde até 1 minuto para ativar."
      );
    }

    if (ultimoStatus === 403 || houveErroSecret) {
      throw new HttpsError(
        "permission-denied",
        "Acesso negado na chave ou no Secret Manager (HTTP 403). Confirme se a chave está restrita à Gemini API e não bloqueada."
      );
    }

    if (
      ultimoStatus === 500 ||
      ultimoStatus === 502 ||
      ultimoStatus === 503 ||
      ultimoStatus === 504
    ) {
      throw new HttpsError(
        "unavailable",
        `Servidores do Gemini temporariamente instáveis (HTTP ${ultimoStatus}). Tente novamente em instantes.`
      );
    }

    if (houveTimeout) {
      throw new HttpsError(
        "deadline-exceeded",
        "O processamento da foto excedeu o tempo limite (45s). Tente com uma foto mais recortada ou melhor iluminação."
      );
    }

    if (houveErroRede) {
      throw new HttpsError(
        "unavailable",
        "Falha de ligação entre o servidor e o Gemini. Tente novamente."
      );
    }

    if (houveRespostaVazia) {
      throw new HttpsError(
        "data-loss",
        "O Gemini respondeu sem conteúdo para esta imagem. Fotografe a lista mais de perto e com foco."
      );
    }

    if (houveRespostaInvalida) {
      throw new HttpsError(
        "internal",
        "O Gemini devolveu um formato inválido que não pôde ser lido. Tente novamente."
      );
    }

    throw new HttpsError(
      "unavailable",
      "Não foi possível concluir a leitura da foto após tentar as chaves disponíveis."
    );
  }
);
