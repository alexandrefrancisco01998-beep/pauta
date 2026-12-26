
import { onCall, onRequest, HttpsError } from "firebase-functions/v2/https";
import { defineSecret }                  from "firebase-functions/params";
import { getApps, initializeApp }        from "firebase-admin/app";
import { getFirestore }                  from "firebase-admin/firestore";
import { getDatabase }                   from "firebase-admin/database";
import * as crypto                       from "crypto";

if (!getApps().length) {
  initializeApp();
}

const db = getFirestore();

// URL explícito da instância Realtime Database
const RTDB_URL = "https://mapasepauta-default-rtdb.firebaseio.com";

// Duração do plano em dias
const PLAN_DURATION_DAYS = 30;

// Endpoint do orquestrador Debito Pay
const ORCHESTRATOR_URL =
  "https://gyqoaningqhurhvdugne.supabase.co/functions/v1/payment-orchestrator";

// Segredos geridos no Secret Manager (nunca hardcoded no código)
const DEBITO_PAY_API_KEY        = defineSecret("DEBITO_PAY_API_KEY");
const DEBITO_PAY_WEBHOOK_SECRET = defineSecret("DEBITO_PAY_WEBHOOK_SECRET");

// ── Tipos e Interfaces ────────────────────────────────────────────
type PaymentMethod = "mpesa" | "emola";
type ActivationSource = "webhook" | "check-status";
type ActivationStatus = "none" | "pending" | "completed" | "failed";
type PlanKey = "individual" | "classe" | "escola";

interface PlanConfig {
  id: PlanKey;
  label: string;
  priceMzn: number;
}

const PLANS: Record<PlanKey, PlanConfig> = {
  individual: { id: "individual", label: "Individual", priceMzn: 50 },
  classe:     { id: "classe",     label: "Classe",     priceMzn: 197 },
  escola:     { id: "escola",     label: "Escola",     priceMzn: 546 },
};

function resolvePlan(rawPlanId?: string): PlanConfig {
  const normalized = (rawPlanId ?? "individual").trim().toLowerCase();
  if (normalized === "individual") return PLANS.individual;
  if (normalized === "classe" || normalized === "turma" || normalized === "super_turma" || normalized === "super turma") {
    return PLANS.classe;
  }
  if (normalized === "escola" || normalized === "super_escola" || normalized === "super escola") {
    return PLANS.escola;
  }
  return PLANS.individual;
}

interface WalletConfig {
  merchantId: string;
  walletCode: string;
}

interface ProcessRequest {
  payment_method: PaymentMethod;
  plan_id?:       string;
  amount?:        number; // Ignorado para cobrança final; mantido só para auditoria
  currency?:      string;
  phone:          string;
  source_id?:     string;
  customer_name?:  string;
  customer_email?: string;
}

interface DebitoPayResponse {
  success?:               boolean;
  payment_id?:            string;
  payment_method?:        string;
  status?:                string;
  transactionId?:         string;
  reference?:             string;
  awaiting_confirmation?: boolean;
  error?:                 string;
  payment?: {
    status?:             string;
    provider_reference?: string;
  };
}

interface PaymentRecord {
  paymentId:             string;
  planId:                PlanKey;
  planLabel:             string;
  method:                PaymentMethod;
  walletCode:            string;
  amount:                number;
  requestedAmount?:      number;
  currency:              string;
  phone:                 string;
  status:                string;
  reference:             string;
  success:               boolean;
  createdAt:             number;
  updatedAt:             number;
  webhookAt?:            number;
  uid:                   string | null;
  proActivationStatus?:  ActivationStatus;
  proActivatedAt?:       number | null;
  proPaymentId?:         string | null;
  proActivationError?:   string | null;
  lastEvent?:            string;
}

type WebhookEvent =
  | "payment.completed"
  | "payment.failed"
  | "payment.refunded"
  | "payment.chargeback";

interface WebhookPayload {
  event: WebhookEvent;
  data: {
    payment_id: string;
    reference?: string;
  };
}

const STATUS_MAP: Record<WebhookEvent, string> = {
  "payment.completed":  "success",
  "payment.failed":     "failed",
  "payment.refunded":   "refunded",
  "payment.chargeback": "chargeback",
};

// Identificadores não-secretos das carteiras
const WALLETS: Record<PaymentMethod, WalletConfig> = {
  mpesa: {
    merchantId: "4370cf3d-6405-48d4-9c04-c50375f3bf71",
    walletCode: "29053",
  },
  emola: {
    merchantId: "4370cf3d-6405-48d4-9c04-c50375f3bf71",
    walletCode: "42038",
  },
};

