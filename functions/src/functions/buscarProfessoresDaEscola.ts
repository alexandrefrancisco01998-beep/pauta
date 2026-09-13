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
    const refs = chunk.map((id) => db.collection("users").doc(id));
    const snaps = await db.getAll(...refs);

    for (const doc of snaps) {
      if (!doc.exists) continue;
      const data = doc.data() as Record<string, string>;
      professores.push({
        id: doc.id,
        nome: data["nome"] ?? data["name"] ?? "",
        foto: data["foto"] ?? data["photoUrl"] ?? "",
        email: data["email"] ?? "", // <- Adicionado para sincronizar com o Kotlin
        turma: "",
        vinculadoEscola: true,
      });
    }
  }

  return { professores };
});