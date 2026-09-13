import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db, Transaction } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import { EscolaData, SalaData, MembroSala } from "../shared/types";

export const vincularMembrosAuto = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId } = request.data as { escolaId: string };
  if (!escolaId) throw new HttpsError("invalid-argument", "escolaId é obrigatório.");

  const escolaDoc = await db.collection("escolas").doc(escolaId).get();
  if (!escolaDoc.exists) throw new HttpsError("not-found", "Escola não encontrada.");

  const escola = escolaDoc.data() as EscolaData;

  if (escola.pedagogicoId !== request.auth?.uid) {
    throw new HttpsError("permission-denied", "Apenas o pedagógico pode vincular membros.");
  }

  const membrosVinculados = new Set<string>(escola.membrosVinculadosIds ?? []);
  const membrosAntigos = membrosVinculados.size;
  const pedagogicosIds = new Set<string>(escola.pedagogicosIds ?? []);

  for (const professorId of escola.professoresIds ?? []) {
    const snapSalas = await db.collection("salas")
      .where("criadorId", "==", professorId)
      .where("privacidade", "==", "publica")
      .get();

    for (const doc of snapSalas.docs) {
      const membros = (doc.data() as SalaData).membros ?? {};
      for (const membro of Object.values(membros) as MembroSala[]) {
        if (membro.userId) {
          membrosVinculados.add(membro.userId);
          pedagogicosIds.add(membro.userId);
        }
      }
    }
  }

  const novosAdicionados = membrosVinculados.size - membrosAntigos;
  if (novosAdicionados === 0) return { novosAdicionados: 0 };

  const novosMembros = [...membrosVinculados].filter(
    (id) => !(escola.membrosVinculadosIds ?? []).includes(id)
  );

  await db.runTransaction(async (transaction: Transaction) => {
    transaction.update(db.collection("escolas").doc(escolaId), {
      pedagogicosIds: [...pedagogicosIds],
      membrosVinculadosIds: [...membrosVinculados],
      ultimaSincronizacao: Date.now(),
    });

    for (const membroId of novosMembros) {
      transaction.update(db.collection("users").doc(membroId), {
        escolaVinculadaId: escolaId,
        escolaVinculadaNome: escola.nome ?? "",
        dataVinculoEscola: Date.now(),
        vinculoPermanente: true,
        podeRemoverVinculo: false,
      });
    }
  });

  await db
    .collection("escolas")
    .doc(escolaId)
    .collection("auditoria_vinculos")
    .add({
      escolaId,
      responsavelId: request.auth?.uid ?? "",
      membrosVinculados: novosMembros,
      quantidadeMembros: novosMembros.length,
      timestamp: Date.now(),
      acao: "VINCULACAO_AUTOMATICA",
      descricao: "Membros vinculados automaticamente à escola",
    });

  return { novosAdicionados };
});
