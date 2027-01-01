import { isAdminRole, type AdminRole, type AuditEvent, type BankMetadata } from "./rbac";

export const ADMIN_REASON_LABELS = {
  INVESTIGATION: "Đang kiểm tra",
  RESOLUTION: "Đã xử lý",
  CORRECTION: "Điều chỉnh thông tin",
};

export function isAdminReason(value: unknown): value is keyof typeof ADMIN_REASON_LABELS {
  return typeof value === "string" && Object.hasOwn(ADMIN_REASON_LABELS, value);
}

export interface OverviewStats {
  totalTrials: number;
  activeSubscriptions: number;
  openSupportTickets: number;
  pendingDeletionRequests: number;
  totalAccounts?: number;
  activeTrials?: number;
  expiredTrials?: number;
  expiredSubscriptions?: number;
  revokedSubscriptions?: number;
  verifiedBanks?: number;
  experimentalBanks?: number;
}

export interface TestAccount {
  uid: string;
  createdAtMs?: number;
  hasTrial: boolean;
  state: string;
  validUntilMs: number | null;
  revision: number;
  source?: "none" | "trial" | "google_play";
  trialStartedAtMs?: number | null;
  trialExpiresAtMs?: number | null;
  entitlementStartedAtMs?: number | null;
  entitlementUpdatedAtMs?: number | null;
  history?: EntitlementChange[];
}

interface EntitlementChange {
  revision: number;
  state: string;
  source: "none" | "trial" | "google_play";
  validUntilMs: number | null;
  updatedAtMs: number;
}

function isEntitlementChange(value: unknown): value is EntitlementChange {
  if (typeof value !== "object" || value === null) return false;
  const change = value as Record<string, unknown>;
  return typeof change.revision === "number" && Number.isSafeInteger(change.revision) && change.revision > 0 &&
    typeof change.state === "string" && /^[A-Z_]{1,40}$/.test(change.state) &&
    (change.source === "none" || change.source === "trial" || change.source === "google_play") &&
    change.validUntilMs !== undefined && isOptionalTimestamp(change.validUntilMs) &&
    typeof change.updatedAtMs === "number" && isOptionalTimestamp(change.updatedAtMs);
}

function isOptionalTimestamp(value: unknown): boolean {
  return value === undefined || value === null ||
    (typeof value === "number" && Number.isSafeInteger(value) && value >= 0 && value <= 8.64e15);
}

function isTestAccount(value: unknown): value is TestAccount {
  if (typeof value !== "object" || value === null) return false;
  const account = value as Record<string, unknown>;
  return typeof account.uid === "string" && /^[A-Za-z0-9][A-Za-z0-9_-]{0,127}$/.test(account.uid) &&
    typeof account.hasTrial === "boolean" && typeof account.state === "string" &&
    /^[A-Z_]{1,40}$/.test(account.state) && typeof account.revision === "number" &&
    Number.isSafeInteger(account.revision) && account.revision >= 0 &&
    (account.source === undefined || account.source === "none" || account.source === "trial" || account.source === "google_play") &&
    isOptionalTimestamp(account.trialStartedAtMs) && isOptionalTimestamp(account.trialExpiresAtMs) &&
    isOptionalTimestamp(account.entitlementStartedAtMs) &&
    isOptionalTimestamp(account.entitlementUpdatedAtMs) &&
    (account.history === undefined || (Array.isArray(account.history) && account.history.length <= 10 &&
      account.history.every(isEntitlementChange))) &&
    (account.validUntilMs === null || (typeof account.validUntilMs === "number" &&
      Number.isSafeInteger(account.validUntilMs) && account.validUntilMs >= 0 && account.validUntilMs <= 8.64e15));
}

export const SUPPORT_STATUSES = ["OPEN", "IN_REVIEW", "CLOSED"] as const;
export type SupportStatus = (typeof SUPPORT_STATUSES)[number];

export interface SupportTicketItem {
  ticketId: string;
  category: string;
  message: string;
  appVersion: string | null;
  status: SupportStatus | null;
  createdAtMs: number | null;
  updatedAtMs?: number | null;
}

export interface Page<T> { items: T[]; nextCursor: string | null }
export interface AccountRow {
  uid: string;
  createdAtMs: number | null;
  accountStatus?: string | null;
  trialStatus?: string | null;
  entitlementState?: string | null;
  deletionStatus?: string | null;
}
export interface AccountFilters {
  accountStatus?: string;
  trialStatus?: string;
  entitlementState?: string;
  deletionStatus?: string;
  from?: number;
  to?: number;
}
export type AccountSearch = { uid: string } | { email: string };
export interface DeletionRow {
  uid: string;
  status: "PENDING" | "PROCESSING" | "COMPLETED" | null;
  requestedAtMs: number | null;
  lastErrorAtMs?: number | null;
}
export interface AccountDetail {
  uid: string;
  account: TestAccount | null;
  deletionStatus: DeletionRow["status"] | null;
  identity: { email: string | null; displayName: string | null; disabled: boolean } | null;
}
export interface SystemInfo {
  apiVersion: string;
  environment: string | null;
  status: string;
  ready: boolean | null;
  firestore: "AVAILABLE";
  configurationUpdatedAtMs: number | null;
  minSupportedVersionCode: number;
  latestVersionCode: number;
  featureFlags: Record<string, boolean>;
  capabilities: Record<string, boolean>;
}

