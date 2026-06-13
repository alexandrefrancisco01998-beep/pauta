// Cloud Function HTTP (não-callable) que recebe os webhooks assinados
// da Debito Pay e regista o pagamento já APROVADO em
// `pagantes_professores`, no formato lido por GerenciarPagamentosActivity
// (PagamentoModel), e adiciona o utilizador ao nó "vips" para liberar
// o acesso PRO imediatamente (sem revisão manual).
//
// Formato gravado em pagantes_professores/{push_id}:
//   email_usuario, codigo_transacao, tipo_pagamento, valor, plano,
//   dias_validade, sms_completo, status, data_envio, data_expiracao,
//   data_validacao, motivo_rejeicao
//
// Configure esta URL em: Debito Pay → Settings → Webhooks
//   Produção: https://us-central1-mapasepauta.cloudfunctions.net/debitoPayWebhook

import { onRequest } from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";
import { getFirestore } from "firebase-admin/firestore";
import { getDatabase } from "firebase-admin/database";
import { getAuth } from "firebase-admin/auth";
import {
  DEBITO_PAY_WEBHOOK_SECRET,
  PAUTAA_PRO_PRICE_MZN,
} from "../utils/config/debitoPayConfig";
import { verifyDebitoPaySignature } from "../utils/webhookSignature";
import { DebitoPayWebhookPayload } from "../types/debitoPay";

// Validade do plano PRO em dias (1 mês)
const PRO_DIAS_VALIDADE = 30;
const NOME_PLANO = "PRO";

export const debitoPayWebhook = onRequest(
  { secrets: [DEBITO_PAY_WEBHOOK_SECRET] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).send("Method Not Allowed");
      return;
    }

    const signature = req.header("x-webhook-signature");
    const isValid = verifyDebitoPaySignature(
      req.rawBody,
      signature,
      DEBITO_PAY_WEBHOOK_SECRET.value()
    );

    if (!isValid) {
      logger.warn("Webhook Debito Pay com assinatura inválida", { signature });
      res.status(401).send("Invalid signature");
      return;
    }

    const payload = req.body as DebitoPayWebhookPayload;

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

  // Idempotência
  const eventRef = db
    .collection("webhook_events")
    .doc(`${data.payment_id}_${event}`);

  const existing = await eventRef.get();
  if (existing.exists) {
    logger.info("Evento já processado, ignorando", {
      payment_id: data.payment_id,
      event,
    });
    return;
  }

  // Recupera o pagamento pendente local (criado em criarPagamentoPro)
  const pendingRef = db.collection("pagamentos_pendentes").doc(data.payment_id);
  const pendingDoc = await pendingRef.get();
  const uid = pendingDoc.data()?.uid as string | undefined;

  switch (event) {
    case "payment.completed":
      await pendingRef.set({ status: "success" }, { merge: true });

      if (uid) {
        await registarPagamentoAprovado(uid, data);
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
      await pendingRef.set({ status: event }, { merge: true });
      if (uid) {
        await revogarPro(uid);
      }
      break;

    default:
      logger.warn("Evento de webhook desconhecido", { event });
  }

  await eventRef.set({
    processed_at: new Date().toISOString(),
    payment_id: data.payment_id,
    event,
  });
}

/**
 * Cria um registo já APROVADO em `pagantes_professores` (formato
 * PagamentoModel) e adiciona o utilizador ao nó "vips" — liberação
 * automática e imediata do PRO, sem revisão manual.
 */
