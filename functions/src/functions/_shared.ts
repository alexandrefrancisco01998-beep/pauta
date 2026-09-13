import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { getDatabase } from "firebase-admin/database";
import { CallableRequest, HttpsError } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import * as ExcelJS from "exceljs";
import { BorderStyle } from "docx";

if (!admin.apps.length) {
  admin.initializeApp();
}

export const db = getFirestore();
export const rtdb = getDatabase();
export { FieldValue };
export { admin };

// ─────────────────────────────────────────────────────────────────
//  GROQ CONFIG
// ─────────────────────────────────────────────────────────────────
export const GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions";
export const GROQ_KEY     = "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";
export const GROQ_MODEL   = "llama-3.3-70b-versatile";

// ─────────────────────────────────────────────────────────────────
//  TIPOS
// ─────────────────────────────────────────────────────────────────
export interface PedidoPermuta {
  userId: string | null;
  nome: string;
  distritoAtual: string;
  distritoDesejado: string;
  whatsapp: string;
  status: "pendente" | "com_candidatos" | "cancelado" | "substituido";
  melhorScore: number;
  candidatos: Candidato[];
  distritosRelacionados: string[];
  criadoEm: admin.firestore.Timestamp;
  atualizadoEm: admin.firestore.Timestamp;
}

export interface Candidato {
  pedidoId: string;
  score: number;
  distritoAtual: string;
  distritoDesejado: string;
}

export interface MensagemChat {
  role: "user" | "assistant";
  content: string;
}

export interface MembroSala {
  userId: string;
  nome: string;
  foto: string;
}

export interface SalaData {
  nome?: string;
  codigo?: string;
  descricao?: string;
  criadorId?: string;
  criadorNome?: string;
  criadorFoto?: string;
  categoria?: string;
  privacidade?: string;
  escolaId?: string;
  cor?: string;
  ativa?: boolean;
  totalMembros?: number;
  classe?: string | null;
  membros?: Record<string, MembroSala>;
}

export interface EscolaData {
  id?: string;
  nome?: string;
  pedagogicoId?: string;
  pedagogicoNome?: string;
  professoresIds?: string[];
  pedagogicosIds?: string[];
  membrosVinculadosIds?: string[];
  emailsMembros?: string[];
  ultimaSincronizacao?: number;
  dataCriacao?: number;
}

export interface NotificacaoData {
  type: string;
  seguidorId: string;
  seguidorNome: string;
  seguidorFoto: string;
  lida: boolean;
  timestamp: FirebaseFirestore.FieldValue;
}

