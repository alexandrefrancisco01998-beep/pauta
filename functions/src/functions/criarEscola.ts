import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import { EscolaData } from "../shared/types";
import { assertUserPlan } from "./debitoPay";

export const criarEscola = onCall({ memory: "256MiB" }, async (request: CallableRequest) => {
  exigirAuth(request.auth);
  const uid = request.auth!.uid;

  // Garante estritamente que apenas utilizadores com o plano Super Escola ativo podem criar uma escola
  await assertUserPlan(uid, "escola");

  const { nome, pedagogicoId, pedagogicoNome } = request.data as {
    nome: string;
    pedagogicoId: string;
    pedagogicoNome: string;
  };

  if (!nome || !pedagogicoId) {
    throw new HttpsError("invalid-argument", "nome e pedagogicoId são obrigatórios.");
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
