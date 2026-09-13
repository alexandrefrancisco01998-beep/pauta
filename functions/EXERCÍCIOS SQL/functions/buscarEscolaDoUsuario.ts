import { onCall, CallableRequest, HttpsError } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";
import { EscolaData } from "../shared/types";

export const buscarEscolaDoUsuario = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const { userId } = request.data as { userId: string };
  if (!userId) throw new HttpsError("invalid-argument", "userId é obrigatório.");

  const escolasRef = db.collection("escolas");

  // 1 — Pedagógico
  const snapPedagogico = await escolasRef
    .where("pedagogicoId", "==", userId)
    .limit(1)
    .get();

  if (!snapPedagogico.empty) {
    const doc = snapPedagogico.docs[0];
    return { escola: { id: doc.id, ...doc.data() }, isPedagogico: true };
  }

  // 2 — Vinculado (escolaVinculadaId no user)
  const userDoc = await db.collection("users").doc(userId).get();
  const escolaVinculadaId: string | undefined = userDoc.exists
    ? (userDoc.data() as Record<string, unknown>)?.escolaVinculadaId as string
    : undefined;

  if (escolaVinculadaId) {
    const escolaDoc = await escolasRef.doc(escolaVinculadaId).get();
    if (escolaDoc.exists) {
      return { escola: { id: escolaDoc.id, ...escolaDoc.data() }, isPedagogico: false };
    }
  }

  // 3 — Membro vinculado
  const snapMembro = await escolasRef
    .where("membrosVinculadosIds", "array-contains", userId)
    .limit(1)
    .get();

  if (!snapMembro.empty) {
    const doc = snapMembro.docs[0];
    const escola = { id: doc.id, ...doc.data() } as EscolaData;

    await db.collection("users").doc(userId).update({
      escolaVinculadaId: doc.id,
      escolaVinculadaNome: escola.nome ?? "",
      dataVinculoEscola: Date.now(),
      vinculoPermanente: true,
    });

    return { escola, isPedagogico: false };
  }

  return { escola: null, isPedagogico: false };
});
