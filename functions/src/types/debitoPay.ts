// Tipos para a integração com Debito Pay
// https://docs.debitopay.com (API de Pagamentos)

export type PaymentMethod =
  | "mpesa"
  | "emola"
  | "mkesh"
  | "visa_mastercard"
  | "payfast";

export type PaymentStatus = "pending" | "success" | "failed" | "expired";

export interface ProcessPaymentRequest {
  action: "process";
  payment_method: PaymentMethod;
  merchant_id: string;
  wallet_code: string;
  amount: number;
  currency: "MZN" | "ZAR";
  phone?: string;
  customer_name?: string;
  customer_email?: string;
  customer_phone?: string;
  return_url?: string;
  source?: string;
  source_id?: string;
}

export interface CheckStatusRequest {
  action: "check-status";
  payment_id: string;
}

export interface ProcessPaymentResponse {
  success: boolean;
  payment_id?: string;
  payment_method?: PaymentMethod;
  status?: PaymentStatus;
  transactionId?: string;
  reference?: string;
  checkout_url?: string;
  awaiting_confirmation?: boolean;
  error?: string;
}

export interface CheckStatusResponse {
  success: boolean;
  payment?: {
    id: string;
    status: PaymentStatus;
    provider_reference: string;
    payment_method: PaymentMethod;
    amount: number;
    currency: string;
  };
  error?: string;
}

export interface WalletBalanceResponse {
  success: boolean;
  wallets: Array<{
    wallet_id: string;
    wallet_code: string;
    currency: string;
    payment_method: PaymentMethod;
    balance: number;
    status: string;
    allowed_domain?: string;
    updated_at: string;
  }>;
  error?: string;
}

export interface DebitoPayWebhookPayload {
  event:
    | "payment.completed"
    | "payment.failed"
    | "payment.refunded"
    | "payment.chargeback";
  data: {
    payment_id: string;
    merchant_id: string;
    wallet_code: string;
    amount: number;
    currency: string;
    method: PaymentMethod;
    reference: string;
    paid_at: string;
  };
  timestamp: string;
}

// Payload recebido do app Android para iniciar uma compra PRO
export interface CreateProPaymentRequest {
  payment_method: PaymentMethod;
  amount: number;
  currency: "MZN" | "ZAR";
  phone?: string;
  customer_name?: string;
  customer_email?: string;
  customer_phone?: string;
  return_url?: string;
}
