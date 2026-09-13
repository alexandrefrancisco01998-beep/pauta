import { onCall, CallableRequest } from "firebase-functions/v2/https";
import { db } from "../shared/admin";
import { exigirAuth } from "../shared/helpers";

export const marcarNotificacoesLidas = onCall(async (request: CallableRequest) => {
  exigirAuth(request.auth);

  const userId = request.auth!.uid;

  const snapshot = await db
    .collection("users")
    .doc(userId)
    .collection("notificacoes")
    .where("lida", "==", false)
    .get();

  const batch = db.batch();
  snapshot.docs.forEach((doc) => batch.update(doc.ref, { lida: true }));
  await batch.commit();

  return { marcadas: snapshot.size };
});
