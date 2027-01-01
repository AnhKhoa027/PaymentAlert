import { createHash, randomUUID } from "node:crypto";
import {
  REAUTH_MAX_AGE_SECONDS,
  TRIAL_DURATION_MS,
  grantsPaidAccess,
  resolveEffectiveEntitlement,
  shouldProcessRtdn,
} from "./entitlement.js";
import type {
  AdminRole,
  AdminAuditEvent,
  AdminCollection,
  AdminIdentityDirectory,
  AdminPageQuery,
  AdminRecord,
  ApiRequest,
  ApiResponse,
  BackendStore,
  ParserStatus,
  PublicConfig,
  PurchaseVerifier,
  VerifiedPurchaseResult,
  SupportTicket,
} from "./types.js";
import { AccountDeletionRequestedError } from "./types.js";
import {
  ADMIN_REASONS,
  SUPPORT_TOPICS,
  containsSensitiveBankingData,
  errorResponse,
  hashPurchaseToken,
  isNonEmptyString,
  isVersionLabel,
} from "./validation.js";

export interface RouterCapabilities {
  privilegedWrites?: boolean;
  accountDeletionQueue?: boolean;
  playEvents?: boolean;
}

export interface RouterDependencies {
  store: BackendStore;
  purchaseVerifier: PurchaseVerifier;
  expectedPackageName: string;
  allowedProductIds: ReadonlySet<string>;
  nowProvider?: () => number;
  devTestUids?: ReadonlySet<string>;
  capabilities?: RouterCapabilities;
  environment?: string;
  readiness?: () => Promise<boolean>;
  adminIdentities?: AdminIdentityDirectory;
}

function capabilityUnavailable(requestId: string, message: string): ApiResponse {
  return errorResponse(503, "CAPABILITY_UNAVAILABLE", message, requestId, false);
}

const VALID_PARSER_STATUSES: ReadonlySet<ParserStatus> = new Set([
  "EXPERIMENTAL",
  "VERIFIED",
  "TEMPORARILY_UNSUPPORTED",
  "DISABLED",
]);
const ADMIN_ROLES: readonly AdminRole[] = ["super_admin", "support_admin", "product_admin", "readonly_analyst"];
const DASHBOARD_ROLES: readonly AdminRole[] = ["super_admin", "product_admin", "readonly_analyst"];
const SUPPORT_ROLES: readonly AdminRole[] = ["super_admin", "support_admin"];
const AUDIT_ACTIONS = new Set(["UPDATE_BANK_METADATA", "UPDATE_SUPPORT_STATUS"]);
const AUDIT_RESULTS = new Set<unknown>(["SUCCEEDED", "FAILED"]);
const AUDIT_IDENTIFIER = /^[A-Za-z0-9_-]{1,128}$/;
const SUPPORT_STATES = new Set<unknown>(["OPEN", "IN_REVIEW", "CLOSED"]);
const DELETION_STATES = new Set<unknown>(["PENDING", "PROCESSING", "COMPLETED"]);
const ENTITLEMENT_STATES = new Set<unknown>([
  "TRIAL_ELIGIBLE", "TRIAL_ACTIVE", "TRIAL_EXPIRED", "SUBSCRIPTION_PENDING", "SUBSCRIPTION_ACTIVE",
  "SUBSCRIPTION_GRACE_PERIOD", "SUBSCRIPTION_ON_HOLD", "SUBSCRIPTION_CANCELED", "SUBSCRIPTION_EXPIRED",
  "SUBSCRIPTION_REVOKED", "ENTITLEMENT_UNKNOWN",
]);
const ACCOUNT_FILTERS = {
  accountStatus: new Set<unknown>(["ACTIVE", "DISABLED"]),
  trialStatus: new Set<unknown>(["NONE", "ACTIVE", "EXPIRED"]),
  entitlementState: ENTITLEMENT_STATES,
  deletionStatus: new Set<unknown>(["NONE", ...DELETION_STATES]),
};
const ACCOUNT_FILTER_KEYS = Object.keys(ACCOUNT_FILTERS) as (keyof typeof ACCOUNT_FILTERS)[];
const ACCOUNT_SCAN_LIMIT = 100;
const SUPPORT_VERSION = /^\d{1,3}\.\d{1,3}\.\d{1,3}$/;

function safeTimestamp(value: unknown) {
  return typeof value === "number" && Number.isSafeInteger(value) && value >= 0 && value <= 8.64e15 ? value : null;
}

function publicFeatureFlags(config: PublicConfig) {
  return Object.fromEntries(["safeTestMode", "orderAmountMatching"].flatMap(key => {
    const value = config.featureFlags?.[key];
    return typeof value === "boolean" ? [[key, value]] : [];
  }));
}

function isDocumentId(value: string) {
  return value.trim().length > 0 && Buffer.byteLength(value, "utf8") <= 512 &&
    !/[\/\u0000-\u001f\u007f]/.test(value) && value !== "." && value !== ".." && !/^__.*__$/.test(value);
}