// ─────────────────────────────────────────────────────────────────
//  MAPA DE VIZINHOS — distritos de Moçambique
// ─────────────────────────────────────────────────────────────────
export const VIZINHOS: Record<string, string[]> = {
  // ── MAPUTO PROVÍNCIA ──────────────────────────────────────────
  "Boane":           ["Maputo Cidade", "Namaacha", "Moamba", "Matola"],
  "Magude":          ["Moamba", "Manhiça", "Bilene", "Chibuto"],
  "Manhiça":         ["Marracuene", "Moamba", "Magude", "Bilene"],
  "Marracuene":      ["Maputo Cidade", "Manhiça", "Moamba"],
  "Matola":          ["Maputo Cidade", "Boane", "Moamba"],
  "Matutuíne":       ["Maputo Cidade", "Namaacha"],
  "Moamba":          ["Boane", "Matola", "Magude", "Manhiça", "Marracuene"],
  "Namaacha":        ["Boane", "Matutuíne"],
  "Maputo Cidade":   ["Matola", "Marracuene", "Boane", "Matutuíne"],

  // ── GAZA ──────────────────────────────────────────────────────
  "Bilene":          ["Manhiça", "Magude", "Chibuto", "Xai-Xai"],
  "Chibuto":         ["Bilene", "Magude", "Guijá", "Chókwè", "Xai-Xai"],
  "Chicualacuala":   ["Chigubo", "Guijá", "Massangena"],
  "Chigubo":         ["Chicualacuala", "Massangena", "Mabote"],
  "Chókwè":          ["Chibuto", "Guijá", "Massingir", "Limpopo"],
  "Guijá":           ["Chibuto", "Chókwè", "Chicualacuala", "Massingir"],
  "Limpopo":         ["Chókwè", "Xai-Xai"],
  "Mabalane":        ["Massingir", "Chigubo"],
  "Mandlakazi":      ["Xai-Xai", "Chibuto"],
  "Massangena":      ["Chicualacuala", "Chigubo", "Mabote"],
  "Massingir":       ["Guijá", "Chókwè", "Mabalane"],
  "Xai-Xai":        ["Bilene", "Chibuto", "Mandlakazi", "Limpopo"],

  // ── INHAMBANE ─────────────────────────────────────────────────
  "Funhalouro":      ["Mabote", "Panda", "Vilankulo"],
  "Govuro":          ["Vilankulo", "Mabote", "Machanga"],
  "Homoine":         ["Inharrime", "Jangamo", "Massinga"],
  "Inharrime":       ["Homoine", "Zavala", "Jangamo"],
  "Inhambane Cidade":["Jangamo", "Massinga"],
  "Jangamo":         ["Inharrime", "Homoine", "Inhambane Cidade"],
  "Mabote":          ["Funhalouro", "Govuro", "Massangena", "Chigubo"],
  "Massinga":        ["Homoine", "Morrumbene", "Inhambane Cidade", "Vilankulo"],
  "Morrumbene":      ["Massinga", "Jangamo", "Panda"],
  "Panda":           ["Morrumbene", "Funhalouro", "Chibuto"],
  "Vilankulo":       ["Govuro", "Funhalouro", "Massinga"],
  "Zavala":          ["Inharrime", "Quissico"],
  "Quissico":        ["Zavala", "Inharrime"],

  // ── SOFALA ────────────────────────────────────────────────────
  "Báruè":           ["Tambara", "Gondola", "Macossa"],
  "Beira":           ["Dondo", "Buzi"],
  "Buzi":            ["Beira", "Dondo", "Nova Mambone", "Chibabava"],
  "Chibabava":       ["Buzi", "Machanga", "Nhamatanda"],
  "Chemba":          ["Caia", "Marromeu", "Cheringoma"],
  "Cheringoma":      ["Chemba", "Marromeu", "Machanga"],
  "Caia":            ["Chemba", "Mutarara", "Mopeia"],
  "Dondo":           ["Beira", "Buzi", "Nhamatanda"],
  "Gorongosa":       ["Nhamatanda", "Muanza", "Cheringoma"],
  "Machanga":        ["Chibabava", "Cheringoma", "Govuro"],
  "Maringué":        ["Cheringoma", "Muanza"],
  "Marromeu":        ["Chemba", "Cheringoma", "Mopeia"],
  "Muanza":          ["Gorongosa", "Maringué"],
  "Nhamatanda":      ["Dondo", "Chibabava", "Gorongosa"],
  "Nova Mambone":    ["Buzi", "Govuro"],
  "Tambara":         ["Báruè", "Macossa", "Mutarara"],

  // ── MANICA ────────────────────────────────────────────────────
  "Bárue":           ["Gondola", "Tambara"],
  "Chimoio":         ["Gondola", "Sussundenga", "Manica"],
  "Gondola":         ["Chimoio", "Báruè", "Sussundenga"],
  "Guro":            ["Macossa", "Báruè", "Tambara"],
  "Macossa":         ["Guro", "Báruè", "Tambara"],
  "Manica":          ["Chimoio", "Sussundenga", "Báruè"],
  "Mossurize":       ["Sussundenga", "Espungabera"],
  "Sussundenga":     ["Chimoio", "Gondola", "Manica", "Mossurize"],
  "Espungabera":     ["Mossurize"],

  // ── TETE ──────────────────────────────────────────────────────
  "Angónia":         ["Tsangano", "Macanga"],
  "Cahora-Bassa":    ["Changara", "Zumbo", "Magoe"],
  "Changara":        ["Cahora-Bassa", "Tete Cidade", "Mutarara"],
  "Chiuta":          ["Moatize", "Tsangano"],
  "Macanga":         ["Angónia", "Tsangano", "Zumbo"],
  "Magoe":           ["Cahora-Bassa", "Zumbo"],
  "Marara":          ["Tete Cidade", "Mutarara"],
  "Moatize":         ["Tete Cidade", "Tsangano", "Chiuta"],
  "Mutarara":        ["Changara", "Marara", "Caia", "Tambara"],
  "Tete Cidade":     ["Changara", "Moatize", "Marara"],
  "Tsangano":        ["Angónia", "Moatize", "Chiuta"],
  "Zumbo":           ["Cahora-Bassa", "Macanga", "Magoe"],

  // ── ZAMBÉZIA ──────────────────────────────────────────────────
  "Alto Molócuè":    ["Guruè", "Milange", "Lugela"],
  "Chinde":          ["Mopeia", "Inhassunge"],
  "Gilé":            ["Pebane", "Ile", "Namarrói"],
  "Guruè":           ["Alto Molócuè", "Milange", "Lugela", "Ile"],
  "Ile":             ["Guruè", "Gilé", "Namarrói", "Mocuba"],
  "Inhassunge":      ["Chinde", "Mopeia", "Quelimane"],
  "Lugela":          ["Guruè", "Alto Molócuè", "Milange", "Mocuba"],
  "Maganja da Costa":["Quelimane", "Mocuba", "Namacurra"],
  "Milange":         ["Alto Molócuè", "Guruè", "Lugela"],
  "Mocuba":          ["Lugela", "Ile", "Namacurra", "Maganja da Costa"],
  "Mopeia":          ["Chinde", "Inhassunge", "Morrumbala", "Caia"],
  "Morrumbala":      ["Mopeia", "Quelimane"],
  "Namarrói":        ["Gilé", "Ile"],
  "Namacurra":       ["Quelimane", "Mocuba", "Maganja da Costa"],
  "Pebane":          ["Gilé", "Mocuba"],
  "Quelimane":       ["Namacurra", "Inhassunge", "Maganja da Costa", "Morrumbala"],

  // ── NAMPULA ───────────────────────────────────────────────────
  "Angoche":         ["Moma", "Mogincual"],
  "Eráti":           ["Memba", "Nacala-Porto", "Monapo"],
  "Ilha de Moçambique":["Mossuril", "Monapo"],
  "Lalaua":          ["Murrupula", "Ribáuè"],
  "Malema":          ["Ribáuè", "Murrupula", "Mecubúri"],
  "Meconta":         ["Monapo", "Murrupula", "Nacala-a-Velha"],
  "Mecubúri":        ["Malema", "Ribáuè", "Murrupula"],
  "Memba":           ["Eráti", "Nacala-Porto"],
  "Mogincual":       ["Angoche", "Moma"],
  "Mogovolas":       ["Moma", "Nampula Cidade"],
  "Moma":            ["Angoche", "Mogincual", "Mogovolas"],
  "Monapo":          ["Eráti", "Ilha de Moçambique", "Meconta", "Mossuril"],
  "Mossuril":        ["Ilha de Moçambique", "Monapo"],
  "Muecate":         ["Nampula Cidade", "Ribáuè"],
  "Murrupula":       ["Lalaua", "Malema", "Meconta", "Mecubúri"],
  "Nacala-a-Velha":  ["Nacala-Porto", "Meconta"],
  "Nacala-Porto":    ["Nacala-a-Velha", "Memba", "Eráti"],
  "Nampula Cidade":  ["Muecate", "Mogovolas", "Ribáuè"],
  "Ribáuè":          ["Lalaua", "Malema", "Mecubúri", "Muecate", "Nampula Cidade"],

  // ── CABO DELGADO ──────────────────────────────────────────────
  "Ancuabe":         ["Chiúre", "Montepuez"],
  "Balama":          ["Namuno", "Montepuez"],
  "Chiúre":          ["Ancuabe", "Montepuez", "Mecúfi"],
  "Ibo":             ["Quissanga", "Macomia"],
  "Macomia":         ["Quissanga", "Ibo", "Muidumbe"],
  "Mecúfi":          ["Chiúre", "Pemba"],
  "Meluco":          ["Macomia", "Muidumbe", "Nangade"],
  "Mocímboa da Praia":["Muidumbe", "Nangade"],
  "Montepuez":       ["Ancuabe", "Balama", "Chiúre", "Namuno"],
  "Muidumbe":        ["Macomia", "Meluco", "Mocímboa da Praia"],
  "Mueda":           ["Nangade", "Muidumbe"],
  "Nangade":         ["Mueda", "Meluco", "Mocímboa da Praia"],
  "Namuno":          ["Balama", "Montepuez"],
  "Pemba":           ["Mecúfi", "Chiúre"],
  "Quissanga":       ["Ibo", "Macomia"],

  // ── NIASSA ────────────────────────────────────────────────────
  "Chimbonila":      ["Lichinga", "Mandimba"],
  "Cuamba":          ["Mandimba", "Metarica", "Majune"],
  "Lago":            ["Lichinga", "Mandimba", "Metarica"],
  "Lichinga":        ["Chimbonila", "Lago", "Sanga"],
  "Majune":          ["Cuamba", "Metarica", "Muembe"],
  "Mandimba":        ["Chimbonila", "Cuamba", "Lago"],
  "Marrupa":         ["Muembe", "Sanga"],
  "Metarica":        ["Cuamba", "Lago", "Majune"],
  "Muembe":          ["Majune", "Marrupa"],
  "Sanga":           ["Lichinga", "Marrupa"],
};