async function registarPagamentoAprovado(
  uid: string,
  data: DebitoPayWebhookPayload["data"]
): Promise<void> {
  const db = getDatabase();

  const userRecord = await getAuth().getUser(uid);
  const email = userRecord.email;

  if (!email) {
    logger.warn("Utilizador sem e-mail associado, não foi possível ativar PRO", {
      uid,
    });
    return;
  }

  const agora = new Date();
  const dataEnvio = formatarData(agora);

  const dataExpiracaoDate = new Date(agora);
  dataExpiracaoDate.setDate(dataExpiracaoDate.getDate() + PRO_DIAS_VALIDADE);
  const dataExpiracao = formatarData(dataExpiracaoDate);

  const pagamento = {
    email_usuario: email,
    codigo_transacao: data.reference,
    tipo_pagamento: data.method, // "mpesa" | "emola"
    valor: data.amount || PAUTAA_PRO_PRICE_MZN,
    plano: NOME_PLANO,
    dias_validade: PRO_DIAS_VALIDADE,
    sms_completo: `Pagamento confirmado via Debito Pay. Referência: ${data.reference}`,
    status: "aprovado",
    data_envio: dataEnvio,
    data_expiracao: dataExpiracao,
    data_validacao: dataEnvio,
    motivo_rejeicao: "",
  };

  await db.ref("pagantes_professores").push(pagamento);

  // Adiciona ao nó "vips" — liberação imediata do acesso PRO
  await adicionarVip(email);

  // Atualiza o perfil do utilizador (mesmo padrão de atualizarPerfilUsuario)
  await atualizarPerfilUsuario(email, NOME_PLANO, dataExpiracao, true);

  logger.info("Pagamento aprovado automaticamente e PRO ativado", {
    uid,
    email,
    expira_em: dataExpiracao,
  });
}

/**
 * Marca os registos "aprovado" deste utilizador como "expirado" e
 * remove do nó "vips" — usado em refund.
 */
async function revogarPro(uid: string): Promise<void> {
  const db = getDatabase();
  const userRecord = await getAuth().getUser(uid);
  const email = userRecord.email;

  if (!email) {
    logger.warn("Utilizador sem e-mail associado, não foi possível revogar PRO", {
      uid,
    });
    return;
  }

  const ref = db.ref("pagantes_professores");
  const snapshot = await ref
    .orderByChild("email_usuario")
    .equalTo(email)
    .get();

  if (snapshot.exists()) {
    const updates: Record<string, unknown> = {};
    snapshot.forEach((child) => {
      if (child.child("status").val() === "aprovado") {
        updates[`${child.key}/status`] = "expirado";
      }
    });
    if (Object.keys(updates).length > 0) {
      await ref.update(updates);
    }
  }

  await removerVip(email);
  await atualizarPerfilUsuario(email, "", "", false);

  logger.info("PRO revogado (refund)", { uid, email });
}

/**
 * Equivalente a VipsManager.sanitizarEmail() no Android.
 * "prof.joao@escola.mz" → "prof_joao_escola_mz"
 */
function sanitizarEmail(email: string): string {
  return email
    .toLowerCase()
    .replace(/@/g, "_")
    .replace(/\./g, "_")
    .replace(/#/g, "_")
    .replace(/\$/g, "_")
    .replace(/\[/g, "_")
    .replace(/\]/g, "_");
}

async function adicionarVip(email: string): Promise<void> {
  const db = getDatabase();
  const emailKey = sanitizarEmail(email);
  await db.ref("vips").child(emailKey).set(true);
}

async function removerVip(email: string): Promise<void> {
  const db = getDatabase();
  const emailKey = sanitizarEmail(email);
  await db.ref("vips").child(emailKey).remove();
}

/**
 * Equivalente a atualizarPerfilUsuario() no Android — atualiza
 * plano_ativo / tipo_plano / data_expiracao_plano em "usuarios".
 */
async function atualizarPerfilUsuario(
  email: string,
  plano: string,
  dataExpiracao: string,
  ativo: boolean
): Promise<void> {
  const db = getDatabase();
  const snapshot = await db
    .ref("usuarios")
    .orderByChild("email")
    .equalTo(email)
    .get();

  if (!snapshot.exists()) return;

  const updates: Record<string, unknown> = {};
  snapshot.forEach((child) => {
    const userId = child.key;
    if (!userId) return;
    updates[`${userId}/plano_ativo`] = ativo;
    updates[`${userId}/tipo_plano`] = ativo ? plano : "";
    updates[`${userId}/data_expiracao_plano`] = ativo ? dataExpiracao : "";
  });

  await db.ref("usuarios").update(updates);
}

/**
 * Formata uma data no padrão "yyyy-MM-dd HH:mm:ss" (mesmo formato
 * usado por SimpleDateFormat no app Android), em UTC.
 */
function formatarData(date: Date): string {
  const pad = (n: number) => n.toString().padStart(2, "0");
  return (
    `${date.getUTCFullYear()}-${pad(date.getUTCMonth() + 1)}-${pad(date.getUTCDate())} ` +
    `${pad(date.getUTCHours())}:${pad(date.getUTCMinutes())}:${pad(date.getUTCSeconds())}`
  );
}