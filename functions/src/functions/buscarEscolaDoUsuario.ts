import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";

export const buscarDadosEscola = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { escolaId, userId } = request.data as {
    escolaId: string;
    userId: string;
  };

  if (!escolaId) throw new HttpsError("invalid-argument", "escolaId é obrigatório.");
  if (!userId)   throw new HttpsError("invalid-argument", "userId é obrigatório.");

  // ── 1. Turmas ATIVAS da escola ──────────────────────────────────────────
  const turmasSnap = await db.collection("salas")
    .where("escolaId", "==", escolaId)
    .where("ativa", "==", true)          // FIX: exclui turmas apagadas
    .get();

  const turmas = await Promise.all(
    turmasSnap.docs.map(async (doc) => {
      const s = doc.data();

      // FIX: buscar subcoleção disciplinas de cada sala
      const disciplinasSnap = await db
        .collection("salas")
        .doc(doc.id)
        .collection("disciplinas")
        .get();

      const disciplinas = disciplinasSnap.docs.map((d) => ({
        id:           d.id,
        nome:         d.data().nome          ?? "",
        professor:    d.data().professor      ?? "",
        cargaHoraria: d.data().cargaHoraria   ?? "",
        descricao:    d.data().descricao      ?? "",
      }));

      return {
        id:          doc.id,
        nome:        s.nome        ?? "",
        codigo:      s.codigo      ?? "",
        descricao:   s.descricao   ?? "",
        classe:      s.classe      ?? "",
        criadorId:   s.criadorId   ?? "",
        criadorNome: s.criadorNome ?? "",
        criadorFoto: s.criadorFoto ?? "",
        categoria:   s.categoria   ?? "Geral",
        privacidade: s.privacidade ?? "publica",
        escolaId:    s.escolaId    ?? "",
        cor:         s.cor         ?? "bottom_nav_glow",
        ativa:       s.ativa       ?? true,
        totalMembros: s.totalMembros ?? 0,
        disciplinas,                         // NOVO
      };
    })
  );

  // ── 2. Professores da escola ────────────────────────────────────────────
  const escolaDoc = await db.collection("escolas").doc(escolaId).get();
  const escolaData = escolaDoc.data() ?? {};
  const professoresIds: string[] = escolaData.professoresIds ?? [];

  const professores = await Promise.all(
    professoresIds.map(async (profId) => {
      try {
        const userDoc = await db.collection("users").doc(profId).get();
        const u = userDoc.data() ?? {};
        return {
          id:             profId,
          nome:           u.nome  ?? "",
          foto:           u.foto  ?? "",
          email:          u.email ?? "",
          vinculadoEscola: true,
        };
      } catch {
        return null;
      }
    })
  ).then((list) => list.filter(Boolean));

  // ── 3. Papéis do userId ─────────────────────────────────────────────────
  const isCoordenador: boolean =
    (escolaData.coordenadoresIds ?? []).includes(userId);
  const isProfessor: boolean =
    professoresIds.includes(userId);

  return {
    turmas,
    professores,
    isCoordenador,
    isProfessor,
  };
});