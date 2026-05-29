import { HttpsError, CallableRequest } from "firebase-functions/v2/https";
import { getMessaging } from "firebase-admin/messaging";
import { db, rtdb, FieldValue, admin } from "./admin";
import { MatchResult } from "./types";

// ─────────────────────────────────────────────────────────────────
//  HELPER — autenticação obrigatória
// ─────────────────────────────────────────────────────────────────

export function exigirAuth(auth: CallableRequest["auth"]): void {
  if (!auth) {
    throw new HttpsError("unauthenticated", "Autenticação necessária.");
  }
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — chunk array
// ─────────────────────────────────────────────────────────────────

export function chunkArray<T>(arr: T[], size: number): T[][] {
  const chunks: T[][] = [];
  for (let i = 0; i < arr.length; i += size) {
    chunks.push(arr.slice(i, i + size));
  }
  return chunks;
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — verificar Premium via RTDB
// ─────────────────────────────────────────────────────────────────

export async function verificarPremium(emailUsuario: string): Promise<boolean> {
  if (!emailUsuario) return false;
  const agora = Date.now();

  const snap = await rtdb
    .ref("pagantes_professores")
    .orderByChild("email_usuario")
    .equalTo(emailUsuario)
    .get();

  if (!snap.exists()) return false;

  let isPremium = false;
  snap.forEach((child: admin.database.DataSnapshot) => {
    const data = child.val() as Record<string, unknown>;
    const status = data["status"] as string;
    const expiracao = Number(data["timestamp_expiracao"]) || 0;
    const valor = Number(data["valor"]) || 0;

    if (status === "aprovado" && (valor === 200 || valor === 2000) && expiracao > agora) {
      isPremium = true;
    }
  });

  return isPremium;
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — salvar notificação no histórico
// ─────────────────────────────────────────────────────────────────

export async function salvarNotificacaoHistorico(
  seguidoId: string,
  seguidorId: string,
  seguidorNome: string,
  seguidorFoto: string
): Promise<void> {
  const notificacao = {
    type: "novo_seguidor",
    seguidorId,
    seguidorNome,
    seguidorFoto,
    lida: false,
    timestamp: FieldValue.serverTimestamp(),
  };

  await db
    .collection("users")
    .doc(seguidoId)
    .collection("notificacoes")
    .add(notificacao);
}

// ─────────────────────────────────────────────────────────────────
//  HELPER — Enviar notificação FCM por userId
// ─────────────────────────────────────────────────────────────────

export async function notificarUsuario(
    userId: string,
    titulo: string,
    body: string,
    data: Record<string, string>
): Promise<void> {
    if (!userId) return;

    try {
        const userDoc = await db.collection("users").doc(userId).get();
        const fcmToken = userDoc.data()?.fcmToken as string | undefined;
        if (!fcmToken) {
            console.log(`[PermutaMoz] Sem token para ${userId}`);
            return;
        }

        await getMessaging().send({
            token: fcmToken,
            notification: { title: titulo, body },
            data,
            android: {
                priority: "high",
                notification: { channelId: "permuta_channel" },
            },
        });

        // Guardar no histórico de notificações do utilizador
        await db.collection("users").doc(userId)
            .collection("notificacoes").add({
                ...data,
                titulo,
                body,
                lida: false,
                timestamp: FieldValue.serverTimestamp(),
            });

        console.log(`[PermutaMoz] Notificação enviada para ${userId}: ${titulo}`);
    } catch (err: any) {
        if (
            err.code === "messaging/registration-token-not-registered" ||
            err.code === "messaging/invalid-registration-token"
        ) {
            await db.collection("users").doc(userId).update({ fcmToken: FieldValue.delete() });
        }
        console.error(`[PermutaMoz] Erro FCM para ${userId}:`, err.message);
    }
}
