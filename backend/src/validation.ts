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

const SENSITIVE_BANKING_PATTERNS: RegExp[] = [
  /\b(?:otp|smart\s*otp|ma\s*xac\s*thuc|verification code)\b/,
  /\b(?:mat\s*khau|password|pin\s*ngan\s*hang)\b/,
  /[+-]\s*\d+(?:[., ]\d+)*\s*(?:vnd|dong|d|₫)(?![\p{L}\p{N}])/u,
  /\b(?:nhan duoc|chuyen den|ghi co|ghi no|so du|balance|credit|debit)\b[^\d]{0,40}\d+(?:[., ]\d+)*\s*(?:vnd|dong|d|₫|usd|eur)(?![\p{L}\p{N}])/u,
  /\b(?:so tai khoan|stk|account (?:number|no))\b[\s.:#-]*(?:\d[ .-]?){6,}/,
];

/**
 * Rejects support messages that appear to contain OTPs, banking passwords, or raw
 * transaction alerts and bank account numbers before persisting a support message.
 */
export function containsSensitiveBankingData(text: string): boolean {
  const normalized = text.normalize("NFKD").toLowerCase()
    .replace(/\p{M}+/gu, "").replace(/đ/g, "d").replace(/\s+/g, " ");
  return SENSITIVE_BANKING_PATTERNS.some(pattern => pattern.test(normalized));
}

export function isVersionLabel(value: unknown): value is string {
  return typeof value === "string" && /^\d[\w.+-]{0,39}$/.test(value.trim());
}

export const SUPPORT_TOPICS: ReadonlyMap<string, string> = new Map([
  ["setup", "Cần hướng dẫn cài đặt"],
  ["speech", "Cần hỗ trợ giọng đọc"],
  ["billing", "Cần hỗ trợ về thuê bao"],
  ["bug", "Cần hỗ trợ về lỗi ứng dụng"],
  ["account", "Cần hỗ trợ về tài khoản"],
]);

export const ADMIN_REASONS: ReadonlySet<unknown> = new Set(["INVESTIGATION", "RESOLUTION", "CORRECTION"]);