// ── Helpers de Segurança e Rede ───────────────────────────────────
function isValidHmacSha256(
  rawBody: Buffer | undefined,
  headerVal: string,
  secret: string
): boolean {
  if (!rawBody || !headerVal || !secret) return false;
  const sigHex = headerVal.replace(/^sha256=/i, "").trim();
  if (!/^[0-9a-f]{64}$/i.test(sigHex)) return false;

  const expectedHex = crypto
    .createHmac("sha256", secret)
    .update(rawBody)
    .digest("hex");

  const sigBuf = Buffer.from(sigHex, "hex");
  const expBuf = Buffer.from(expectedHex, "hex");
  if (sigBuf.length !== expBuf.length) return false;

  return crypto.timingSafeEqual(sigBuf, expBuf);
}

async function fetchOrchestrator(
  apiKey: string,
  payload: Record<string, unknown>
): Promise<DebitoPayResponse> {
  const res = await fetch(ORCHESTRATOR_URL, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type":  "application/json",
      Accept:        "application/json",
    },
    body:   JSON.stringify(payload),
    signal: AbortSignal.timeout(15000),
  });

  if (!res.ok) {
    const text = await res.text().catch(() => "");
    throw new Error(`HTTP ${res.status}: ${text.slice(0, 200)}`);
  }

  return (await res.json()) as DebitoPayResponse;
}

// ── Gravação Estável no Realtime DB (Plano PRO + Log Pós-Sucesso) ─
async function ativarProfessorPro(
  uid: string,
  paymentId: string,
  meta: {
    source: ActivationSource;
    reference?: string;
    planId: PlanKey;
    planLabel: string;
  }
): Promise<string> {
  const rtdb = getDatabase();
  const ref = rtdb.refFromURL(`${RTDB_URL}/pagantes_professores/${uid}`);

  const agora = new Date();

  const txResult = await ref.transaction((current) => {
    const atual = (current ?? {}) as {
      pro?: boolean;
      expira_em?: string;
      payment_id?: string;
    };

    let baseDate = agora;
    if (atual.expira_em) {
      const parsed = new Date(atual.expira_em);
      if (!Number.isNaN(parsed.getTime()) && parsed > agora) {
        baseDate = parsed;
      }
    }

    const expiraEm = new Date(baseDate.getTime());
    expiraEm.setUTCDate(expiraEm.getUTCDate() + PLAN_DURATION_DAYS);

    return {
      pro:        true,
      plano_id:   meta.planId,
      plano_nome: meta.planLabel,
      expira_em:  expiraEm.toISOString(),
      payment_id: paymentId,
      updatedAt:  agora.toISOString(),
    };
  });

  const committedVal = txResult.snapshot?.val() as { expira_em?: string } | null;
  const expiraFinalIso = committedVal?.expira_em ?? agora.toISOString();

  const registroSucesso = {
    uid,
    plano_id:   meta.planId,
    plano_nome: meta.planLabel,
    payment_id: paymentId,
    source:     meta.source,
    reference:  meta.reference ?? null,
    expira_em:  expiraFinalIso,
    ativado_em: agora.toISOString(),
  };

  await Promise.all([
    rtdb.refFromURL(`${RTDB_URL}/uid_sucesso_pro/${uid}`).set(registroSucesso),
    rtdb.refFromURL(`${RTDB_URL}/historico_ativacoes/${paymentId}`).set(registroSucesso),
  ]);

  console.log(
    `[RTDB SUCCESS] Plano ${meta.planLabel} ativado: uid=${uid} (payment=${paymentId})`
  );
  return expiraFinalIso;
}

