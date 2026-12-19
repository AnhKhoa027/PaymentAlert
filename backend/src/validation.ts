import { createHash } from "node:crypto";
import type { ApiErrorBody, ApiResponse } from "./types.js";

export function errorResponse(
  status: number,
  code: string,
  message: string,
  requestId: string,
  retryable = false,
): ApiResponse<ApiErrorBody> {
  return {
    status,
    body: { code, message, requestId, retryable },
  };
}

export function hashPurchaseToken(purchaseToken: string): string {
  return createHash("sha256").update(purchaseToken, "utf8").digest("hex");
}

export function isNonEmptyString(val: unknown, minLen = 1, maxLen = 4096): val is string {
  return typeof val === "string" && val.trim().length >= minLen && val.trim().length <= maxLen;
}

const SENSITIVE_SUPPORT_PATTERNS: RegExp[] = [
  /\b(otp|smart\s*otp|mã\s*xác\s*thực|ma\s*xac\s*thuc)\b/i,
  /\b(mật\s*khẩu|mat\s*khau|password|pin\s*ngân\s*hàng)\b/i,
  /(\+\s*\d{1,3}(?:[.,]\d{3})+\s*(vnd|vnđ|đồng|dong|đ))/i,
];

/**
 * Rejects support messages that appear to contain OTPs, banking passwords, or raw
 * incoming transaction alerts so sensitive banking content never enters Firestore.
 */
export function containsSensitiveBankingData(text: string): boolean {
  return SENSITIVE_SUPPORT_PATTERNS.some((pattern) => pattern.test(text));
}

export const SUPPORTED_CATEGORIES = new Set([
  "setup",
  "speech",
  "billing",
  "bank_format_feedback",
  "bug",
  "account",
  "other",
]);
