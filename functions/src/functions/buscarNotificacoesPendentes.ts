import { onCall, CallableRequest } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";

export const buscarNotificacoesPendentes = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const userId = request.auth!.uid;

  const snapshot = await db
    .collection("users")
    .doc(userId)
    .collection("notificacoes")
    .where("lida", "==", false)
    .orderBy("timestamp", "desc")
    .limit(20)
    .get();

  const notificacoes = snapshot.docs.map((doc) => {
    const data = doc.data();
    return {
      id: doc.id,
      type: data.type ?? "",
      seguidorId: data.seguidorId ?? "",
      seguidorNome: data.seguidorNome ?? "",
      seguidorFoto: data.seguidorFoto ?? "",
      lida: data.lida ?? false,
      timestamp: (data.timestamp as FirebaseFirestore.Timestamp)?.toDate().toISOString() ?? null,
    };
  });

  return { notificacoes };
});
