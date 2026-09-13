import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import { FieldValue } from "firebase-admin/firestore";

export const entrarNaSala = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { codigo } = request.data as { codigo: string };
  if (!codigo?.trim()) throw new HttpsError("invalid-argument", "Código é obrigatório.");

  const uid = request.auth!.uid;
  const codigoFormatado = codigo.toUpperCase().trim();

  // ── 1. Busca sala pelo código ──────────────────────────────────────────────
  const query = await db.collection("salas")
    .where("codigo", "==", codigoFormatado)
    .limit(1)
    .get();

  if (query.empty) {
    throw new HttpsError("not-found", "Sala não encontrada com este código.");
  }

  const salaDoc  = query.docs[0];
  const sala     = salaDoc.data();
  const salaId   = salaDoc.id;
  const agora    = FieldValue.serverTimestamp();

  // ✅ FIX 1: usa salasComoMembro em vez de minhasSalas
  const membroDocRef       = db.collection("salas").doc(salaId).collection("membros").doc(uid);
  const salasComoMembroRef = db.collection("users").doc(uid).collection("salasComoMembro").doc(salaId);

  // ── 2. Busca dados do utilizador (fora da transaction — só leitura) ────────
  const userDoc  = await db.collection("users").doc(uid).get();
  const userData = userDoc.data() ?? {};
  const nome     = userData.nome ?? userData.name ?? "Professor";
  const foto     = userData.photoUrl ?? "";
  const email    = userData.email ?? "";

  // ── 3. Transaction atómica ─────────────────────────────────────────────────
  let jaEraMembro = false;

  await db.runTransaction(async (tx) => {
    const membroSnap = await tx.get(membroDocRef);

    // 3a. Já é membro registado — não faz nada
    if (membroSnap.exists) {
      jaEraMembro = true;
      return;
    }

    // ✅ FIX 2: removidos campos tipo/tambemEMembro do documento membro
    tx.set(membroDocRef, {
      userId:      uid,
      nome,
      foto,
      email,
      dataEntrada: agora,
    });

    // ✅ FIX 1 + FIX 2: escreve em salasComoMembro sem tipo/tambemEMembro
    tx.set(salasComoMembroRef, {
      salaId,
      nome:            sala.nome,
      classe:          sala.classe,
      codigo:          sala.codigo,
      cor:             sala.cor ?? "bottom_nav_glow",
      ultimaAtividade: agora,
      estaNaSala:      true,
    });

    tx.update(salaDoc.ref, {
      totalMembros:    FieldValue.increment(1),
      ultimaAtividade: agora,
    });
  });

  // ── 4. Resposta ────────────────────────────────────────────────────────────
  return {
    success:     true,
    jaEraMembro,
    sala: {
      id:           salaId,
      nome:         sala.nome,
      classe:       sala.classe,
      codigo:       sala.codigo,
      cor:          sala.cor,
      criadorId:    sala.criadorId,
      totalMembros: jaEraMembro
        ? sala.totalMembros
        : (sala.totalMembros ?? 0) + 1,
    },
  };
});
