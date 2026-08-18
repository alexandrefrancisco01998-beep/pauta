import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth, chunkArray } from "../shared/helpers";
import { EscolaData, SalaData, MembroSala } from "../shared/types";

export const buscarDadosEscola = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId, userId } = request.data as { escolaId: string; userId: string };
  if (!escolaId || !userId) {
    throw new HttpsError("invalid-argument", "escolaId e userId são obrigatórios.");
  }

  const escolaDoc = await db.collection("escolas").doc(escolaId).get();
  if (!escolaDoc.exists) throw new HttpsError("not-found", "Escola não encontrada.");

  const escolaData = escolaDoc.data() as EscolaData;
  const membrosVinculadosIds: string[] = escolaData.membrosVinculadosIds ?? [];
  const professoresIds: string[] = escolaData.professoresIds ?? [];
  const todosMembrosDaEscola = new Set([...membrosVinculadosIds, ...professoresIds]);

  const snapSalas = await db.collection("salas")
    .where("privacidade", "==", "publica")
    .get();

  const turmas: object[] = [];
  const turmasIds = new Set<string>();
  let isCoordenador = false;
  let isProfessor = false;

  for (const doc of snapSalas.docs) {
    const sala = doc.data() as SalaData;
    const membrosKeys = Object.keys(sala.membros ?? {});

    const pertenceAEscola =
      todosMembrosDaEscola.has(sala.criadorId ?? "") ||
      membrosKeys.some((k) => todosMembrosDaEscola.has(k));

    if (!pertenceAEscola) continue;

    turmasIds.add(doc.id);
    turmas.push({
      id: doc.id,
      nome: sala.nome ?? "",
      codigo: sala.codigo ?? "",
      descricao: sala.descricao ?? "",
      criadorId: sala.criadorId ?? "",
      criadorNome: sala.criadorNome ?? "",
      criadorFoto: sala.criadorFoto ?? "",
      categoria: sala.categoria ?? "Geral",
      privacidade: sala.privacidade ?? "publica",
      escolaId: sala.escolaId ?? "",
      cor: sala.cor ?? "bottom_nav_glow",
      ativa: sala.ativa !== false,
      totalMembros: sala.totalMembros ?? 0,
      classe: sala.classe ?? null,
    });

    if (sala.criadorId === userId) isCoordenador = true;
    if (membrosKeys.includes(userId)) isProfessor = true;
  }

  // ─── PROFESSORES ────────────────────────────────────────────────────────────
  // Fonte de verdade: professoresIds guardados diretamente na escola.
  // Estes IDs são UIDs de documento (users/{uid}), por isso a busca é feita
  // com getAll() pelas referências diretas — NÃO com where("id", "in", ...),
  // que dependia de um campo "id" espelhado dentro do doc e falhava sempre
  // que esse campo estava ausente ou desatualizado (ex.: professores
  // adicionados via adicionarProfessor, que nunca escreve esse campo).
  const professores: object[] = [];

  if (professoresIds.length > 0) {
    // Mapa auxiliar: turma do professor (primeira sala onde aparece como membro)
    const turmaDoProf = new Map<string, string>();
    for (const doc of snapSalas.docs) {
      if (!turmasIds.has(doc.id)) continue;
      const sala = doc.data() as SalaData;
      const membros = sala.membros ?? {};
      for (const membro of Object.values(membros) as MembroSala[]) {
        if (membro.userId && !turmaDoProf.has(membro.userId)) {
          turmaDoProf.set(membro.userId, sala.nome ?? "");
        }
      }
    }

    // Busca os dados reais de cada professor pelo UID do documento.
    // getAll() aceita até 500 refs por chamada, mas mantemos o chunk de 30
    // por segurança/consistência com o resto do código.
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
          turma: turmaDoProf.get(doc.id) ?? "",
          vinculadoEscola: true,
        });
      }
    }
  }

  return {
    turmas,
    professores,
    isCoordenador,
    isProfessor,
  };
});
