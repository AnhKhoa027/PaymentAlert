import { randomUUID } from "node:crypto";
import { createApiRouter, type RouterDependencies } from "./handlers.js";
import { AuthServiceUnavailableError } from "./runtimeConfig.js";
import type { ApiResponse, AuthContext } from "./types.js";
import { AccountDeletionRequestedError } from "./types.js";
import { errorResponse } from "./validation.js";

export interface HttpIncomingRequest {
  method: string;
  url: string;
  headers: Record<string, string | string[] | undefined>;
  rawBody?: string | Buffer;
  body?: unknown;
  signal?: AbortSignal;
}

export interface HttpOutgoingResponse {
  status(code: number): HttpOutgoingResponse;
  setHeader(name: string, value: string): void;
  json(payload: unknown): void;
}

export interface AuthTokenVerifier {
  verifyBearerToken(idToken: string, requireCurrentRole?: boolean): Promise<AuthContext | null>;
}

export interface RtdnPushVerifier {
  verifyPushRequest(headers: Record<string, string | undefined>): Promise<boolean>;
}

export interface HttpRequestLogEvent {
  requestId: string;
  method: string;
  path: string;
  status: number;
  durationMs: number;
  code?: string;
  errorName?: string;
}

export interface HttpHandlerDependencies extends RouterDependencies {
  authVerifier: AuthTokenVerifier;
  rtdnVerifier: RtdnPushVerifier;
  allowedWebOrigins?: ReadonlySet<string>;
  maxBodyBytes?: number;
  onRequestComplete?: (event: HttpRequestLogEvent) => void;
}

const DEFAULT_MAX_BODY_BYTES = 64 * 1024;
const WEB_METHODS = new Set(["GET", "PATCH"]);
const WEB_HEADERS = new Set(["authorization", "content-type"]);

function flattenHeaders(headers: Record<string, string | string[] | undefined>): Record<string, string | undefined> {
  const out: Record<string, string | undefined> = {};
  for (const [k, v] of Object.entries(headers)) {
    out[k.toLowerCase()] = Array.isArray(v) ? v[0] : v;
  }
  return out;
}

function sendJson(res: HttpOutgoingResponse, apiRes: ApiResponse) {
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Cache-Control", "no-store");
  res.status(apiRes.status).json(apiRes.body);
}

/**
 * Production HTTP adapter ready to mount on Firebase Cloud Functions v2 `onRequest`.
 * - Enforces JSON payload size limits.
 * - Verifies Firebase ID Token for authenticated endpoints.
 * - Verifies Pub/Sub push authentication for `POST /v1/rtdn` (fails closed).
 * - Never exposes stack traces or sensitive values.
 */