// ── Ativação Idempotente em 2 Fases (Firestore <-> RTDB) ──────────
async function marcarSucessoEAtivarPro(
  paymentId: string,
  options: {
    reference?: string;
    eventName: string;
    source: ActivationSource;
  }
): Promise<{ uid: string | null; activated: boolean; expiraEm?: string }> {
  const paymentRef = db.collection("payments").doc(paymentId);
  const now = Date.now();

  const txResult = await db.runTransaction(async (tx) => {
    const snap = await tx.get(paymentRef);
    if (!snap.exists) {
      return {
        found: false,
        uid: null,
        shouldActivate: false,
        reference: options.reference,
        planId: "individual" as PlanKey,
        planLabel: "Individual",
      };
    }

    const data = snap.data() as PaymentRecord;
    const plan = resolvePlan(data.planId);
    const isCompleted = data.proActivationStatus === "completed" || Boolean(data.proActivatedAt);
    const shouldActivate = Boolean(data.uid) && !isCompleted;

    const resolvedRef =
      options.reference && options.reference.trim().length > 0
        ? options.reference.trim()
        : data.reference;

    const updatePayload: Record<string, unknown> = {
      status:    "success",
      success:   true,
      updatedAt: now,
      lastEvent: options.eventName,
    };

    if (resolvedRef) {
      updatePayload.reference = resolvedRef;
    }

    if (options.source === "webhook") {
      updatePayload.webhookAt = now;
    }

    if (shouldActivate) {
      updatePayload.proActivationStatus = "pending";
      updatePayload.proPaymentId        = paymentId;
      updatePayload.proActivationError  = null;
    }

    tx.update(paymentRef, updatePayload);

    return {
      found:          true,
      uid:            data.uid ?? null,
      shouldActivate,
      reference:      resolvedRef,
      planId:         plan.id,
      planLabel:      plan.label,
    };
  });

  if (!txResult.found) {
    return { uid: null, activated: false };
  }

  if (txResult.shouldActivate && txResult.uid) {
    try {
      const expiraEm = await ativarProfessorPro(txResult.uid, paymentId, {
        source:    options.source,
        reference: txResult.reference,
        planId:    txResult.planId,
        planLabel: txResult.planLabel,
      });

      await paymentRef.set(
        {
          proActivationStatus: "completed",
          proActivatedAt:      Date.now(),
          proActivationError:  null,
          updatedAt:           Date.now(),
        },
        { merge: true }
      );

      return { uid: txResult.uid, activated: true, expiraEm };
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Erro ao ativar PRO no RTDB";
      console.error(`[PRO ACTIVATION FAILED] payment=${paymentId} uid=${txResult.uid}`, err);

      await paymentRef.set(
        {
          proActivationStatus: "failed",
          proActivationError:  msg.slice(0, 500),
          updatedAt:           Date.now(),
        },
        { merge: true }
      );

      throw err;
    }
  }

  return { uid: txResult.uid, activated: false };
}

async function revogarProPorEstorno(
  uid: string,
  paymentId: string,
  event: WebhookEvent
): Promise<void> {
  const rtdb = getDatabase();
  const ref = rtdb.refFromURL(`${RTDB_URL}/pagantes_professores/${uid}`);

  await ref.transaction((current) => {
    if (!current) return current;
    if (current.payment_id && current.payment_id !== paymentId) {
      return current;
    }
    return {
      ...current,
      pro:            false,
      revoked_reason: event,
      revoked_at:     new Date().toISOString(),
    };
  });
}

// ─────────────────────────────────────────────────────────────────
// 1. processDebitoPayment
// ─────────────────────────────────────────────────────────────────
export const processDebitoPayment = onCall<ProcessRequest>(
  {
    region:          "us-central1",
    enforceAppCheck: false,
    secrets:         [DEBITO_PAY_API_KEY],
  },
  async (request) => {
    const authUid = request.auth?.uid;
    if (!authUid) {
      throw new HttpsError("unauthenticated", "Autenticação obrigatória.");
    }

    const {
      payment_method,
      plan_id,
      amount:         requestedAmount,
      currency       = "MZN",
      phone,
      source_id,
      customer_name  = "",
      customer_email = "",
    } = request.data ?? ({} as ProcessRequest);

    if (!payment_method || !phone) {
      throw new HttpsError("invalid-argument", "Campos obrigatórios inválidos ou em falta.");
    }

    const wallet = WALLETS[payment_method];
    if (!wallet) {
      throw new HttpsError("invalid-argument", `Método inválido: ${payment_method}`);
    }

    const plan = resolvePlan(plan_id);
    const authoritativeAmount = plan.priceMzn;

    const apiKey = DEBITO_PAY_API_KEY.value();
    const resolvedSourceId = source_id ?? `FCN_${plan.id}_${authUid}_${Date.now()}`;

    const body = {
      action:         "process",
      payment_method,
      merchant_id:    wallet.merchantId,
      wallet_code:    wallet.walletCode,
      amount:         authoritativeAmount,
      currency,
      phone,
      source:         "app",
      source_id:      resolvedSourceId,
      customer_name,
      customer_email,
    };

    let apiResponse: DebitoPayResponse;
    try {
      apiResponse = await fetchOrchestrator(apiKey, body);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Erro desconhecido";
      throw new HttpsError("unavailable", `Erro ao contactar Debito Pay: ${msg}`);
    }

    const docId = apiResponse.payment_id ?? db.collection("payments").doc().id;
    const now = Date.now();

    const record: PaymentRecord = {
      paymentId:           docId,
      planId:              plan.id,
      planLabel:           plan.label,
      method:              payment_method,
      walletCode:          wallet.walletCode,
      amount:              authoritativeAmount,
      requestedAmount:     typeof requestedAmount === "number" ? requestedAmount : authoritativeAmount,
      currency,
      phone,
      status:              apiResponse.status    ?? "pending",
      reference:           apiResponse.reference ?? apiResponse.transactionId ?? "",
      success:             Boolean(apiResponse.success),
      createdAt:           now,
      updatedAt:           now,
      uid:                 authUid,
      proActivationStatus: "none",
    };

    await db.collection("payments").doc(docId).set(record, { merge: true });

    return {
      success:               Boolean(apiResponse.success),
      payment_id:            docId,
      plan_id:               plan.id,
      status:                record.status,
      transactionId:         apiResponse.transactionId         ?? null,
      awaiting_confirmation: apiResponse.awaiting_confirmation ?? false,
      error:                 apiResponse.error                 ?? null,
    };
  }
);

