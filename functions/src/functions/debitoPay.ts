// src/functions/debitoPay.ts
// Firebase Cloud Functions — Debito Pay Production Integration (Versão Final Blindada)

import { onCall, onRequest, HttpsError } from "firebase-functions/v2/https";
import { getFirestore }                  from "firebase-admin/firestore";
import { getDatabase }                   from "firebase-admin/database";
import * as crypto                       from "crypto";


const db = getFirestore();

// URL explícito da instância Realtime Database
const RTDB_URL = "https://mapasepauta-default-rtdb.firebaseio.com";

// Duração do plano PRO em dias
const PRO_DURATION_DAYS = 30;

// ── Tipos e Interfaces ────────────────────────────────────────────
type PaymentMethod = "mpesa" | "emola";

interface WalletConfig {
  merchantId: string;
  walletCode: string;
  apiKey:     string;
}

interface ProcessRequest {
  payment_method: PaymentMethod;
  amount:         number;
  currency?:      string;
  phone:          string;
  source_id?:     string;
  customer_name?:  string;
  customer_email?: string;
}

interface DebitoPayResponse {
  success:               boolean;
  payment_id?:           string;
  payment_method?:       string;
  status?:               string;
  transactionId?:        string;
  reference?:            string;
  awaiting_confirmation?: boolean;
  error?:                string;
  payment?: {
    status?:             string;
    provider_reference?: string;
  };
}

interface PaymentRecord {
  paymentId:  string;
  method:     string;
  walletCode: string;
  amount:     number;
  currency:   string;
  phone:      string;
  status:     string;
  reference:  string;
  success:    boolean;
  createdAt:  number;
  updatedAt:  number;
  uid:        string | null;
}

type WebhookEvent = "payment.completed" | "payment.failed" | "payment.refunded" | "payment.chargeback";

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

// ── Configuração das carteiras (Server-Side) ───────────────────────
// NOTA: Mantenha as chaves sk_live_... aqui assim que passar a transacionar valores reais.
const WALLETS: Record<PaymentMethod, WalletConfig> = {
  mpesa: {
    merchantId: "4370cf3d-6405-48d4-9c04-c50375f3bf71",
    walletCode: "29053",
    apiKey: "sk_live_pzxIkwpu0DWjFLdvsSDGadOkv3BuFFQX",
  },
  emola: {
    merchantId: "4370cf3d-6405-48d4-9c04-c50375f3bf71",
    walletCode: "42038",
    apiKey: "sk_live_pzxIkwpu0DWjFLdvsSDGadOkv3BuFFQX",
  },
};

const ORCHESTRATOR_URL = "https://gyqoaningqhurhvdugne.supabase.co/functions/v1/payment-orchestrator";

// ── Função Partilhada para Gravação Estável no Realtime DB ─────────
async function ativarProfessorPro(uid: string, paymentId: string): Promise<void> {
  const rtdb = getDatabase();
  const ref = rtdb.refFromURL(`${RTDB_URL}/pagantes_professores/${uid}`);
  
  const existing = await ref.get();
  const agora = new Date(); // Objeto mantido intacto para o updatedAt
  let expiraEm: Date;

  if (existing.exists()) {
    const expiraAtual = existing.child("expira_em").val() as string | null;
    try {
      expiraEm = expiraAtual ? new Date(expiraAtual) : new Date();
    } catch {
      expiraEm = new Date();
    }
  } else {
    expiraEm = new Date();
  }

  // Correção de mutação de referência de data (Garante Junho no updatedAt e Julho no expira_em)
  if (expiraEm < agora) {
    expiraEm = new Date(agora.getTime());
  } else {
    expiraEm = new Date(expiraEm.getTime());
  }

  expiraEm.setDate(expiraEm.getDate() + PRO_DURATION_DAYS);

  await ref.set({
    pro:        true,
    expira_em:  expiraEm.toISOString(), // Vai para o mês seguinte (+30 dias)
    payment_id: paymentId,
    updatedAt:  agora.toISOString(),    // Fica rigorosamente com a data de hoje
  });
  console.log(`[RTDB SUCCESS] Plano PRO ativo para o Professor: uid=${uid}`);
}

