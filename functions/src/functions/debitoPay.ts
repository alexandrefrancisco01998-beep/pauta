import { onCall, onRequest, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { getApps, initializeApp } from "firebase-admin/app";
import { getFirestore, DocumentReference } from "firebase-admin/firestore";
import { getDatabase, Reference } from "firebase-admin/database";
import * as crypto from "crypto";

if (!getApps().length) initializeApp();
const db = getFirestore();

const RTDB_URL = "https://mapasepauta-default-rtdb.firebaseio.com";
// URL base publicado em debito.co.mz/developers/payments-api
const ORCHESTRATOR_URL =
  "https://gyqoaningqhurhvdugne.supabase.co/functions/v1/payment-orchestrator";
const REGION = "us-central1";
const PLAN_DAYS = 30;
// Só chamadas vindas da sua app verificada (registar Play Integrity na consola).
const APP_CHECK = false;
// O M-Pesa responde só depois do PIN: o limite tem de ser folgado.
const GATEWAY_TIMEOUT_MS = 90_000;

const API_KEY = defineSecret("DEBITO_PAY_API_KEY");
const WEBHOOK_SECRET = defineSecret("DEBITO_PAY_WEBHOOK_SECRET");

// ── Configuração ──────────────────────────────────────────────────
const PLANS = {
  individual: { id: "individual", label: "Individual", price: 46.76 },
  classe: { id: "classe", label: "Classe", price: 197.00 },
  escola: { id: "escola", label: "Escola", price: 546.76 },
} as const;
type Plan = (typeof PLANS)[keyof typeof PLANS];

const PLAN_ALIASES: Record<string, Plan> = {
  individual: PLANS.individual,
  classe: PLANS.classe,
  turma: PLANS.classe,
  super_turma: PLANS.classe,
  "super turma": PLANS.classe,
  escola: PLANS.escola,
  super_escola: PLANS.escola,
  "super escola": PLANS.escola,
};

const MERCHANT_ID = "4370cf3d-6405-48d4-9c04-c50375f3bf71";
const WALLETS = {
  mpesa: { walletCode: "29053", phone: /^8[45]\d{7}$/ },
  emola: { walletCode: "42038", phone: /^8[67]\d{7}$/ },
} as const;
type Method = keyof typeof WALLETS;

type Status = "pending" | "success" | "failed" | "refunded" | "chargeback";

interface Payment {
  uid: string;
  planId: string;
  method: Method;
  amount: number;
  currency: "MZN";
  phone: string;
  status: Status;
  gatewayId?: string;
  reference?: string;
  createdAt: number;
  updatedAt: number;
  proActivatedAt?: number;
}

interface GatewayResponse {
  success?: boolean;
  payment_id?: string;
  status?: string;
  transactionId?: string;
  reference?: string;
  awaiting_confirmation?: boolean;
  error?: string;
  payment?: { status?: string; provider_reference?: string; amount?: number; currency?: string };
}

// ── Gateway ───────────────────────────────────────────────────────
class GatewayRejected extends Error {}

async function callGateway(
  body: Record<string, unknown>,
  { idempotencyKey, timeoutMs = GATEWAY_TIMEOUT_MS }: { idempotencyKey?: string; timeoutMs?: number } = {}
): Promise<GatewayResponse> {
  const res = await fetch(ORCHESTRATOR_URL, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${API_KEY.value()}`,
      "Content-Type": "application/json",
      Accept: "application/json",
      ...(idempotencyKey ? { "X-Idempotency-Key": idempotencyKey } : {}),
    },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(timeoutMs),
  });

  if (!res.ok) {
    const detail = `HTTP ${res.status}: ${(await res.text().catch(() => "")).slice(0, 200)}`;
    // Só estes códigos garantem que nada foi cobrado.
    if ([400, 401, 403, 404, 422, 429].includes(res.status)) throw new GatewayRejected(detail);
    throw new Error(detail);
  }
  return (await res.json()) as GatewayResponse;
}

/** Converte o estado do gateway. `success: true` sozinho NÃO significa pago. */
function toStatus(raw: string | undefined): Status {
  switch ((raw ?? "").toLowerCase()) {
    case "success":
    case "completed":
    case "paid":
      return "success";
    case "failed":
    case "cancelled":
    case "rejected":
    case "expired":
      return "failed";
    case "refunded":
      return "refunded";
    case "chargeback":
      return "chargeback";
    default:
      return "pending";
  }
}

// ── Subscrição PRO (RTDB) ─────────────────────────────────────────
const rtdbRef = (path: string): Reference => getDatabase().refFromURL(`${RTDB_URL}/${path}`);

function addDays(date: Date, days: number): Date {
  const d = new Date(date);
  d.setUTCDate(d.getUTCDate() + days);
  return d;
}

/** Fonte de verdade (só o servidor lê/escreve). O RTDB é uma cópia para a app. */
interface Subscription {
  expiraEm: string;
  paymentId: string;
  planId: string;
  applied: Record<string, "aplicado" | "estornado">;
  updatedAt: string;
}

/** Envia para pagantes_professores/{uid} exactamente: expira_em, payment_id, pro, plano_id, updatedAt. */
async function publishPro(ref: Reference, sub: Subscription): Promise<void> {
  await ref.transaction((current) => {
    if (current?.updatedAt > sub.updatedAt) return current; // nunca recuar
    return {
      expira_em: sub.expiraEm,
      payment_id: sub.paymentId,
      pro: Date.parse(sub.expiraEm) > Date.now(),
      plano_id: sub.planId,
      updatedAt: sub.updatedAt,
    };
  });
}

// ── Máquina de estados (única via de actualização) ────────────────
function canChange(from: Status, to: Status): boolean {
  if (from === to || from === "refunded" || from === "chargeback") return false;
  if (from === "success") return to === "refunded" || to === "chargeback";
  return true; // pending e failed podem evoluir (confirmação tardia)
}

async function settle(
  ref: DocumentReference,
  incoming: Status,
  extra: { gatewayId?: string; reference?: string } = {}
): Promise<{ status: Status; uid: string; expiraEm: string | null }> {
  const { uid } = (await ref.get()).data() as Payment;
  const proRef = rtdbRef(`pagantes_professores/${uid}`);
  const node = (await proRef.get()).val(); // respeita activações manuais
  const subRef = db.collection("subscriptions").doc(uid);

  // Uma só transacção: estado do pagamento + dias da subscrição.
  const { status, sub } = await db.runTransaction(async (tx) => {
    const payment = (await tx.get(ref)).data() as Payment;
    const sub = (await tx.get(subRef)).data() as Subscription | undefined;
    const status = canChange(payment.status, incoming) ? incoming : payment.status;
    const now = new Date();

    const patch: Partial<Payment> = { status, updatedAt: now.getTime() };
    if (extra.gatewayId) patch.gatewayId = extra.gatewayId;
    if (extra.reference) patch.reference = extra.reference;

    const state = sub?.applied[ref.id];
    const legacy = !state && (payment.proActivatedAt !== undefined || node?.payment_id === ref.id);
    const expires = Math.max(Date.parse(node?.expira_em) || 0, Date.parse(sub?.expiraEm ?? "") || 0);
    let next: Subscription | undefined;

    if (status === "success" && !state && !legacy) {
      const base = new Date(Math.max(expires, now.getTime()));
      next = {
        expiraEm: addDays(base, PLAN_DAYS).toISOString(),
        paymentId: ref.id,
        planId: payment.planId,
        applied: { ...sub?.applied, [ref.id]: "aplicado" },
        updatedAt: now.toISOString(),
      };
      patch.proActivatedAt = now.getTime();
    } else if ((status === "refunded" || status === "chargeback") && state !== "estornado") {
      const wasApplied = state === "aplicado" || legacy;
      const end = wasApplied && expires ? addDays(new Date(expires), -PLAN_DAYS).getTime() : expires;
      next = {
        expiraEm: end ? new Date(end).toISOString() : "",
        paymentId: sub?.paymentId ?? node?.payment_id ?? ref.id,
        planId: sub?.planId ?? payment.planId,
        applied: { ...sub?.applied, [ref.id]: "estornado" },
        updatedAt: now.toISOString(),
      };
    }

    tx.update(ref, patch);
    if (next) tx.set(subRef, next);
    return { status, sub: next ?? sub };
  });

  // Se falhar, o webhook ou o check-status repetem sem duplicar dias.
  if (sub?.applied[ref.id] && sub.expiraEm) await publishPro(proRef, sub);

  return { status, uid, expiraEm: status === "success" ? sub?.expiraEm ?? null : null };
}

// ── 1. Iniciar pagamento ──────────────────────────────────────────
interface ProcessRequest {
  payment_method: Method;
  plan_id: string;
  phone: string;
  order_id: string;
  user_name?: string;
  discount_pct?: number;
}

export const processDebitoPayment = onCall<ProcessRequest>(
  { region: REGION, enforceAppCheck: APP_CHECK, secrets: [API_KEY], timeoutSeconds: 120, memory: "256MiB" },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Autenticação obrigatória.");

    const { payment_method: method, plan_id, phone, order_id, user_name, discount_pct } = request.data ?? {};
    const wallet = WALLETS[method];
    const plan = PLAN_ALIASES[String(plan_id ?? "").trim().toLowerCase()];
    const msisdn = String(phone ?? "").replace(/\D/g, "").replace(/^258/, "");

    if (!wallet) throw new HttpsError("invalid-argument", "Método de pagamento inválido.");
    if (!plan) throw new HttpsError("invalid-argument", "Plano inválido.");
    if (!wallet.phone.test(msisdn)) {
      throw new HttpsError("invalid-argument", "Número inválido para este método.");
    }
    if (!/^[A-Za-z0-9-]{8,64}$/.test(String(order_id ?? ""))) {
      throw new HttpsError("invalid-argument", "order_id inválido.");
    }

    const descontosPermitidos = [3, 4, 5, 8];
    if (discount_pct !== undefined && discount_pct !== 0 && !descontosPermitidos.includes(discount_pct)) {
      throw new HttpsError("invalid-argument", "Desconto invÃ¡lido.");
    }
    let finalPrice = plan.price;
    const pct = descontosPermitidos.includes(discount_pct ?? 0) ? discount_pct! : 0;
    if (pct > 0 && (plan.id === "classe" || plan.id === "escola")) {
      finalPrice = Math.floor(plan.price * (100 - pct)) / 100;
    }

    const ref = db.collection("payments").doc(`${uid}_${order_id}`);
    const now = Date.now();
    const record: Payment & { userName?: string } = {
      uid,
      userName: user_name || "Professor",
      planId: plan.id,
      method,
      amount: finalPrice,
      currency: "MZN",
      phone: msisdn,
      status: "pending",
      createdAt: now,
      updatedAt: now,
    };

    // Grava ANTES de cobrar. create() falha se o pedido já existir.
    try {
      await ref.create(record);
    } catch (err) {
      if ((err as { code?: number }).code !== 6) throw err; // 6 = ALREADY_EXISTS
      const existing = (await ref.get()).data() as Payment;
      return {
        success: existing.status !== "failed",
        payment_id: ref.id,
        plan_id: existing.planId,
        status: existing.status,
        transactionId: null,
        awaiting_confirmation: existing.status === "pending",
        error: null,
      };
    }

    let api: GatewayResponse;
    try {
      api = await callGateway({
        action: "process",
        payment_method: method,
        merchant_id: MERCHANT_ID,
        wallet_code: wallet.walletCode,
        amount: plan.price,
        currency: "MZN",
        phone: `+258${msisdn}`,
        source: "gateway",
        source_id: ref.id,
        customer_name: request.auth?.token.name ?? "",
        customer_email: request.auth?.token.email ?? "",
      }, { idempotencyKey: order_id });
    } catch (err) {
      console.error(`[GATEWAY] process payment=${ref.id}`, err);
      const rejected = err instanceof GatewayRejected;
      if (rejected) await settle(ref, "failed");
      // Timeout ou erro 5xx: pode ter havido cobrança, fica pendente.
      return {
        success: !rejected,
        payment_id: ref.id,
        plan_id: plan.id,
        status: rejected ? "failed" : "pending",
        transactionId: null,
        awaiting_confirmation: !rejected,
        error: rejected
          ? "Pagamento recusado pelo operador."
          : "Sem confirmação. Não pague de novo; verifique o estado.",
      };
    }

    let status = toStatus(api.status);
    if (status === "pending" && api.success === false && !api.awaiting_confirmation) {
      status = "failed";
    }
    // O M-Pesa pode confirmar já nesta resposta: activa de imediato.
    const result = await settle(ref, status, {
      gatewayId: api.payment_id,
      reference: api.reference ?? api.transactionId,
    });

    return {
      success: result.status !== "failed",
      payment_id: ref.id,
      plan_id: plan.id,
      status: result.status,
      transactionId: api.transactionId ?? null,
      awaiting_confirmation: result.status === "pending",
      error: api.error ?? null,
    };
  }
);

// ── 2. Consultar estado (reconciliação) ───────────────────────────
export const checkDebitoPayStatus = onCall<{ payment_id: string }>(
  { region: REGION, enforceAppCheck: APP_CHECK, secrets: [API_KEY], memory: "256MiB" },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Autenticação obrigatória.");

    const paymentId = String(request.data?.payment_id ?? "");
    if (!paymentId || paymentId.includes("/")) {
      throw new HttpsError("invalid-argument", "payment_id é obrigatório.");
    }

    const ref = db.collection("payments").doc(paymentId);
    const record = (await ref.get()).data() as Payment | undefined;
    if (!record) throw new HttpsError("not-found", "Pagamento não encontrado.");
    if (record.uid !== uid) throw new HttpsError("permission-denied", "Sem permissão.");

    let status = record.status;
    let reference = record.reference;

    // Registos antigos usam o próprio ID do documento como ID do gateway.
    const gatewayId = record.gatewayId ?? (paymentId.startsWith(`${uid}_`) ? null : paymentId);

    if (status === "pending" && gatewayId) {
      try {
        const api = await callGateway({ action: "check-status", payment_id: gatewayId });
        status = toStatus(api.payment?.status ?? api.status);
        if (status === "success" && !sameCharge(record, api.payment)) status = "pending";
        reference = api.payment?.provider_reference ?? api.reference ?? reference;
      } catch (err) {
        console.error(`[GATEWAY] check-status payment=${paymentId}`, err);
        throw new HttpsError("unavailable", "Não foi possível consultar o pagamento.");
      }
    }

    const result = await settle(ref, status, { reference });
    return {
      success: result.status === "success",
      payment_id: paymentId,
      status: result.status,
      activated: result.status === "success",
      uid,
      expira_em: result.expiraEm,
    };
  }
);

// ── 3. Webhook ────────────────────────────────────────────────────
const EVENTS: Record<string, Status> = {
  "payment.completed": "success",
  "payment.failed": "failed",
  "payment.refunded": "refunded",
  "payment.chargeback": "chargeback",
};

function validSignature(body: Buffer | undefined, header: string, secret: string): boolean {
  if (!header || !secret) return false;
  const signature = header.replace(/^sha256=/i, "").trim();
  if (!/^[0-9a-f]{64}$/i.test(signature)) return false;
  const buf = body && Buffer.isBuffer(body) ? body : Buffer.from("");
  const expected = crypto.createHmac("sha256", secret).update(buf).digest();
  return crypto.timingSafeEqual(Buffer.from(signature, "hex"), expected);
}

/** Recusa confirmações com valor ou moeda diferentes do pedido. */
function sameCharge(payment: Payment, data?: { amount?: number; currency?: string }): boolean {
  if (data?.amount !== undefined && Number(data.amount) !== payment.amount) return false;
  return !data?.currency || data.currency === payment.currency;
}

async function findPayment(gatewayId: string): Promise<DocumentReference | null> {
  const payments = db.collection("payments");
  const match = await payments.where("gatewayId", "==", gatewayId).limit(1).get();
  if (!match.empty) return match.docs[0].ref;
  const legacy = await payments.doc(gatewayId).get();
  return legacy.exists ? legacy.ref : null;
}

export const debitoPayWebhook = onRequest(
  { region: REGION, secrets: [WEBHOOK_SECRET, API_KEY] },
  async (req, res): Promise<void> => {
    if (req.method !== "POST") {
      res.status(405).send("Method Not Allowed");
      return;
    }
    const signature = String(req.headers["x-webhook-signature"] ?? "");
    const rawBody = req.rawBody ?? Buffer.from(typeof req.body === "string" ? req.body : JSON.stringify(req.body ?? {}));
    if (!validSignature(rawBody, signature, WEBHOOK_SECRET.value())) {
      res.status(401).send("Unauthorized");
      return;
    }

    const { event, data } = req.body ?? {};
    const eventName = String(event ?? "").toLowerCase().trim();

    // Eventos de ping / teste da plataforma DebitoPay
    if (eventName === "test" || eventName === "ping" || eventName === "payment.test") {
      res.status(200).send("Webhook test successful");
      return;
    }

    const status = EVENTS[eventName];
    if (!status) {
      res.status(200).send("Evento ignorado");
      return;
    }

    // Extração flexível do ID do pagamento (campos possíveis enviados pelo gateway/painel)
    const gatewayId = String(
      data?.payment_id ??
      data?.id ??
      data?.reference ??
      req.body?.payment_id ??
      req.body?.id ??
      ""
    ).trim();

    if (!gatewayId || gatewayId.includes("/")) {
      res.status(400).send("payment_id inválido");
      return;
    }

    // Suporte para IDs sintéticos de teste (ex: TEST-123, test_abc)
    if (/^(test[-_]|demo[-_])/i.test(gatewayId) || gatewayId.toUpperCase().startsWith("TEST")) {
      res.status(200).send("Test payment event processed");
      return;
    }

    try {
      const ref = await findPayment(gatewayId);
      if (!ref) {
        // Não responder 200: o evento não pode ser dado como tratado.
        console.warn(`[WEBHOOK] pagamento desconhecido: ${gatewayId}`);
        res.status(404).send("Pagamento desconhecido");
        return;
      }
      if (status === "success") {
        // Dupla verificação: assinatura válida E confirmação directa no gateway.
        const payment = (await ref.get()).data() as Payment;
        const api = await callGateway({ action: "check-status", payment_id: gatewayId }, { timeoutMs: 4000 });
        if (toStatus(api.payment?.status) !== "success" || !sameCharge(payment, api.payment)) {
          console.warn(`[WEBHOOK] confirmação não verificada: ${gatewayId}`);
          res.status(503).send("Não verificado");
          return;
        }
      }
      await settle(ref, status, { gatewayId, reference: data?.reference ?? data?.provider_reference });
      res.status(200).send("OK");
    } catch (err) {
      console.error("[WEBHOOK]", err);
      res.status(500).send("Erro interno");
    }
  }
);

// ── 4. Verificação e Hierarquia de Planos ───────────────────────────
const PLAN_LEVELS: Record<string, number> = {
  gratis: 0,
  individual: 1,
  turma: 2,
  super_turma: 2,
  classe: 2,
  escola: 3,
  super_escola: 3,
};

export async function getUserPlanLevel(uid: string): Promise<number> {
  if (!uid) return 0;
  const ref = rtdbRef(`pagantes_professores/${uid}`);
  const node = (await ref.get()).val();
  const active = node?.pro === true && Date.parse(node?.expira_em) > Date.now();
  if (!active) return 0;

  const sub = (await db.collection("subscriptions").doc(uid).get()).data() as Subscription | undefined;
  const planId = sub?.planId ?? node?.plano_id ?? "individual";
  return PLAN_LEVELS[planId.toLowerCase()] ?? 1;
}

export async function assertUserPlan(uid: string, requiredPlan: "individual" | "turma" | "escola"): Promise<void> {
  const userLevel = await getUserPlanLevel(uid);
  const requiredLevel = PLAN_LEVELS[requiredPlan] ?? 1;
  if (userLevel < requiredLevel) {
    throw new HttpsError("permission-denied", `Este plano (${requiredPlan}) requer uma subscrição superior ativa.`);
  }
}

export const verificarAcessoPro = onCall(
  { region: REGION, enforceAppCheck: APP_CHECK, memory: "256MiB" },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Autenticação obrigatória.");

    const ref = rtdbRef(`pagantes_professores/${uid}`);
    let node = (await ref.get()).val();
    const active = Date.parse(node?.expira_em) > Date.now();
    if (node?.pro === true && !active) {
      const tx = await ref.transaction((current) =>
        current && !(Date.parse(current.expira_em) > Date.now())
          ? { ...current, pro: false, updatedAt: new Date().toISOString() }
          : current
      );
      node = tx.snapshot.val();
    }

    const sub = (await db.collection("subscriptions").doc(uid).get()).data() as Subscription | undefined;
    const isPro = node?.pro === true && Date.parse(node.expira_em) > Date.now();
    const rawPlan = node?.plano_id ?? node?.planId ?? sub?.planId ?? (isPro ? "individual" : "gratis");
    return {
      isPro,
      plano_id: rawPlan,
      expira_em: (node?.expira_em as string | undefined) ?? null,
    };
  }
);
