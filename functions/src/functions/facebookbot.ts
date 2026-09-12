import { admin } from "../shared/admin";
import {
  onSchedule,
  ScheduledEvent,
} from 'firebase-functions/v2/scheduler';

import {
  onCall,
  HttpsError,
  CallableRequest,
} from 'firebase-functions/v2/https';

import { setGlobalOptions } from 'firebase-functions/v2';
import { defineSecret } from "firebase-functions/params";


import puppeteer from 'puppeteer-core';
import chromium from '@sparticuz/chromium';
import { codeToHtml } from 'shiki';

// ============================================================
// FIREBASE
// ============================================================


const db = admin.firestore();

setGlobalOptions({
  region: 'us-central1',
});

// ============================================================
// CONFIGURAÇÃO
// ============================================================

const PAGE_ID = defineSecret("FACEBOOK_PAGE_ID");
const PAGE_ACCESS_TOKEN = defineSecret("FACEBOOK_PAGE_TOKEN");
const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY_6");

// Graph API
const GRAPH_API_VERSION = 'v23.0';

// Gemini
const GEMINI_TEXT_MODEL = 'gemini-3.6-flash';

// Secrets utilizados pelas functions
const SECRET_NAMES = [
  'FACEBOOK_PAGE_ID',
  'FACEBOOK_PAGE_TOKEN',
  'GEMINI_API_KEY_6',
];

// ============================================================
// VERIFICAÇÃO DE CONFIGURAÇÃO
// ============================================================

function checkRequiredEnv(): void {
  const missing: string[] = [];

  if (!PAGE_ID.value()) {
    missing.push('FACEBOOK_PAGE_ID');
  }

  if (!PAGE_ACCESS_TOKEN.value()) {
    missing.push('FACEBOOK_PAGE_TOKEN');
  }

  if (!GEMINI_API_KEY.value()) {
    missing.push('GEMINI_API_KEY_6');
  }

  if (missing.length > 0) {
    throw new Error(
      `Variáveis de ambiente faltando: ${missing.join(', ')}`
    );
  }
}

// ============================================================
// TIPOS
// ============================================================

type Language =
  | 'html'
  | 'css'
  | 'javascript'
  | 'typescript'
  | 'python'
  | 'java'
  | 'sql';

interface HttpError extends Error {
  httpStatus?: number;
}

interface Logger {
  step(name: string, detail?: string): void;
  start(name: string): void;
  end(name: string, detail?: string): number | null;
}

interface FacebookPostResult {
  id: string;
}

interface TopicBankEntry {
  id: string;
  topic: string;
  category: string;
}

interface PendingExerciseAnswer {
  id: string;
  title: string;
  correctAnswer: string;
  [key: string]: unknown;
}

interface GeneratedLessonContent {
  language: Language;
  topic: string;
  difficulty: string;
  title: string;
  code: string;
  explanation: string;
  exercise: string;
  correctAnswer: string;
  caption: string;
  hashtags: string[];
}

interface ScheduledPostDoc {
  message: string;
  link?: string | null;
  publishAt: admin.firestore.Timestamp;
  status: 'pending' | 'published' | 'error';
}

// ============================================================
// LOG
// ============================================================

function makeLogger(runId: string): Logger {
  const timers: Record<string, number> = {};

  return {
    step(name: string, detail?: string): void {
      console.log(
        `[${runId}] ${name}${detail ? `: ${detail}` : ''}`
      );
    },

    start(name: string): void {
      timers[name] = Date.now();

      console.log(
        `[${runId}] ${name}: iniciando`
      );
    },

    end(name: string, detail?: string): number | null {
      const elapsed = timers[name]
        ? Date.now() - timers[name]
        : null;

      const elapsedText =
        elapsed !== null
          ? ` (${elapsed}ms)`
          : '';

      console.log(
        `[${runId}] ${name}: concluído` +
        `${detail ? ` — ${detail}` : ''}` +
        elapsedText
      );

      return elapsed;
    },
  };
}

// ============================================================
// RETRY
// ============================================================

const RETRY_DELAYS_MS = [
  0,
  5000,
  15000,
  30000,
];

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => {
    setTimeout(resolve, ms);
  });
}

function isRetryableStatus(
  status?: number
): boolean {
  return (
    status === 429 ||
    (
      status !== undefined &&
      status >= 500 &&
      status < 600
    )
  );
}

async function withRetry<T>(
  fn: () => Promise<T>,
  {
    log,
    label,
  }: {
    log: Logger;
    label: string;
  }
): Promise<T> {
  let lastError: HttpError | undefined;

  for (
    let attempt = 0;
    attempt < RETRY_DELAYS_MS.length;
    attempt++
  ) {
    if (RETRY_DELAYS_MS[attempt] > 0) {
      await sleep(
        RETRY_DELAYS_MS[attempt]
      );
    }

    try {
      return await fn();
    } catch (error) {
      lastError = error as HttpError;

      const status = lastError.httpStatus;
      const attemptNum = attempt + 1;

      if (
        !isRetryableStatus(status) ||
        attemptNum === RETRY_DELAYS_MS.length
      ) {
        log.step(
          `${label} falhou definitivamente`,
          `tentativa ${attemptNum}, ${lastError.message}`
        );

        throw lastError;
      }

      log.step(
        `${label} falhou, vai tentar novamente`,
        `tentativa ${attemptNum}, status ${status}`
      );
    }
  }

  throw lastError;
}

// ============================================================
// FACEBOOK — POST DE TEXTO
// ============================================================

async function publishToFacebook({
  message,
  link,
}: {
  message: string;
  link?: string | null;
}): Promise<FacebookPostResult> {
  const url =
    `https://graph.facebook.com/` +
    `${GRAPH_API_VERSION}/${PAGE_ID.value()}/feed`;

  const params = new URLSearchParams({
    message,
    access_token: PAGE_ACCESS_TOKEN.value(),
  });

  if (link) {
    params.append('link', link);
  }

  const response = await fetch(
    url,
    {
      method: 'POST',
      body: params,
    }
  );

  const data = await response.json();

  if (data.error) {
    const error: HttpError = new Error(
      `Erro Facebook API: ${data.error.message}`
    );

    error.httpStatus = response.status;

    throw error;
  }

  return data as FacebookPostResult;
}

// ============================================================
// FACEBOOK — POST DE IMAGEM
// ============================================================

