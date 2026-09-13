import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import { FieldValue } from "firebase-admin/firestore";

export const sairDaSala = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { salaId } = request.data as { salaId: string };
  if (!salaId) throw new HttpsError("invalid-argument", "salaId é obrigatório.");

  const uid = request.auth!.uid;

  const salaDoc = await db.collection("salas").doc(salaId).get();
  if (!salaDoc.exists) throw new HttpsError("not-found", "Sala não encontrada.");

  const membroDoc = await db
    .collection("salas").doc(salaId)
    .collection("membros").doc(uid).get();

  if (!membroDoc.exists) {
    throw new HttpsError("failed-precondition", "Você não é membro desta sala.");
  }

  const agora = FieldValue.serverTimestamp();

  // ✅ FIX 1: apaga em salasComoMembro em vez de minhasSalas
  // ✅ FIX 2: removida lógica criadorId === uid — sair só afecta membros
  const salasComoMembroRef = db
    .collection("users").doc(uid)
    .collection("salasComoMembro").doc(salaId);

  const batch = db.batch();
  batch.delete(membroDoc.ref);
  batch.delete(salasComoMembroRef);
  batch.update(salaDoc.ref, {
    totalMembros:    FieldValue.increment(-1),
    ultimaAtividade: agora,
  });

  await batch.commit();

  console.log(`Utilizador ${uid} saiu da sala ${salaId}.`);

  return { success: true };
});
