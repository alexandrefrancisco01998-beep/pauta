// Serviço de baixo nível: chamadas HTTP cruas à Debito Pay.
// Nunca chamado diretamente pelo app — apenas pelas Cloud Functions.

import {
  DEBITO_PAY_BASE_URL,
} from "../utils/config/debitoPayConfig";
import {
  ProcessPaymentRequest,
  ProcessPaymentResponse,
  CheckStatusRequest,
  CheckStatusResponse,
  WalletBalanceResponse,
} from "../types/debitoPay";

/**
 * POST /payment-orchestrator (action: "process")
 * Cria uma cobrança em qualquer método (M-Pesa, e-Mola, mKesh, Visa/MC, PayFast).
 */
export async function processPayment(
  apiKey: string,
  body: ProcessPaymentRequest
): Promise<ProcessPaymentResponse> {
  const res = await fetch(`${DEBITO_PAY_BASE_URL}/payment-orchestrator`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
      Accept: "application/json",
    },
    body: JSON.stringify(body),
  });

  const json = (await res.json()) as ProcessPaymentResponse;

  if (!res.ok || !json.success) {
    throw new DebitoPayError(
      json.error ?? `Erro HTTP ${res.status} no payment-orchestrator`,
      res.status,
      json
    );
  }

  return json;
}

/**
 * POST /payment-orchestrator (action: "check-status")
 * Consulta o estado atual de um pagamento.
 */
export async function checkPaymentStatus(
  apiKey: string,
  paymentId: string
): Promise<CheckStatusResponse> {
  const body: CheckStatusRequest = {
    action: "check-status",
    payment_id: paymentId,
  };

  const res = await fetch(`${DEBITO_PAY_BASE_URL}/payment-orchestrator`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
      Accept: "application/json",
    },
    body: JSON.stringify(body),
  });

  const json = (await res.json()) as CheckStatusResponse;

  if (!res.ok || !json.success) {
    throw new DebitoPayError(
      json.error ?? `Erro HTTP ${res.status} no check-status`,
      res.status,
      json
    );
  }

  return json;
}

/**
 * GET /wallet-balance
 * Consulta o saldo das carteiras do merchant autenticado.
 */
export async function getWalletBalance(
  apiKey: string,
  walletCode?: string
): Promise<WalletBalanceResponse> {
  const url = new URL(`${DEBITO_PAY_BASE_URL}/wallet-balance`);
  if (walletCode) {
    url.searchParams.set("wallet_code", walletCode);
  }

  const res = await fetch(url.toString(), {
    method: "GET",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      Accept: "application/json",
    },
  });

  const json = (await res.json()) as WalletBalanceResponse;

  if (!res.ok || !json.success) {
    throw new DebitoPayError(
      json.error ?? `Erro HTTP ${res.status} no wallet-balance`,
      res.status,
      json
    );
  }

  return json;
}

/**
 * Erro tipado para respostas de erro da Debito Pay,
 * preservando o status HTTP e o corpo original.
 */
export class DebitoPayError extends Error {
  constructor(
    message: string,
    public readonly httpStatus: number,
    public readonly body: unknown
  ) {
    super(message);
    this.name = "DebitoPayError";
  }
}