async function publishImageToFacebook({
  imageUrl,
  message,
}: {
  imageUrl: string;
  message: string;
}): Promise<FacebookPostResult> {
  if (!PAGE_ID.value() || !PAGE_ACCESS_TOKEN.value()) {
    throw new Error(
      'Facebook não configurado.'
    );
  }

  const url =
    `https://graph.facebook.com/` +
    `${GRAPH_API_VERSION}/${PAGE_ID.value()}/photos`;

  const params = new URLSearchParams({
    url: imageUrl,
    message,
    access_token: PAGE_ACCESS_TOKEN.value(),
  });

  const response = await fetch(
    url,
    {
      method: 'POST',
      body: params,
    }
  );

  const data = await response.json();

  if (data.error) {
    const error: HttpError = new Error(
      `Erro Facebook API: ${data.error.message}`
    );

    error.httpStatus = response.status;

    throw error;
  }

  return {
    id: data.post_id || data.id,
  };
}

// ============================================================
// LINGUAGENS
// ============================================================

const LANGUAGES: Language[] = [
  'html',
  'css',
  'javascript',
  'typescript',
  'python',
  'java',
  'sql',
];

// ============================================================
// BANCO DE TEMAS
// ============================================================

const TOPIC_SEED:
  Record<Language, Record<string, string[]>> = {

  html: {
    forms: [
      'form',
      'input',
      'button',
      'label',
      'select',
    ],

    estrutura: [
      'tags semânticas',
      'table',
      'div e span',
    ],

    midia: [
      'img',
      'video',
      'audio',
    ],

    links: [
      'a',
    ],
  },

  css: {
    layout: [
      'flexbox',
      'grid',
      'position',
    ],

    visual: [
      'border-radius',
      'box-shadow',
      'cores e gradientes',
    ],

    interacao: [
      'animation',
      'transition',
      'hover',
    ],

    responsivo: [
      'media query',
      'unidades relativas',
    ],
  },

  javascript: {
    variaveis: [
      'let e const',
      'escopo de variáveis',
    ],

    controle_fluxo: [
      'if/else',
      'switch',
      'for',
      'while',
    ],

    arrays: [
      'array',
      'map',
      'filter',
      'reduce',
    ],

    assincronismo: [
      'fetch',
      'async/await',
      'promises',
    ],
  },

  typescript: {
    tipos: [
      'types',
      'interfaces',
      'enums',
    ],

    avancado: [
      'generics',
      'classes',
    ],
  },

  python: {
    basico: [
      'print',
      'input',
      'variáveis',
    ],

    controle_fluxo: [
      'if',
      'loops',
    ],

    estruturas: [
      'listas',
      'dicionários',
      'tuplas',
    ],

    funcoes: [
      'funções',
      'parâmetros',
    ],
  },

  java: {
    poo: [
      'classes',
      'objetos',
      'métodos',
    ],

    colecoes: [
      'ArrayList',
      'HashMap',
    ],

    controle_fluxo: [
      'if',
      'for',
      'Scanner',
    ],
  },

  sql: {
    consulta: [
      'SELECT',
      'WHERE',
      'ORDER BY',
    ],

    escrita: [
      'INSERT',
      'UPDATE',
      'DELETE',
    ],

    agregacao: [
      'GROUP BY',
      'JOIN',
    ],
  },
};

// ============================================================
// SEED DO BANCO DE TEMAS
// ============================================================

async function seedTopicBankIfNeeded(): Promise<number> {
  let batch = db.batch();

  let added = 0;
  let operations = 0;

  for (
    const language of Object.keys(TOPIC_SEED) as Language[]
  ) {
    const categories = TOPIC_SEED[language];

    for (
      const category of Object.keys(categories)
    ) {
      for (
        const topic of categories[category]
      ) {
        const docId =
          `${language}__${category}__${topic}`
            .replace(/[/\s]/g, '_');

        const ref =
          db.collection('topicBank').doc(docId);

        const existing =
          await ref.get();

        if (!existing.exists) {
          batch.set(ref, {
            language,
            category,
            topic,
            used: false,
            createdAt:
              admin.firestore.FieldValue
                .serverTimestamp(),
          });

          added++;
          operations++;

          if (operations >= 450) {
            await batch.commit();

            batch = db.batch();
            operations = 0;
          }
        }
      }
    }
  }

  if (operations > 0) {
    await batch.commit();
  }

  return added;
}

// ============================================================
// LINGUAGENS RECENTES
// ============================================================

async function getRecentLanguages(
  limit = 2
): Promise<Language[]> {
  const snapshot =
    await db
      .collection('postHistory')
      .orderBy(
        'publishedAt',
        'desc'
      )
      .limit(limit)
      .get();

  return snapshot.docs.map(
    (doc) =>
      doc.data().language as Language
  );
}

// ============================================================
// ÚLTIMA CATEGORIA
// ============================================================

async function getLastCategory(): Promise<string | null> {
  const snapshot =
    await db
      .collection('postHistory')
      .orderBy(
        'publishedAt',
        'desc'
      )
      .limit(1)
      .get();

  if (snapshot.empty) {
    return null;
  }

  return (
    snapshot.docs[0]
      .data()
      .category as string
  ) || null;
}

// ============================================================
// ESCOLHER LINGUAGEM
// ============================================================

function pickLanguage(
  recentLanguages: Language[]
): Language {
  let candidates =
    LANGUAGES.slice();

  if (
    recentLanguages.length >= 2 &&
    recentLanguages[0] === recentLanguages[1]
  ) {
    candidates =
      candidates.filter(
        (lang) =>
          lang !== recentLanguages[0]
      );
  }

  return candidates[
    Math.floor(
      Math.random() *
      candidates.length
    )
  ];
}

// ============================================================
// ESCOLHER TEMA
// ============================================================