// ─────────────────────────────────────────────────────────────────
//  HELPER — vizinhos de um distrito
// ─────────────────────────────────────────────────────────────────
export function getVizinhos(distrito: string): string[] {
  const normalizado = Object.keys(VIZINHOS).find(
    (k) => k.toLowerCase() === distrito.toLowerCase()
  );
  return normalizado ? VIZINHOS[normalizado] : [];
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — sugestões de parceiros vizinhos no Firestore
// ─────────────────────────────────────────────────────────────────
export async function buscarSugestoesVizinhas(
  distritoDesejado: string,
  distritoAtual: string,
  excluirUserId?: string
): Promise<{ nome: string; distritoAtual: string; distritoDesejado: string; grau: "exacto" | "vizinho" }[]> {
  const vizinhosDoDesejado = getVizinhos(distritoDesejado);
  const vizinhosDoAtual    = getVizinhos(distritoAtual);
  const resultados: any[]  = [];

  // 1. Correspondência exacta (A quer B, B quer A)
  const snapExacto = await db
    .collection("permuta_requests")
    .where("distritoAtual",    "==", distritoDesejado)
    .where("distritoDesejado", "==", distritoAtual)
    .where("status", "in", ["pendente", "com_candidatos"])
    .limit(3)
    .get();

  snapExacto.docs.forEach((d) => {
    const p = d.data() as PedidoPermuta;
    if (d.data().userId !== excluirUserId) {
      resultados.push({ nome: p.nome ?? "Colega", distritoAtual: p.distritoAtual, distritoDesejado: p.distritoDesejado, grau: "exacto" });
    }
  });

  // 2. Vizinhos: alguém que está num vizinho do desejado e quer ir para vizinho do actual
  if (resultados.length < 3 && vizinhosDoDesejado.length > 0) {
    const snapVizinho = await db
      .collection("permuta_requests")
      .where("distritoAtual",    "in", vizinhosDoDesejado.slice(0, 10))
      .where("distritoDesejado", "in", [distritoAtual, ...vizinhosDoAtual.slice(0, 9)])
      .where("status", "in", ["pendente", "com_candidatos"])
      .limit(5)
      .get();

    snapVizinho.docs.forEach((d) => {
      const p = d.data() as PedidoPermuta;
      if (d.data().userId !== excluirUserId && !resultados.find((r) => r.distritoAtual === p.distritoAtual)) {
        resultados.push({ nome: p.nome ?? "Colega", distritoAtual: p.distritoAtual, distritoDesejado: p.distritoDesejado, grau: "vizinho" });
      }
    });
  }

  return resultados.slice(0, 4);
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — autenticação obrigatória
// ─────────────────────────────────────────────────────────────────
export function exigirAuth(auth: CallableRequest["auth"]): void {
  if (!auth) {
    throw new HttpsError("unauthenticated", "Autenticação necessária.");
  }
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — salvar notificação no histórico
// ─────────────────────────────────────────────────────────────────
export async function salvarNotificacaoHistorico(
  seguidoId: string,
  seguidorId: string,
  seguidorNome: string,
  seguidorFoto: string
): Promise<void> {
  const notificacao: NotificacaoData = {
    type: "novo_seguidor",
    seguidorId,
    seguidorNome,
    seguidorFoto,
    lida: false,
    timestamp: FieldValue.serverTimestamp(),
  };

  await db
    .collection("users")
    .doc(seguidoId)
    .collection("notificacoes")
    .add(notificacao);
}

// ─────────────────────────────────────────────────────────────────
//  HELPERS — permuta (score / distritos relacionados)
// ─────────────────────────────────────────────────────────────────
export function calcularScore(meu: PedidoPermuta, outro: PedidoPermuta): number {
  let score = 0;
  const { distritoAtual: meuAtual, distritoDesejado: meuDesejado } = meu;
  const { distritoAtual: outroAtual, distritoDesejado: outroDesejado } = outro;

  if (meuAtual === outroDesejado && outroAtual === meuDesejado) return 100;

  if (meuDesejado === outroAtual)   score += 50;
  if (outroDesejado === meuAtual)   score += 50;

  const vizMeuDesejado   = VIZINHOS[meuDesejado]   ?? [];
  const vizOutroDesejado = VIZINHOS[outroDesejado] ?? [];

  if (vizMeuDesejado.includes(outroAtual))    score += 25;
  if (vizOutroDesejado.includes(meuAtual))    score += 25;

  return Math.min(score, 99);
}

export function distritosRelacionados(pedido: Partial<PedidoPermuta>): string[] {
  const vizAtual    = VIZINHOS[pedido.distritoAtual!]    ?? [];
  const vizDesejado = VIZINHOS[pedido.distritoDesejado!] ?? [];
  return [...new Set([pedido.distritoAtual!, pedido.distritoDesejado!, ...vizAtual, ...vizDesejado])];
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — verificar Premium via RTDB
// ─────────────────────────────────────────────────────────────────
export async function verificarPremium(emailUsuario: string): Promise<boolean> {
  if (!emailUsuario) return false;
  const agora = Date.now();

  const snap = await rtdb
    .ref("pagantes_professores")
    .orderByChild("email_usuario")
    .equalTo(emailUsuario)
    .get();

  if (!snap.exists()) return false;

  let isPremium = false;
  snap.forEach((child: admin.database.DataSnapshot) => {
    const data = child.val() as Record<string, unknown>;
    const status = data["status"] as string;
    const expiracao = Number(data["timestamp_expiracao"]) || 0;
    const valor = Number(data["valor"]) || 0;

    if (status === "aprovado" && (valor === 200 || valor === 2000) && expiracao > agora) {
      isPremium = true;
    }
  });

  return isPremium;
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — chunk array
// ─────────────────────────────────────────────────────────────────
export function chunkArray<T>(arr: T[], size: number): T[][] {
  const chunks: T[][] = [];
  for (let i = 0; i < arr.length; i += size) {
    chunks.push(arr.slice(i, i + size));
  }
  return chunks;
}

// ================================================================
// TIPOS — CADERNETA
// ================================================================
export interface AlunoPayload {
  nome: string;
  notas: (string | null)[];
}

export interface CadernetaPayload {
  alunos: AlunoPayload[];
  disciplina: string;
  turma: string;
  formato: "xlsx" | "docx";
}

// ================================================================
// HELPERS — cálculos de notas
// ================================================================
export function toNum(v: string | null | undefined): number | null {
  if (!v || v.trim() === "") return null;
  const n = parseFloat(v.replace(",", "."));
  return isNaN(n) ? null : n;
}

export function fmt(v: number | null): string {
  if (v === null) return "";
  return v.toFixed(1).replace(".", ",");
}

export function calcMACS(a: number | null, b: number | null, c: number | null): number | null {
  const vals = [a, b, c].filter((x): x is number => x !== null);
  if (vals.length === 0) return null;
  return vals.reduce((s, x) => s + x, 0) / vals.length;
}

export function calcMT(macs: number | null, at: number | null): number | null {
  if (macs === null && at === null) return null;
  const m = macs ?? 0;
  const a = at ?? 0;
  return Math.round((m * 2 + a) / 3);
}

export function calcMF(mt1: number | null, mt2: number | null, mt3: number | null): number | null {
  const vals = [mt1, mt2, mt3].filter((x): x is number => x !== null);
  if (vals.length === 0) return null;
  return Math.round(vals.reduce((s, x) => s + x, 0) / vals.length);
}

export function applyStyle(ws: ExcelJS.Worksheet, cellRef: string, style: Partial<ExcelJS.Style>): void {
  ws.getCell(cellRef).style = style as ExcelJS.Style;
}

export const DOCX_BORDER = {
  top:    { style: BorderStyle.SINGLE, size: 1, color: "CCCCCC" },
  bottom: { style: BorderStyle.SINGLE, size: 1, color: "CCCCCC" },
  left:   { style: BorderStyle.SINGLE, size: 1, color: "CCCCCC" },
  right:  { style: BorderStyle.SINGLE, size: 1, color: "CCCCCC" },
};