function readAccountQuery(req: ApiRequest, search: boolean) {
  const params = req.query ?? new URLSearchParams(req.path.split("?")[1]);
  if ([...params.keys()].some(key => params.getAll(key).length !== 1 ||
      !(Object.hasOwn(ACCOUNT_FILTERS, key) || key === "from" || key === "to" ||
        (!search && (key === "limit" || key === "cursor"))))) return null;

  const filters = ACCOUNT_FILTER_KEYS.map(key => [key, params.get(key)] as const);
  if (filters.some(([key, value]) => value !== null && !ACCOUNT_FILTERS[key].has(value))) return null;
  const from = params.get("from");
  const to = params.get("to");
  const limit = params.get("limit") ?? "25";
  if ([from, to].some(value => value !== null && !/^\d{1,15}$/.test(value)) ||
      (from !== null && to !== null && Number(from) >= Number(to)) ||
      !/^(?:[1-9][0-9]?|100)$/.test(limit)) return null;

  const scope = JSON.stringify(["accounts", filters, from, to]);
  const cursor = params.get("cursor");
  let after: string | undefined;
  if (cursor !== null) {
    if (!/^[A-Za-z0-9_-]{1,1300}$/.test(cursor)) return null;
    const decoded = Buffer.from(cursor, "base64url").toString("utf8");
    if (!decoded.startsWith(scope) || !isDocumentId(decoded.slice(scope.length))) return null;
    after = decoded.slice(scope.length);
  }
  return {
    filters, from: from === null ? null : Number(from), to: to === null ? null : Number(to),
    size: Number(limit), after, cursorFor: (uid: string) => Buffer.from(scope + uid).toString("base64url"),
  };
}

async function adminPage<T>(req: ApiRequest, collection: AdminCollection, map: (row: AdminRecord) => T, store: BackendStore,
  auditMatch?: (row: T, filters: { result: string | null; actor: string | null; target: string | null }) => boolean) {
  const params = req.query ?? new URLSearchParams(req.path.split("?")[1]);
  const filterKey = collection === "adminAudit" ? "action" :
    collection === "support" || collection === "deletionRequests" ? "status" : "";
  const filters = collection === "adminAudit" ? AUDIT_ACTIONS : collection === "support"
    ? new Set(["OPEN", "IN_REVIEW", "CLOSED"]) : new Set(["PENDING", "PROCESSING", "COMPLETED"]);
  const filter = filterKey ? params.get(filterKey) : null;
  const limit = params.get("limit") ?? "25";
  const cursor = params.get("cursor");
  const fromValue = params.get("from");
  const toValue = params.get("to");
  const from = fromValue === null ? undefined : Number(fromValue);
  const to = toValue === null ? undefined : Number(toValue);
  const timeFilter = collection === "adminAudit";
  // Firestore orderBy excludes missing timestamps. For unbounded dates use document IDs, including legacy rows.
  const chronological = collection === "support" || (timeFilter && (from !== undefined || to !== undefined));
  const result = params.get("result");
  const actor = params.get("actor");
  const target = params.get("target");
  if (timeFilter && (actor !== null || target !== null) && req.auth?.role !== "super_admin") {
    return errorResponse(403, "FORBIDDEN", "Bạn không có quyền lọc theo định danh audit.", req.requestId);
  }
  const validTime = (value: string | null) => value === null || /^\d{1,15}$/.test(value);
  const prefix = JSON.stringify(timeFilter ? [collection, filter, from, to, result, actor, target] : [collection, filter, from, to]);
  let after: string | undefined;
  let afterTime: number | undefined;
  const valid = [...params.keys()].every(key => (key === filterKey || key === "limit" || key === "cursor" ||
    (timeFilter && ["from", "to", "result", "actor", "target"].includes(key))) &&
    params.getAll(key).length === 1);
  if (cursor && /^[A-Za-z0-9_-]{1,1200}$/.test(cursor)) {
    const decoded = Buffer.from(cursor, "base64url").toString("utf8");
    if (decoded.startsWith(prefix)) {
      const data = /^((?:\d+(?:\.\d+)?(?:e[-+]?\d+)?)?):(.+)$/s.exec(decoded.slice(prefix.length));
      if (data?.[2] && isDocumentId(data[2]) && Boolean(data[1]) === chronological) {
        const time = Number(data[1]);
        if (Number.isFinite(time) && time <= 8.64e15 && (timeFilter || Number.isSafeInteger(time))) {
          after = data[2];
          afterTime = chronological ? time : undefined;
        }
      }
    }
  }
  if (!valid || !/^(?:[1-9][0-9]?|100)$/.test(limit) || (filter !== null && !filters.has(filter)) ||
      (result !== null && !AUDIT_RESULTS.has(result)) ||
      [actor, target].some(value => value !== null && !AUDIT_IDENTIFIER.test(value)) ||
      !validTime(fromValue) || !validTime(toValue) || (from !== undefined && to !== undefined && from >= to) ||
      (cursor !== null && !after)) {
    return errorResponse(400, "INVALID_ADMIN_QUERY", "Bộ lọc hoặc phân trang không hợp lệ.", req.requestId);
  }
  const size = Number(limit);
  const scan = auditMatch && (result !== null || actor !== null || target !== null);
  const scanLimit = scan ? 100 : size;
  const page: AdminPageQuery = { limit: scanLimit + 1, after, afterTime, chronological,
    from: timeFilter && chronological ? from ?? 0 : from, to: timeFilter && chronological ? to ?? 1e15 : to };
  if (filter && (filterKey === "action" || filterKey === "status")) page.filter = { field: filterKey, value: filter };
  const rows = await store.listAdminRecords(collection, page);
  const items: T[] = [];
  let index = 0;
  for (; index < Math.min(scanLimit, rows.length) && items.length < size; index++) {
    const row = rows[index]!;
    if (timeFilter && chronological && safeTimestamp(row.data.createdAtMs) === null) continue;
    const mapped = map(row);
    if (!scan || auditMatch(mapped, { result, actor, target })) items.push(mapped);
  }
  const last = rows[index - 1];
  const time = chronological ? last?.data.createdAtMs : "";
  return { status: 200, body: {
    items, nextCursor: last && rows.length > index && (!chronological ||
        (timeFilter ? Number.isFinite(time) : Number.isSafeInteger(time)))
      ? Buffer.from(`${prefix}${time}:${last.id}`).toString("base64url") : null,
  } };
}

