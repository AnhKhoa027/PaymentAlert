import { createHash, randomUUID } from "node:crypto";
import {
  REAUTH_MAX_AGE_SECONDS,
  TRIAL_DURATION_MS,
  resolveEffectiveEntitlement,
} from "./entitlement.js";
import type {
  AdminRole,
  ApiRequest,
  ApiResponse,
  BackendStore,
  ParserStatus,
  PurchaseVerifier,
} from "./types.js";
import {
  SUPPORTED_CATEGORIES,
  containsSensitiveBankingData,
  errorResponse,
  hashPurchaseToken,
  isNonEmptyString,
  isVersionLabel,
} from "./validation.js";

export interface RouterDependencies {
  store: BackendStore;
  purchaseVerifier: PurchaseVerifier;
  expectedPackageName: string;
  allowedProductIds: ReadonlySet<string>;
  nowProvider?: () => number;
}

const VALID_PARSER_STATUSES: ReadonlySet<ParserStatus> = new Set([
  "EXPERIMENTAL",
  "VERIFIED",
  "TEMPORARILY_UNSUPPORTED",
  "DISABLED",
]);

function requireAuth(req: ApiRequest): ApiResponse | null {
  if (!req.auth || !req.auth.uid) {
    return errorResponse(401, "UNAUTHENTICATED", "Vui lòng đăng nhập để thực hiện thao tác này.", req.requestId);
  }
  return null;
}

function requireRole(req: ApiRequest, allowed: readonly AdminRole[]): ApiResponse | null {
  const authErr = requireAuth(req);
  if (authErr) return authErr;
  if (!req.auth?.role || !allowed.includes(req.auth.role)) {
    return errorResponse(403, "FORBIDDEN", "Bạn không có quyền thực hiện thao tác quản trị này.", req.requestId);
  }
  return null;
}

