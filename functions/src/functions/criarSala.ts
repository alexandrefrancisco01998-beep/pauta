import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import { FieldValue } from "firebase-admin/firestore";


const CODIGO_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function gerarCodigoRaw(): string {
  const chars = CODIGO_CHARS.split("");
  let raw = "";
  for (let i = 0; i < 10; i++) {
    raw += chars[Math.floor(Math.random() * chars.length)];
  }
  return raw;
}

function formatarCodigo(raw: string): string {
  return `${raw.substring(0, 4)}-${raw.substring(4, 8)}-${raw.substring(8)}`;
}

async function gerarCodigoUnico(): Promise<string> {
  for (let i = 0; i < 3; i++) {
    const codigo = formatarCodigo(gerarCodigoRaw());
    const snap = await db.collection("salas")
      .where("codigo", "==", codigo)
      .limit(1).get();
    if (snap.empty) return codigo;
  }
  // Fallback com timestamp
  return formatarCodigo(gerarCodigoRaw()).slice(0, -2) +
    Date.now().toString().slice(-2);
}

export const criarSala = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { nome, classe, descricao, categoria, cor, escolaId } = request.data as {
    nome: string;
    classe: string;
    descricao: string;
    categoria?: string;
    cor?: string;
    escolaId?: string;
  };

  if (!nome?.trim()) throw new HttpsError("invalid-argument", "Nome é obrigatório.");
  if (!classe?.trim()) throw new HttpsError("invalid-argument", "Classe é obrigatória.");

  const uid = request.auth!.uid;

  // Busca dados do utilizador
  const userDoc = await db.collection("users").doc(uid).get();
  const userData = userDoc.data() ?? {};
  const criadorNome = userData.nome ?? userData.name ?? "Professor";
  const criadorFoto = userData.photoUrl ?? "";

  const codigo = await gerarCodigoUnico();
  const salaRef = db.collection("salas").doc();
  const salaId = salaRef.id;
  const agora = FieldValue.serverTimestamp();

  const sala = {
    id: salaId,
    codigo,
    nome: nome.trim(),
    classe: classe.trim(),
    descricao: descricao?.trim() ?? "",
    criadorId: uid,
    criadorNome,
    criadorFoto,
    escolaId: escolaId ?? "",
    totalMembros: 0,
    categoria: categoria ?? "Geral",
    privacidade: "publica",
    dataCriacao: agora,
    ultimaAtividade: agora,
    cor: cor ?? "bottom_nav_glow",
  };

  // ✅ FIX 1: removido campo "tipo"; FIX 3: estaNaSala agora é true
  const salaRefData = {
    salaId,
    nome: nome.trim(),
    classe: classe.trim(),
    codigo,
    cor: cor ?? "bottom_nav_glow",
    ultimaAtividade: agora,
    estaNaSala: true,
  };

  const salaRefDoc = db
    .collection("users").doc(uid)
    .collection("minhasSalas").doc(salaId);

  // ✅ FIX 2: escreve em salas/{salaId}/criador/{uid}
  const criadorSubRef = db
    .collection("salas").doc(salaId)
    .collection("criador").doc(uid);

  const batch = db.batch();
  batch.set(salaRef, sala);
  batch.set(salaRefDoc, salaRefData);
  batch.set(criadorSubRef, {
    userId:      uid,
    nome:        criadorNome,
    foto:        criadorFoto,
    dataCriacao: agora,
  });

  // Se tem escola, adiciona ao array turmasIds
  if (escolaId) {
    const escolaRef = db.collection("escolas").doc(escolaId);
    batch.update(escolaRef, {
      turmasIds: FieldValue.arrayUnion(salaId),
    });
  }

  await batch.commit();

  console.log(`Sala criada: ${nome} | código: ${codigo} | escola: ${escolaId ?? "nenhuma"}`);

  return { success: true, salaId, codigo };
});
