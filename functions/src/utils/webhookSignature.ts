// Validação da assinatura HMAC-SHA256 dos webhooks da Debito Pay.

import * as crypto from "crypto";

/**
 * Verifica se a assinatura recebida no header `x-webhook-signature`
 * corresponde ao HMAC-SHA256 do corpo bruto da requisição, usando o
 * webhook secret configurado no painel da Debito Pay.
 *
 * IMPORTANTE: `rawBody` deve ser o corpo EXACTO recebido (string/Buffer),
 * antes de qualquer JSON.parse — caso contrário a assinatura não bate.
 */
export function verifyDebitoPaySignature(
  rawBody: string | Buffer,
  signature: string | undefined,
  secret: string
): boolean {
  if (!signature) return false;

  const expected = crypto
    .createHmac("sha256", secret)
    .update(rawBody)
    .digest("hex");

  // Comparação em tempo constante para evitar timing attacks
  const expectedBuf = Buffer.from(expected, "utf-8");
  const signatureBuf = Buffer.from(signature, "utf-8");

  if (expectedBuf.length !== signatureBuf.length) {
    return false;
  }

  return crypto.timingSafeEqual(expectedBuf, signatureBuf);
}
