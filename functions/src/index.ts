import { onCall, onRequest, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { onValueCreated } from "firebase-functions/v2/database";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { getFirestore, FieldValue, Transaction } from "firebase-admin/firestore";
import { getDatabase } from "firebase-admin/database";
import { getMessaging } from "firebase-admin/messaging";
import * as admin from "firebase-admin";
import * as ExcelJS from "exceljs";
import {
  Document,
  Packer,
  Paragraph,
  TextRun,
  Table,
  TableRow,
  TableCell,
  AlignmentType,
  PageOrientation,
  BorderStyle,
  WidthType,
  ShadingType,
  VerticalAlign,
} from "docx";

// 🔥 inicializa apenas UMA vez
if (!admin.apps.length) {
  admin.initializeApp();
}

// 🔥 serviços únicos (sem duplicação)
const rtdb = getDatabase();

const db = getFirestore();   // adicione esta linha
// ─────────────────────────────────────────────────────────────────
//  GROQ CONFIG
// ─────────────────────────────────────────────────────────────────
const GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions";
const GROQ_KEY     = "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";
const GROQ_MODEL   = "llama-3.3-70b-versatile";

// ─────────────────────────────────────────────────────────────────
//  TIPOS
// ─────────────────────────────────────────────────────────────────
interface PedidoPermuta {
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

interface Candidato {
  pedidoId: string;
  score: number;
  distritoAtual: string;
  distritoDesejado: string;
}

interface MensagemChat {
  role: "user" | "assistant";
  content: string;
}

// ─────────────────────────────────────────────────────────────────
//  MAPA DE VIZINHOS — 154 distritos de Moçambique
// ─────────────────────────────────────────────────────────────────

// ─────────────────────────────────────────────────────────────────
const VIZINHOS: Record<string, string[]> = {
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
function getVizinhos(distrito: string): string[] {
  const normalizado = Object.keys(VIZINHOS).find(
    (k) => k.toLowerCase() === distrito.toLowerCase()
  );
  return normalizado ? VIZINHOS[normalizado] : [];
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — sugestões de parceiros vizinhos no Firestore
// ─────────────────────────────────────────────────────────────────
async function buscarSugestoesVizinhas(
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

interface MembroSala {
  userId: string;
  nome: string;
  foto: string;
}

interface SalaData {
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

interface EscolaData {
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

interface NotificacaoData {
  type: string;
  seguidorId: string;
  seguidorNome: string;
  seguidorFoto: string;
  lida: boolean;
  timestamp: FirebaseFirestore.FieldValue;
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — autenticação obrigatória
// ─────────────────────────────────────────────────────────────────

function exigirAuth(auth: CallableRequest["auth"]): void {
  if (!auth) {
    throw new HttpsError("unauthenticated", "Autenticação necessária.");
  }
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — salvar notificação no histórico
// ─────────────────────────────────────────────────────────────────

async function salvarNotificacaoHistorico(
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
//  notificarNovoSeguidor
//  Escuta: users/{seguidoId}/followers/{seguidorId} no RTDB
// ─────────────────────────────────────────────────────────────────

export const notificarNovoSeguidor = onValueCreated(
  "users/{seguidoId}/followers/{seguidorId}",
  async (event) => {
    const seguidoId = event.params.seguidoId;
    const seguidorId = event.params.seguidorId;

    try {
      const [seguidorDoc, seguidoDoc] = await Promise.all([
        db.collection("users").doc(seguidorId).get(),
        db.collection("users").doc(seguidoId).get(),
      ]);

      if (!seguidorDoc.exists || !seguidoDoc.exists) return;

      const seguidorData = seguidorDoc.data() as Record<string, string>;
      const seguidoData = seguidoDoc.data() as Record<string, string>;

      const seguidorNome = seguidorData.name ?? "Alguém";
      const seguidorFoto = seguidorData.photoUrl ?? "";
      const fcmToken = seguidoData.fcmToken ?? "";

      await salvarNotificacaoHistorico(seguidoId, seguidorId, seguidorNome, seguidorFoto);

      if (!fcmToken) {
        console.log(`Usuário ${seguidoId} sem fcmToken — notificação salva no histórico`);
        return;
      }

      try {
        await getMessaging().send({
          token: fcmToken,
          notification: {
            title: "Novo seguidor! 🎉",
            body: `${seguidorNome} começou a te seguir`,
          },
          data: {
            type: "novo_seguidor",
            seguidorId,
            seguidorNome,
            seguidorFoto,
          },
          android: {
            priority: "high",
            notification: { channelId: "seguidores_channel" },
          },
        });
        console.log(`Push enviado para ${seguidoId}`);
      } catch (fcmError: unknown) {
        const err = fcmError as { code?: string; message?: string };
        if (
          err.code === "messaging/registration-token-not-registered" ||
          err.code === "messaging/invalid-registration-token"
        ) {
          console.warn(`Token inválido para ${seguidoId}. Removendo...`);
          await db.collection("users").doc(seguidoId).update({
            fcmToken: FieldValue.delete(),
          });
        } else {
          console.error("Erro FCM:", err.code, err.message);
        }
      }
    } catch (error) {
      console.error("Erro em notificarNovoSeguidor:", error);
    }
  }
);

// ─────────────────────────────────────────────────────────────────
//  buscarNotificacoesPendentes
// ─────────────────────────────────────────────────────────────────

export const buscarNotificacoesPendentes = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const userId = request.auth!.uid;

  const snapshot = await db
    .collection("users")
    .doc(userId)
    .collection("notificacoes")
    .where("lida", "==", false)
    .orderBy("timestamp", "desc")
    .limit(20)
    .get();

  const notificacoes = snapshot.docs.map((doc) => {
    const data = doc.data();
    return {
      id: doc.id,
      type: data.type ?? "",
      seguidorId: data.seguidorId ?? "",
      seguidorNome: data.seguidorNome ?? "",
      seguidorFoto: data.seguidorFoto ?? "",
      lida: data.lida ?? false,
      timestamp: (data.timestamp as FirebaseFirestore.Timestamp)?.toDate().toISOString() ?? null,
    };
  });

  return { notificacoes };
});

// ─────────────────────────────────────────────────────────────────
//  marcarNotificacoesLidas
// ─────────────────────────────────────────────────────────────────

export const marcarNotificacoesLidas = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const userId = request.auth!.uid;

  const snapshot = await db
    .collection("users")
    .doc(userId)
    .collection("notificacoes")
    .where("lida", "==", false)
    .get();

  const batch = db.batch();
  snapshot.docs.forEach((doc) => batch.update(doc.ref, { lida: true }));
  await batch.commit();

  return { marcadas: snapshot.size };
});

// ─────────────────────────────────────────────────────────────────
//  buscarEscolaDoUsuario
//  Verifica email do usuário logado contra emailsMembros da escola
// ─────────────────────────────────────────────────────────────────

export const buscarEscolaDoUsuario = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const uid = request.auth!.uid;
  const emailUsuario = (request.auth!.token?.email ?? "").toLowerCase().trim();

  const escolasRef = db.collection("escolas");

  // 1. É pedagógico da escola?
  const snapPedagogico = await escolasRef
    .where("pedagogicoId", "==", uid)
    .limit(1)
    .get();

  if (!snapPedagogico.empty) {
    const doc = snapPedagogico.docs[0];
    return { escola: { id: doc.id, ...doc.data() }, isPedagogico: true };
  }

  // 2. Tem escolaVinculadaId no perfil?
  const userDoc = await db.collection("users").doc(uid).get();
  const userData = userDoc.exists
    ? (userDoc.data() as Record<string, unknown>)
    : undefined;
  const escolaVinculadaId = userData?.escolaVinculadaId as string | undefined;

  if (escolaVinculadaId) {
    const escolaDoc = await escolasRef.doc(escolaVinculadaId).get();
    if (escolaDoc.exists) {
      return { escola: { id: escolaDoc.id, ...escolaDoc.data() }, isPedagogico: false };
    }
  }

  // 3. Está em membrosVinculadosIds?
  const snapMembro = await escolasRef
    .where("membrosVinculadosIds", "array-contains", uid)
    .limit(1)
    .get();

  if (!snapMembro.empty) {
    const doc = snapMembro.docs[0];
    const escola = { id: doc.id, ...doc.data() } as EscolaData;

    await db.collection("users").doc(uid).update({
      escolaVinculadaId: doc.id,
      escolaVinculadaNome: escola.nome ?? "",
      dataVinculoEscola: Date.now(),
      vinculoPermanente: true,
    });

    return { escola, isPedagogico: false };
  }

  // 4. Buscar pelo email em emailsMembros
  if (emailUsuario) {
    const snapEmail = await escolasRef
      .where("emailsMembros", "array-contains", emailUsuario)
      .limit(1)
      .get();

    if (!snapEmail.empty) {
      const doc = snapEmail.docs[0];
      const escola = { id: doc.id, ...doc.data() } as EscolaData;

      await db.collection("users").doc(uid).update({
        escolaVinculadaId: doc.id,
        escolaVinculadaNome: escola.nome ?? "",
        dataVinculoEscola: Date.now(),
        vinculoPermanente: true,
      });

      await escolasRef.doc(doc.id).update({
        membrosVinculadosIds: FieldValue.arrayUnion(uid),
      });

      return { escola, isPedagogico: false };
    }
  }

  return { escola: null, isPedagogico: false };
});

// ─────────────────────────────────────────────────────────────────
//  buscarDadosEscola
// ─────────────────────────────────────────────────────────────────

export const buscarDadosEscola = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId, userId } = request.data as { escolaId: string; userId: string };
  if (!escolaId || !userId) {
    throw new HttpsError("invalid-argument", "escolaId e userId são obrigatórios.");
  }

  const escolaDoc = await db.collection("escolas").doc(escolaId).get();
  if (!escolaDoc.exists) throw new HttpsError("not-found", "Escola não encontrada.");

  const escolaData = escolaDoc.data() as EscolaData;
  const membrosVinculadosIds: string[] = escolaData.membrosVinculadosIds ?? [];
  const professoresIds: string[] = escolaData.professoresIds ?? [];
  const todosMembrosDaEscola = new Set([...membrosVinculadosIds, ...professoresIds]);

  const snapSalas = await db.collection("salas")
    .where("privacidade", "==", "publica")
    .get();

  const turmas: object[] = [];
  const turmasIds = new Set<string>();
  let isCoordenador = false;
  let isProfessor = false;

  for (const doc of snapSalas.docs) {
    const sala = doc.data() as SalaData;
    const membrosKeys = Object.keys(sala.membros ?? {});

    const pertenceAEscola =
      todosMembrosDaEscola.has(sala.criadorId ?? "") ||
      membrosKeys.some((k) => todosMembrosDaEscola.has(k));

    if (!pertenceAEscola) continue;

    turmasIds.add(doc.id);
    turmas.push({
      id: doc.id,
      nome: sala.nome ?? "",
      codigo: sala.codigo ?? "",
      descricao: sala.descricao ?? "",
      criadorId: sala.criadorId ?? "",
      criadorNome: sala.criadorNome ?? "",
      criadorFoto: sala.criadorFoto ?? "",
      categoria: sala.categoria ?? "Geral",
      privacidade: sala.privacidade ?? "publica",
      escolaId: sala.escolaId ?? "",
      cor: sala.cor ?? "bottom_nav_glow",
      ativa: sala.ativa !== false,
      totalMembros: sala.totalMembros ?? 0,
      classe: sala.classe ?? null,
    });

    if (sala.criadorId === userId) isCoordenador = true;
    if (membrosKeys.includes(userId)) isProfessor = true;
  }

  const membrosSet = new Set(membrosVinculadosIds);
  const professoresMap = new Map<string, object>();

  for (const doc of snapSalas.docs) {
    if (!turmasIds.has(doc.id)) continue;
    const sala = doc.data() as SalaData;
    const membros = sala.membros ?? {};

    for (const membro of Object.values(membros) as MembroSala[]) {
      if (!membro.userId || professoresMap.has(membro.userId)) continue;
      if (!membrosSet.has(membro.userId)) continue;
      professoresMap.set(membro.userId, {
        id: membro.userId,
        nome: membro.nome ?? "",
        foto: membro.foto ?? "",
        turma: sala.nome ?? "",
        vinculadoEscola: true,
      });
    }
  }

  return {
    turmas,
    professores: [...professoresMap.values()],
    isCoordenador,
    isProfessor,
  };
});

// ─────────────────────────────────────────────────────────────────
//  criarEscola
// ─────────────────────────────────────────────────────────────────

export const criarEscola = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { nome, pedagogicoId, pedagogicoNome } = request.data as {
    nome: string;
    pedagogicoId: string;
    pedagogicoNome: string;
  };

  if (!nome || !pedagogicoId) {
    throw new HttpsError("invalid-argument", "nome e pedagogicoId são obrigatórios.");
  }

  const emailUsuario: string = request.auth?.token?.email ?? "";
  const isPremium = await verificarPremium(emailUsuario);

  if (!isPremium) {
    throw new HttpsError(
      "permission-denied",
      "Assinatura premium necessária para criar uma escola."
    );
  }

  const docRef = db.collection("escolas").doc();

  const novaEscola: EscolaData = {
    id: docRef.id,
    nome,
    pedagogicoId,
    pedagogicoNome,
    professoresIds: [],
    pedagogicosIds: [pedagogicoId],
    membrosVinculadosIds: [pedagogicoId],
    emailsMembros: emailUsuario ? [emailUsuario.toLowerCase().trim()] : [],
    ultimaSincronizacao: Date.now(),
    dataCriacao: Date.now(),
  };

  await docRef.set(novaEscola);

  await db.collection("users").doc(pedagogicoId).update({
    escolaVinculadaId: docRef.id,
    escolaVinculadaNome: nome,
    dataVinculoEscola: Date.now(),
    vinculoPermanente: true,
  });

  return { escolaId: docRef.id };
});

