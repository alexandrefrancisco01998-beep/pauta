import * as logger from "firebase-functions/logger";
import { admin } from "../../shared/admin";

// ─────────────────────────────────────────────────────────────────
// Busca o token FCM salvo no Firestore:
// users/{uid}/fcmToken
// ─────────────────────────────────────────────────────────────────

async function buscarTokenFcm(uid: string): Promise<string | null> {
  try {
    const doc = await admin
      .firestore()
      .collection("users")
      .doc(uid)
      .get();

    if (!doc.exists) {
      logger.info("Usuário não encontrado", { uid });
      return null;
    }

    const token = doc.get("fcmToken");

    if (typeof token !== "string" || token.trim() === "") {
      logger.info("Usuário sem token FCM", { uid });
      return null;
    }

    return token;
  } catch (err) {
    logger.error("Erro ao buscar token FCM", { uid, err });
    return null;
  }
}

// ─────────────────────────────────────────────────────────────────
// Envia push para um único usuário.
// Falhas nunca bloqueiam o fluxo principal.
// ─────────────────────────────────────────────────────────────────

export async function enviarNotificacaoParaUsuario(
  uid: string,
  titulo: string,
  corpo: string,
  dadosExtra: Record<string, string> = {}
): Promise<boolean> {
  const token = await buscarTokenFcm(uid);

  if (!token) {
    logger.info("Sem token FCM, notificação ignorada", { uid });
    return false;
  }

  try {
    await admin.messaging().send({
      token,
      notification: {
        title: titulo,
        body: corpo,
      },
      data: dadosExtra,
      android: {
        priority: "high",
        notification: {
          channelId: "pautaa_notificacoes",
        },
      },
    });

    logger.info("Notificação enviada", { uid, titulo });

    return true;
  } catch (err: any) {
    logger.warn("Falha ao enviar notificação", {
      uid,
      codigo: err?.code,
      mensagem: err?.message,
    });

    // Remove automaticamente tokens inválidos
    if (
      err?.code === "messaging/registration-token-not-registered" ||
      err?.code === "messaging/invalid-registration-token"
    ) {
      try {
        await admin
          .firestore()
          .collection("users")
          .doc(uid)
          .update({
            fcmToken: admin.firestore.FieldValue.delete(),
          });

        logger.info("Token inválido removido", { uid });
      } catch (e) {
        logger.error("Erro ao remover token inválido", { uid, e });
      }
    }

    return false;
  }
}

// ─────────────────────────────────────────────────────────────────
// Envia a mesma notificação para vários usuários.
// ─────────────────────────────────────────────────────────────────

export async function enviarNotificacaoParaVarios(
  uids: string[],
  titulo: string,
  corpo: string,
  dadosExtra: Record<string, string> = {}
): Promise<void> {
  await Promise.allSettled(
    [...new Set(uids)].map((uid) =>
      enviarNotificacaoParaUsuario(uid, titulo, corpo, dadosExtra)
    )
  );
}