export function createHttpHandler(deps: HttpHandlerDependencies) {
  const router = createApiRouter(deps);
  const maxBodyBytes = deps.maxBodyBytes ?? DEFAULT_MAX_BODY_BYTES;

  return async function httpHandler(req: HttpIncomingRequest, res: HttpOutgoingResponse): Promise<void> {
    const startedAt = Date.now();
    const requestId = `req_${randomUUID()}`;
    const headers = flattenHeaders(req.headers);
    const path = (req.url || "/").split("?")[0] ?? "/";
    const method = (req.method || "GET").toUpperCase();

    const finish = (apiRes: ApiResponse, errorName?: string) => {
      if (req.signal?.aborted) return;
      sendJson(res, apiRes);
      if (deps.onRequestComplete) {
        const body = apiRes.body as { code?: unknown } | undefined;
        const code = typeof body?.code === "string" ? body.code : undefined;
        deps.onRequestComplete({
          requestId,
          method,
          path,
          status: apiRes.status,
          durationMs: Date.now() - startedAt,
          code,
          errorName,
        });
      }
    };

    try {
      const origin = headers["origin"];
      const allowedOrigin = origin && deps.allowedWebOrigins?.has(origin) ? origin : undefined;
      res.setHeader("Vary", "Origin");
      if (method === "OPTIONS" && origin && path.startsWith("/v1/")) {
        const requestedMethod = headers["access-control-request-method"] ?? "";
        const requestedHeaders = (headers["access-control-request-headers"] ?? "")
          .split(",").map(value => value.trim().toLowerCase()).filter(Boolean);
        res.setHeader("Vary", "Origin, Access-Control-Request-Method, Access-Control-Request-Headers");
        const browserPost = (path === "/v1/account/deletion-requests" || path === "/v1/admin/accounts/search") &&
          requestedMethod === "POST";
        if (!allowedOrigin || (!WEB_METHODS.has(requestedMethod) && !browserPost) ||
            !requestedHeaders.every(header => WEB_HEADERS.has(header))) {
          finish(errorResponse(403, "CORS_FORBIDDEN", "Yêu cầu từ trình duyệt không được phép.", requestId));
          return;
        }
        res.setHeader("Access-Control-Allow-Origin", allowedOrigin);
        res.setHeader("Access-Control-Allow-Methods", browserPost ? "POST" : "GET, PATCH");
        res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
        finish({ status: 204, body: {} });
        return;
      }
      if (origin && !allowedOrigin && (path.startsWith("/v1/admin/") || path === "/v1/account/deletion-requests")) {
        finish(errorResponse(403, "CORS_FORBIDDEN", "Yêu cầu từ trình duyệt không được phép.", requestId));
        return;
      }
      if (allowedOrigin) res.setHeader("Access-Control-Allow-Origin", allowedOrigin);

      // Parse and bound body size safely
      let parsedBody: unknown = req.body;
      if (parsedBody === undefined && req.rawBody !== undefined) {
        const rawBytes = Buffer.isBuffer(req.rawBody) ? req.rawBody : Buffer.from(req.rawBody, "utf8");
        if (rawBytes.byteLength > maxBodyBytes) {
          finish(errorResponse(413, "PAYLOAD_TOO_LARGE", "Dữ liệu gửi lên vượt giới hạn cho phép.", requestId));
          return;
        }
        if (rawBytes.byteLength > 0) {
          try {
            parsedBody = JSON.parse(rawBytes.toString("utf8"));
          } catch {
            finish(errorResponse(400, "INVALID_JSON", "Định dạng JSON không hợp lệ.", requestId));
            return;
          }
        }
      } else if (parsedBody !== undefined) {
        const approxSize = Buffer.byteLength(JSON.stringify(parsedBody), "utf8");
        if (approxSize > maxBodyBytes) {
          finish(errorResponse(413, "PAYLOAD_TOO_LARGE", "Dữ liệu gửi lên vượt giới hạn cho phép.", requestId));
          return;
        }
      }

      // RTDN push endpoint uses its own Pub/Sub push authentication verifier (fail-closed).
      if (method === "POST" && path === "/v1/rtdn") {
        const rtdnOk = await deps.rtdnVerifier.verifyPushRequest(headers);
        if (!rtdnOk) {
          finish(errorResponse(401, "INVALID_RTDN_AUTH", "Xác thực sự kiện RTDN thất bại.", requestId));
          return;
        }
      }

      // Parse Firebase Bearer ID token when present; fail closed on invalid token.
      let auth: AuthContext | null = null;
      const authHeader = headers["authorization"];
      if (authHeader) {
        if (!authHeader.startsWith("Bearer ")) {
          finish(errorResponse(401, "INVALID_AUTH_HEADER", "Tiêu đề xác thực không hợp lệ.", requestId));
          return;
        }
        const token = authHeader.slice("Bearer ".length).trim();
        if (!token) {
          finish(errorResponse(401, "INVALID_AUTH_HEADER", "Thiếu mã xác thực.", requestId));
          return;
        }
        auth = await deps.authVerifier.verifyBearerToken(token, path.startsWith("/v1/admin/"));
        if (!auth) {
          finish(errorResponse(401, "INVALID_TOKEN", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.", requestId));
          return;
        }
      }

      if (req.signal?.aborted) return;
      const apiRes = await router({
        method,
        path,
        query: new URLSearchParams((req.url || "/").slice(path.length + 1)),
        headers,
        body: parsedBody,
        auth,
        requestId,
      });
      finish(apiRes);
    } catch (error) {
      if (error instanceof AccountDeletionRequestedError) {
        finish(errorResponse(403, "ACCOUNT_DELETION_REQUESTED", "Tài khoản đã được yêu cầu xóa.", requestId));
        return;
      }
      if (error instanceof AuthServiceUnavailableError) {
        finish(
          errorResponse(
            503,
            "AUTH_SERVICE_UNAVAILABLE",
            "Dịch vụ xác thực tạm thời không khả dụng. Vui lòng thử lại sau.",
            requestId,
            true,
          ),
          error.name,
        );
        return;
      }
      // Never leak stack traces or internal exception messages to clients.
      const errorName = error instanceof Error ? error.name : "UnknownError";
      finish(errorResponse(500, "INTERNAL_ERROR", "Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau.", requestId, true), errorName);
    }
  };
}