// ─────────────────────────────────────────────────────────────────
// 2. checkDebitoPayStatus (Rede de Segurança Ativa)
// ─────────────────────────────────────────────────────────────────
export const checkDebitoPayStatus = onCall<{ payment_id: string }>(
  {
    region:          "us-central1",
    enforceAppCheck: false,
    secrets:         [DEBITO_PAY_API_KEY],
  },
  async (request) => {
    const authUid = request.auth?.uid;
    if (!authUid) {
      throw new HttpsError("unauthenticated", "Autenticação obrigatória.");
    }

    const { payment_id } = request.data ?? ({} as { payment_id: string });
    if (!payment_id) {
      throw new HttpsError("invalid-argument", "payment_id é obrigatório.");
    }

    const paymentRef = db.collection("payments").doc(payment_id);
    const snap = await paymentRef.get();
    if (!snap.exists) {
      throw new HttpsError("not-found", "Pagamento não encontrado.");
    }

    const record = snap.data() as PaymentRecord;
    if (record.uid && record.uid !== authUid) {
      throw new HttpsError("permission-denied", "Sem permissão para consultar este pagamento.");
    }

    const wallet = WALLETS[record.method];
    if (!wallet) {
      throw new HttpsError("failed-precondition", "Carteira inválida no registo.");
    }

    const apiKey = DEBITO_PAY_API_KEY.value();

    let apiResponse: DebitoPayResponse;
    try {
      apiResponse = await fetchOrchestrator(apiKey, {
        action:     "check-status",
        payment_id,
      });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Erro de comunicação com o gateway";
      throw new HttpsError("unavailable", msg);
    }

    const newStatus = apiResponse.payment?.status ?? apiResponse.status ?? record.status;
    const providerRef = apiResponse.payment?.provider_reference ?? apiResponse.reference;

    if (newStatus === "success") {
      console.log(`[PULL TRIGGER] Confirmando PRO via checkStatus para payment=${payment_id}`);
      const res = await marcarSucessoEAtivarPro(payment_id, {
        reference: providerRef,
        eventName: "check-status.success",
        source:    "check-status",
      });

      return {
        success:   true,
        payment_id,
        status:    "success",
        activated: res.activated,
        uid:       res.uid,
        expira_em: res.expiraEm ?? null,
      };
    }

    if (record.status !== "success") {
      const updateData: Record<string, unknown> = {
        status:    newStatus,
        updatedAt: Date.now(),
      };
      if (providerRef) {
        updateData.reference = providerRef;
      }
      await paymentRef.update(updateData);
    }

    return {
      success:   Boolean(apiResponse.success),
      payment_id,
      status:    record.status === "success" ? "success" : newStatus,
      activated: false,
      uid:       record.uid,
      expira_em: null,
    };
  }
);

