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

  // professoresIds são UIDs de documento (users/{uid}), por isso usamos
  // getAll() com as referências diretas, em vez de where("id", "in", chunk)
  // — essa query dependia de um campo "id" espelhado dentro do doc do user,
  // que podia estar ausente ou desatualizado e fazia a busca devolver vazio.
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
        turma: "",
        vinculadoEscola: true,
      });
    }
  }

  return { professores };
});