async function pickTopic(
  language: Language,
  log: Logger
): Promise<TopicBankEntry> {

  let snapshot =
    await db
      .collection('topicBank')
      .where(
        'language',
        '==',
        language
      )
      .where(
        'used',
        '==',
        false
      )
      .get();

  if (snapshot.empty) {

    log.step(
      'Reciclando banco de temas',
      `nenhum tema pendente para ${language}`
    );

    const allForLanguage =
      await db
        .collection('topicBank')
        .where(
          'language',
          '==',
          language
        )
        .get();

    if (allForLanguage.empty) {
      throw new Error(
        `Nenhum tema cadastrado para ${language}. ` +
        `Rode seedTopicBank primeiro.`
      );
    }

    let resetBatch =
      db.batch();

    let operations = 0;

    for (
      const doc of allForLanguage.docs
    ) {
      resetBatch.update(
        doc.ref,
        {
          used: false,
        }
      );

      operations++;

      if (operations >= 450) {
        await resetBatch.commit();

        resetBatch = db.batch();
        operations = 0;
      }
    }

    if (operations > 0) {
      await resetBatch.commit();
    }

    snapshot =
      await db
        .collection('topicBank')
        .where(
          'language',
          '==',
          language
        )
        .where(
          'used',
          '==',
          false
        )
        .get();
  }

  const lastCategory =
    await getLastCategory();

  const docs =
    snapshot.docs;

  const preferred =
    lastCategory
      ? docs.filter(
          (doc) =>
            doc.data().category !==
            lastCategory
        )
      : docs;

  const pool =
    preferred.length > 0
      ? preferred
      : docs;

  const shuffled =
    pool
      .slice()
      .sort(
        () =>
          Math.random() - 0.5
      );

  for (
    const candidate of shuffled
  ) {
    try {

      const reserved =
        await db.runTransaction(
          async (tx) => {

            const freshDoc =
              await tx.get(
                candidate.ref
              );

            if (
              !freshDoc.exists ||
              freshDoc.data()?.used === true
            ) {
              return null;
            }

            tx.update(
              candidate.ref,
              {
                used: true,
                reservedAt:
                  admin.firestore
                    .FieldValue
                    .serverTimestamp(),
              }
            );

            return {
              id: freshDoc.id,
              ...freshDoc.data(),
            } as TopicBankEntry;
          }
        );

      if (reserved) {
        return {
          id: reserved.id,
          topic: reserved.topic,
          category: reserved.category,
        };
      }

    } catch (error) {

      log.step(
        'Falha ao reservar tema',
        `${candidate.id}: ${
          (error as Error).message
        }`
      );
    }
  }

  throw new Error(
    `Não foi possível reservar tema para ${language}.`
  );
}

// ============================================================
// EXERCÍCIO PENDENTE
// ============================================================

async function getPendingExerciseAnswer():
  Promise<PendingExerciseAnswer | null> {

  const snapshot =
    await db
      .collection('postHistory')
      .where(
        'hadExercise',
        '==',
        true
      )
      .where(
        'answerRevealed',
        '==',
        false
      )
      .orderBy(
        'publishedAt',
        'desc'
      )
      .limit(1)
      .get();

  if (snapshot.empty) {
    return null;
  }

  const doc =
    snapshot.docs[0];

  return {
    id: doc.id,
    ...doc.data(),
  } as PendingExerciseAnswer;
}

// ============================================================
// GEMINI
// ============================================================