// ─────────────────────────────────────────────────────────────────
// 1. processDebitoPayment
// ─────────────────────────────────────────────────────────────────
export const processDebitoPayment = onCall<ProcessRequest>(
  { region: "us-central1", enforceAppCheck: false },
  async (request) => {
    const {
      payment_method,
      amount,
      currency       = "MZN",
      phone,
      source_id,
      customer_name  = "",
      customer_email = "",
    } = request.data;

    if (!payment_method || !amount || !phone) {
      throw new HttpsError("invalid-argument", "Campos obrigatórios em falta");
    }

    const wallet = WALLETS[payment_method];
    if (!wallet) {
      throw new HttpsError("invalid-argument", `Método inválido: ${payment_method}`);
    }

    const body = {
      action:         "process",
      payment_method,
      merchant_id:    wallet.merchantId,
      wallet_code:    wallet.walletCode,
      amount,
      currency,
      phone,
      source:         "app",
      source_id:      source_id ?? `FCN_${Date.now()}`,
      customer_name,
      customer_email,
    };

    let apiResponse: DebitoPayResponse;
    try {
      const res = await fetch(ORCHESTRATOR_URL, {
        method:  "POST",
        headers: {
          "Authorization": `Bearer ${wallet.apiKey}`,
          "Content-Type":  "application/json",
          "Accept":        "application/json",
        },
        body: JSON.stringify(body),
      });
      apiResponse = await res.json() as DebitoPayResponse;
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Erro desconhecido";
      throw new HttpsError("unavailable", `Erro ao contactar Debito Pay: ${msg}`);
    }

    const docId = apiResponse.payment_id ?? db.collection("payments").doc().id;

    const record: PaymentRecord = {
      paymentId:  docId,
      method:     payment_method,
      walletCode: wallet.walletCode,
      amount,
      currency,
      phone,
      status:     apiResponse.status    ?? "pending",
      reference:  apiResponse.reference ?? apiResponse.transactionId ?? "",
      success:    apiResponse.success,
      createdAt:  Date.now(),
      updatedAt:  Date.now(),
      uid:        request.auth?.uid ?? null,
    };

    await db.collection("payments").doc(docId).set(record);

    return {
      success:               apiResponse.success,
      payment_id:            docId,
      status:                apiResponse.status,
      transactionId:         apiResponse.transactionId        ?? null,
      awaiting_confirmation: apiResponse.awaiting_confirmation ?? false,
       error:                 apiResponse.error ?? null,   // ← linha nova
    };
  }
);



// ─────────────────────────────────────────────────────────────────
// 2. checkDebitoPayStatus (Rede de Segurança Ativa)
// ─────────────────────────────────────────────────────────────────
export const checkDebitoPayStatus = onCall<{ payment_id: string }>(
  { region: "us-central1", enforceAppCheck: false },
  async (request) => {
    const { payment_id } = request.data;

    if (!payment_id) {
      throw new HttpsError("invalid-argument", "payment_id é obrigatório");
    }

    const snap = await db.collection("payments").doc(payment_id).get();
    if (!snap.exists) {
      throw new HttpsError("not-found", "Pagamento não encontrado");
    }

    const record = snap.data() as PaymentRecord;
    const wallet = WALLETS[record.method as PaymentMethod];

    let apiResponse: DebitoPayResponse;
    try {
      const res = await fetch(ORCHESTRATOR_URL, {
        method:  "POST",
        headers: {
          "Authorization": `Bearer ${wallet.apiKey}`,
          "Content-Type":  "application/json",
        },
        body: JSON.stringify({ action: "check-status", payment_id }),
      });
      apiResponse = await res.json() as DebitoPayResponse;
    } catch (err: unknown) {
      throw new HttpsError("unavailable", "Erro de comunicação com o gateway");
    }

    const newStatus = apiResponse.payment?.status ?? record.status;

    await db.collection("payments").doc(payment_id).update({
      status:    newStatus,
      updatedAt: Date.now(),
    });

    if (newStatus === "success" && record.status !== "success") {
      if (record.uid) {
        console.log(`[PULL TRIGGER] Ativando PRO via checkStatus para o uid: ${record.uid}`);
        await ativarProfessorPro(record.uid, payment_id);
      }
    }

    return {
      success: apiResponse.success,
      payment_id,
      status:  newStatus,
    };
  }
);