// ─────────────────────────────────────────────────────────────────
//  adicionarProfessor
//  Apenas o pedagógico pode adicionar; salva email do professor
// ─────────────────────────────────────────────────────────────────

export const adicionarProfessor = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId, email } = request.data as {
    escolaId: string;
    email: string;
  };

  if (!escolaId || !email) {
    throw new HttpsError("invalid-argument", "escolaId e email são obrigatórios.");
  }

  let professorId: string;
  try {
    const userRecord = await admin.auth().getUserByEmail(email.toLowerCase().trim());
    professorId = userRecord.uid;
  } catch (e) {
    throw new HttpsError("not-found", "Nenhum professor encontrado com esse email.");
  }

  const escolaDoc = await db.collection("escolas").doc(escolaId).get();
  if (!escolaDoc.exists) throw new HttpsError("not-found", "Escola não encontrada.");

  const escolaData = escolaDoc.data() as EscolaData;
  if (escolaData.pedagogicoId !== request.auth!.uid) {
    throw new HttpsError("permission-denied", "Apenas o pedagógico pode adicionar professores.");
  }

  const professorDoc = await db.collection("users").doc(professorId).get();
  const professorEmail: string = professorDoc.exists
    ? ((professorDoc.data() as Record<string, unknown>)?.email as string ?? "").toLowerCase().trim()
    : email.toLowerCase().trim();

  const updateData: Record<string, any> = {
    professoresIds: FieldValue.arrayUnion(professorId),
    membrosVinculadosIds: FieldValue.arrayUnion(professorId),
  };

  if (professorEmail) {
    updateData.emailsMembros = FieldValue.arrayUnion(professorEmail);
  }

  await db.collection("escolas").doc(escolaId).update(updateData);

  return { sucesso: true, message: "Professor adicionado com sucesso!" };
});

// ─────────────────────────────────────────────────────────────────
//  removerProfessor
// ─────────────────────────────────────────────────────────────────

