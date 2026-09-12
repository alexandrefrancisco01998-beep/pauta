import * as logger from "firebase-functions/logger";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { admin } from "../../shared/admin";

const REGION = "us-central1";

interface RegistrarFcmTokenRequest {
  fcmToken: string;
}

export const registrarFcmToken = onCall(
  { region: REGION, enforceAppCheck: false },
  async (request): Promise<{ sucesso: boolean }> => {
    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário estar autenticado para registar o token."
      );
    }

    const uid = request.auth.uid;
    const data = request.data as RegistrarFcmTokenRequest;

    const token = (data?.fcmToken ?? "").trim();

    if (!token || token.length < 20) {
      throw new HttpsError(
        "invalid-argument",
        "Token FCM inválido."
      );
    }

    try {
      await admin
        .firestore()
        .collection("users")
        .doc(uid)
        .set(
          {
            fcmToken: token,
          },
          { merge: true }
        );

      logger.info("Token FCM registado", { uid });

      return {
        sucesso: true,
      };
    } catch (err) {
      logger.error("Erro ao salvar token", {
        uid,
        err,
      });

      throw new HttpsError(
        "internal",
        "Falha ao salvar o token."
      );
    }
  }
);