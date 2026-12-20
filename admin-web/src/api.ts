import type { AuditEvent, BankMetadata } from "./rbac";

export interface OverviewStats {
  totalTrials: number;
  activeSubscriptions: number;
  openSupportTickets: number;
  pendingDeletionRequests: number;
  bankingTransactionsAccessible: boolean;
}

export const SUPPORT_STATUSES = ["OPEN", "IN_REVIEW", "CLOSED"] as const;
export type SupportStatus = (typeof SUPPORT_STATUSES)[number];

export interface SupportTicketItem {
  ticketId: string;
  uid: string;
  category: string;
  message: string;
  appVersion: string;
  status: SupportStatus;
  createdAtMs: number;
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
    init?: { method?: string; body?: unknown },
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
        body: init?.body !== undefined ? JSON.stringify(init.body) : undefined,
      });
      const payload = (await res.json()) as Record<string, unknown>;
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

  return {
    getPublicConfig: () => request<{ banks: BankMetadata[] }>("/v1/config", null, undefined, false),
    getOverview: (idToken: string | null) => request<OverviewStats>("/v1/admin/overview", idToken),
    getSupportTickets: (idToken: string | null) => request<{ items: SupportTicketItem[] }>("/v1/admin/support", idToken),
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
      const trimmedReason = reason.trim();
      if (trimmedReason.length < 5 || trimmedReason.length > 300) {
        return { ok: false, status: 400, code: "REASON_REQUIRED", message: "Lý do cập nhật cần từ 5 đến 300 ký tự." };
      }
      return request<SupportTicketItem>(`/v1/admin/support/${ticketId}`, idToken, {
        method: "PATCH",
        body: { status, reason: trimmedReason },
      });
    },
    getAuditLogs: (idToken: string | null) => request<{ items: AuditEvent[] }>("/v1/admin/audit", idToken),
    updateBankMetadata: (
      idToken: string | null,
      bankId: string,
      patch: { status: BankMetadata["status"]; reason: string },
    ) => {
      if (!patch.reason || patch.reason.trim().length < 5) {
        return Promise.resolve<AdminApiResult<BankMetadata>>({
          ok: false,
          status: 400,
          code: "REASON_REQUIRED",
          message: "Bắt buộc nhập lý do tối thiểu 5 ký tự để ghi nhật ký audit.",
        });
      }
      return request<BankMetadata>(`/v1/admin/banks/${encodeURIComponent(bankId)}`, idToken, {
        method: "PATCH",
        body: { status: patch.status, reason: patch.reason.trim() },
      });
    },
  };
}
