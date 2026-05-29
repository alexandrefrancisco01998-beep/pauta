import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db, FieldValue } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";

export const adicionarProfessor = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId, professorId } = request.data as {
    escolaId: string;
    professorId: string;
  };

  if (!escolaId || !professorId) {
    throw new HttpsError("invalid-argument", "escolaId e professorId são obrigatórios.");
  }

  await db.collection("escolas").doc(escolaId).update({
    professoresIds: FieldValue.arrayUnion(professorId),
    membrosVinculadosIds: FieldValue.arrayUnion(professorId),
  });

  return { sucesso: true };
});