// ─────────────────────────────────────────────────────────────────
// 3. debitoPayWebhook (Notificação Assíncrona via Gateway)
// ─────────────────────────────────────────────────────────────────
export const debitoPayWebhook = onRequest(
  { region: "us-central1" },
  async (req, res): Promise<void> => {

    // Chave secreta de validação do Webhook
    const DEBITO_PAY_WEBHOOK_SECRET = "whsec_f9528952758a0fe11fe0f175673d2de810de60d7a35a85ee944a66713d3127d8"; 
    
    const signatureHeader = (req.headers["x-webhook-signature"] as string) ?? "";
    const signature = signatureHeader.replace(/^sha256=/, "");

    const expected = crypto
      .createHmac("sha256", DEBITO_PAY_WEBHOOK_SECRET)
      .update(req.rawBody)
      .digest("hex");

    const valid = crypto.timingSafeEqual(Buffer.from(expected, "hex"), Buffer.from(signature, "hex"));

    if (!valid) {
      console.warn("Assinatura do Webhook inválida.");
      res.status(401).send("Unauthorized");
      return;
    }

    const { event, data } = req.body as WebhookPayload;

    if (!data?.payment_id) {
      res.status(400).send("payment_id em falta");
      return;
    }

    const newStatus = STATUS_MAP[event];
    if (!newStatus) {
      res.status(200).send("Evento ignorado");
      return;
    }

    try {
      await db.collection("payments").doc(data.payment_id).update({
        status:    newStatus,
        reference: data.reference ?? "",
        updatedAt: Date.now(),
        webhookAt: Date.now(),
      });
    } catch (err) {
      res.status(500).send("Erro interno no Firestore");
      return;
    }

    if (event === "payment.completed") {
      const snap = await db.collection("payments").doc(data.payment_id).get();
      const uid  = snap.data()?.uid as string | null;

      if (uid) {
        console.log(`[PUSH TRIGGER] Ativando PRO via Webhook para o uid: ${uid}`);
        await ativarProfessorPro(uid, data.payment_id);
      }
    }

    res.status(200).send("OK");
  }
);

// ─────────────────────────────────────────────────────────────────
// 4. verificarAcessoPro (A Blindagem Inviolável Contra Fraudes)
// ─────────────────────────────────────────────────────────────────
export const verificarAcessoPro = onCall<{ uid: string }>(
  { region: "us-central1", enforceAppCheck: false },
  async (request) => {
    const { uid } = request.data;

    if (!uid) {
      throw new HttpsError("invalid-argument", "O UID do utilizador é obrigatório.");
    }

    const rtdb = getDatabase();
    const ref = rtdb.refFromURL(`${RTDB_URL}/pagantes_professores/${uid}`);
    const snapshot = await ref.get();

    // Se o nó não existe no RTDB, o acesso não é PRO
    if (!snapshot.exists()) {
      return { isPro: false };
    }

    const pro = snapshot.child("pro").val() as boolean == true;
    const expiraEmStr = snapshot.child("expira_em").val() as string | null;

    if (!pro || !expiraEmStr) {
      return { isPro: false };
    }

    const agora = new Date(); // Relógio atómico e imutável dos servidores Google Cloud
    const expiraEm = new Date(expiraEmStr);

    // Avaliação de validade temporal executada inteiramente no Backend
    const valido = expiraEm > agora;

    // [AUTO-CLEANUP INTELIGENTE] Se expirou no relógio do servidor, atualiza o RTDB automaticamente
    if (!valido) {
      console.log(`[BACKEND AUTO-BLOCK] Plano do uid ${uid} expirou. Atualizando base de dados.`);
      await ref.update({
        pro: false,
        updatedAt: agora.toISOString()
      });
      return { isPro: false };
    }

    return { isPro: true };
  }
);