export const removerProfessor = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId, professorId } = request.data as {
    escolaId: string;
    professorId: string;
  };

  if (!escolaId || !professorId) {
    throw new HttpsError("invalid-argument", "escolaId e professorId são obrigatórios.");
  }

  const professorDoc = await db.collection("users").doc(professorId).get();
  const professorEmail: string = professorDoc.exists
    ? ((professorDoc.data() as Record<string, unknown>)?.email as string ?? "").toLowerCase().trim()
    : "";

  const updateEscola: Record<string, any> = {
    professoresIds: FieldValue.arrayRemove(professorId),
    membrosVinculadosIds: FieldValue.arrayRemove(professorId),
  };
  if (professorEmail) {
    updateEscola.emailsMembros = FieldValue.arrayRemove(professorEmail);
  }
  await db.collection("escolas").doc(escolaId).update(updateEscola);

  await db.collection("users").doc(professorId).update({
    escolaVinculadaId: FieldValue.delete(),
    escolaVinculadaNome: FieldValue.delete(),
    dataVinculoEscola: FieldValue.delete(),
    vinculoPermanente: FieldValue.delete(),
  });

  return { sucesso: true, message: "Professor removido com sucesso!" };
});

// ─────────────────────────────────────────────────────────────────
//  buscarProfessoresDaEscola
// ─────────────────────────────────────────────────────────────────

export const buscarProfessoresDaEscola = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { professoresIds } = request.data as { professoresIds: string[] };
  if (!Array.isArray(professoresIds) || professoresIds.length === 0) {
    return { professores: [] };
  }

  const professores: object[] = [];
  const chunks = chunkArray(professoresIds, 30);

  for (const chunk of chunks) {
    const snap = await db.collection("users").where("id", "in", chunk).get();
    for (const doc of snap.docs) {
      const data = doc.data() as Record<string, string>;
      professores.push({
        id: data["id"] ?? doc.id,
        nome: data["nome"] ?? data["name"] ?? "",
        foto: data["foto"] ?? data["photoUrl"] ?? "",
        turma: "",
        vinculadoEscola: true,
      });
    }
  }

  return { professores };
});

// ─────────────────────────────────────────────────────────────────
//  vincularMembrosAuto
// ─────────────────────────────────────────────────────────────────

export const vincularMembrosAuto = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId } = request.data as { escolaId: string };
  if (!escolaId) throw new HttpsError("invalid-argument", "escolaId é obrigatório.");

  const escolaDoc = await db.collection("escolas").doc(escolaId).get();
  if (!escolaDoc.exists) throw new HttpsError("not-found", "Escola não encontrada.");

  const escola = escolaDoc.data() as EscolaData;

  if (escola.pedagogicoId !== request.auth?.uid) {
    throw new HttpsError("permission-denied", "Apenas o pedagógico pode vincular membros.");
  }

  const membrosVinculados = new Set<string>(escola.membrosVinculadosIds ?? []);
  const membrosAntigos = membrosVinculados.size;
  const pedagogicosIds = new Set<string>(escola.pedagogicosIds ?? []);

  for (const professorId of escola.professoresIds ?? []) {
    const snapSalas = await db.collection("salas")
      .where("criadorId", "==", professorId)
      .where("privacidade", "==", "publica")
      .get();

    for (const doc of snapSalas.docs) {
      const membros = (doc.data() as SalaData).membros ?? {};
      for (const membro of Object.values(membros) as MembroSala[]) {
        if (membro.userId) {
          membrosVinculados.add(membro.userId);
          pedagogicosIds.add(membro.userId);
        }
      }
    }
  }

  const novosAdicionados = membrosVinculados.size - membrosAntigos;
  if (novosAdicionados === 0) return { novosAdicionados: 0 };

  const novosMembros = [...membrosVinculados].filter(
    (id) => !(escola.membrosVinculadosIds ?? []).includes(id)
  );

  await db.runTransaction(async (transaction: Transaction) => {
    transaction.update(db.collection("escolas").doc(escolaId), {
      pedagogicosIds: [...pedagogicosIds],
      membrosVinculadosIds: [...membrosVinculados],
      ultimaSincronizacao: Date.now(),
    });

    for (const membroId of novosMembros) {
      transaction.update(db.collection("users").doc(membroId), {
        escolaVinculadaId: escolaId,
        escolaVinculadaNome: escola.nome ?? "",
        dataVinculoEscola: Date.now(),
        vinculoPermanente: true,
        podeRemoverVinculo: false,
      });
    }
  });

  await db
    .collection("escolas")
    .doc(escolaId)
    .collection("auditoria_vinculos")
    .add({
      escolaId,
      responsavelId: request.auth?.uid ?? "",
      membrosVinculados: novosMembros,
      quantidadeMembros: novosMembros.length,
      timestamp: Date.now(),
      acao: "VINCULACAO_AUTOMATICA",
      descricao: "Membros vinculados automaticamente à escola",
    });

  return { novosAdicionados };
});

