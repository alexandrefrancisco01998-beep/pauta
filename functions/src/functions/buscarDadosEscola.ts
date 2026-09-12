import { onCall, CallableRequest } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth, chunkArray } from "../shared/helpers";

export const buscarDadosEscola = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId, userId } = request.data as { escolaId: string; userId: string };
  if (!escolaId) {
    return { turmas: [], professores: [], isCoordenador: false, isProfessor: false };
  }

  // 1. Obter documento da escola
  const escolaDoc = await db.collection("escolas").doc(escolaId).get();
  if (!escolaDoc.exists) {
    return { turmas: [], professores: [], isCoordenador: false, isProfessor: false };
  }

  const escolaData = escolaDoc.data() || {};
  const professoresIds: string[] = escolaData["professoresIds"] || [];

  // 2. Buscar dados dos professores na coleção users
  const professores: object[] = [];
  if (professoresIds.length > 0) {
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
          email: data["email"] ?? "",
          turma: "",
          vinculadoEscola: true,
        });
      }
    }
  }

  // 3. Buscar turmas da escola
  const turmasSnaps = await db.collection("turmas").where("escolaId", "==", escolaId).get();
  const turmas = turmasSnaps.docs.map((doc) => ({
    id: doc.id,
    ...doc.data(),
  }));

  // 4. Verificar papéis do utilizador
  const isCoordenador = (escolaData["coordenadoresIds"] || []).includes(userId);
  const isProfessor = professoresIds.includes(userId);

  return {
    turmas,
    professores,
    isCoordenador,
    isProfessor,
  };
});