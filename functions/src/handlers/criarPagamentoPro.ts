// Cloud Function callable (Firebase Functions v2) chamada pelo app Android
// para iniciar o pagamento da subscrição PRO do Pautaa.
//
// O app autentica via Firebase ID Token (igual a criarSala, entrarNaSala, etc.)
// e envia apenas o método de pagamento + dados do cliente.
// A chave da Debito Pay nunca sai do servidor.

import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";
import { getFirestore } from "firebase-admin/firestore";
import { processPayment, DebitoPayError } from "../services/debitoPayService";
import {
  DEBITO_PAY_API_KEY,
  DEBITO_PAY_CONFIG,
  PAUTAA_PRO_PRICE_MZN,
  PAUTAA_RETURN_URL,
} from "../utils/config/debitoPayConfig";
import {
  CreateProPaymentRequest,
  ProcessPaymentRequest,
} from "../types/debitoPay";

export const criarPagamentoPro = onCall(
  { secrets: [DEBITO_PAY_API_KEY] },
  async (request) => {
    // 1. Garantir utilizador autenticado
    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "É necessário estar autenticado para criar um pagamento."
      );
    }

    const uid = request.auth.uid;
    const data = request.data as CreateProPaymentRequest;

    // 2. Validação básica do payload
    if (!data?.payment_method || !data?.currency) {
      throw new HttpsError(
        "invalid-argument",
        "payment_method e currency são obrigatórios."
      );
    }

    const walletCode = DEBITO_PAY_CONFIG.walletCodes[data.payment_method];

    if (!walletCode || walletCode.startsWith("TODO_")) {
      throw new HttpsError(
        "failed-precondition",
        `Carteira não configurada para o método ${data.payment_method}.`
      );
    }

    // 3. Montar o pedido para o payment-orchestrator
    // Valor fixo da PRO (não confiar em valor enviado pelo cliente)
    const amount =
      data.currency === "MZN" ? PAUTAA_PRO_PRICE_MZN : data.amount;

    const orchestratorBody: ProcessPaymentRequest = {
      action: "process",
      payment_method: data.payment_method,
      merchant_id: DEBITO_PAY_CONFIG.merchantId,
      wallet_code: walletCode,
      amount,
      currency: data.currency,
      phone: data.phone,
      customer_name: data.customer_name,
      customer_email: data.customer_email,
      customer_phone: data.customer_phone,
      return_url: data.return_url ?? PAUTAA_RETURN_URL,
      source: "pautaa_android",
      source_id: uid, // permite ligar o pagamento ao utilizador no webhook
    };

    try {
      const result = await processPayment(
        DEBITO_PAY_API_KEY.value(),
        orchestratorBody
      );

      // 4. Guardar referência local do pagamento pendente
      if (result.payment_id) {
        await getFirestore()
          .collection("pagamentos_pendentes")
          .doc(result.payment_id)
          .set({
            uid,
            payment_method: data.payment_method,
            amount,
            currency: data.currency,
            status: result.status ?? "pending",
            created_at: new Date().toISOString(),
          });
      }

      logger.info("Pagamento PRO criado", {
        uid,
        payment_id: result.payment_id,
        method: data.payment_method,
      });

      return result;
    } catch (err) {
      if (err instanceof DebitoPayError) {
        logger.error("Erro Debito Pay ao criar pagamento", {
          uid,
          httpStatus: err.httpStatus,
          body: err.body,
        });
        throw new HttpsError("internal", err.message);
      }
      logger.error("Erro inesperado ao criar pagamento", { uid, err });
      throw new HttpsError("internal", "Erro ao processar pagamento.");
    }
  }
);