function supportTicketResponse(ticket: SupportTicket) {
  const { ticketId, category, appVersion, status, createdAtMs } = ticket;
  const topic = SUPPORT_TOPICS.get(category);
  return { ticketId, category: topic ? category : "legacy", message: topic ?? "Yêu cầu hỗ trợ cũ",
    appVersion: topic && typeof appVersion === "string" && SUPPORT_VERSION.test(appVersion) ? appVersion : null,
    status: SUPPORT_STATES.has(status) ? status : null, createdAtMs: safeTimestamp(createdAtMs), updatedAtMs: safeTimestamp(ticket.updatedAtMs) };
}

function adminAuditResponse(event: AdminAuditEvent, showIdentifiers: boolean) {
  const { eventId, actorUid, actorRole, action, targetType, targetId, createdAtMs, reason } = event;
  const known = AUDIT_ACTIONS.has(action);
  const validTarget = known && (targetType === "bank" ? /^[a-z0-9_]{1,40}$/.test(targetId)
    : targetType === "support" && /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/.test(targetId));
  return { eventId, actorUid: showIdentifiers && typeof actorUid === "string" && AUDIT_IDENTIFIER.test(actorUid) ? actorUid : null,
    actorRole: ADMIN_ROLES.includes(actorRole) ? actorRole : null, action: known ? action : "LEGACY",
    targetType: validTarget ? targetType : null, targetId: showIdentifiers && validTarget ? targetId : null, createdAtMs: safeTimestamp(createdAtMs),
    result: known && AUDIT_RESULTS.has(event.result) ? event.result : null, reason: ADMIN_REASONS.has(reason) ? reason : null,
    correlationId: typeof event.correlationId === "string" && /^req_[0-9a-f-]{36}$/.test(event.correlationId) ? event.correlationId : null };
}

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
  const allowPrivilegedWrites = deps.capabilities?.privilegedWrites ?? true;
  const allowDeletionQueue = deps.capabilities?.accountDeletionQueue ?? true;
  const allowPlayEvents = allowPrivilegedWrites && (deps.capabilities?.playEvents ?? true);

  async function finishPlayAcknowledgement(purchaseToken: string, tokenHash: string, uid: string, verified: VerifiedPurchaseResult) {
    const verifier = deps.purchaseVerifier;
    if (!verifier.acknowledgeSubscription || !grantsPaidAccess(verified, nowMs())) return;
    const recorded = await deps.store.getPurchase(tokenHash);
    if (recorded?.uid !== uid || recorded.productId !== verified.productId || recorded.packageName !== verified.packageName ||
        recorded.supersededBy || recorded.acknowledged || !grantsPaidAccess(recorded, nowMs())) return;
    if (!verified.acknowledged) {
      await verifier.acknowledgeSubscription({ purchaseToken, productId: verified.productId, packageName: verified.packageName });
    }
    await deps.store.markPurchaseAcknowledged(tokenHash, uid);
  }

  function acknowledgementUnavailable(requestId: string) {
    return errorResponse(503, "PLAY_ACKNOWLEDGEMENT_UNAVAILABLE", "Google Play đang xử lý giao dịch. Vui lòng thử lại.", requestId, true);
  }

  async function readAdminAccount(uid: string) {
    try {
      const account = await deps.store.readAccount(uid);
      if (!account) return null;
      const { state, validUntilMs, revision, source } =
        resolveEffectiveEntitlement(account.entitlement, nowMs(), account.hasTrial);
      const history = await deps.store.listEntitlementChanges(uid);
      return {
        uid, createdAtMs: account.createdAtMs, hasTrial: account.hasTrial, state, validUntilMs, revision, source,
        trialStartedAtMs: account.trial?.activatedAtMs ?? null, trialExpiresAtMs: account.trial?.expiresAtMs ?? null,
        entitlementStartedAtMs: account.entitlement?.startedAtMs ??
          (source === "trial" ? account.trial?.activatedAtMs ?? null : null),
        entitlementUpdatedAtMs: account.entitlement?.updatedAtMs ?? null,
        history: history.filter(change => change.revision <= (revision ?? 0)).map(change => ({
          revision: change.revision, state: change.state, source: change.source,
          validUntilMs: change.validUntilMs, updatedAtMs: change.updatedAtMs,
        })),
      };
    } catch (error) {
      if (error instanceof AccountDeletionRequestedError) return null;
      throw error;
    }
  }

  async function summarizeAccount(row: AdminRecord, now: number) {
    const uid = row.id;
    const identity = await deps.adminIdentities?.byUid(uid);
    const accountStatus = identity ? identity.disabled ? "DISABLED" : "ACTIVE" : null;
    const base = { uid, createdAtMs: safeTimestamp(row.data.createdAtMs), accountStatus };
    try {
      const account = await deps.store.readAccount(uid);
      const expiry = safeTimestamp(account?.trial?.expiresAtMs);
      const start = safeTimestamp(account?.trial?.activatedAtMs);
      const trialStatus = !account ? null : !account.hasTrial ? "NONE"
        : expiry === null || start === null || start > now || expiry <= start ? null
          : expiry > now ? "ACTIVE" : "EXPIRED";
      const effective = account && resolveEffectiveEntitlement(account.entitlement, now, account.hasTrial);
      const validExpiry = effective && (effective.validUntilMs === null || safeTimestamp(effective.validUntilMs) !== null);
      const entitlementState = validExpiry && ENTITLEMENT_STATES.has(effective.state) ? effective.state : null;
      return { ...base, trialStatus, entitlementState, deletionStatus: account ? "NONE" : null };
    } catch (error) {
      if (!(error instanceof AccountDeletionRequestedError)) throw error;
      const deletion = await deps.store.getDeletionRequest(uid);
      return { ...base, trialStatus: null, entitlementState: null,
        deletionStatus: deletion && DELETION_STATES.has(deletion.status) ? deletion.status : null };
    }
  }

  async function listAccounts(req: ApiRequest, search: boolean): Promise<ApiResponse> {
    const query = readAccountQuery(req, search);
    if (!query) return errorResponse(400, "INVALID_ADMIN_QUERY", "Bộ lọc hoặc phân trang không hợp lệ.", req.requestId);
    const { filters, from, to, size, after, cursorFor } = query;
    const now = nowMs();
    async function matchingAccount(record: AdminRecord) {
      const created = safeTimestamp(record.data.createdAtMs);
      if ((from !== null && (created === null || created < from)) ||
          (to !== null && (created === null || created >= to))) return null;
      const summary = await summarizeAccount(record, now);
      return filters.every(([key, value]) => value === null || value === summary[key]) ? summary : null;
    }

    if (search) {
      const fields = req.body as Record<string, unknown> | undefined;
      if (!fields || typeof fields !== "object" || Array.isArray(fields) || Object.keys(fields).length !== 1) {
        return errorResponse(400, "INVALID_ACCOUNT_SEARCH", "Nhập một email hoặc UID.", req.requestId);
      }
      let uid: string | undefined;
      if (typeof fields.email === "string" && fields.email.length <= 254 && /^[^\s@\p{Cc}]+@[^\s@\p{Cc}]+\.[^\s@\p{Cc}]+$/u.test(fields.email)) {
        if (!deps.adminIdentities) return capabilityUnavailable(req.requestId, "Chưa thể tra cứu email.");
        uid = (await deps.adminIdentities.byEmail(fields.email))?.uid;
      } else if (typeof fields.uid === "string" && fields.uid.length <= 128 && isDocumentId(fields.uid)) {
        uid = fields.uid;
      } else {
        return errorResponse(400, "INVALID_ACCOUNT_SEARCH", "Email hoặc UID không hợp lệ.", req.requestId);
      }
      const record = uid && isDocumentId(uid) ? await deps.store.getAdminUser(uid) : null;
      const item = record ? await matchingAccount(record) : null;
      return { status: 200, body: { items: item ? [item] : [], nextCursor: null } };
    }

    const items: NonNullable<Awaited<ReturnType<typeof matchingAccount>>>[] = [];
    const scanLimit = filters.some(([, value]) => value !== null) || from !== null || to !== null ? ACCOUNT_SCAN_LIMIT : size;
    const records = await deps.store.listAdminRecords("users", { limit: scanLimit + 1, after, chronological: false });
    for (let offset = 0; offset < Math.min(scanLimit, records.length); offset += 10) {
      const batch = records.slice(offset, Math.min(offset + 10, scanLimit));
      const matches = await Promise.all(batch.map(matchingAccount));
      for (const [index, match] of matches.entries()) {
        if (!match) continue;
        items.push(match);
        if (items.length === size) {
          const nextCursor = records.length > offset + index + 1 ? cursorFor(match.uid) : null;
          return { status: 200, body: { items, nextCursor } };
        }
      }
    }
    const nextCursor = records.length > scanLimit ? cursorFor(records[scanLimit - 1]!.id) : null;
    return { status: 200, body: { items, nextCursor } };
  }

  return async function handle(req: ApiRequest): Promise<ApiResponse> {
    const method = req.method.toUpperCase();
    const path = req.path.split("?")[0] ?? "/";

    // Public configuration (non-sensitive)
    if (method === "GET" && path === "/v1/config") {
      const cfg = await deps.store.getPublicConfig();
      const { minSupportedVersionCode, latestVersionCode, trialDurationDays, offlineCacheMaxAgeSec, updatedAtMs } = cfg;
      const banks = cfg.banks.map(({ bankId, displayName, shortName, parserVersion, status, updatedAtMs }) =>
        ({ bankId, displayName, shortName, parserVersion, status, updatedAtMs }));
      return { status: 200, body: { minSupportedVersionCode, latestVersionCode, trialDurationDays, offlineCacheMaxAgeSec,
        updatedAtMs, banks, featureFlags: publicFeatureFlags(cfg), serverTimeMs: nowMs() } };
    }

    if (req.auth && !(method === "POST" && path === "/v1/account/deletion-requests") &&
        await deps.store.getDeletionRequest(req.auth.uid)) {
      return errorResponse(403, "ACCOUNT_DELETION_REQUESTED", "Tài khoản đã được yêu cầu xóa.", req.requestId);
    }

    if ((method === "GET" || method === "PUT") && path === "/v1/account") {
      const authErr = requireAuth(req);
      if (authErr) return authErr;
      const { uid } = req.auth!;
      const t = nowMs();
      const body = req.body as Record<string, unknown> | undefined;
      if (method === "PUT" && body !== undefined &&
          (body === null || typeof body !== "object" || Array.isArray(body) ||
           (body.autoTrial !== undefined && typeof body.autoTrial !== "boolean"))) {
        return errorResponse(400, "INVALID_REQUEST", "Yêu cầu đồng bộ không hợp lệ.", req.requestId);
      }
      const autoTrial = method === "PUT" && body?.autoTrial === true;
      if (autoTrial && !allowPrivilegedWrites) {
        return capabilityUnavailable(req.requestId, "Máy chủ chưa thể cấp quyền dùng thử.");
      }
      const account = await deps.store.readAccount(uid, method === "PUT" ? t : undefined, autoTrial);
      if (!account) {
        return errorResponse(404, "ACCOUNT_NOT_INITIALIZED", "Tài khoản chưa được khởi tạo.", req.requestId);
      }
      const serverTimeMs = nowMs();
      return {
        status: 200,
        body: {
          uid, createdAtMs: account.createdAtMs, serverTimeMs,
          entitlement: { ...resolveEffectiveEntitlement(account.entitlement, serverTimeMs, account.hasTrial), uid },
          trial: account.trial ? { activatedAtMs: account.trial.activatedAtMs, expiresAtMs: account.trial.expiresAtMs } : null,
        },
      };
    }

    // Current user entitlement
    if (method === "GET" && path === "/v1/entitlement") {
      const authErr = requireAuth(req);
      if (authErr) return authErr;
      const uid = req.auth!.uid;
      const { entitlement, hasTrial } = await deps.store.readEntitlement(uid);
      const t = nowMs();
      const effective = resolveEffectiveEntitlement(entitlement, t, hasTrial);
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
      if (!allowPrivilegedWrites) {
        return capabilityUnavailable(
          req.requestId,
          "Môi trường máy chủ hiện tại chưa được cấp quyền kích hoạt dùng thử.",
        );
      }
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
      if (!allowPlayEvents) {
        return capabilityUnavailable(
          req.requestId,
          "Môi trường máy chủ hiện tại chưa được cấp quyền xác minh thuê bao.",
        );
      }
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
      const { outcome } = await deps.store.applyPurchaseEvent({
        purchaseTokenHash: tokenHash,
        ...(verified.linkedPurchaseTokenHash && { linkedPurchaseTokenHash: verified.linkedPurchaseTokenHash }),
        uid,
        productId: verified.productId,
        packageName: verified.packageName,
        state: verified.state,
        validUntilMs: verified.validUntilMs,
        ...(verified.startedAtMs !== undefined && { startedAtMs: verified.startedAtMs }),
        acknowledged: verified.acknowledged,
        lastEventTimeMs: verified.eventTimeMs,
        eventSource: "verification",
        updatedAtMs: t,
      }, verified.autoRenewing);
      if (outcome === "conflict") {
        return errorResponse(409, "TOKEN_ALREADY_BOUND", "Giao dịch mua này đã gắn với tài khoản khác.", req.requestId);
      }
      if (outcome === "deleting") {
        return errorResponse(403, "ACCOUNT_DELETION_REQUESTED", "Tài khoản đã được yêu cầu xóa.", req.requestId);
      }
      try {
        await finishPlayAcknowledgement(purchaseToken, tokenHash, uid, verified);
      } catch {
        return acknowledgementUnavailable(req.requestId);
      }
      const latest = await deps.store.readEntitlement(uid);
      const serverTimeMs = nowMs();

      return {
        status: 200,
        body: {
          verified: true,
          entitlement: {
            ...resolveEffectiveEntitlement(latest.entitlement, serverTimeMs, latest.hasTrial),
            uid,
          },
          serverTimeMs,
        },
      };
    }

    // Google Play RTDN event handler (idempotent + out-of-order safe)
    if (method === "POST" && path === "/v1/rtdn") {
      if (!allowPlayEvents) {
        return capabilityUnavailable(
          req.requestId,
          "Môi trường máy chủ hiện tại chưa được cấp quyền xử lý sự kiện RTDN.",
        );
      }
      const body = (req.body ?? {}) as Record<string, unknown>;
      const purchaseToken = body.purchaseToken;
      const packageName = body.packageName;
      const eventTimeMs = body.eventTimeMs;
      const notificationType = body.notificationType;

      if (!isNonEmptyString(purchaseToken, 10, 2048) || packageName !== deps.expectedPackageName ||
          typeof eventTimeMs !== "number" || !Number.isSafeInteger(eventTimeMs) || eventTimeMs <= 0 ||
          (notificationType !== undefined && (typeof notificationType !== "number" ||
            !Number.isSafeInteger(notificationType) || notificationType <= 0))) {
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
      const retryAcknowledgement = deps.purchaseVerifier.acknowledgeSubscription && !purchase.acknowledged &&
        !purchase.supersededBy && grantsPaidAccess(purchase, nowMs());
      if (!shouldProcessRtdn(purchase, eventTimeMs, notificationType === 12) && !retryAcknowledgement) {
        return { status: 200, body: { ignored: true, reason: "out_of_order_event" } };
      }

      const verified = await deps.purchaseVerifier.verifySubscription({
        purchaseToken,
        productId: purchase.productId,
        packageName,
        expectedAccountId: createHash("sha256").update(purchase.uid).digest("hex"),
      });
      if (!verified.valid || verified.packageName !== packageName || verified.productId !== purchase.productId) {
        return { status: 200, body: { ignored: true, reason: "verification_rejected" } };
      }

      const t = nowMs();
      if (notificationType === 12 && verified.state !== "SUBSCRIPTION_EXPIRED" && verified.state !== "SUBSCRIPTION_REVOKED") {
        return errorResponse(503, "PLAY_REVOCATION_UNCONFIRMED", "Chưa thể xác minh trạng thái thu hồi.", req.requestId, true);
      }
      const state = notificationType === 12 && verified.state === "SUBSCRIPTION_EXPIRED"
        ? "SUBSCRIPTION_REVOKED" : verified.state;
      const { outcome } = await deps.store.applyPurchaseEvent({
        ...purchase,
        ...(verified.linkedPurchaseTokenHash && { linkedPurchaseTokenHash: verified.linkedPurchaseTokenHash }),
        state,
        validUntilMs: verified.validUntilMs,
        ...(verified.startedAtMs !== undefined && { startedAtMs: verified.startedAtMs }),
        acknowledged: verified.acknowledged,
        lastEventTimeMs: eventTimeMs,
        verifiedAtMs: verified.eventTimeMs,
        eventSource: "rtdn",
        updatedAtMs: t,
      }, verified.autoRenewing);
      if (outcome === "applied" || outcome === "stale") {
        try {
          await finishPlayAcknowledgement(purchaseToken, tokenHash, purchase.uid, verified);
        } catch {
          return acknowledgementUnavailable(req.requestId);
        }
      }
      if (outcome !== "applied") {
        const reason = outcome === "deleting" ? "account_deletion_requested" : "out_of_order_event";
        return { status: 200, body: { ignored: true, reason } };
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
      if (body.appVersion !== undefined &&
          (typeof body.appVersion !== "string" || !SUPPORT_VERSION.test(body.appVersion.trim()))) {
        return errorResponse(400, "INVALID_APP_VERSION", "Phiên bản ứng dụng không hợp lệ.", req.requestId);
      }
      const appVersion = body.appVersion?.trim() ?? "unknown";
      if (body.diagnosticConsent !== undefined && typeof body.diagnosticConsent !== "boolean") {
        return errorResponse(400, "INVALID_DIAGNOSTIC_CONSENT", "Đồng ý gửi chẩn đoán phải là giá trị boolean.", req.requestId);
      }
      const diagnosticConsent = body.diagnosticConsent === true;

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

      const topicLabel = SUPPORT_TOPICS.get(category);
      if (!topicLabel || message !== topicLabel) {
        return errorResponse(400, "INVALID_SUPPORT_TOPIC", "Vui lòng chọn một chủ đề hỗ trợ có sẵn.", req.requestId);
      }
      const key = req.headers["idempotency-key"];
      let ticketId = randomUUID() as string;
      if (key !== undefined) {
        if (!/^[A-Za-z0-9_-]{16,128}$/.test(key)) {
          return errorResponse(400, "INVALID_IDEMPOTENCY_KEY", "Mã gửi lại yêu cầu hỗ trợ không hợp lệ.", req.requestId);
        }
        const hash = createHash("sha256").update(JSON.stringify([req.auth!.uid, key])).digest("hex");
        ticketId = `${hash.slice(0, 8)}-${hash.slice(8, 12)}-${hash.slice(12, 16)}-${hash.slice(16, 20)}-${hash.slice(20, 32)}`;
      }
      const ticket = await deps.store.createSupportTicket({
        ticketId,
        uid: req.auth!.uid,
        category,
        message: topicLabel,
        appVersion,
        diagnosticConsent,
        status: "OPEN",
        createdAtMs: nowMs(),
      });
      if (ticket.uid !== req.auth!.uid || ticket.category !== category ||
          ticket.appVersion !== appVersion || ticket.diagnosticConsent !== diagnosticConsent) {
        return errorResponse(409, "IDEMPOTENCY_CONFLICT", "Mã này đã được dùng cho một yêu cầu hỗ trợ khác.", req.requestId);
      }
      return { status: 201, body: { ticketId: ticket.ticketId, status: ticket.status } };
    }

    if (method === "GET" && path === "/v1/admin/session") {
      const roleErr = requireRole(req, ADMIN_ROLES);
      if (roleErr) return roleErr;
      return { status: 200, body: { role: req.auth!.role! } };
    }

    // Account deletion request (requires recent authentication, idempotent)
    if (method === "POST" && path === "/v1/account/deletion-requests") {
      const authErr = requireAuth(req);
      if (authErr) return authErr;
      if (!allowDeletionQueue) {
        return capabilityUnavailable(
          req.requestId,
          "Môi trường máy chủ hiện tại chưa kích hoạt bộ xử lý xóa tài khoản.",
        );
      }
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
      const roleErr = requireRole(req, DASHBOARD_ROLES);
      if (roleErr) return roleErr;
      const [overview, config] = await Promise.all([deps.store.getOverviewStats(nowMs()), deps.store.getPublicConfig()]);
      return { status: 200, body: { ...overview,
        verifiedBanks: config.banks.filter(bank => bank.status === "VERIFIED").length,
        experimentalBanks: config.banks.filter(bank => bank.status === "EXPERIMENTAL").length,
        bankingTransactionsAccessible: false } };
    }

    if (method === "GET" && path === "/v1/admin/system") {
      const roleErr = requireRole(req, DASHBOARD_ROLES);
      if (roleErr) return roleErr;
      const config = await deps.store.getPublicConfig();
      return { status: 200, body: {
        apiVersion: "v1", environment: deps.environment ?? null, status: "AVAILABLE",
        ready: deps.readiness ? await deps.readiness() : null,
        firestore: "AVAILABLE",
        configurationUpdatedAtMs: config.updatedAtMs || null, minSupportedVersionCode: config.minSupportedVersionCode,
        latestVersionCode: config.latestVersionCode, featureFlags: publicFeatureFlags(config),
        capabilities: { accountDeletionQueue: allowDeletionQueue, privilegedWrites: allowPrivilegedWrites, playEvents: allowPlayEvents },
      } };
    }

    if (method === "POST" && path === "/v1/admin/accounts/search") {
      const roleErr = requireRole(req, ["super_admin"]);
      if (roleErr) return roleErr;
      return listAccounts(req, true);
    }

    if (method === "GET" && path === "/v1/admin/accounts") {
      const roleErr = requireRole(req, ["super_admin"]);
      if (roleErr) return roleErr;
      return listAccounts(req, false);
    }

    if (method === "GET" && path.startsWith("/v1/admin/accounts/")) {
      const roleErr = requireRole(req, ["super_admin"]);
      if (roleErr) return roleErr;
      let uid: string;
      try { uid = decodeURIComponent(path.slice("/v1/admin/accounts/".length)); }
      catch { uid = ""; }
      if (!isDocumentId(uid)) return errorResponse(400, "INVALID_UID", "UID không hợp lệ.", req.requestId);
      const deletion = await deps.store.getDeletionRequest(uid);
      const account = deletion ? null : await readAdminAccount(uid);
      const identity = account ? await deps.adminIdentities?.byUid(uid) : null;
      return account || deletion ? { status: 200, body: { uid, account, deletionStatus: deletion?.status ?? null,
        identity: identity ?? null } }
        : errorResponse(404, "ACCOUNT_NOT_INITIALIZED", "Tài khoản chưa được khởi tạo.", req.requestId);
    }

    if (method === "GET" && path === "/v1/admin/deletion-requests") {
      const roleErr = requireRole(req, ["super_admin"]);
      if (roleErr) return roleErr;
      return adminPage(req, "deletionRequests", ({ id, data }) => ({
        uid: id, status: DELETION_STATES.has(data.status) ? data.status : null,
        requestedAtMs: safeTimestamp(data.requestedAtMs), lastErrorAtMs: safeTimestamp(data.lastErrorAtMs),
      }), deps.store);
    }

    if (method === "GET" && path === "/v1/admin/test-accounts" && deps.devTestUids?.size) {
      const roleErr = requireRole(req, ["super_admin"]);
      if (roleErr) return roleErr;
      const accounts = await Promise.all([...deps.devTestUids].map(readAdminAccount));
      return { status: 200, body: { items: accounts.filter(account => account !== null) } };
    }

    // Admin support tickets
    if (method === "GET" && path === "/v1/admin/support") {
      const roleErr = requireRole(req, SUPPORT_ROLES);
      if (roleErr) return roleErr;
      return adminPage(req, "support", row => supportTicketResponse({ ...row.data, ticketId: row.id } as SupportTicket), deps.store);
    }

    const ticketMatch = /^\/v1\/admin\/support\/([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})$/.exec(path);
    if (method === "GET" && ticketMatch) {
      const roleErr = requireRole(req, ["super_admin", "support_admin"]);
      if (roleErr) return roleErr;
      const ticket = await deps.store.getSupportTicket(ticketMatch[1]!);
      return ticket ? { status: 200, body: supportTicketResponse({ ...ticket, ticketId: ticketMatch[1]! }) }
        : errorResponse(404, "TICKET_NOT_FOUND", "Không tìm thấy yêu cầu hỗ trợ.", req.requestId);
    }
    if (method === "PATCH" && ticketMatch) {
      const roleErr = requireRole(req, ["super_admin", "support_admin"]);
      if (roleErr) return roleErr;
      if (!allowPrivilegedWrites) {
        return capabilityUnavailable(
          req.requestId,
          "Môi trường máy chủ hiện tại chưa được cấp quyền ghi nhật ký quản trị.",
        );
      }
      const body = (req.body ?? {}) as Record<string, unknown>;
      const status = body.status;
      if (Object.keys(body).some(key => key !== "status" && key !== "reason")) {
        return errorResponse(400, "INVALID_SUPPORT_PATCH", "Trường cập nhật không hợp lệ.", req.requestId);
      }
      if (status !== "OPEN" && status !== "IN_REVIEW" && status !== "CLOSED") {
        return errorResponse(400, "INVALID_SUPPORT_STATUS", "Trạng thái yêu cầu hỗ trợ không hợp lệ.", req.requestId);
      }
      const reason = body.reason;
      if (typeof reason !== "string" || !ADMIN_REASONS.has(reason)) {
        return errorResponse(400, "REASON_REQUIRED", "Vui lòng chọn lý do cập nhật.", req.requestId);
      }
      const updated = await deps.store.updateSupportStatus(status, {
        eventId: randomUUID(),
        actorUid: req.auth!.uid,
        actorRole: req.auth!.role!,
        action: "UPDATE_SUPPORT_STATUS",
        result: "SUCCEEDED",
        targetType: "support",
        targetId: ticketMatch[1]!,
        correlationId: req.requestId,
        reason,
        createdAtMs: nowMs(),
      });
      if (!updated) {
        return errorResponse(404, "TICKET_NOT_FOUND", "Không tìm thấy yêu cầu hỗ trợ.", req.requestId);
      }
      if (updated === "conflict") {
        return errorResponse(409, "INVALID_SUPPORT_TRANSITION", "Không thể chuyển yêu cầu sang trạng thái này.", req.requestId);
      }
      return { status: 200, body: supportTicketResponse({ ...updated, ticketId: ticketMatch[1]! }) };
    }

    // Admin audit logs
    if (method === "GET" && path === "/v1/admin/audit") {
      const roleErr = requireRole(req, ["super_admin", "readonly_analyst"]);
      if (roleErr) return roleErr;
      return adminPage(req, "adminAudit", row => adminAuditResponse({ ...row.data, eventId: row.id } as AdminAuditEvent,
        req.auth?.role === "super_admin"), deps.store, (row, { actor, target, result }) =>
        (actor === null || row.actorUid === actor) && (target === null || row.targetId === target) &&
        (result === null || row.result === result));
    }

    // Admin bank metadata update (requires reason + writes append-only audit event)
    const bankMatch = /^\/v1\/admin\/banks\/([a-z0-9_]+)$/.exec(path);
    if (method === "PATCH" && bankMatch) {
      const roleErr = requireRole(req, ["super_admin", "product_admin"]);
      if (roleErr) return roleErr;
      if (!allowPrivilegedWrites) {
        return capabilityUnavailable(
          req.requestId,
          "Môi trường máy chủ hiện tại chưa được cấp quyền ghi nhật ký quản trị.",
        );
      }
      const bankId = bankMatch[1]!;
      const body = (req.body ?? {}) as Record<string, unknown>;
      if (Object.keys(body).some(key => key !== "status" && key !== "parserVersion" && key !== "reason")) {
        return errorResponse(400, "INVALID_BANK_PATCH", "Trường cập nhật không hợp lệ.", req.requestId);
      }
      const reason = body.reason;
      if (typeof reason !== "string" || !ADMIN_REASONS.has(reason)) {
        return errorResponse(400, "REASON_REQUIRED", "Vui lòng chọn lý do cập nhật.", req.requestId);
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

      if (patch.status === undefined && patch.parserVersion === undefined) {
        return errorResponse(400, "EMPTY_BANK_UPDATE", "Vui lòng chọn thông tin ngân hàng cần cập nhật.", req.requestId);
      }
      const t = nowMs();
      const updated = await deps.store.updateBankMetadata(patch, {
        eventId: randomUUID(),
        actorUid: req.auth!.uid,
        actorRole: req.auth!.role!,
        action: "UPDATE_BANK_METADATA",
        result: "SUCCEEDED",
        targetType: "bank",
        correlationId: req.requestId,
        targetId: bankId,
        reason,
        createdAtMs: t,
      });
      if (!updated) {
        return errorResponse(404, "BANK_NOT_FOUND", "Không tìm thấy ngân hàng.", req.requestId);
      }
      if (updated === "conflict") {
        return errorResponse(409, "INVALID_BANK_TRANSITION", "Trạng thái nguồn cần được xác minh trước khi mở lại.", req.requestId);
      }

      return { status: 200, body: updated };
    }

    return errorResponse(404, "NOT_FOUND", "Đường dẫn API không tồn tại.", req.requestId);
  };
}