async function generateLesson({
  language,
  topic,
  includeExercise,
}: {
  language: Language;
  topic: string;
  includeExercise: boolean;
}): Promise<GeneratedLessonContent> {

  if (!GEMINI_API_KEY.value()) {
    throw new Error(
      'GEMINI_API_KEY_6 não configurada.'
    );
  }

  const exerciseInstruction =
    includeExercise

      ? `
EXERCÍCIO:
Crie uma frase para completar lacuna.

Use EXATAMENTE duas alternativas:

A) alternativa 1
B) alternativa 2

Apenas UMA está correta.

NÃO revele a resposta no campo exercise.

Coloque a resposta correta separadamente
no campo correctAnswer como "A" ou "B".
`

      : `
EXERCÍCIO:
Não criar exercício.

exercise deve ser "".
correctAnswer deve ser "".
`;

  const systemInstruction =
    'Você é um professor de programação com mais de 15 anos de experiência ensinando iniciantes. ' +
    'Escreva como uma pessoa real: amigável, motivadora e natural. ' +
    'Nunca use linguagem robótica ou frases típicas de IA. ' +
    'Nunca diga "como IA". ' +
    'Nunca diga "gerado automaticamente". ' +
    'No máximo 2 emojis em toda a publicação.';

  const prompt = `
Crie UMA publicação completa para Facebook ensinando:

CONCEITO:
"${topic}"

LINGUAGEM:
${language.toUpperCase()}

NÍVEL:
Escolha entre Iniciante, Básico ou Intermediário.

CÓDIGO:
- deve funcionar corretamente;
- máximo 12 linhas;
- código simples;
- sem erros;
- ensinar apenas "${topic}".

EXPLICAÇÃO:
- máximo 3 frases;
- linguagem simples;
- adequada para iniciantes.

${exerciseInstruction}

LEGENDA:
- tom de professor;
- natural;
- amigável;
- máximo 3 parágrafos curtos;
- máximo 2 emojis.

HASHTAGS:
Entre 5 e 8 hashtags.

Responda APENAS JSON puro.

Formato:

{
  "difficulty": "Iniciante",
  "title": "Título",
  "code": "código",
  "explanation": "explicação",
  "exercise": "",
  "correctAnswer": "",
  "caption": "legenda",
  "hashtags": [
    "#Programacao",
    "#JavaScript"
  ]
}
`;

  const response =
    await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/` +
      `${GEMINI_TEXT_MODEL}:generateContent?key=${GEMINI_API_KEY.value()}`,
      {
        method: 'POST',

        headers: {
          'Content-Type':
            'application/json',
        },

        body: JSON.stringify({
          system_instruction: {
            parts: [
              {
                text: systemInstruction,
              },
            ],
          },

          contents: [
            {
              parts: [
                {
                  text: prompt,
                },
              ],
            },
          ],

          generationConfig: {
            response_mime_type:
              'application/json',
          },
        }),
      }
    );

  const data =
    await response.json();

  if (data.error) {
    throw new Error(
      `Erro Gemini: ${data.error.message}`
    );
  }

  const rawText:
    string | undefined =
    data
      .candidates?.[0]
      ?.content?.parts?.[0]
      ?.text;

  if (!rawText) {
    throw new Error(
      'Gemini retornou resposta vazia.'
    );
  }

  let parsed: any;

  try {
    parsed =
      JSON.parse(rawText);
  } catch {
    throw new Error(
      'Gemini retornou JSON inválido.'
    );
  }

  return {
    language,
    topic,

    difficulty:
      parsed.difficulty ||
      'Iniciante',

    title:
      parsed.title ||
      topic,

    code:
      parsed.code ||
      '',

    explanation:
      parsed.explanation ||
      '',

    exercise:
      parsed.exercise ||
      '',

    correctAnswer:
      parsed.correctAnswer ||
      '',

    caption:
      parsed.caption ||
      '',

    hashtags:
      Array.isArray(
        parsed.hashtags
      )
        ? parsed.hashtags
        : [],
  };
}

// ============================================================
// GERADOR DE HTML
//
// Gemini
// ↓
// Shiki (codeToHtml)
// ↓
// HTML com highlight
// ↓
// template do card
// ============================================================

// Largura fixa em 1080px (padrão de feed mobile). A altura da
// imagem se ADAPTA ao card: card cresce/encolhe com o número
// de linhas de código (dentro de limites), e a imagem tem
// exatamente a altura do card + margem — sem sobra vazia.
const IMAGE_WIDTH = 1080;
const CODE_AREA_WIDTH = 1000;
const CODE_AREA_MAX_HEIGHT = 1180;
const MIN_IMAGE_HEIGHT = 780;
const MAX_IMAGE_HEIGHT = 1500;

const CODE_FONT =
  "'JetBrains Mono', ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace";

// Tamanho de fonte confortável e fixo; só encolhe (nunca abaixo
// de CODE_FONT_SIZE_MIN) quando o código é longo demais para
// caber em CODE_AREA_MAX_HEIGHT sem cortar.
const CODE_FONT_SIZE = 24;
const CODE_LINE_HEIGHT = 38;
const CODE_FONT_SIZE_MIN = 14;

function escapeHtml(
  value: string
): string {
  return value
    .replace(
      /&/g,
      '&amp;'
    )
    .replace(
      /</g,
      '&lt;'
    )
    .replace(
      />/g,
      '&gt;'
    )
    .replace(
      /"/g,
      '&quot;'
    )
    .replace(
      /'/g,
      '&apos;'
    );
}

// ------------------------------------------------------------
// IDENTIDADE VISUAL POR LINGUAGEM
// Fundo sólido de marca por linguagem (estilo cartão simples) +
// ícone (SVG inline) fiel ao logo oficial ao lado do título.
// ------------------------------------------------------------

interface LanguageStyle {
  background: string;
  icon: string;
}

const LANGUAGE_STYLES: Record<Language, LanguageStyle> = {
  html: {
    background: 'linear-gradient(160deg, #FF6B35 0%, #E44D26 55%, #C23A16 100%)',
    icon: `<path d="M4 3h24l-2.2 24.4L16 29.5 6.2 27.4 4 3Z" fill="#fff" opacity="0.15"/>
      <path d="M16 5.6v21.8l7.9-2.2 1.8-19.6H16Z" fill="#fff" opacity="0.1"/>
      <path d="M16 13.1h-4.9l-.3-3.3H16V6.6H8l.9 9.9h7.1v-3.4Z" fill="#fff"/>
      <path d="M16 19.9h-3.4l-.2-2.6H9.2l.5 5.3 6.3 1.7v-4.4Z" fill="#fff"/>
      <path d="M16 13.1v3.2h4.1l-.4 4.3-3.7 1v4.4l6.3-1.7.9-9.6H16Z" fill="#fff" opacity="0.85"/>
      <path d="M16 6.6v3.2h7.7l.3-3.2H16Z" fill="#fff" opacity="0.85"/>`,
  },

  css: {
    background: 'linear-gradient(160deg, #4C8DFF 0%, #2965F1 55%, #1B45B8 100%)',
    icon: `<path d="M4 3h24l-2.2 24.4L16 29.5 6.2 27.4 4 3Z" fill="#fff" opacity="0.15"/>
      <path d="M16 5.6v21.8l7.9-2.2 1.8-19.6H16Z" fill="#fff" opacity="0.1"/>
      <path d="M16 13.4h6.9l.3-3.3H16V6.6h9.5l-.1 1.3-1 10.7H16v-3.2Z" fill="#fff"/>
      <path d="M16 19.9h3.4l-.2 2.7-3.2.9v4.4l6.2-1.7.8-8.5H16v2.2Z" fill="#fff"/>
      <path d="M16 13.4v3.2h-3.2l.3 3.5 2.9.8v4.4l-6.2-1.7-.4-4.9h3.1l.1 1.6 3.1.8" fill="#fff" opacity="0.85"/>
      <path d="M9 6.6h7v3.5H9.4L9 6.6Z" fill="#fff" opacity="0.85"/>`,
  },

  javascript: {
    background: 'linear-gradient(160deg, #FDE547 0%, #F0DB4F 55%, #D4BC1F 100%)',
    icon: `<path d="M16.9 22.6c.5.9 1.2 1.5 2.4 1.5 1 0 1.7-.5 1.7-1.2 0-.8-.7-1.1-1.9-1.6l-.6-.3c-1.9-.8-3.1-1.8-3.1-3.9 0-1.9 1.5-3.4 3.8-3.4 1.6 0 2.8.6 3.6 2l-2 1.3c-.4-.8-.9-1.1-1.6-1.1-.7 0-1.2.5-1.2 1.1 0 .7.4 1 1.6 1.5l.6.3c2.2 1 3.4 1.9 3.4 4.1 0 2.3-1.8 3.6-4.2 3.6-2.3 0-3.8-1.1-4.6-2.6l2.1-1.3Z" fill="#1a1a1a"/>
      <path d="M9 22.9c.4.7.9 1.2 1.8 1.2.9 0 1.5-.4 1.5-1.7v-8.9h2.5v9.3c0 2.6-1.5 3.8-3.7 3.8-2 0-3.2-1-3.8-2.3L9 22.9Z" fill="#1a1a1a"/>`,
  },

  typescript: {
    background: 'linear-gradient(160deg, #4E96E0 0%, #3178C6 55%, #1F5296 100%)',
    icon: `<path d="M17.6 16.2H21v-2H12v2h3.4v9.3h2.2v-9.3Z" fill="#fff"/>
      <path d="M22 22.3c.5.8 1.2 1.4 2.3 1.4 1 0 1.6-.5 1.6-1.1 0-.8-.6-1-1.7-1.5l-.6-.3c-1.7-.7-2.8-1.6-2.8-3.5 0-1.7 1.3-3 3.4-3 1.4 0 2.5.5 3.2 1.8l-1.8 1.1c-.4-.7-.8-1-1.4-1-.6 0-1 .4-1 1 0 .7.4.9 1.4 1.4l.6.2c2 .9 3.1 1.7 3.1 3.7 0 2-1.6 3.2-3.8 3.2-2.1 0-3.5-1-4.1-2.3l1.6-1.1Z" fill="#fff"/>`,
  },

  python: {
    background: 'linear-gradient(160deg, #4B8BC4 0%, #3776AB 45%, #FFD43B 100%)',
    icon: `<path d="M15.9 3c-4.6 0-4.3 2-4.3 2v2.1h4.4v.6H9.6S6 7.3 6 12s3.1 4.5 3.1 4.5h1.9v-2.6s-.1-3.1 3-3.1h4.3s2.9.1 2.9-2.8V5.9S21.6 3 15.9 3Zm-2.4 1.6c.5 0 .9.4.9.9s-.4.9-.9.9-.9-.4-.9-.9.4-.9.9-.9Z" fill="#fff"/>
      <path d="M16.1 29c4.6 0 4.3-2 4.3-2v-2.1h-4.4v-.6h6.4s3.6.4 3.6-4.3-3.1-4.5-3.1-4.5h-1.9v2.6s.1 3.1-3 3.1h-4.3s-2.9-.1-2.9 2.8v4.1s-.4 2.9 5.3 2.9Zm2.4-1.6c-.5 0-.9-.4-.9-.9s.4-.9.9-.9.9.4.9.9-.4.9-.9.9Z" fill="#fff" opacity="0.85"/>`,
  },

  java: {
    background: 'linear-gradient(160deg, #F0654A 0%, #EA2D2E 55%, #B81A1B 100%)',
    icon: `<path d="M12.7 22.4s-1.3.8.9 1c2.7.3 4.1.3 7-.2 0 0 .8.5 1.9.9-6.7 2.9-15.2-.2-9.8-1.7Z" fill="#fff"/>
      <path d="M11.9 19s-1.5 1.1.7 1.3c2.9.3 5.2.3 9.2-.4 0 0 .5.5 1.4.8-8.1 2.4-17.1.2-11.3-1.7Z" fill="#fff"/>
      <path d="M18.3 13.6c1.6 1.9-.4 3.5-.4 3.5s4-2 2.1-4.6c-1.7-2.4-3-3.6 4.1-7.8 0 0-11.2 2.8-5.8 8.9Z" fill="#fff"/>
      <path d="M24.6 24.5s1 .8-1.1 1.5c-4 1.2-16.8 1.5-20.4 0-1.3-.5.9-1.3 1.6-1.4.7-.2 1.1-.1 1.1-.1-1.3-.9-8.1 1.7-3.5 2.5 12.7 2 23.1-.9 22.3-2.5Z" fill="#fff"/>
      <path d="M13.3 15.7s-5.8 1.4-2 1.9c1.6.2 4.9.2 7.9-.1 2.5-.2 5-.7 5-.7s-.9.4-1.5.8c-6.1 1.6-17.9.9-14.5-.8 2.9-1.4 5.1-1.1 5.1-1.1Z" fill="#fff"/>
      <path d="M21.9 21.1c6.2-3.2 3.3-6.3 1.3-5.9-.5.1-.7.2-.7.2s.2-.3.5-.4c3.9-1.4 6.9 4.1-1.3 6.3 0 0 .1-.1.2-.2Z" fill="#fff"/>`,
  },

  sql: {
    background: 'linear-gradient(160deg, #FFAA4D 0%, #F29111 55%, #C46E05 100%)',
    icon: `<ellipse cx="16" cy="8" rx="10" ry="4" fill="#fff"/>
      <path d="M6 8v6c0 2.2 4.5 4 10 4s10-1.8 10-4V8" fill="none" stroke="#fff" stroke-width="2"/>
      <path d="M6 14v6c0 2.2 4.5 4 10 4s10-1.8 10-4v-6" fill="none" stroke="#fff" stroke-width="2"/>
      <path d="M6 20v3c0 2.2 4.5 4 10 4s10-1.8 10-4v-3" fill="none" stroke="#fff" stroke-width="2"/>`,
  },
};

function languageDisplayName(language: Language): string {
  const names: Record<Language, string> = {
    html: 'HTML',
    css: 'CSS',
    javascript: 'JavaScript',
    typescript: 'TypeScript',
    python: 'Python',
    java: 'Java',
    sql: 'SQL',
  };

  return names[language];
}

interface GeneratedCodeCard {
  html: string;
  imageHeight: number;
}

async function generateCodeHtml({
  code,
  language,
}: {
  code: string;
  language: Language;
  title: string;
  difficulty: string;
}): Promise<GeneratedCodeCard> {

  const highlightedCode =
    await codeToHtml(
      code,
      {
        lang: language,
        theme: 'github-dark',
      }
    );

  const lines = code.split('\n');
  const lineCount = lines.length;

  const lineNumbers =
    Array.from(
      { length: lineCount },
      (_, index) => index + 1
    )
      .map(
        (n) =>
          `<span class="line-number">${n}</span>`
      )
      .join('');

  // Fonte de código com tamanho fixo e confortável de ler — o
  // que se adapta ao conteúdo é a ALTURA DO CARD, não a fonte.
  // Poucas linhas → card baixo. Muitas linhas → card alto, até
  // o teto de CODE_AREA_MAX_HEIGHT, onde a fonte diminui para
  // caber sem cortar (código sempre completo e legível).
  const naturalCodeHeight = lineCount * CODE_LINE_HEIGHT;
  const codeAreaHeight = Math.min(naturalCodeHeight, CODE_AREA_MAX_HEIGHT);

  const overflowRatio = naturalCodeHeight > CODE_AREA_MAX_HEIGHT
    ? CODE_AREA_MAX_HEIGHT / naturalCodeHeight
    : 1;

  const effectiveFontSize = Math.max(
    CODE_FONT_SIZE_MIN,
    Math.round(CODE_FONT_SIZE * overflowRatio)
  );

  const effectiveLineHeight = Math.max(
    Math.round(effectiveFontSize * 1.4),
    Math.round(CODE_LINE_HEIGHT * overflowRatio)
  );

  const style = LANGUAGE_STYLES[language];
  const langLabel = languageDisplayName(language);

  // Cabeçalho (barra de bolinhas + título) soma ~120px fixos;
  // o restante da imagem acompanha a altura do código.
  const chromeHeight = 120;
  const cardPadding = 64; // margem entre card e bordas da imagem
  const rawImageHeight = codeAreaHeight + chromeHeight + cardPadding;

  const imageHeight = Math.min(
    MAX_IMAGE_HEIGHT,
    Math.max(MIN_IMAGE_HEIGHT, rawImageHeight)
  );

  const htmlOutput = `
<!DOCTYPE html>
<html lang="pt-BR">
<head>
<meta charset="UTF-8" />
<style>
  * {
    margin: 0;
    padding: 0;
    box-sizing: border-box;
    -webkit-font-smoothing: antialiased;
    text-rendering: optimizeLegibility;
  }

  html, body {
    width: ${IMAGE_WIDTH}px;
    height: ${imageHeight}px;
  }

  body {
    font-family: -apple-system, 'Segoe UI', Arial, sans-serif;
    background: ${style.background};
    position: relative;
    overflow: hidden;
  }

  .stage {
    position: absolute;
    top: 0;
    left: 0;
    width: ${IMAGE_WIDTH}px;
    height: ${imageHeight}px;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  /* ---------------------------------------------------------
     CARD — fundo sólido/gradiente da linguagem, cartão escuro
     centralizado, estilo simples (referência: janela macOS)
  --------------------------------------------------------- */

  .card {
    position: relative;
    width: ${CODE_AREA_WIDTH + 80}px;
    border-radius: 28px;
    background: #14161E;
    box-shadow:
      0 40px 90px rgba(0, 0, 0, 0.35),
      0 0 0 1px rgba(255, 255, 255, 0.05);
    overflow: hidden;
  }

  .window-bar {
    position: relative;
    display: flex;
    align-items: center;
    height: 72px;
    padding: 0 32px;
  }

  .window-dots {
    display: flex;
    align-items: center;
    gap: 10px;
  }

  .dot {
    width: 16px;
    height: 16px;
    border-radius: 50%;
  }

  .dot-red { background: #FF5F57; }
  .dot-yellow { background: #FEBC2E; }
  .dot-green { background: #28C840; }

  .window-title {
    position: absolute;
    left: 0;
    right: 0;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10px;
    pointer-events: none;
  }

  .window-title .lang-icon {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 26px;
    height: 26px;
  }

  .window-title span {
    color: #F0F6FC;
    font-size: 24px;
    font-weight: 700;
    letter-spacing: 0.3px;
  }

  .code-area {
    display: flex;
    width: ${CODE_AREA_WIDTH}px;
    height: ${codeAreaHeight}px;
    margin: 8px auto 44px;
    overflow: hidden;
  }

  .line-numbers {
    display: flex;
    flex-direction: column;
    padding: 0 26px 0 40px;
    text-align: right;
    flex-shrink: 0;
  }

  .line-number {
    color: #4A5264;
    font-family: ${CODE_FONT};
    font-size: ${effectiveFontSize}px;
    line-height: ${effectiveLineHeight}px;
    height: ${effectiveLineHeight}px;
  }

  .code-content {
    flex: 1;
    padding-right: 40px;
    overflow: hidden;
  }

  .code-content pre {
    background: transparent !important;
    font-family: ${CODE_FONT} !important;
    font-size: ${effectiveFontSize}px !important;
    line-height: ${effectiveLineHeight}px !important;
    white-space: pre;
    font-variant-ligatures: none;
  }

  .code-content code {
    font-family: ${CODE_FONT} !important;
    font-size: ${effectiveFontSize}px !important;
    line-height: ${effectiveLineHeight}px !important;
  }
</style>
</head>
<body>

  <div class="stage">
    <div class="card">

      <div class="window-bar">
        <div class="window-dots">
          <div class="dot dot-red"></div>
          <div class="dot dot-yellow"></div>
          <div class="dot dot-green"></div>
        </div>
        <div class="window-title">
          <div class="lang-icon">
            <svg width="26" height="26" viewBox="0 0 32 32" xmlns="http://www.w3.org/2000/svg">
              ${style.icon}
            </svg>
          </div>
          <span>${escapeHtml(langLabel)}</span>
        </div>
      </div>

      <div class="code-area">
        <div class="line-numbers">${lineNumbers}</div>
        <div class="code-content">${highlightedCode}</div>
      </div>

    </div>
  </div>

</body>
</html>
`;

  return {
    html: htmlOutput,
    imageHeight,
  };
}


// ============================================================
// HTML → PNG (Puppeteer)
// ============================================================

async function htmlToPng(
  html: string,
  height: number
): Promise<Buffer> {

  const browser =
    await puppeteer.launch({
      headless: true,

      args:
        chromium.args,

      executablePath:
        await chromium.executablePath(),
    });

  try {

    const page =
      await browser.newPage();

    await page.setViewport({
      width: IMAGE_WIDTH,
      height,
      deviceScaleFactor: 2,
    });

    await page.setContent(
      html,
      {
        waitUntil: 'load',
      }
    );

    const screenshot =
      await page.screenshot({
        type: 'png',
        clip: {
          x: 0,
          y: 0,
          width: IMAGE_WIDTH,
          height,
        },
      });

    return Buffer.from(
      screenshot
    );

  } finally {

    await browser.close();
  }
}

// ============================================================
// FIREBASE STORAGE
//
// O arquivo recebe uma URL assinada.
// Isso evita depender de makePublic(), que pode não funcionar
// em buckets com determinadas configurações de segurança.
// ============================================================

async function saveImageToStorage(
  png: Buffer,
  fileName: string
): Promise<{
  url: string;
  path: string;
}> {

  const bucket =
    admin.storage().bucket();

  const path =
    `facebook-posts/${fileName}`;

  const file =
    bucket.file(path);

  await file.save(
    png,
    {
      metadata: {
        contentType:
          'image/png',

        cacheControl:
          'public,max-age=31536000',
      },
    }
  );

  const [url] =
    await file.getSignedUrl({
      version: 'v4',

      action: 'read',

      // Tempo suficiente para o Facebook
      // buscar a imagem.
      expires:
        Date.now() +
        60 * 60 * 1000,
    });

  return {
    url,
    path,
  };
}

// ============================================================
// PIPELINE PRINCIPAL
// ============================================================

async function publishCodeLesson({
  includeExercise = false,
  isFirstOfDay = false,
}: {
  includeExercise?: boolean;
  isFirstOfDay?: boolean;
} = {}): Promise<FacebookPostResult> {

  const runId =
    Date.now().toString(36);

  const log =
    makeLogger(runId);

  log.start(
    'Pipeline total'
  );

  // ----------------------------------------------------------
  // LINGUAGEM
  // ----------------------------------------------------------

  log.step(
    'Escolhendo linguagem'
  );

  const recentLanguages =
    await getRecentLanguages(2);

  const language =
    pickLanguage(
      recentLanguages
    );

  log.step(
    'Linguagem escolhida',
    language
  );

  // ----------------------------------------------------------
  // TEMA
  // ----------------------------------------------------------

  log.step(
    'Buscando tema'
  );

  const {
    topic,
    category,
  } =
    await pickTopic(
      language,
      log
    );

  log.step(
    'Tema escolhido',
    `${topic} (${category})`
  );

  // ----------------------------------------------------------
  // RESPOSTA PENDENTE
  // ----------------------------------------------------------

  let pendingAnswer:
    PendingExerciseAnswer | null =
    null;

  if (isFirstOfDay) {

    pendingAnswer =
      await getPendingExerciseAnswer();

    if (pendingAnswer) {

      log.step(
        'Resposta pendente encontrada',
        pendingAnswer.title
      );
    }
  }

  // ----------------------------------------------------------
  // GEMINI
  // ----------------------------------------------------------

  log.start(
    'Chamada ao Gemini'
  );

  const content =
    await generateLesson({
      language,
      topic,
      includeExercise,
    });

  log.end(
    'Chamada ao Gemini',
    content.title
  );

  // ----------------------------------------------------------
  // HASHTAGS
  // ----------------------------------------------------------

  const hashtagsText =
    content.hashtags
      .map(
        (tag) =>
          tag.startsWith('#')
            ? tag
            : `#${tag}`
      )
      .join(' ');

  // ----------------------------------------------------------
  // LEGENDA
  // ----------------------------------------------------------

  const captionParts:
    string[] = [];

  if (pendingAnswer) {

    captionParts.push(
      `📌 Resposta do desafio de ontem ` +
      `(${pendingAnswer.title}): ` +
      `alternativa ${pendingAnswer.correctAnswer}!`
    );
  }

  captionParts.push(
    content.caption
  );

  captionParts.push(
    content.explanation
  );

  if (
    includeExercise &&
    content.exercise
  ) {

    captionParts.push(
      `💡 Teste seu conhecimento! ` +
      `Comente A ou B:\n` +
      content.exercise
    );
  }

  captionParts.push(
    hashtagsText
  );

  const finalCaption =
    captionParts
      .filter(Boolean)
      .join('\n\n');

  // ----------------------------------------------------------
  // GERAR HTML
  // ----------------------------------------------------------

  log.start(
    'Gerando HTML com Shiki'
  );

  const { html, imageHeight } =
    await generateCodeHtml({
      code: content.code,
      language: content.language,
      title: content.title,
      difficulty: content.difficulty,
    });

  log.end(
    'Gerando HTML com Shiki'
  );

  // ----------------------------------------------------------
  // HTML → PNG
  // ----------------------------------------------------------

  log.start(
    'Convertendo HTML para PNG com Puppeteer'
  );

  const png =
    await htmlToPng(html, imageHeight);

  log.end(
    'Convertendo HTML para PNG com Puppeteer',
    `${png.length} bytes`
  );

  // ----------------------------------------------------------
  // STORAGE
  // ----------------------------------------------------------

  const fileName =
    `${content.language}-` +
    `${Date.now()}-` +
    `${Math.random()
      .toString(36)
      .substring(2, 8)}.png`;

  log.start(
    'Salvando PNG no Firebase Storage'
  );

  const {
    url: imageUrl,
    path: imagePath,
  } =
    await saveImageToStorage(
      png,
      fileName
    );

  log.end(
    'Salvando PNG no Firebase Storage',
    imagePath
  );

  // ----------------------------------------------------------
  // FACEBOOK
  // ----------------------------------------------------------

  log.start(
    'Publicando imagem no Facebook'
  );

  const fbResult =
    await withRetry(
      () =>
        publishImageToFacebook({
          imageUrl,
          message: finalCaption,
        }),
      {
        log,
        label:
          'Publicação da imagem no Facebook',
      }
    );

  log.end(
    'Publicando imagem no Facebook',
    fbResult.id
  );

  // ----------------------------------------------------------
  // HISTÓRICO
  // ----------------------------------------------------------

  log.step(
    'Salvando histórico'
  );

  await db
    .collection('postHistory')
    .add({

      language,

      topic,

      category,

      difficulty:
        content.difficulty,

      title:
        content.title,

      code:
        content.code,

      explanation:
        content.explanation,

      exercise:
        content.exercise,

      correctAnswer:
        content.correctAnswer,

      caption:
        content.caption,

      hashtags:
        content.hashtags,

      // IMAGEM
      imageUrl,

      imagePath,

      hadExercise:
        includeExercise &&
        Boolean(
          content.exercise
        ),

      answerRevealed:
        false,

      facebookPostId:
        fbResult.id,

      status:
        'published',

      publishedAt:
        admin.firestore
          .FieldValue
          .serverTimestamp(),
    });

  // ----------------------------------------------------------
  // MARCAR RESPOSTA COMO REVELADA
  // ----------------------------------------------------------

  if (pendingAnswer) {

    await db
      .collection('postHistory')
      .doc(pendingAnswer.id)
      .update({
        answerRevealed:
          true,
      });
  }

  log.end(
    'Pipeline total',
    `post ${fbResult.id}`
  );

  return fbResult;
}

// ============================================================
// AGENDAMENTO
// ============================================================

function makeScheduledLessonSlot({
  cron,
  label,
  includeExercise,
  isFirstOfDay,
}: {
  cron: string;
  label: string;
  includeExercise: boolean;
  isFirstOfDay: boolean;
}) {

  return onSchedule(
    {
      schedule: cron,

      timeZone:
        'Africa/Maputo',

      memory:
        '1GiB',

      timeoutSeconds:
        180,

      secrets:
        SECRET_NAMES,
    },

    async (
      _event: ScheduledEvent
    ) => {

      try {

        checkRequiredEnv();

        await publishCodeLesson({
          includeExercise,
          isFirstOfDay,
        });

      } catch (error) {

        console.error(
          `Erro ao publicar aula (${label}):`,
          (error as Error).message
        );

        throw error;
      }
    }
  );
}

// ============================================================
// 07:00
// ============================================================

export const publishLessonSlot1 =
  makeScheduledLessonSlot({
    cron:
      '0 7 * * *',

    label:
      '7:00',

    includeExercise:
      false,

    isFirstOfDay:
      true,
  });

// ============================================================
// 12:00
// ============================================================

export const publishLessonSlot2 =
  makeScheduledLessonSlot({
    cron:
      '0 12 * * *',

    label:
      '12:00',

    includeExercise:
      false,

    isFirstOfDay:
      false,
  });

// ============================================================
// 17:00
// ============================================================

export const publishLessonSlot3 =
  makeScheduledLessonSlot({
    cron:
      '0 17 * * *',

    label:
      '17:00',

    includeExercise:
      false,

    isFirstOfDay:
      false,
  });

// ============================================================
// 22:55
// ============================================================

export const publishLessonSlot4 =
  makeScheduledLessonSlot({
    cron:
      '55 22 * * *',

    label:
      '22:55',

    includeExercise:
      true,

    isFirstOfDay:
      false,
  });

// ============================================================
// TESTE MANUAL
// ============================================================

export const testPublishLessonNow =
  onCall(

    {
      memory:
        '1GiB',

      timeoutSeconds:
        180,

      secrets:
        SECRET_NAMES,
    },

    async (
      request: CallableRequest<{
        includeExercise?: boolean;
        isFirstOfDay?: boolean;
      }>
    ) => {

      if (!request.auth) {

        throw new HttpsError(
          'unauthenticated',
          'Usuário não autenticado.'
        );
      }

      if (
        request.auth.token.admin !== true
      ) {

        throw new HttpsError(
          'permission-denied',
          'Usuário sem permissão para publicar.'
        );
      }

      checkRequiredEnv();

      try {

        const result =
          await publishCodeLesson({
            includeExercise:
              Boolean(
                request.data
                  ?.includeExercise
              ),

            isFirstOfDay:
              Boolean(
                request.data
                  ?.isFirstOfDay
              ),
          });

        return {
          success:
            true,

          postId:
            result.id,
        };

      } catch (error) {

        console.error(
          'Erro no teste manual:',
          error
        );

        throw new HttpsError(
          'internal',
          (error as Error).message
        );
      }
    }
  );

// ============================================================
// SEED DOS TEMAS
// ============================================================

export const seedTopicBank =
  onCall(
    {},

    async (
      request: CallableRequest
    ) => {

      if (!request.auth) {

        throw new HttpsError(
          'unauthenticated',
          'Usuário não autenticado.'
        );
      }

      if (
        request.auth.token.admin !== true
      ) {

        throw new HttpsError(
          'permission-denied',
          'Usuário sem permissão.'
        );
      }

      const added =
        await seedTopicBankIfNeeded();

      return {
        success:
          true,

        topicsAdded:
          added,
      };
    }
  );

// ============================================================
// POSTS MANUAIS AGENDADOS
// ============================================================

export const scheduledFacebookPost =
  onSchedule(

    {
      schedule:
        'every 15 minutes',

      secrets:
        SECRET_NAMES,
    },

    async (
      _event: ScheduledEvent
    ) => {

      checkRequiredEnv();

      const now =
        admin.firestore.Timestamp.now();

      const log =
        makeLogger(
          'scheduled-posts'
        );

      const snapshot =
        await db
          .collection('scheduledPosts')
          .where(
            'status',
            '==',
            'pending'
          )
          .where(
            'publishAt',
            '<=',
            now
          )
          .get();

      if (snapshot.empty) {

        console.log(
          'Nenhum post pendente.'
        );

        return;
      }

      const jobs =
        snapshot.docs.map(
          async (doc) => {

            const post =
              doc.data() as ScheduledPostDoc;

            try {

              const result =
                await withRetry(
                  () =>
                    publishToFacebook({
                      message:
                        post.message,

                      link:
                        post.link ||
                        null,
                    }),

                  {
                    log,

                    label:
                      `Post agendado ${doc.id}`,
                  }
                );

              await doc.ref.update({

                status:
                  'published',

                facebookPostId:
                  result.id,

                publishedAt:
                  admin.firestore
                    .FieldValue
                    .serverTimestamp(),
              });

              console.log(
                `Post ${doc.id} publicado: ${result.id}`
              );

            } catch (error) {

              console.error(
                `Erro ao publicar post ${doc.id}:`,
                (error as Error).message
              );

              await doc.ref.update({

                status:
                  'error',

                error:
                  (error as Error).message,
              });
            }
          }
        );

      await Promise.all(
        jobs
      );
    }
  );

// ============================================================
// PUBLICAR AGORA
// ============================================================

export const publishNow =
  onCall(

    {
      secrets:
        SECRET_NAMES,
    },

    async (
      request: CallableRequest<{
        message?: string;
        link?: string;
      }>
    ) => {

      if (!request.auth) {

        throw new HttpsError(
          'unauthenticated',
          'Usuário não autenticado.'
        );
      }

      if (
        request.auth.token.admin !== true
      ) {

        throw new HttpsError(
          'permission-denied',
          'Usuário sem permissão para publicar.'
        );
      }

      checkRequiredEnv();

      const {
        message,
        link,
      } =
        request.data || {};

      if (!message) {

        throw new HttpsError(
          'invalid-argument',
          'O campo "message" é obrigatório.'
        );
      }

      try {

        const result =
          await withRetry(
            () =>
              publishToFacebook({
                message,
                link,
              }),

            {
              log:
                makeLogger(
                  'publish-now'
                ),

              label:
                'publishNow',
            }
          );

        return {
          success:
            true,

          postId:
            result.id,
        };

      } catch (error) {

        throw new HttpsError(
          'internal',
          (error as Error).message
        );
      }
    }
  );