// ─────────────────────────────────────────────────────────────────
//  HELPERS
// ─────────────────────────────────────────────────────────────────
function calcularScore(meu: PedidoPermuta, outro: PedidoPermuta): number {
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

function distritosRelacionados(pedido: Partial<PedidoPermuta>): string[] {
  const vizAtual    = VIZINHOS[pedido.distritoAtual!]    ?? [];
  const vizDesejado = VIZINHOS[pedido.distritoDesejado!] ?? [];
  return [...new Set([pedido.distritoAtual!, pedido.distritoDesejado!, ...vizAtual, ...vizDesejado])];
}

// ─────────────────────────────────────────────────────────────────
//  FUNCTION 1 — chatPermuta
// ─────────────────────────────────────────────────────────────────

// ─────────────────────────────────────────────────────────────────
//  FUNCTION 1 — chatPermuta (com function calling)
// ─────────────────────────────────────────────────────────────────
export const chatPermuta = onCall(
  { timeoutSeconds: 60, memory: "256MiB" },
  async (request: CallableRequest) => {

    // ── 1. VALIDAÇÃO ──────────────────────────────────────────────
    const { messages, userId, sessionId } = request.data as {
      messages: MensagemChat[];
      userId?: string;
      sessionId?: string;
    };

    if (!messages?.length) {
      throw new HttpsError("invalid-argument", "messages obrigatório");
    }

    // ── 2. CONTEXTO DO UTILIZADOR ─────────────────────────────────
    let contextoUtilizador = "Sem pedido activo.";
    let pedidoActivoId: string | null = null;
    let pedidoActivoData: PedidoPermuta | null = null;

    if (userId) {
      const snapActivo = await db
        .collection("permuta_requests")
        .where("userId", "==", userId)
        .where("status", "in", ["pendente", "com_candidatos"])
        .orderBy("criadoEm", "desc")
        .limit(1)
        .get();

      if (!snapActivo.empty) {
        const doc = snapActivo.docs[0];
        pedidoActivoId   = doc.id;
        pedidoActivoData = doc.data() as PedidoPermuta;
        const p          = pedidoActivoData;
        const temCandidatos = (p.melhorScore ?? 0) > 0;
        const vizinhosDesejado = getVizinhos(p.distritoDesejado);

        contextoUtilizador = `PEDIDO ACTIVO:
- Actual: ${p.distritoAtual} | Desejado: ${p.distritoDesejado}
- WhatsApp: ${p.whatsapp} | Estado: ${p.status}
- Parceiros: ${temCandidatos ? `${p.candidatos.length} (melhor: ${p.melhorScore}%)` : "nenhum ainda"}
- Distritos vizinhos de ${p.distritoDesejado}: ${vizinhosDesejado.join(", ") || "não mapeados"}
- ID: ${doc.id}`;
      }

      // Histórico compacto
      const snapHist = await db
        .collection("permuta_requests")
        .where("userId", "==", userId)
        .where("status", "in", ["concluido", "cancelado", "substituido"])
        .orderBy("criadoEm", "desc")
        .limit(3)
        .get();

      if (!snapHist.empty) {
        const linhas = snapHist.docs.map((d) => {
          const h = d.data() as PedidoPermuta;
          return `${h.distritoAtual}→${h.distritoDesejado}[${h.status}]`;
        }).join(" | ");
        contextoUtilizador += `\nHISTÓRICO: ${linhas}`;
      }
    }

    // ── 3. SYSTEM PROMPT (ultra-conciso) ─────────────────────────
    const systemPrompt = `És o assistente do PermutaMoz. Ajudas professores a trocar postos entre distritos.

${contextoUtilizador}

REGRAS ABSOLUTAS:
- Máximo 4 frases por resposta. Nunca escreves parágrafos longos.
- Português simples. Proibido: "match","score","database","algoritmo","IA","sistema".
- Compatibilidade exacta → "encontrámos um colega!" | Vizinho próximo → "há um colega perto, em [distrito]" | Sem nada → "ainda à procura 🔍".
- Para registar: pede distritoAtual, distritoDesejado, whatsapp um de cada vez. Confirma tudo numa linha. Chama registar_permuta só após confirmação.
- Emojis apenas: 🤝 📍 📱 ✅

LÓGICA DE VIZINHANÇA (usa sempre):
- Se não há parceiro exacto, sugere colegas em distritos VIZINHOS do desejado.
- Usa a ferramenta buscar_sugestoes para isso.
- Diz sempre o nome do distrito vizinho ao utilizador de forma natural.`;

    // ── 4. FERRAMENTAS ────────────────────────────────────────────
    const tools = [
      {
        type: "function",
        function: {
          name: "registar_permuta",
          description: "Regista o pedido de permuta após confirmação. Pedidos anteriores ficam guardados como 'substituido'.",
          parameters: {
            type: "object",
            properties: {
              distritoAtual:    { type: "string", description: "Distrito onde trabalha actualmente" },
              distritoDesejado: { type: "string", description: "Distrito para onde quer transferir" },
              whatsapp:         { type: "string", description: "Número WhatsApp (ex: 841234567)" },
              nome:             { type: "string", description: "Nome (opcional)" },
            },
            required: ["distritoAtual", "distritoDesejado", "whatsapp"],
          },
        },
      },
      {
        type: "function",
        function: {
          name: "cancelar_permuta",
          description: "Cancela o pedido activo. O registo fica no banco com status 'cancelado'.",
          parameters: { type: "object", properties: {}, required: [] },
        },
      },
      {
        type: "function",
        function: {
          name: "buscar_sugestoes",
          description: "Busca parceiros exactos e também colegas em distritos vizinhos do desejado. Usa SEMPRE quando o utilizador pergunta se há alguém disponível.",
          parameters: {
            type: "object",
            properties: {
              distritoDesejado: { type: "string", description: "Distrito desejado pelo utilizador" },
              distritoAtual:    { type: "string", description: "Distrito actual do utilizador" },
            },
            required: ["distritoDesejado", "distritoAtual"],
          },
        },
      },
      {
        type: "function",
        function: {
          name: "consultar_candidatos",
          description: "Lista os candidatos/parceiros do pedido activo.",
          parameters: { type: "object", properties: {}, required: [] },
        },
      },
      {
        type: "function",
        function: {
          name: "consultar_historico",
          description: "Histórico completo de pedidos do utilizador.",
          parameters: { type: "object", properties: {}, required: [] },
        },
      },
      {
        type: "function",
        function: {
          name: "atualizar_whatsapp",
          description: "Actualiza o WhatsApp do pedido activo.",
          parameters: {
            type: "object",
            properties: {
              whatsapp: { type: "string", description: "Novo número WhatsApp" },
            },
            required: ["whatsapp"],
          },
        },
      },
      {
        type: "function",
        function: {
          name: "verificar_estado",
          description: "Verifica estado do pedido activo e devolve vizinhos do distrito desejado.",
          parameters: { type: "object", properties: {}, required: [] },
        },
      },
    ];

    // ── 5. PRIMEIRA CHAMADA AO GROQ ───────────────────────────────
    const groqRes = await fetch(GROQ_API_URL, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "Authorization": `Bearer ${GROQ_KEY}`,
      },
      body: JSON.stringify({
        model: GROQ_MODEL,
        messages: [
          { role: "system", content: systemPrompt },
          ...messages,
        ],
        tools,
        tool_choice: "auto",
        max_tokens: 200,
        temperature: 0.5,
      }),
    });

    if (!groqRes.ok) {
      const err = await groqRes.text();
      console.error("[chatPermuta] Groq error:", err);
      throw new HttpsError("internal", "Erro ao contactar IA");
    }

    const groqData         = await groqRes.json() as any;
    const assistantMessage = groqData.choices?.[0]?.message;

    let resposta        = assistantMessage?.content ?? "";
    let pedidoRegistado = false;
    let pedidoCancelado = false;

    // ── 6. PROCESSAR TOOL CALLS ───────────────────────────────────
    const toolCalls = assistantMessage?.tool_calls ?? [];

    if (toolCalls.length > 0) {
      const toolResults: any[] = [];

      for (const toolCall of toolCalls) {
        const toolName = toolCall.function?.name as string;
        let args: any = {};
        try {
          args = JSON.parse(toolCall.function?.arguments ?? "{}");
        } catch { args = {}; }

        // ── registar_permuta ─────────────────────────────────────
        if (toolName === "registar_permuta") {
          try {
            if (userId) {
              const anteriores = await db
                .collection("permuta_requests")
                .where("userId", "==", userId)
                .where("status", "in", ["pendente", "com_candidatos"])
                .get();
              const batch = db.batch();
              anteriores.forEach((doc) =>
                batch.update(doc.ref, {
                  status:       "substituido",
                  atualizadoEm: admin.firestore.FieldValue.serverTimestamp(),
                })
              );
              await batch.commit();
            }

            const vizinhosRegisto = getVizinhos(args.distritoAtual);

            const novoPedido = {
              userId:                userId ?? null,
              nome:                  args.nome ?? "Professor(a)",
              distritoAtual:         args.distritoAtual,
              distritoDesejado:      args.distritoDesejado,
              whatsapp:              args.whatsapp,
              status:                "pendente",
              melhorScore:           0,
              candidatos:            [],
              vizinhosDistritoAtual: vizinhosRegisto,
              distritosRelacionados: distritosRelacionados({
                distritoAtual:    args.distritoAtual,
                distritoDesejado: args.distritoDesejado,
              }),
              origem:                "chat",
              criadoEm:              admin.firestore.FieldValue.serverTimestamp(),
              atualizadoEm:          admin.firestore.FieldValue.serverTimestamp(),
            };

            const ref = await db.collection("permuta_requests").add(novoPedido);
            pedidoRegistado = true;
            pedidoActivoId  = ref.id;

            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: true, pedidoId: ref.id }),
            });

            console.info(`[chatPermuta] Registado: ${ref.id} | userId: ${userId}`);
          } catch (e) {
            console.error("[chatPermuta] Erro registar_permuta:", e);
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: false, erro: "Falha ao guardar" }),
            });
          }

        // ── cancelar_permuta ──────────────────────────────────────
        } else if (toolName === "cancelar_permuta") {
          try {
            if (userId) {
              const snap = await db
                .collection("permuta_requests")
                .where("userId", "==", userId)
                .where("status", "in", ["pendente", "com_candidatos"])
                .get();
              const batch = db.batch();
              snap.forEach((doc) =>
                batch.update(doc.ref, {
                  status:       "cancelado",
                  atualizadoEm: admin.firestore.FieldValue.serverTimestamp(),
                })
              );
              await batch.commit();
              pedidoCancelado = true;
            }
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: true }),
            });
          } catch (e) {
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: false }),
            });
          }

        // ── buscar_sugestoes (exacto + vizinhos) ──────────────────
        } else if (toolName === "buscar_sugestoes") {
          try {
            const sugestoes = await buscarSugestoesVizinhas(
              args.distritoDesejado,
              args.distritoAtual,
              userId
            );
            const vizinhos  = getVizinhos(args.distritoDesejado);
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({
                sucesso:          true,
                total:            sugestoes.length,
                sugestoes,
                vizinhosProximos: vizinhos,
              }),
            });
          } catch (e) {
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: false }),
            });
          }

        // ── consultar_candidatos ──────────────────────────────────
        } else if (toolName === "consultar_candidatos") {
          try {
            let resultado: any = { sucesso: false, mensagem: "Sem pedido activo." };
            if (pedidoActivoId) {
              const doc = await db.collection("permuta_requests").doc(pedidoActivoId).get();
              if (doc.exists) {
                const p = doc.data() as PedidoPermuta;
                resultado = {
                  sucesso:         true,
                  total:           p.candidatos?.length ?? 0,
                  melhorScore:     p.melhorScore ?? 0,
                  vizinhosDesejado: getVizinhos(p.distritoDesejado),
                  candidatos:      (p.candidatos ?? []).slice(0, 3).map((c: any) => ({
                    distritoAtual:    c.distritoAtual,
                    distritoDesejado: c.distritoDesejado,
                    compatibilidade:  c.score,
                  })),
                };
              }
            }
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify(resultado),
            });
          } catch (e) {
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: false }),
            });
          }

        // ── consultar_historico ───────────────────────────────────
        } else if (toolName === "consultar_historico") {
          try {
            let resultado: any = { sucesso: false, historico: [] };
            if (userId) {
              const snap = await db
                .collection("permuta_requests")
                .where("userId", "==", userId)
                .orderBy("criadoEm", "desc")
                .limit(10)
                .get();
              resultado = {
                sucesso: true,
                total:   snap.size,
                historico: snap.docs.map((d) => {
                  const h = d.data() as PedidoPermuta;
                  return {
                    id:               d.id,
                    distritoAtual:    h.distritoAtual,
                    distritoDesejado: h.distritoDesejado,
                    status:           h.status,
                    melhorScore:      h.melhorScore ?? 0,
                  };
                }),
              };
            }
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify(resultado),
            });
          } catch (e) {
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: false }),
            });
          }

        // ── atualizar_whatsapp ────────────────────────────────────
        } else if (toolName === "atualizar_whatsapp") {
          try {
            let resultado: any = { sucesso: false, mensagem: "Sem pedido activo." };
            if (pedidoActivoId && args.whatsapp) {
              await db.collection("permuta_requests").doc(pedidoActivoId).update({
                whatsapp:     args.whatsapp,
                atualizadoEm: admin.firestore.FieldValue.serverTimestamp(),
              });
              resultado = { sucesso: true, whatsapp: args.whatsapp };
            }
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify(resultado),
            });
          } catch (e) {
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: false }),
            });
          }

        // ── verificar_estado ──────────────────────────────────────
        } else if (toolName === "verificar_estado") {
          try {
            let resultado: any = { sucesso: false, mensagem: "Sem pedido activo." };
            if (pedidoActivoId) {
              const doc = await db.collection("permuta_requests").doc(pedidoActivoId).get();
              if (doc.exists) {
                const p = doc.data() as PedidoPermuta;
                resultado = {
                  sucesso:          true,
                  status:           p.status,
                  melhorScore:      p.melhorScore ?? 0,
                  totalCandidatos:  p.candidatos?.length ?? 0,
                  distritoAtual:    p.distritoAtual,
                  distritoDesejado: p.distritoDesejado,
                  vizinhosDesejado: getVizinhos(p.distritoDesejado),
                  vizinhosAtual:    getVizinhos(p.distritoAtual),
                };
              }
            }
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify(resultado),
            });
          } catch (e) {
            toolResults.push({
              tool_call_id: toolCall.id,
              role: "tool",
              name: toolName,
              content: JSON.stringify({ sucesso: false }),
            });
          }
        }
      }

      // ── 7. SEGUNDA CHAMADA: RESPOSTA FINAL ───────────────────────
      const followUpRes = await fetch(GROQ_API_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Authorization": `Bearer ${GROQ_KEY}`,
        },
        body: JSON.stringify({
          model: GROQ_MODEL,
          messages: [
            { role: "system", content: systemPrompt },
            ...messages,
            {
              role:       "assistant",
              content:    assistantMessage.content ?? "",
              tool_calls: toolCalls,
            },
            ...toolResults,
          ],
          max_tokens: 200,
          temperature: 0.5,
        }),
      });

      if (followUpRes.ok) {
        const followUpData = await followUpRes.json() as any;
        resposta = followUpData.choices?.[0]?.message?.content ?? resposta;
      }
    }

    // ── 8. GUARDAR SESSÃO ─────────────────────────────────────────
    if (sessionId) {
      await db.collection("chat_sessions").doc(sessionId).set(
        {
          userId:         userId ?? null,
          pedidoActivoId: pedidoActivoId ?? null,
          messages:       [...messages, { role: "assistant", content: resposta }],
          atualizadoEm:   admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }

    // ── 9. RETORNO ────────────────────────────────────────────────
    return { resposta, pedidoRegistado, pedidoCancelado };
  }
);
// ─────────────────────────────────────────────────────────────────
//  FUNCTION 2 — submeterPermuta
// ─────────────────────────────────────────────────────────────────
export const submeterPermuta = onCall(
  { timeoutSeconds: 30 },
  async (request: CallableRequest) => {
    const { userId, nome, distritoAtual, distritoDesejado, whatsapp } = request.data as {
      userId?: string;
      nome?: string;
      distritoAtual: string;
      distritoDesejado: string;
      whatsapp: string;
    };

    if (!distritoAtual || !distritoDesejado || !whatsapp) {
      throw new HttpsError("invalid-argument", "Campos obrigatórios em falta");
    }
    if (!VIZINHOS[distritoAtual]) {
      throw new HttpsError("invalid-argument", `Distrito desconhecido: ${distritoAtual}`);
    }

    // Cancelar pedidos anteriores
    if (userId) {
      const anteriores = await db.collection("permuta_requests")
        .where("userId", "==", userId)
        .where("status", "in", ["pendente", "com_candidatos"])
        .get();
      const batch = db.batch();
      anteriores.forEach((doc) => batch.update(doc.ref, { status: "substituido" }));
      await batch.commit();
    }

    const novoPedido: Omit<PedidoPermuta, "criadoEm" | "atualizadoEm"> & {
      criadoEm: admin.firestore.FieldValue;
      atualizadoEm: admin.firestore.FieldValue;
    } = {
      userId: userId ?? null,
      nome: nome ?? "Professor(a)",
      distritoAtual,
      distritoDesejado,
      whatsapp,
      status: "pendente",
      melhorScore: 0,
      candidatos: [],
      distritosRelacionados: distritosRelacionados({ distritoAtual, distritoDesejado }),
      criadoEm: admin.firestore.FieldValue.serverTimestamp(),
      atualizadoEm: admin.firestore.FieldValue.serverTimestamp(),
    };

    const ref = await db.collection("permuta_requests").add(novoPedido);
    return { id: ref.id };
  }
);