export type AdminApiResult<T> =
  | { ok: true; data: T }
  | { ok: false; status: number; code: string; message: string };

export type FetchFn = (input: string, init?: RequestInit) => Promise<{
  ok: boolean;
  status: number;
  json(): Promise<unknown>;
}>;

export function createAdminApiClient(
  baseUrl: string,
  fetchImpl: FetchFn = (url, init) => fetch(url, init),
  allowLocalHttpForDev = false,
) {
  const configuredBase = baseUrl.trim();
  let endpoint: URL | undefined;
  try {
    if (/^https?:\/\//i.test(configuredBase)) endpoint = new URL(configuredBase);
  } catch {
    // Invalid configuration is returned below without contacting the server.
  }
  const isLocalHttp = endpoint?.protocol === "http:" && allowLocalHttpForDev &&
    (endpoint.hostname === "localhost" || endpoint.hostname === "127.0.0.1");
  const normalizedBase = endpoint && (endpoint.protocol === "https:" || isLocalHttp) &&
    !endpoint.username && !endpoint.password && !configuredBase.includes("?") && !configuredBase.includes("#")
    ? endpoint.href.replace(/\/+$/, "")
    : undefined;

  async function request<T>(
    path: string,
    idToken: string | null,
    init?: { method?: string; body?: unknown; signal?: AbortSignal },
    requireAuth = true,
  ): Promise<AdminApiResult<T>> {
    if (!configuredBase) {
      return {
        ok: false,
        status: 0,
        code: "API_UNCONFIGURED",
        message: "Chưa cấu hình VITE_API_BASE_URL cho web quản trị.",
      };
    }
    if (!normalizedBase) {
      return {
        ok: false,
        status: 0,
        code: "INVALID_API_URL",
        message: "URL máy chủ quản trị không hợp lệ. Hãy kiểm tra cấu hình kết nối.",
      };
    }
    if (requireAuth && (!idToken || idToken.trim().length === 0)) {
      return {
        ok: false,
        status: 401,
        code: "UNAUTHENTICATED",
        message: "Vui lòng đăng nhập quản trị trước khi truy cập dữ liệu.",
      };
    }

    const headers: Record<string, string> = { Accept: "application/json" };
    if (idToken && idToken.trim().length > 0) {
      headers.Authorization = `Bearer ${idToken.trim()}`;
    }
    if (init?.body !== undefined) {
      headers["Content-Type"] = "application/json";
    }

    try {
      const res = await fetchImpl(`${normalizedBase}${path}`, {
        method: init?.method ?? "GET",
        redirect: "error",
        headers,
        credentials: "omit",
        cache: "no-store",
        signal: init?.signal ? AbortSignal.any([init.signal, AbortSignal.timeout(8000)]) : AbortSignal.timeout(8000),
        body: init?.body !== undefined ? JSON.stringify(init.body) : undefined,
      });
      const json = await res.json().catch(() => null);
      const payload = json && typeof json === "object" && !Array.isArray(json)
        ? json as Record<string, unknown>
        : null;
      if (!res.ok) {
        const code = typeof payload?.code === "string" ? payload.code : `HTTP_${res.status}`;
        const defaultMsg =
          res.status === 401
            ? "Phiên đăng nhập không hợp lệ hoặc đã hết hạn."
            : res.status === 403
              ? "Tài khoản không có quyền truy cập chức năng quản trị này."
              : "Không thể tải dữ liệu từ máy chủ quản trị.";
        const message = typeof payload?.message === "string" ? payload.message : defaultMsg;
        return { ok: false, status: res.status, code, message };
      }
      if (!payload) {
        return { ok: false, status: res.status, code: "INVALID_RESPONSE", message: "Máy chủ trả về dữ liệu không hợp lệ." };
      }
      return { ok: true, data: payload as unknown as T };
    } catch {
      return {
        ok: false,
        status: 0,
        code: "NETWORK_ERROR",
        message: "Không thể kết nối máy chủ backend.",
      };
    }
  }

  function getPage<T>(path: string, token: string | null, cursor?: string, filter?: [string, string], signal?: AbortSignal,
    range?: { from?: number; to?: number }, audit?: { actor?: string; target?: string; result?: string }) {
    const params = new URLSearchParams();
    if (cursor) params.set("cursor", cursor);
    if (filter?.[1]) params.set(...filter);
    if (range?.from !== undefined) params.set("from", String(range.from));
    if (range?.to !== undefined) params.set("to", String(range.to));
    for (const [key, value] of Object.entries(audit ?? {})) if (value) params.set(key, value);
    const query = params.toString();
    return request<Page<T>>(query ? `${path}?${query}` : path, token, { signal });
  }

  return {
    getSession: async (idToken: string | null): Promise<AdminApiResult<{ role: AdminRole }>> => {
      const result = await request<{ role: unknown }>("/v1/admin/session", idToken);
      if (!result.ok) return result;
      if (!isAdminRole(result.data.role)) {
        return { ok: false, status: 403, code: "INVALID_SESSION", message: "Máy chủ chưa xác nhận vai trò quản trị." };
      }
      return { ok: true, data: { role: result.data.role } };
    },
    getPublicConfig: () => request<{ banks: BankMetadata[] }>("/v1/config", null, undefined, false),
    getOverview: (idToken: string | null, signal?: AbortSignal) => request<OverviewStats>("/v1/admin/overview", idToken, { signal }),
    getTestAccounts: async (idToken: string | null): Promise<AdminApiResult<{ items: TestAccount[] }>> => {
      const result = await request<{ items: unknown }>("/v1/admin/test-accounts", idToken);
      if (!result.ok) return result;
      const { items } = result.data;
      if (!Array.isArray(items) || items.length > 20 || !items.every(isTestAccount)) {
        return { ok: false, status: 200, code: "INVALID_RESPONSE", message: "Danh sách tài khoản thử không hợp lệ." };
      }
      return { ok: true, data: { items } };
    },
    getAccounts: (token: string | null, cursor?: string, signal?: AbortSignal, filters?: AccountFilters, search?: AccountSearch) => {
      const params = new URLSearchParams();
      if (cursor && !search) params.set("cursor", cursor);
      for (const [key, value] of Object.entries(filters ?? {})) {
        if (value !== undefined && value !== "") params.set(key, String(value));
      }
      const query = params.size ? `?${params}` : "";
      return search
        ? request<Page<AccountRow>>(`/v1/admin/accounts/search${query}`, token, { method: "POST", body: search, signal })
        : request<Page<AccountRow>>(`/v1/admin/accounts${query}`, token, { signal });
    },
    getAccount: (token: string | null, uid: string, signal?: AbortSignal) =>
      request<AccountDetail>(`/v1/admin/accounts/${encodeURIComponent(uid)}`, token, { signal }),
    getDeletions: (token: string | null, cursor?: string, status = "", signal?: AbortSignal) =>
      getPage<DeletionRow>("/v1/admin/deletion-requests", token, cursor, ["status", status], signal),
    getSystem: (token: string | null, signal?: AbortSignal) =>
      request<SystemInfo>("/v1/admin/system", token, { signal }),
    getSupportTickets: (token: string | null, cursor?: string, status = "", signal?: AbortSignal) =>
      getPage<SupportTicketItem>("/v1/admin/support", token, cursor, ["status", status], signal),
    getSupportTicket: (token: string | null, ticketId: string, signal?: AbortSignal) =>
      request<SupportTicketItem>(`/v1/admin/support/${encodeURIComponent(ticketId)}`, token, { signal }),
    updateSupportStatus: async (
      idToken: string | null,
      ticketId: string,
      status: SupportStatus,
      reason: string,
    ): Promise<AdminApiResult<SupportTicketItem>> => {
      if (!/^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/.test(ticketId)) {
        return { ok: false, status: 400, code: "INVALID_TICKET_ID", message: "Mã yêu cầu hỗ trợ không hợp lệ." };
      }
      if (!SUPPORT_STATUSES.includes(status)) {
        return { ok: false, status: 400, code: "INVALID_SUPPORT_STATUS", message: "Trạng thái hỗ trợ không hợp lệ." };
      }
      if (!isAdminReason(reason)) {
        return { ok: false, status: 400, code: "REASON_REQUIRED", message: "Vui lòng chọn lý do cập nhật." };
      }
      return request<SupportTicketItem>(`/v1/admin/support/${ticketId}`, idToken, {
        method: "PATCH",
        body: { status, reason },
      });
    },
    getAuditLogs: (token: string | null, cursor?: string, action = "", signal?: AbortSignal, from?: number, to?: number,
      filters?: { actor?: string; target?: string; result?: string }) =>
      getPage<AuditEvent>("/v1/admin/audit", token, cursor, ["action", action], signal, { from, to }, filters),
    updateBankMetadata: (
      idToken: string | null,
      bankId: string,
      patch: { status: "EXPERIMENTAL" | "TEMPORARILY_UNSUPPORTED"; reason: string },
    ): Promise<AdminApiResult<BankMetadata>> => {
      if (!/^[a-z0-9_]+$/.test(bankId)) {
        return Promise.resolve({ ok: false, status: 400, code: "INVALID_BANK_ID", message: "Mã ngân hàng không hợp lệ." });
      }
      const { reason } = patch;
      if (!isAdminReason(reason)) {
        return Promise.resolve({
          ok: false,
          status: 400,
          code: "REASON_REQUIRED",
          message: "Vui lòng chọn lý do cập nhật.",
        });
      }
      return request<BankMetadata>(`/v1/admin/banks/${bankId}`, idToken, {
        method: "PATCH",
        body: { status: patch.status, reason },
      });
    },
  };
}
