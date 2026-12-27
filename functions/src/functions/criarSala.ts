import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import { FieldValue } from "firebase-admin/firestore";
import { getUserPlanLevel } from "./debitoPay";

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

  // Validação de plano: Requer Super Turma (nível >= 2)
  const planLevel = await getUserPlanLevel(uid);
  if (planLevel < 2) {
    throw new HttpsError("permission-denied", "A criação de salas colaborativas requer o plano Super Turma ou superior.");
  }

  // Busca dados do utilizador
  const userDoc = await db.collection("users").doc(uid).get();
  const userData = userDoc.data() ?? {};
  const criadorNome = userData.nome ?? userData.name ?? "Professor";
  const criadorFoto = userData.photoUrl ?? "";

  let escolaDocRef: FirebaseFirestore.DocumentReference | null = null;
  let escolaIdFinal: string = escolaId ?? "";

  // 1. Se o cliente enviou o escolaId, usa a referência direta
  if (escolaIdFinal) {
    const docRef = db.collection("escolas").doc(escolaIdFinal);
    const docSnap = await docRef.get();

    if (!docSnap.exists) {
      throw new HttpsError("not-found", "A escola informada não foi encontrada.");
    }

    const data = docSnap.data() ?? {};
    const professores: string[] = data.professoresIds ?? [];
    const membros: string[] = data.membrosVinculadosIds ?? [];
    const pedagogicos: string[] = data.pedagogicosIds ?? [];
    const pedagogicoId: string = data.pedagogicoId ?? "";

    const pertence =
      professores.includes(uid) ||
      membros.includes(uid) ||
      pedagogicos.includes(uid) ||
      pedagogicoId === uid;

    if (!pertence) {
      throw new HttpsError("permission-denied", "Você não pertence a esta escola.");
    }

    escolaDocRef = docRef;
  } 
  // 2. Se o cliente NÃO enviou o escolaId, descobre a única escola do usuário no Firestore
  else {
    const escolaQuery = await db.collection("escolas")
      .where("professoresIds", "array-contains", uid)
      .limit(1)
      .get();

    if (!escolaQuery.empty) {
      escolaDocRef = escolaQuery.docs[0].ref;
      escolaIdFinal = escolaQuery.docs[0].id;
    }
  }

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
    escolaId: escolaIdFinal,
    totalMembros: 0,
    categoria: categoria ?? "Geral",
    privacidade: "publica",
    dataCriacao: agora,
    ultimaAtividade: agora,
    cor: cor ?? "bottom_nav_glow",
  };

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

  const criadorSubRef = db
    .collection("salas").doc(salaId)
    .collection("criador").doc(uid);

  const batch = db.batch();
  batch.set(salaRef, sala);
  batch.set(salaRefDoc, salaRefData);
  batch.set(criadorSubRef, {
    userId: uid,
    nome: criadorNome,
    foto: criadorFoto,
    dataCriacao: agora,
  });

  // Se uma escola válida foi identificada ou validada, anexa a sala a ela no batch
  if (escolaDocRef) {
    batch.update(escolaDocRef, {
      turmasIds: FieldValue.arrayUnion(salaId),
    });
  }

  await batch.commit();

  console.log(`Sala criada: ${nome} | código: ${codigo} | escola: ${escolaIdFinal || "nenhuma"}`);

  return { success: true, salaId, codigo };
});