// ─────────────────────────────────────────────────────────────────
//  FUNCTION 3 — processarNovoPedido (Firestore trigger)
// ─────────────────────────────────────────────────────────────────
export const processarNovoPedido = onDocumentCreated(
  "permuta_requests/{pedidoId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const novo = snap.data() as PedidoPermuta;
    const novoId = event.params.pedidoId;

    const activosSnap = await db.collection("permuta_requests")
      .where("status", "in", ["pendente", "com_candidatos"])
      .get();

    const batch = db.batch();
    let melhorScore = 0;
    const candidatosDoNovo: Candidato[] = [];

    for (const doc of activosSnap.docs) {
      if (doc.id === novoId) continue;
      const outro = doc.data() as PedidoPermuta;

      const scoreParaNovo  = calcularScore(novo, outro);
      const scoreParaOutro = calcularScore(outro, novo);

      if (scoreParaNovo > 0) {
        candidatosDoNovo.push({
          pedidoId: doc.id,
          score: scoreParaNovo,
          distritoAtual: outro.distritoAtual,
          distritoDesejado: outro.distritoDesejado,
        });
        if (scoreParaNovo > melhorScore) melhorScore = scoreParaNovo;
      }

      if (scoreParaOutro > 0) {
        const candidatosOutro: Candidato[] = outro.candidatos ?? [];
        const jaExiste = candidatosOutro.some((c) => c.pedidoId === novoId);
        if (!jaExiste) {
          candidatosOutro.push({
            pedidoId: novoId,
            score: scoreParaOutro,
            distritoAtual: novo.distritoAtual,
            distritoDesejado: novo.distritoDesejado,
          });
          batch.update(doc.ref, {
            candidatos: candidatosOutro,
            melhorScore: Math.max(outro.melhorScore ?? 0, scoreParaOutro),
            status: "com_candidatos",
            atualizadoEm: admin.firestore.FieldValue.serverTimestamp(),
          });
        }
      }
    }

    batch.update(snap.ref, {
      candidatos: candidatosDoNovo,
      melhorScore,
      status: melhorScore > 0 ? "com_candidatos" : "pendente",
      atualizadoEm: admin.firestore.FieldValue.serverTimestamp(),
    });

    await batch.commit();
    console.info(`Pedido ${novoId}: ${candidatosDoNovo.length} candidatos, melhor score: ${melhorScore}`);
  }
);

