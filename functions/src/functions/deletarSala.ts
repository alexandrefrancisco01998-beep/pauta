import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import { FieldValue } from "firebase-admin/firestore";

export const deletarSala = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { salaId } = request.data as { salaId: string };
  if (!salaId) throw new HttpsError("invalid-argument", "salaId é obrigatório.");

  const uid = request.auth!.uid;

  // 1. Busca a sala
  const salaDoc = await db.collection("salas").doc(salaId).get();
  if (!salaDoc.exists) throw new HttpsError("not-found", "Sala não encontrada.");

  const sala = salaDoc.data()!;
  if (sala.criadorId !== uid) {
    throw new HttpsError("permission-denied", "Apenas o criador pode apagar a sala.");
  }

  const escolaId: string = sala.escolaId ?? "";

  // 2. Busca todos os membros (subcoleção)
  const membrosSnap = await db
    .collection("salas").doc(salaId)
    .collection("membros").get();

  const membrosIds: string[] = membrosSnap.docs.map((d) => d.id);

  // 3. Busca todas as disciplinas (subcoleção)
  const disciplinasSnap = await db
    .collection("salas").doc(salaId)
    .collection("disciplinas").get();

  // 4. Busca todas as mensagens (subcoleção)
  const mensagensSnap = await db
    .collection("salas").doc(salaId)
    .collection("mensagens").get();

  // ✅ FIX 2: busca subcoleção criador
  const criadorSnap = await db
    .collection("salas").doc(salaId)
    .collection("criador").get();

  // 5. Apaga em batches (Firestore limita 500 ops por batch)
  const batches: FirebaseFirestore.WriteBatch[] = [];
  let batch = db.batch();
  let opCount = 0;

  const addOp = (op: () => void) => {
    if (opCount >= 490) {
      batches.push(batch);
      batch = db.batch();
      opCount = 0;
    }
    op();
    opCount++;
  };

  // Apaga membros da subcoleção
  for (const doc of membrosSnap.docs) {
    addOp(() => batch.delete(doc.ref));
  }

  // Apaga disciplinas da subcoleção
  for (const doc of disciplinasSnap.docs) {
    addOp(() => batch.delete(doc.ref));
  }

  // Apaga mensagens da subcoleção
  for (const doc of mensagensSnap.docs) {
    addOp(() => batch.delete(doc.ref));
  }

  // ✅ FIX 2: apaga subcoleção criador
  for (const doc of criadorSnap.docs) {
    addOp(() => batch.delete(doc.ref));
  }

  // ✅ FIX 1: remove salasComoMembro de cada membro (em vez de minhasSalas)
  for (const membroId of membrosIds) {
    const refDoc = db
      .collection("users").doc(membroId)
      .collection("salasComoMembro").doc(salaId);
    addOp(() => batch.delete(refDoc));
  }

  // Remove minhasSalas do criador
  const criadorRefDoc = db
    .collection("users").doc(uid)
    .collection("minhasSalas").doc(salaId);
  addOp(() => batch.delete(criadorRefDoc));

  // Remove da escola se existir
  if (escolaId) {
    const escolaRef = db.collection("escolas").doc(escolaId);
    addOp(() =>
      batch.update(escolaRef, {
        turmasIds: FieldValue.arrayRemove(salaId),
      })
    );
  }

  // Apaga o documento principal da sala
  addOp(() => batch.delete(salaDoc.ref));

  // Confirma o último batch
  batches.push(batch);

  // Executa todos os batches em sequência
  for (const b of batches) {
    await b.commit();
  }

  console.log(
    `Sala ${salaId} apagada. Membros: ${membrosIds.length}, ` +
    `Disciplinas: ${disciplinasSnap.size}, Mensagens: ${mensagensSnap.size}`
  );

  return { success: true, salaId };
});
