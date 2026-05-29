import { onCall, CallableRequest } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth, chunkArray } from "../shared/helpers";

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