// ─────────────────────────────────────────────────────────────────
//  FUNCTION 4 — buscarCandidatos
// ─────────────────────────────────────────────────────────────────
export const buscarCandidatos = onCall(
  { timeoutSeconds: 30 },
  async (request: CallableRequest) => {
    const { userId, pedidoId } = request.data as { userId?: string; pedidoId?: string };

    let meuDoc: admin.firestore.DocumentSnapshot;

    if (pedidoId) {
      meuDoc = await db.collection("permuta_requests").doc(pedidoId).get();
    } else if (userId) {
      const snap = await db.collection("permuta_requests")
        .where("userId", "==", userId)
        .where("status", "in", ["pendente", "com_candidatos"])
        .orderBy("criadoEm", "desc")
        .limit(1)
        .get();
      if (snap.empty) return { temPedido: false, candidatos: [] };
      meuDoc = snap.docs[0];
    } else {
      throw new HttpsError("invalid-argument", "userId ou pedidoId obrigatório");
    }

    if (!meuDoc.exists) return { temPedido: false, candidatos: [] };

    const meu = meuDoc.data() as PedidoPermuta;
    const candidatosDetalhados: object[] = [];

    for (const c of (meu.candidatos ?? [])) {
      const outroDoc = await db.collection("permuta_requests").doc(c.pedidoId).get();
      if (!outroDoc.exists) continue;
      const outro = outroDoc.data() as PedidoPermuta;
      if (outro.status === "cancelado" || outro.status === "substituido") continue;

      candidatosDetalhados.push({
        pedidoId: c.pedidoId,
        score: c.score,
        nome: outro.nome,
        distritoAtual: outro.distritoAtual,
        distritoDesejado: outro.distritoDesejado,
        whatsapp: outro.whatsapp,
        matchPerfeito: c.score === 100,
      });
    }

    candidatosDetalhados.sort((a: any, b: any) => b.score - a.score);

    return {
      temPedido: true,
      meuPedido: {
        id: meuDoc.id,
        distritoAtual: meu.distritoAtual,
        distritoDesejado: meu.distritoDesejado,
        status: meu.status,
        melhorScore: meu.melhorScore,
      },
      candidatos: candidatosDetalhados,
    };
  }
);

