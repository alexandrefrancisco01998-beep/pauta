// Cloud Function callable para o app consultar o estado de um pagamento
// (usado em fallback/polling para e-Mola, mKesh, cartões — quando o
// webhook ainda não chegou).

import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";
import { getFirestore } from "firebase-admin/firestore";
import { checkPaymentStatus, DebitoPayError } from "../services/debitoPayService";
import { DEBITO_PAY_API_KEY } from "../utils/config/debitoPayConfig";

interface ConsultarPagamentoRequest {
  payment_id: string;
}

export const consultarEstadoPagamento = onCall(
  { secrets: [DEBITO_PAY_API_KEY] },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "É necessário estar autenticado.");
    }

    const { payment_id } = request.data as ConsultarPagamentoRequest;
    if (!payment_id) {
      throw new HttpsError("invalid-argument", "payment_id é obrigatório.");
    }

    // Garante que o utilizador só consulta os próprios pagamentos
    const db = getFirestore();
    const docRef = db.collection("pagamentos_pendentes").doc(payment_id);
    const doc = await docRef.get();

    if (!doc.exists || doc.data()?.uid !== request.auth.uid) {
      throw new HttpsError("permission-denied", "Pagamento não encontrado.");
    }

    try {
      const result = await checkPaymentStatus(
        DEBITO_PAY_API_KEY.value(),
        payment_id
      );

      // Sincroniza o estado local com o resultado da Debito Pay
      if (result.payment?.status) {
        await docRef.update({ status: result.payment.status });
      }

      return result;
    } catch (err) {
      if (err instanceof DebitoPayError) {
        logger.error("Erro Debito Pay ao consultar estado", {
          payment_id,
          httpStatus: err.httpStatus,
          body: err.body,
        });
        throw new HttpsError("internal", err.message);
      }
      logger.error("Erro inesperado ao consultar estado", { payment_id, err });
      throw new HttpsError("internal", "Erro ao consultar pagamento.");
    }
  }
);
