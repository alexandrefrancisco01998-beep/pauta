// Configuração central para a integração Debito Pay
// A API key vive em Secret Manager, nunca em código nem no app Android.

import { defineSecret } from "firebase-functions/params";
import { PaymentMethod } from "../types/debitoPay";

/**
 * Secret configurado via:
 *   firebase functions:secrets:set DEBITO_PAY_API_KEY
 *
 * Em desenvolvimento, use a chave sk_sandbox_...
 * Em produção, use a chave sk_live_...
 */
export const DEBITO_PAY_API_KEY = defineSecret("DEBITO_PAY_API_KEY");

/**
 * Secret do webhook (HMAC-SHA256), configurado via:
 *   firebase functions:secrets:set DEBITO_PAY_WEBHOOK_SECRET
 */
export const DEBITO_PAY_WEBHOOK_SECRET = defineSecret(
  "DEBITO_PAY_WEBHOOK_SECRET"
);

export const DEBITO_PAY_BASE_URL =
  "https://gyqoaningqhurhvdugne.supabase.co/functions/v1";

// Identificadores públicos do merchant Pautaa.
// NÃO são segredos, mas centralizamos para fácil manutenção.
//
// Cada wallet_code está atado a UM payment_method no painel da Debito Pay
// (ver resposta de /wallet-balance). Por isso o mapeamento é por método,
// não por moeda.
export const DEBITO_PAY_CONFIG = {
  merchantId: "MERCHANT_UUID_AQUI", // TODO: substituir pelo merchant_id real
  walletCodes: {
    mpesa: "TODO_WALLET_CODE_MPESA",
    emola: "TODO_WALLET_CODE_EMOLA",
  } as Partial<Record<PaymentMethod, string>>,
};

// Valor da assinatura PRO mensal do Pautaa
export const PAUTAA_PRO_PRICE_MZN = 150;

// URL de retorno usada pelo Hosted Checkout (Visa/MC e PayFast)
export const PAUTAA_RETURN_URL =
  "https://pautaa.app/checkout/result"; // TODO: ajustar para domínio real
