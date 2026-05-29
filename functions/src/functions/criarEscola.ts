import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth, verificarPremium } from "../shared/helpers";
import { EscolaData } from "../shared/types";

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