export function createApiRouter(deps: RouterDependencies) {
  const nowMs = deps.nowProvider ?? (() => Date.now());

  return async function handle(req: ApiRequest): Promise<ApiResponse> {
    const method = req.method.toUpperCase();
    const path = req.path.split("?")[0] ?? "/";

    // Public configuration (non-sensitive)
    if (method === "GET" && path === "/v1/config") {
      const cfg = await deps.store.getPublicConfig();
      return { status: 200, body: { ...cfg, serverTimeMs: nowMs() } };
    }

    // Current user entitlement
    if (method === "GET" && path === "/v1/entitlement") {
      const authErr = requireAuth(req);
      if (authErr) return authErr;
      const uid = req.auth!.uid;
      const [ent, trial] = await Promise.all([
        deps.store.getEntitlement(uid),
        deps.store.getTrial(uid),
      ]);
      const t = nowMs();
      const effective = resolveEffectiveEntitlement(ent, t, trial !== null);
      return {
        status: 200,
        body: {
          ...effective,
          uid,
          serverTimeMs: t,
        },
      };
    }

    // Explicit 7-day trial activation (once per account, server timestamp, idempotent)
    if (method === "POST" && path === "/v1/trial/activate") {
      const authErr = requireAuth(req);
      if (authErr) return authErr;
      const uid = req.auth!.uid;
      const t = nowMs();

      const { trial, entitlement, alreadyActivated, granted } = await deps.store.activateTrial({
        uid,
        activatedAtMs: t,
        expiresAtMs: t + TRIAL_DURATION_MS,
        source: "user_explicit_activation",
      });
      return {
        status: !alreadyActivated && granted ? 201 : 200,
        body: { alreadyActivated, trial, entitlement, serverTimeMs: t },
      };
    }

    // Server-side Google Play subscription verification
    if (method === "POST" && path === "/v1/purchases/verify") {
      const authErr = requireAuth(req);
      if (authErr) return authErr;
      const uid = req.auth!.uid;
      const body = (req.body ?? {}) as Record<string, unknown>;
      const purchaseToken = body.purchaseToken;
      const productId = body.productId;
      const packageName = body.packageName;

      if (!isNonEmptyString(purchaseToken, 10, 2048)) {
        return errorResponse(400, "INVALID_PURCHASE_TOKEN", "Mã giao dịch mua không hợp lệ.", req.requestId);
      }
      if (!isNonEmptyString(productId, 3, 128) || !deps.allowedProductIds.has(productId)) {
        return errorResponse(400, "INVALID_PRODUCT_ID", "Gói thuê bao không được hỗ trợ.", req.requestId);
      }
      if (!isNonEmptyString(packageName, 3, 255) || packageName !== deps.expectedPackageName) {
        return errorResponse(400, "INVALID_PACKAGE_NAME", "Tên gói ứng dụng không khớp.", req.requestId);
      }

      const tokenHash = hashPurchaseToken(purchaseToken);
      const existingPurchase = await deps.store.getPurchase(tokenHash);
      if (existingPurchase && existingPurchase.uid !== uid) {
        return errorResponse(409, "TOKEN_ALREADY_BOUND", "Giao dịch mua này đã gắn với tài khoản khác.", req.requestId);
      }

      const verified = await deps.purchaseVerifier.verifySubscription({
        purchaseToken,
        productId,
        packageName,
        expectedAccountId: createHash("sha256").update(uid).digest("hex"),
      });

      if (!verified.valid || verified.packageName !== deps.expectedPackageName || verified.productId !== productId) {
        return errorResponse(402, "PURCHASE_VERIFICATION_FAILED", "Không thể xác minh giao dịch mua trên Google Play.", req.requestId, true);
      }

      const t = nowMs();
      const { outcome, entitlement } = await deps.store.applyPurchaseEvent({
        purchaseTokenHash: tokenHash,
        uid,
        productId: verified.productId,
        packageName: verified.packageName,
        state: verified.state,
        validUntilMs: verified.validUntilMs,
        acknowledged: verified.acknowledged,
        lastEventTimeMs: verified.eventTimeMs,
        updatedAtMs: t,
      }, verified.autoRenewing);
      if (outcome === "conflict") {
        return errorResponse(409, "TOKEN_ALREADY_BOUND", "Giao dịch mua này đã gắn với tài khoản khác.", req.requestId);
      }

      return {
        status: 200,
        body: {
          verified: true,
          entitlement: resolveEffectiveEntitlement(entitlement, t, true),
          serverTimeMs: t,
        },
      };
    }

    // Google Play RTDN event handler (idempotent + out-of-order safe)
    if (method === "POST" && path === "/v1/rtdn") {
      const body = (req.body ?? {}) as Record<string, unknown>;
      const purchaseToken = body.purchaseToken;
      const packageName = body.packageName;
      const eventTimeMs = body.eventTimeMs;

      if (!isNonEmptyString(purchaseToken, 10, 2048) || packageName !== deps.expectedPackageName ||
          typeof eventTimeMs !== "number" || !Number.isSafeInteger(eventTimeMs) || eventTimeMs <= 0) {
        return errorResponse(400, "INVALID_RTDN_EVENT", "Sự kiện RTDN không hợp lệ.", req.requestId);
      }

      const tokenHash = hashPurchaseToken(purchaseToken);
      const purchase = await deps.store.getPurchase(tokenHash);
      if (!purchase) {
        // Acknowledge unknown token safely without creating fake entitlements.
        return { status: 200, body: { ignored: true, reason: "unknown_purchase" } };
      }

      if (!deps.allowedProductIds.has(purchase.productId) ||
          (body.productId !== undefined && body.productId !== purchase.productId)) {
        return errorResponse(400, "INVALID_RTDN_PRODUCT", "Gói thuê bao của sự kiện không hợp lệ.", req.requestId);
      }
      if (eventTimeMs <= purchase.lastEventTimeMs) {
        return { status: 200, body: { ignored: true, reason: "out_of_order_event" } };
      }

      const verified = await deps.purchaseVerifier.verifySubscription({
        purchaseToken,
        productId: purchase.productId,
        packageName,
      });
      if (!verified.valid || verified.packageName !== packageName || verified.productId !== purchase.productId) {
        return { status: 200, body: { ignored: true, reason: "verification_rejected" } };
      }

      const t = nowMs();
      const state = body.notificationType === 12 && verified.state === "SUBSCRIPTION_EXPIRED"
        ? "SUBSCRIPTION_REVOKED" : verified.state;
      const { outcome } = await deps.store.applyPurchaseEvent({
        ...purchase,
        state,
        validUntilMs: verified.validUntilMs,
        acknowledged: verified.acknowledged,
        lastEventTimeMs: eventTimeMs,
        updatedAtMs: t,
      }, verified.autoRenewing);
      if (outcome !== "applied") {
        return { status: 200, body: { ignored: true, reason: "out_of_order_event" } };
      }

      return { status: 200, body: { updated: true, state } };
    }

    // Customer support submission (rejects sensitive banking payloads)
    if (method === "POST" && path === "/v1/support") {
      const authErr = requireAuth(req);
      if (authErr) return authErr;
      const body = (req.body ?? {}) as Record<string, unknown>;
      const category = typeof body.category === "string" ? body.category.trim() : "";
      const message = typeof body.message === "string" ? body.message.trim() : "";
      if (body.appVersion !== undefined && !isVersionLabel(body.appVersion)) {
        return errorResponse(400, "INVALID_APP_VERSION", "Phiên bản ứng dụng không hợp lệ.", req.requestId);
      }
      const appVersion = body.appVersion?.trim() ?? "unknown";
      if (body.diagnosticConsent !== undefined && typeof body.diagnosticConsent !== "boolean") {
        return errorResponse(400, "INVALID_DIAGNOSTIC_CONSENT", "Đồng ý gửi chẩn đoán phải là giá trị boolean.", req.requestId);
      }
      const diagnosticConsent = body.diagnosticConsent === true;

      if (!SUPPORTED_CATEGORIES.has(category)) {
        return errorResponse(400, "INVALID_CATEGORY", "Danh mục hỗ trợ không hợp lệ.", req.requestId);
      }
      if (!isNonEmptyString(message, 5, 2000)) {
        return errorResponse(400, "INVALID_MESSAGE", "Nội dung yêu cầu cần từ 5 đến 2000 ký tự.", req.requestId);
      }
      if (containsSensitiveBankingData(message)) {
        return errorResponse(
          400,
          "SENSITIVE_DATA_REJECTED",
          "Vui lòng không gửi OTP, mật khẩu hoặc nội dung thông báo chuyển khoản thô.",
          req.requestId,
        );
      }

      const ticketId = randomUUID();
      await deps.store.createSupportTicket({
        ticketId,
        uid: req.auth!.uid,
        category,
        message,
        appVersion,
        diagnosticConsent,
        status: "OPEN",
        createdAtMs: nowMs(),
      });
      return { status: 201, body: { ticketId, status: "OPEN" } };
    }

    // Account deletion request (requires recent authentication, idempotent)
    if (method === "POST" && path === "/v1/account/deletion-requests") {
      const authErr = requireAuth(req);
      if (authErr) return authErr;
      const requestedAtMs = nowMs();
      const nowSec = Math.floor(requestedAtMs / 1000);
      const authTimeSeconds = req.auth!.authTimeSeconds;
      if (!Number.isSafeInteger(authTimeSeconds) || authTimeSeconds < 1 || authTimeSeconds > nowSec ||
          nowSec - authTimeSeconds > REAUTH_MAX_AGE_SECONDS) {
        return errorResponse(
          401,
          "REAUTH_REQUIRED",
          "Vui lòng đăng nhập lại gần đây trước khi gửi yêu cầu xóa tài khoản.",
          req.requestId,
        );
      }

      const created = await deps.store.saveDeletionRequestIfAbsent({
        uid: req.auth!.uid,
        requestedAtMs,
        reauthenticatedAtSec: authTimeSeconds,
        status: "PENDING",
      });
      return { status: 202, body: created };
    }

    // Admin overview (NO banking transactions exposed)
    if (method === "GET" && path === "/v1/admin/overview") {
      const roleErr = requireRole(req, ["super_admin", "product_admin", "readonly_analyst"]);
      if (roleErr) return roleErr;
      const overview = await deps.store.getOverviewStats();
      return { status: 200, body: { ...overview, bankingTransactionsAccessible: false } };
    }

    // Admin support tickets
    if (method === "GET" && path === "/v1/admin/support") {
      const roleErr = requireRole(req, ["super_admin", "support_admin"]);
      if (roleErr) return roleErr;
      const items = await deps.store.listSupportTickets();
      return { status: 200, body: { items } };
    }

    const ticketMatch = /^\/v1\/admin\/support\/([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})$/.exec(path);
    if (method === "PATCH" && ticketMatch) {
      const roleErr = requireRole(req, ["super_admin", "support_admin"]);
      if (roleErr) return roleErr;
      const body = (req.body ?? {}) as Record<string, unknown>;
      const status = body.status;
      if (status !== "OPEN" && status !== "IN_REVIEW" && status !== "CLOSED") {
        return errorResponse(400, "INVALID_SUPPORT_STATUS", "Trạng thái yêu cầu hỗ trợ không hợp lệ.", req.requestId);
      }
      const reason = typeof body.reason === "string" ? body.reason.trim() : "";
      if (!isNonEmptyString(reason, 5, 300)) {
        return errorResponse(400, "REASON_REQUIRED", "Lý do cập nhật cần từ 5 đến 300 ký tự.", req.requestId);
      }
      if (containsSensitiveBankingData(reason)) {
        return errorResponse(400, "SENSITIVE_DATA_REJECTED", "Vui lòng bỏ thông tin ngân hàng nhạy cảm khỏi lý do.", req.requestId);
      }
      const updated = await deps.store.updateSupportStatus(status, {
        eventId: randomUUID(),
        actorUid: req.auth!.uid,
        actorRole: req.auth!.role!,
        action: "UPDATE_SUPPORT_STATUS",
        targetType: "support",
        targetId: ticketMatch[1]!,
        reason,
        createdAtMs: nowMs(),
      });
      if (!updated) {
        return errorResponse(404, "TICKET_NOT_FOUND", "Không tìm thấy yêu cầu hỗ trợ.", req.requestId);
      }
      return { status: 200, body: updated };
    }

    // Admin audit logs
    if (method === "GET" && path === "/v1/admin/audit") {
      const roleErr = requireRole(req, ["super_admin", "readonly_analyst"]);
      if (roleErr) return roleErr;
      const items = await deps.store.listAuditEvents();
      return { status: 200, body: { items } };
    }

    // Admin bank metadata update (requires reason + writes append-only audit event)
    const bankMatch = /^\/v1\/admin\/banks\/([a-z0-9_]+)$/.exec(path);
    if (method === "PATCH" && bankMatch) {
      const roleErr = requireRole(req, ["super_admin", "product_admin"]);
      if (roleErr) return roleErr;
      const bankId = bankMatch[1]!;
      const body = (req.body ?? {}) as Record<string, unknown>;
      const reason = typeof body.reason === "string" ? body.reason.trim() : "";
      if (!isNonEmptyString(reason, 5, 300)) {
        return errorResponse(400, "REASON_REQUIRED", "Bắt buộc nhập lý do thay đổi để ghi nhật ký audit.", req.requestId);
      }
      if (containsSensitiveBankingData(reason)) {
        return errorResponse(400, "SENSITIVE_DATA_REJECTED", "Vui lòng bỏ thông tin ngân hàng nhạy cảm khỏi lý do thay đổi.", req.requestId);
      }

      const patch: { status?: ParserStatus; parserVersion?: string } = {};
      if (body.status !== undefined) {
        if (body.status === "VERIFIED") {
          return errorResponse(400, "BANK_VERIFICATION_REQUIRED", "Chỉ xác minh ngân hàng sau khi kiểm tra mẫu thông báo và chữ ký ứng dụng.", req.requestId);
        }
        if (typeof body.status !== "string" || !VALID_PARSER_STATUSES.has(body.status as ParserStatus)) {
          return errorResponse(400, "INVALID_PARSER_STATUS", "Trạng thái parser không hợp lệ.", req.requestId);
        }
        patch.status = body.status as ParserStatus;
      }
      if (body.parserVersion !== undefined) {
        if (!isVersionLabel(body.parserVersion)) {
          return errorResponse(400, "INVALID_PARSER_VERSION", "Phiên bản parser không hợp lệ.", req.requestId);
        }
        patch.parserVersion = body.parserVersion.trim();
      }

      const t = nowMs();
      const updated = await deps.store.updateBankMetadata(patch, {
        eventId: randomUUID(),
        actorUid: req.auth!.uid,
        actorRole: req.auth!.role!,
        action: "UPDATE_BANK_METADATA",
        targetType: "bank",
        targetId: bankId,
        reason,
        createdAtMs: t,
      });
      if (!updated) {
        return errorResponse(404, "BANK_NOT_FOUND", "Không tìm thấy ngân hàng.", req.requestId);
      }

      return { status: 200, body: updated };
    }

    return errorResponse(404, "NOT_FOUND", "Đường dẫn API không tồn tại.", req.requestId);
  };
}
