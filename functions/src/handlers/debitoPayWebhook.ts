// Cloud Function HTTP (não-callable) que recebe os webhooks assinados
// da Debito Pay e atualiza o estado da subscrição PRO do utilizador
// em `pagantes_professores` (Realtime Database), seguindo o padrão
// já usado pelo ProStatusChecker.
//
// Configure esta URL em: Debito Pay → Settings → Webhooks
//   Produção: https://<region>-<project>.cloudfunctions.net/debitoPayWebhook

import { onRequest } from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";
import { getFirestore } from "firebase-admin/firestore";
import { getDatabase } from "firebase-admin/database";
import {
  DEBITO_PAY_WEBHOOK_SECRET,
} from "../config/debitoPayConfig";
import { verifyDebitoPaySignature } from "../utils/webhookSignature";
import { DebitoPayWebhookPayload } from "../types/debitoPay";

// Validade da subscrição PRO em dias (1 mês)
const PRO_DURATION_DAYS = 30;

export const debitoPayWebhook = onRequest(
  { secrets: [DEBITO_PAY_WEBHOOK_SECRET] },
  async (req, res) => {
    // 1. Apenas POST
    if (req.method !== "POST") {
      res.status(405).send("Method Not Allowed");
      return;
    }

    // 2. Validar assinatura HMAC-SHA256
    // IMPORTANTE: req.rawBody está disponível por padrão nas Cloud Functions v2.
    const signature = req.header("x-webhook-signature");
    const isValid = verifyDebitoPaySignature(
      req.rawBody,
      signature,
      DEBITO_PAY_WEBHOOK_SECRET.value()
    );

    if (!isValid) {
      logger.warn("Webhook Debito Pay com assinatura inválida", {
        signature,
      });
      res.status(401).send("Invalid signature");
      return;
    }

    const payload = req.body as DebitoPayWebhookPayload;

    // 3. Responder 200 rapidamente (boas práticas: <5s) e processar depois
    res.status(200).send("OK");

    try {
      await processWebhookEvent(payload);
    } catch (err) {
      logger.error("Erro ao processar webhook Debito Pay", {
        event: payload?.event,
        payment_id: payload?.data?.payment_id,
        err,
      });
    }
  }
);

async function processWebhookEvent(
  payload: DebitoPayWebhookPayload
): Promise<void> {
  const { event, data } = payload;
  const db = getFirestore();

  logger.info("Webhook Debito Pay recebido", {
    event,
    payment_id: data.payment_id,
    method: data.method,
    amount: data.amount,
  });

  // 4. Idempotência: verifica se este evento já foi processado
  const eventRef = db
    .collection("webhook_events")
    .doc(`${data.payment_id}_${event}`);

  const existing = await eventRef.get();
  if (existing.exists) {
    logger.info("Evento de webhook já processado, ignorando", {
      payment_id: data.payment_id,
      event,
    });
    return;
  }

  // 5. Buscar o pagamento pendente local (criado em criarPagamentoPro)
  const pendingRef = db.collection("pagamentos_pendentes").doc(data.payment_id);
  const pendingDoc = await pendingRef.get();
  const uid = pendingDoc.data()?.uid as string | undefined;

  switch (event) {
    case "payment.completed":
      await pendingRef.set({ status: "success" }, { merge: true });

      if (uid) {
        await activarPro(uid, data.paid_at);
      } else {
        logger.warn("payment.completed sem uid associado", {
          payment_id: data.payment_id,
        });
      }
      break;

    case "payment.failed":
      await pendingRef.set({ status: "failed" }, { merge: true });
      break;

    case "payment.refunded":
    case "payment.chargeback":
      await pendingRef.set({ status: event }, { merge: true });
      if (uid) {
        await desactivarPro(uid);
      }
      break;

    default:
      logger.warn("Evento de webhook desconhecido", { event });
  }

  // 6. Marcar evento como processado (idempotência)
  await eventRef.set({
    processed_at: new Date().toISOString(),
    payment_id: data.payment_id,
    event,
  });
}

/**
 * Ativa o estado PRO do utilizador em `pagantes_professores`,
 * consistente com ProStatusChecker.
 */
async function activarPro(uid: string, paidAt: string): Promise<void> {
  const db = getDatabase();
  const expiresAt =
    new Date(paidAt).getTime() + PRO_DURATION_DAYS * 24 * 60 * 60 * 1000;

  await db.ref(`pagantes_professores/${uid}`).set({
    pro: true,
    ativado_em: paidAt,
    expira_em: new Date(expiresAt).toISOString(),
  });

  logger.info("PRO ativado", { uid, expira_em: new Date(expiresAt).toISOString() });
}

async function desactivarPro(uid: string): Promise<void> {
  const db = getDatabase();
  await db.ref(`pagantes_professores/${uid}`).update({ pro: false });
  logger.info("PRO desativado (refund/chargeback)", { uid });
}