// ─────────────────────────────────────────────────────────────────
// 3. debitoPayWebhook (Notificação Assíncrona via Gateway)
// ─────────────────────────────────────────────────────────────────
export const debitoPayWebhook = onRequest(
  {
    region:  "us-central1",
    secrets: [DEBITO_PAY_WEBHOOK_SECRET],
  },
  async (req, res): Promise<void> => {
    if (req.method !== "POST") {
      res.status(405).send("Method Not Allowed");
      return;
    }

    const secret = DEBITO_PAY_WEBHOOK_SECRET.value();
    const signatureHeader = String(req.headers["x-webhook-signature"] ?? "");

    if (!isValidHmacSha256(req.rawBody, signatureHeader, secret)) {
      console.warn("Assinatura do Webhook inválida.");
      res.status(401).send("Unauthorized");
      return;
    }

    const payload = req.body as WebhookPayload | undefined;
    const event = payload?.event;
    const paymentId = payload?.data?.payment_id;

    if (!paymentId) {
      res.status(400).send("payment_id em falta");
      return;
    }

    const newStatus = event ? STATUS_MAP[event] : undefined;
    if (!newStatus) {
      res.status(200).send("Evento ignorado");
      return;
    }

    try {
      if (event === "payment.completed") {
        console.log(`[PUSH TRIGGER] Ativando PRO via Webhook para payment=${paymentId}`);
        await marcarSucessoEAtivarPro(paymentId, {
          reference: payload?.data?.reference,
          eventName: event,
          source:    "webhook",
        });
      } else {
        const paymentRef = db.collection("payments").doc(paymentId);
        const snap = await paymentRef.get();
        const existing = snap.exists ? (snap.data() as PaymentRecord) : null;

        if (event === "payment.failed" && existing?.status === "success") {
          console.warn(`[WEBHOOK IGNORED] payment.failed fora de ordem para payment=${paymentId}`);
          res.status(200).send("Ignored out-of-order failure");
          return;
        }

        const updateData: Record<string, unknown> = {
          status:    newStatus,
          success:   false,
          updatedAt: Date.now(),
          webhookAt: Date.now(),
          lastEvent: event,
        };
        if (payload?.data?.reference) {
          updateData.reference = payload.data.reference;
        }
        await paymentRef.set(updateData, { merge: true });

        if (
          (event === "payment.refunded" || event === "payment.chargeback") &&
          existing?.uid
        ) {
          await revogarProPorEstorno(existing.uid, paymentId, event);
        }
      }
    } catch (err) {
      console.error("[WEBHOOK ERROR]", err);
      res.status(500).send("Erro interno ao processar webhook");
      return;
    }

    res.status(200).send("OK");
  }
);

// ─────────────────────────────────────────────────────────────────
// 4. verificarAcessoPro (A Blindagem Contra Fraudes)
// ─────────────────────────────────────────────────────────────────
export const verificarAcessoPro = onCall<{ uid?: string }>(
  { region: "us-central1", enforceAppCheck: false },
  async (request) => {
    const authUid = request.auth?.uid;
    if (!authUid) {
      throw new HttpsError("unauthenticated", "Autenticação obrigatória.");
    }

    const targetUid = request.data?.uid ?? authUid;
    if (targetUid !== authUid) {
      throw new HttpsError("permission-denied", "Só pode verificar o seu próprio estado PRO.");
    }

    const rtdb = getDatabase();
    const ref = rtdb.refFromURL(`${RTDB_URL}/pagantes_professores/${authUid}`);
    const snapshot = await ref.get();

    if (!snapshot.exists()) {
      return { isPro: false, plano_id: null, expira_em: null };
    }

    const pro = snapshot.child("pro").val() === true;
    const planoId = snapshot.child("plano_id").val() as string | null;
    const expiraEmStr = snapshot.child("expira_em").val() as string | null;

    if (!pro || !expiraEmStr) {
      return { isPro: false, plano_id: planoId, expira_em: null };
    }

    const agora = new Date();
    const expiraEm = new Date(expiraEmStr);
    if (Number.isNaN(expiraEm.getTime())) {
      return { isPro: false, plano_id: planoId, expira_em: null };
    }

    if (expiraEm <= agora) {
      console.log(`[BACKEND AUTO-BLOCK] Plano expirado para uid=${authUid}.`);
      await ref.transaction((current) => {
        if (!current) return current;
        const expAtual = new Date(String(current.expira_em ?? ""));
        if (!Number.isNaN(expAtual.getTime()) && expAtual <= new Date()) {
          return {
            ...current,
            pro:       false,
            updatedAt: new Date().toISOString(),
          };
        }
        return current;
      });
      return { isPro: false, plano_id: planoId, expira_em: expiraEm.toISOString() };
    }

    return { isPro: true, plano_id: planoId, expira_em: expiraEm.toISOString() };
  }
);