// ─────────────────────────────────────────────────────────────────
//  FUNCTION 5 — cancelarPermuta
// ─────────────────────────────────────────────────────────────────
export const cancelarPermuta = onCall(
  { timeoutSeconds: 15 },
  async (request: CallableRequest) => {
    const { userId, pedidoId } = request.data as { userId?: string; pedidoId?: string };

    let docRef: admin.firestore.DocumentReference;

    if (pedidoId) {
      docRef = db.collection("permuta_requests").doc(pedidoId);
    } else if (userId) {
      const snap = await db.collection("permuta_requests")
        .where("userId", "==", userId)
        .where("status", "in", ["pendente", "com_candidatos"])
        .get();
      if (snap.empty) return { cancelado: false };
      docRef = snap.docs[0].ref;
    } else {
      throw new HttpsError("invalid-argument", "userId ou pedidoId obrigatório");
    }

    await docRef.update({
      status: "cancelado",
      atualizadoEm: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { cancelado: true };
  }
);

// ─────────────────────────────────────────────────────────────────
//  HELPER — verificar Premium via RTDB
// ─────────────────────────────────────────────────────────────────

async function verificarPremium(emailUsuario: string): Promise<boolean> {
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








// ================================================================
// TIPOS
// CADERNETA
// ================================================================
interface AlunoPayload {
  nome: string;
  notas: (string | null)[];
}

interface CadernetaPayload {
  alunos: AlunoPayload[];
  disciplina: string;
  turma: string;
  formato: "xlsx" | "docx";
}

// ================================================================
// HELPER — valor numérico ou null
// ================================================================
function toNum(v: string | null | undefined): number | null {
  if (!v || v.trim() === "") return null;
  const n = parseFloat(v.replace(",", "."));
  return isNaN(n) ? null : n;
}

function fmt(v: number | null): string {
  if (v === null) return "";
  return v.toFixed(1).replace(".", ",");
}

function calcMACS(a: number | null, b: number | null, c: number | null): number | null {
  const vals = [a, b, c].filter((x): x is number => x !== null);
  if (vals.length === 0) return null;
  return vals.reduce((s, x) => s + x, 0) / vals.length;
}

function calcMT(macs: number | null, at: number | null): number | null {
  if (macs === null && at === null) return null;
  const m = macs ?? 0;
  const a = at ?? 0;
  return Math.round((m * 2 + a) / 3);
}

function calcMF(mt1: number | null, mt2: number | null, mt3: number | null): number | null {
  const vals = [mt1, mt2, mt3].filter((x): x is number => x !== null);
  if (vals.length === 0) return null;
  return Math.round(vals.reduce((s, x) => s + x, 0) / vals.length);
}

// ================================================================
// GERAR EXCEL
// ================================================================
async function gerarExcel(alunos: AlunoPayload[], disciplina: string, turma: string): Promise<Buffer> {
  const wb = new ExcelJS.Workbook();
  wb.creator = "Pautaa";
  const ws = wb.addWorksheet("Caderneta", {
    pageSetup: { paperSize: 9, orientation: "landscape", fitToPage: true, fitToWidth: 1, fitToHeight: 0 },
  });

  // ── Larguras das colunas ──────────────────────────────────────
  ws.getColumn(1).width  = 5;   // Nº
  ws.getColumn(2).width  = 28;  // Nome
  for (let c = 3; c <= 20; c++) ws.getColumn(c).width = 7;
  ws.getColumn(21).width = 8;   // MF

  // ── Estilos base ─────────────────────────────────────────────
  const styleDark = {
    fill:      { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FF2C3E50" } },
    font:      { bold: true, color: { argb: "FFFFFFFF" }, size: 10, name: "Calibri" },
    alignment: { horizontal: "center" as const, vertical: "middle" as const, wrapText: true },
    border: {
      top:    { style: "thin" as const },
      bottom: { style: "thin" as const },
      left:   { style: "thin" as const },
      right:  { style: "thin" as const },
    },
  };
  const styleBlue = {
    ...styleDark,
    fill: { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FF2980B9" } },
  };
  const styleCalc = {
    fill:      { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FFD5E8F0" } },
    font:      { bold: true, size: 9, name: "Calibri" },
    alignment: { horizontal: "center" as const, vertical: "middle" as const },
    border: styleDark.border,
  };
  const styleNormal = {
    fill:      { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FFFFFFFF" } },
    font:      { size: 9, name: "Calibri" },
    alignment: { horizontal: "center" as const, vertical: "middle" as const },
    border: styleDark.border,
  };
  const styleMF = {
    fill:      { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: "FFE8F8E8" } },
    font:      { bold: true, size: 10, name: "Calibri" },
    alignment: { horizontal: "center" as const, vertical: "middle" as const },
    border: styleDark.border,
  };

  // ── Título ────────────────────────────────────────────────────
  ws.mergeCells("A1:U1");
  const tituloCell = ws.getCell("A1");
  tituloCell.value = `CADERNETA DE NOTAS — ${disciplina.toUpperCase()} | Turma: ${turma}`;
  tituloCell.style = {
    fill:      { type: "pattern", pattern: "solid", fgColor: { argb: "FF1A252F" } },
    font:      { bold: true, color: { argb: "FFFFFFFF" }, size: 12, name: "Calibri" },
    alignment: { horizontal: "center", vertical: "middle" },
  };
  ws.getRow(1).height = 28;

  // ── Linha 2 — Trimestres (merge) ─────────────────────────────
  ws.mergeCells("A2:A3"); applyStyle(ws, "A2", styleDark); ws.getCell("A2").value = "Nº";
  ws.mergeCells("B2:B3"); applyStyle(ws, "B2", styleDark); ws.getCell("B2").value = "Aluno";

  ws.mergeCells("C2:H2"); applyStyle(ws, "C2", styleBlue); ws.getCell("C2").value = "1º Trimestre";
  ws.mergeCells("I2:N2"); applyStyle(ws, "I2", styleBlue); ws.getCell("I2").value = "2º Trimestre";
  ws.mergeCells("O2:T2"); applyStyle(ws, "O2", styleBlue); ws.getCell("O2").value = "3º Trimestre";

  ws.mergeCells("U2:U3"); applyStyle(ws, "U2", styleDark); ws.getCell("U2").value = "MF";

  ws.getRow(2).height = 22;

  // ── Linha 3 — Sub-colunas ─────────────────────────────────────
  const subCols = ["1ºACS","2ºACS","3ºACS","MACS","AT","MT"];
  const colLetras = ["C","D","E","F","G","H","I","J","K","L","M","N","O","P","Q","R","S","T"];
  colLetras.forEach((col, i) => {
    applyStyle(ws, `${col}3`, styleBlue);
    ws.getCell(`${col}3`).value = subCols[i % 6];
  });
  ws.getRow(3).height = 20;

  // ── Dados ──────────────────────────────────────────────────────
  alunos.forEach((aluno, idx) => {
    const row = idx + 4;
    const r   = `${row}`;
    const isEven = idx % 2 === 0;
    const bgRow = isEven ? "FFF0F4F8" : "FFFFFFFF";

    const styleRow = {
      ...styleNormal,
      fill: { type: "pattern" as const, pattern: "solid" as const, fgColor: { argb: bgRow } },
    };

    ws.getRow(row).height = 18;

    // Nº e Nome
    ws.getCell(`A${r}`).value = idx + 1;
    ws.getCell(`A${r}`).style = styleRow;

    ws.getCell(`B${r}`).value = aluno.nome;
    ws.getCell(`B${r}`).style = {
      ...styleRow,
      alignment: { horizontal: "left", vertical: "middle" },
      font: { size: 9, name: "Calibri" },
    };

    // Índices das notas: 0-17 conforme NotaActivity
    // ACS: 0,1,2 / MACS:3 / AT:4 / MT:5  (T1)
    //      6,7,8 / MACS:9 / AT:10/ MT:11 (T2)
    //     12,13,14/MACS:15/ AT:16/ MT:17 (T3)

    const colMap: Record<number, string> = {
      0:"C", 1:"D", 2:"E",  4:"G",  // T1 ACS + AT (MACS:F, MT:H = fórmula)
      6:"I", 7:"J", 8:"K", 10:"M",  // T2
     12:"O",13:"P",14:"Q", 16:"S",  // T3
    };

    Object.entries(colMap).forEach(([idx2, col]) => {
      const val = toNum(aluno.notas[parseInt(idx2)]);
      ws.getCell(`${col}${r}`).value = val;
      ws.getCell(`${col}${r}`).style = styleRow;
    });

    // MACS com fórmula real
    ws.getCell(`F${r}`).value = { formula: `=IFERROR(ROUND(AVERAGE(C${r},D${r},E${r}),1),"")` };
    ws.getCell(`F${r}`).style = styleCalc;

    ws.getCell(`L${r}`).value = { formula: `=IFERROR(ROUND(AVERAGE(I${r},J${r},K${r}),1),"")` };
    ws.getCell(`L${r}`).style = styleCalc;

    ws.getCell(`R${r}`).value = { formula: `=IFERROR(ROUND(AVERAGE(O${r},P${r},Q${r}),1),"")` };
    ws.getCell(`R${r}`).style = styleCalc;

    // MT = ROUND((MACS*2 + AT) / 3, 0)
    ws.getCell(`H${r}`).value = { formula: `=IFERROR(ROUND((F${r}*2+G${r})/3,0),"")` };
    ws.getCell(`H${r}`).style = styleCalc;

    ws.getCell(`N${r}`).value = { formula: `=IFERROR(ROUND((L${r}*2+M${r})/3,0),"")` };
    ws.getCell(`N${r}`).style = styleCalc;

    ws.getCell(`T${r}`).value = { formula: `=IFERROR(ROUND((R${r}*2+S${r})/3,0),"")` };
    ws.getCell(`T${r}`).style = styleCalc;

    // MF = ROUND(AVERAGE das MT não vazias)
    ws.getCell(`U${r}`).value = {
      formula: `=IFERROR(ROUND(AVERAGEIF(H${r}:H${r},"<>"&"",H${r}:H${r})+`
        + `AVERAGEIF(N${r}:N${r},"<>"&"",N${r}:N${r})+`
        + `AVERAGEIF(T${r}:T${r},"<>"&"",T${r}:T${r}))/`
        + `((IF(H${r}<>"",1,0)+IF(N${r}<>"",1,0)+IF(T${r}<>"",1,0)),0),"")`,
    };
    // Fórmula simplificada e correcta para MF
    ws.getCell(`U${r}`).value = {
      formula: `=IFERROR(ROUND(AVERAGE(IF(H${r}<>"",H${r}),IF(N${r}<>"",N${r}),IF(T${r}<>"",T${r})),0),"")`,
    };
    ws.getCell(`U${r}`).style = {
      ...styleMF,
      font: {
        ...styleMF.font,
        color: { argb: "FF006400" }, // verde escuro — será sobreposto se quiser condicional
      },
    };
  });

  // ── Freeze panes ─────────────────────────────────────────────
  ws.views = [{ state: "frozen", xSplit: 2, ySplit: 3, activeCell: "C4" }];

  const buffer = await wb.xlsx.writeBuffer();
  return Buffer.from(buffer);
}

function applyStyle(ws: ExcelJS.Worksheet, cellRef: string, style: Partial<ExcelJS.Style>): void {
  ws.getCell(cellRef).style = style as ExcelJS.Style;
}

// ================================================================
// GERAR WORD
// ================================================================
async function gerarWord(alunos: AlunoPayload[], disciplina: string, turma: string): Promise<Buffer> {
  const border = {
    top:    { style: BorderStyle.SINGLE, size: 1, color: "CCCCCC" },
    bottom: { style: BorderStyle.SINGLE, size: 1, color: "CCCCCC" },
    left:   { style: BorderStyle.SINGLE, size: 1, color: "CCCCCC" },
    right:  { style: BorderStyle.SINGLE, size: 1, color: "CCCCCC" },
  };

  const cellOpts = (
    text: string,
    opts: {
      bold?: boolean;
      color?: string;
      bg?: string;
      width: number;
      columnSpan?: number;
      rowSpan?: number;
      size?: number;
    }
  ): TableCell => {
    return new TableCell({
      columnSpan: opts.columnSpan,
      rowSpan:    opts.rowSpan,
      width:      { size: opts.width, type: WidthType.DXA },
      shading:    opts.bg ? { fill: opts.bg, type: ShadingType.CLEAR } : undefined,
      borders:    border,
      margins:    { top: 40, bottom: 40, left: 60, right: 60 },
      verticalAlign: VerticalAlign.CENTER,
      children: [
        new Paragraph({
          alignment: AlignmentType.CENTER,
          children: [
            new TextRun({
              text,
              bold:  opts.bold ?? false,
              color: opts.color ?? "000000",
              size:  opts.size ?? 14,
              font:  "Calibri",
            }),
          ],
        }),
      ],
    });
  };

  const W_NUM   = 400;
  const W_NOME  = 2200;
  const W_COL   = 600;
  const W_MF    = 700;
  const W_TRI   = W_COL * 6;
  const W_TOTAL = W_NUM + W_NOME + W_TRI * 3 + W_MF;

  // Linha 1 do cabeçalho — agrupamento de trimestres
  const headerRow1 = new TableRow({
    tableHeader: true,
    height:      { value: 400, rule: "exact" },
    children: [
      cellOpts("Nº",          { bold: true, color: "FFFFFF", bg: "2C3E50", width: W_NUM,  rowSpan: 2 }),
      cellOpts("Aluno",       { bold: true, color: "FFFFFF", bg: "2C3E50", width: W_NOME, rowSpan: 2 }),
      cellOpts("1º Trimestre",{ bold: true, color: "FFFFFF", bg: "2980B9", width: W_TRI,  columnSpan: 6 }),
      cellOpts("2º Trimestre",{ bold: true, color: "FFFFFF", bg: "2980B9", width: W_TRI,  columnSpan: 6 }),
      cellOpts("3º Trimestre",{ bold: true, color: "FFFFFF", bg: "2980B9", width: W_TRI,  columnSpan: 6 }),
      cellOpts("MF",          { bold: true, color: "FFFFFF", bg: "2C3E50", width: W_MF,   rowSpan: 2 }),
    ],
  });

  const subCols = ["1ºACS","2ºACS","3ºACS","MACS","AT","MT"];
  const headerRow2 = new TableRow({
    tableHeader: true,
    height:      { value: 380, rule: "exact" },
    children: [
      ...Array(3).fill(null).flatMap(() =>
        subCols.map(c =>
          cellOpts(c, { bold: true, color: "FFFFFF", bg: "3498DB", width: W_COL, size: 13 })
        )
      ),
    ],
  });

  const dataRows = alunos.map((aluno, idx) => {
    const isEven = idx % 2 === 0;
    const bg     = isEven ? "F0F4F8" : "FFFFFF";

    const notas = aluno.notas;
    // Calcular valores para o Word (sem fórmulas — valores calculados)
    const acs1t1 = toNum(notas[0]);  const acs2t1 = toNum(notas[1]);  const acs3t1 = toNum(notas[2]);
    const att1   = toNum(notas[4]);
    const acs1t2 = toNum(notas[6]);  const acs2t2 = toNum(notas[7]);  const acs3t2 = toNum(notas[8]);
    const att2   = toNum(notas[10]);
    const acs1t3 = toNum(notas[12]); const acs2t3 = toNum(notas[13]); const acs3t3 = toNum(notas[14]);
    const att3   = toNum(notas[16]);

    const macs1 = calcMACS(acs1t1, acs2t1, acs3t1);
    const mt1   = calcMT(macs1, att1);
    const macs2 = calcMACS(acs1t2, acs2t2, acs3t2);
    const mt2   = calcMT(macs2, att2);
    const macs3 = calcMACS(acs1t3, acs2t3, acs3t3);
    const mt3   = calcMT(macs3, att3);
    const mf    = calcMF(mt1, mt2, mt3);

    const mfColor = mf !== null && mf < 10 ? "CC0000" : "006400";

    const cell = (val: string | null, calc = false) =>
      cellOpts(val ?? "", {
        bg:    calc ? "D5E8F0" : bg,
        bold:  calc,
        width: W_COL,
        size:  13,
      });

    return new TableRow({
      height: { value: 350, rule: "exact" },
      children: [
        cellOpts(`${idx + 1}`,  { bg, width: W_NUM,  size: 13 }),
        // Nome — alinhado à esquerda
        new TableCell({
          width:   { size: W_NOME, type: WidthType.DXA },
          shading: { fill: bg, type: ShadingType.CLEAR },
          borders: border,
          margins: { top: 40, bottom: 40, left: 80, right: 40 },
          verticalAlign: VerticalAlign.CENTER,
          children: [new Paragraph({
            alignment: AlignmentType.LEFT,
            children: [new TextRun({ text: aluno.nome, size: 14, font: "Calibri" })],
          })],
        }),
        // T1
        cell(fmt(acs1t1)), cell(fmt(acs2t1)), cell(fmt(acs3t1)),
        cell(fmt(macs1), true), cell(fmt(att1)), cell(fmt(mt1), true),
        // T2
        cell(fmt(acs1t2)), cell(fmt(acs2t2)), cell(fmt(acs3t2)),
        cell(fmt(macs2), true), cell(fmt(att2)), cell(fmt(mt2), true),
        // T3
        cell(fmt(acs1t3)), cell(fmt(acs2t3)), cell(fmt(acs3t3)),
        cell(fmt(macs3), true), cell(fmt(att3)), cell(fmt(mt3), true),
        // MF
        new TableCell({
          width:   { size: W_MF, type: WidthType.DXA },
          shading: { fill: "E8F8E8", type: ShadingType.CLEAR },
          borders: border,
          margins: { top: 40, bottom: 40, left: 60, right: 60 },
          verticalAlign: VerticalAlign.CENTER,
          children: [new Paragraph({
            alignment: AlignmentType.CENTER,
            children: [new TextRun({
              text:  fmt(mf),
              bold:  true,
              color: mfColor,
              size:  16,
              font:  "Calibri",
            })],
          })],
        }),
      ],
    });
  });

  const doc = new Document({
    sections: [{
      properties: {
        page: {
          size: {
            width:       15840,
            height:      12240,
            orientation: PageOrientation.LANDSCAPE,
          },
          margin: { top: 720, bottom: 720, left: 720, right: 720 },
        },
      },
      children: [
        // Título
        new Paragraph({
          alignment: AlignmentType.CENTER,
          spacing: { before: 0, after: 200 },
          children: [
            new TextRun({
              text:  `CADERNETA DE NOTAS — ${disciplina.toUpperCase()}`,
              bold:  true,
              size:  28,
              color: "1A252F",
              font:  "Calibri",
            }),
          ],
        }),
        new Paragraph({
          alignment: AlignmentType.CENTER,
          spacing: { before: 0, after: 300 },
          children: [
            new TextRun({
              text:  `Turma: ${turma}`,
              size:  22,
              color: "555555",
              font:  "Calibri",
            }),
          ],
        }),
        new Table({
          width:        { size: W_TOTAL, type: WidthType.DXA },
          columnWidths: [
            W_NUM, W_NOME,
            W_COL, W_COL, W_COL, W_COL, W_COL, W_COL,
            W_COL, W_COL, W_COL, W_COL, W_COL, W_COL,
            W_COL, W_COL, W_COL, W_COL, W_COL, W_COL,
            W_MF,
          ],
          rows: [headerRow1, headerRow2, ...dataRows],
        }),
      ],
    }],
  });

  return Packer.toBuffer(doc);
}





// ================================================================
// CLOUD FUNCTION — onCall v2
// ================================================================
export const gerarCaderneta = onCall(
  { memory: "512MiB", timeoutSeconds: 120 },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Autenticação necessária.");
    }

    const { alunos, disciplina, turma, formato } = request.data as CadernetaPayload;

    if (!alunos || !disciplina || !formato) {
      throw new HttpsError("invalid-argument", "Dados incompletos.");
    }

    try {
      let buffer: Buffer;
      let filename: string;
      const nome = disciplina.replace(/[^a-zA-Z0-9]/g, "_");

      if (formato === "xlsx") {
        buffer   = await gerarExcel(alunos, disciplina, turma);
        filename = `Caderneta_${nome}.xlsx`;
      } else if (formato === "docx") {
        buffer   = await gerarWord(alunos, disciplina, turma);
        filename = `Caderneta_${nome}.docx`;
      } else {
        throw new HttpsError("invalid-argument", "Formato inválido. Use 'xlsx' ou 'docx'.");
      }

      return {
        base64:   buffer.toString("base64"),
        filename: filename,
      };
    } catch (e: any) {
      console.error("gerarCaderneta error", e);
      throw new HttpsError("internal", `Erro ao gerar ficheiro: ${e.message}`);
    }
  }
);




export const kambafyWebhook = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).send("Method Not Allowed");
    return; // sai da função, mas sem retornar valor
  }

  try {
    const evento = req.body;
    const email = evento?.customer?.email;
    const status = evento?.status;

    if (!email) {
      res.status(400).send("Email não encontrado");
      return;
    }

    const ref = rtdb.ref("pagantes_professores");
    const snapshot = await ref
      .orderByChild("email_usuario")
      .equalTo(email)
      .once("value");

    const novoStatus = status === "active" ? "ativo" : "cancelado";

    if (snapshot.exists()) {
      const updates: any = {};
      snapshot.forEach((child) => {
        updates[`pagantes_professores/${child.key}/status`] = novoStatus;
        updates[`pagantes_professores/${child.key}/atualizadoEm`] = Date.now();
      });
      await rtdb.ref().update(updates);
    } else {
      if (status === "active") {
        await rtdb.ref("pagantes_professores").push({
          email_usuario: email,
          status: "ativo",
          criadoEm: Date.now(),
        });
      }
    }

    console.log(`Processado: ${email} → ${status}`);
    res.status(200).send("OK");
  } catch (error) {
    console.error(error);
    res.status(500).send("Erro interno");
  }
});






function chunkArray<T>(arr: T[], size: number): T[][] {
  const chunks: T[][] = [];
  for (let i = 0; i < arr.length; i += size) {
    chunks.push(arr.slice(i, i + size));
  }
  return chunks;
}