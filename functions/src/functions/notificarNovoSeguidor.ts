import { onValueCreated } from "firebase-functions/v2/database";
import { getMessaging } from "firebase-admin/messaging";
import { FieldValue } from "firebase-admin/firestore";
import { db } from "../shared/admin";
import { salvarNotificacaoHistorico } from "../shared/helpers";

export const notificarNovoSeguidor = onValueCreated(
  "users/{seguidoId}/followers/{seguidorId}",
  async (event) => {
    const seguidoId = event.params.seguidoId;
    const seguidorId = event.params.seguidorId;

    try {
      const [seguidorDoc, seguidoDoc] = await Promise.all([
        db.collection("users").doc(seguidorId).get(),
        db.collection("users").doc(seguidoId).get(),
      ]);

      if (!seguidorDoc.exists || !seguidoDoc.exists) return;

      const seguidorData = seguidorDoc.data() as Record<string, string>;
      const seguidoData = seguidoDoc.data() as Record<string, string>;

      const seguidorNome = seguidorData.name ?? "Alguém";
      const seguidorFoto = seguidorData.photoUrl ?? "";
      const fcmToken = seguidoData.fcmToken ?? "";

      // Sempre salva no histórico (garante entrega para usuários sem token)
      await salvarNotificacaoHistorico(seguidoId, seguidorId, seguidorNome, seguidorFoto);

      if (!fcmToken) {
        console.log(`Usuário ${seguidoId} sem fcmToken — notificação salva no histórico`);
        return;
      }

      try {
        await getMessaging().send({
          token: fcmToken,
          notification: {
            title: "Novo seguidor! 🎉",
            body: `${seguidorNome} começou a te seguir`,
          },
          data: {
            type: "novo_seguidor",
            seguidorId,
            seguidorNome,
            seguidorFoto,
          },
          android: {
            priority: "high",
            notification: { channelId: "seguidores_channel" },
          },
        });
        console.log(`Push enviado para ${seguidoId}`);
      } catch (fcmError: unknown) {
        const err = fcmError as { code?: string; message?: string };
        // Token inválido ou expirado — remove do Firestore
        if (
          err.code === "messaging/registration-token-not-registered" ||
          err.code === "messaging/invalid-registration-token"
        ) {
          console.warn(`Token inválido para ${seguidoId}. Removendo...`);
          await db.collection("users").doc(seguidoId).update({
            fcmToken: FieldValue.delete(),
          });
        } else {
          console.error("Erro FCM:", err.code, err.message);
        }
      }
    } catch (error) {
      console.error("Erro em notificarNovoSeguidor:", error);
    }
  }
);
