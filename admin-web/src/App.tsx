import { type FormEvent, useEffect, useRef, useState } from "react";
import { ADMIN_REASON_LABELS, createAdminApiClient, isAdminReason, SUPPORT_STATUSES, type AccountDetail, type AccountFilters, type AccountRow, type AccountSearch, type AdminApiResult, type DeletionRow, type OverviewStats, type SupportStatus, type SupportTicketItem, type SystemInfo, type TestAccount } from "./api";
import { createFirebaseAdminSession, isFirebaseAdminConfigured, isLocalAdminEndpoint, type AdminSession } from "./firebaseSession";
import { canAccessTab, ROLE_LABELS_VI, type AdminTab, type AuditEvent, type BankMetadata } from "./rbac";
import { bankLogo, logo } from "../../web-brand";

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? "";
const FIREBASE_CONFIG = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY as string | undefined,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN as string | undefined,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID as string | undefined,
};
const emulatorUrl = import.meta.env.VITE_FIREBASE_AUTH_EMULATOR_URL ?? "";
const emulatorProject = FIREBASE_CONFIG.projectId ?? "";
const LOCAL_ADMIN = isLocalAdminEndpoint(API_BASE, import.meta.env.DEV) &&
  isLocalAdminEndpoint(emulatorUrl, import.meta.env.DEV) && /^demo-[a-z0-9-]+$/.test(emulatorProject);
const api = createAdminApiClient(API_BASE, undefined, LOCAL_ADMIN);
const firebaseSession = LOCAL_ADMIN
  ? createFirebaseAdminSession({ projectId: emulatorProject, apiKey: "demo-key", authDomain: "localhost" }, api.getSession, emulatorUrl)
  : API_BASE.startsWith("https://") && isFirebaseAdminConfigured(FIREBASE_CONFIG)
    ? createFirebaseAdminSession(FIREBASE_CONFIG, api.getSession)
    : null;
const SHOW_TEST_ACCOUNTS = import.meta.env.VITE_SHOW_TEST_ACCOUNTS === "true";
const REASON_OPTIONS = Object.entries(ADMIN_REASON_LABELS).map(([value, label]) =>
  <option key={value} value={value}>{label}</option>);
const SUPPORT_LABELS: Record<SupportStatus, string> = {
  OPEN: "Đang mở",
  IN_REVIEW: "Đang xử lý",
  CLOSED: "Đã đóng",
};
const TABS: { id: AdminTab; label: string }[] = [
  { id: "overview", label: "Tổng quan" },
  { id: "accounts", label: "Tài khoản & thuê bao" },
  { id: "banks", label: "Ngân hàng & Parser" },
  { id: "support", label: "Yêu cầu hỗ trợ" },
  { id: "audit", label: "Nhật ký audit" },
  { id: "deletions", label: "Yêu cầu xóa tài khoản" },
  { id: "system", label: "Hệ thống" },
  ...(SHOW_TEST_ACCOUNTS ? [{ id: "test-accounts", label: "Tài khoản thử" } as const] : []),
];
const ENTITLEMENT_LABELS: Readonly<Record<string, string>> = {
  TRIAL_ELIGIBLE: "Có thể dùng thử",
  TRIAL_ACTIVE: "Đang dùng thử",
  TRIAL_EXPIRED: "Hết hạn dùng thử",
  SUBSCRIPTION_PENDING: "Thuê bao chờ xử lý",
  SUBSCRIPTION_ACTIVE: "Thuê bao đang hoạt động",
  SUBSCRIPTION_GRACE_PERIOD: "Thuê bao trong thời gian ân hạn",
  SUBSCRIPTION_ON_HOLD: "Thuê bao tạm giữ",
  SUBSCRIPTION_CANCELED: "Đã hủy gia hạn",
  SUBSCRIPTION_EXPIRED: "Thuê bao hết hạn",
  SUBSCRIPTION_REVOKED: "Thuê bao đã thu hồi",
};
const DATE_TIME = new Intl.DateTimeFormat("vi-VN", { dateStyle: "short", timeStyle: "short", timeZone: "Asia/Ho_Chi_Minh" });
const DELETION_LABELS = { PENDING: "Chờ xử lý", PROCESSING: "Đang xử lý", COMPLETED: "Đã hoàn tất" };
const ACCOUNT_COLUMNS = [
  { key: "accountStatus", label: "Trạng thái tài khoản", values: { ACTIVE: "Đang hoạt động", DISABLED: "Đã vô hiệu hóa" } },
  { key: "trialStatus", label: "Dùng thử", values: { NONE: "Chưa dùng thử", ACTIVE: "Đang dùng thử", EXPIRED: "Hết hạn" } },
  { key: "entitlementState", label: "Quyền sử dụng", values: { ...ENTITLEMENT_LABELS, ENTITLEMENT_UNKNOWN: "Chưa xác định" } },
  { key: "deletionStatus", label: "Yêu cầu xóa", values: { NONE: "Chưa yêu cầu", ...DELETION_LABELS } },
] as const satisfies readonly { key: keyof AccountFilters; label: string; values: Readonly<Record<string, string>> }[];
const AUDIT_LABELS = { UPDATE_BANK_METADATA: "Cập nhật ngân hàng", UPDATE_SUPPORT_STATUS: "Cập nhật hỗ trợ" };
const AUDIT_RESULT_LABELS: Readonly<Record<string, string>> = { SUCCEEDED: "Thành công", FAILED: "Thất bại" };

function formatDate(value: number | null | undefined) {
  return typeof value === "number" && Number.isFinite(value) && Math.abs(value) <= 8.64e15
    ? DATE_TIME.format(value) : "Chưa có dữ liệu";
}

function routeTab() {
  return TABS.find(item => `#${item.id}` === window.location.hash)?.id;
}

export function App() {
  const sessionRef = useRef<AdminSession | null>(null);
  const [session, setSession] = useState<AdminSession | null>(null);
  const [tab, setTab] = useState<AdminTab>("overview");
  const [reload, setReload] = useState(0);
  const [loading, setLoading] = useState(false);
  const [restoring, setRestoring] = useState(Boolean(firebaseSession));
  const [signingOut, setSigningOut] = useState(false);
  const [loadFailed, setLoadFailed] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [dark, setDark] = useState(() => window.matchMedia("(prefers-color-scheme: dark)").matches);
  const [menuOpen, setMenuOpen] = useState(false);
  const [filter, setFilter] = useState("");
  const [auditFrom, setAuditFrom] = useState("");
  const [auditTo, setAuditTo] = useState("");
  const [auditFilters, setAuditFilters] = useState<{ actor?: string; target?: string; result?: string }>();
  const [ticketSearch, setTicketSearch] = useState("");
  const [cursor, setCursor] = useState<string | undefined>();
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [accounts, setAccounts] = useState<AccountRow[]>([]);
  const [accountFilters, setAccountFilters] = useState<AccountFilters>();
  const [accountSearch, setAccountSearch] = useState<AccountSearch>();
  const [deletions, setDeletions] = useState<DeletionRow[]>([]);
  const [system, setSystem] = useState<SystemInfo | null>(null);
  const [account, setAccount] = useState<AccountDetail | null>(null);
  const [lookupBusy, setLookupBusy] = useState(false);
  const accountRequest = useRef<AbortController | null>(null);

  const [overview, setOverview] = useState<OverviewStats | null>(null);
  const [banks, setBanks] = useState<BankMetadata[]>([]);
  const [tickets, setTickets] = useState<SupportTicketItem[]>([]);
  const [audits, setAudits] = useState<AuditEvent[]>([]);
  const [testAccounts, setTestAccounts] = useState<TestAccount[]>([]);
  const [bankReason, setBankReason] = useState<Record<string, string>>({});
  const [savingBank, setSavingBank] = useState(false);
  const [savingTicket, setSavingTicket] = useState<string | null>(null);
  const mutationPending = savingBank || savingTicket !== null;

  function clearSession(error: string | null = null) {
    const previous = sessionRef.current;
    sessionRef.current = null;
    if (previous) {
      setSigningOut(true);
      void previous.signOut().catch(() => {
        setErrorMsg("Không thể kết thúc phiên Firebase. Hãy đóng tab trước khi đăng nhập lại.");
        setStatusMsg(null);
      }).finally(() => setSigningOut(false));
    }
    setSession(null);
    setOverview(null);
    setBanks([]);
    setTickets([]);
    setAudits([]);
    setTestAccounts([]);
    setAccounts([]);
    setAccountFilters(undefined);
    setAccountSearch(undefined);
    setDeletions([]);
    setSystem(null);
    resetAccount();
    setFilter("");
    setAuditFrom("");
    setAuditTo("");
    setAuditFilters(undefined);
    setTicketSearch("");
    setCursor(undefined);
    setNextCursor(null);
    setBankReason({});
    setSavingBank(false);
    setSavingTicket(null);
    setLoading(false);
    setLoadFailed(false);
    setErrorMsg(error);
    setStatusMsg(error ? null : "Đã đăng xuất và xóa phiên trên trình duyệt.");
  }

  function showError(error: { status: number; code: string; message: string }) {
    if (error.status === 401 || error.status === 403) {
      clearSession(error.status === 401 ? "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
        : "Tài khoản không còn quyền truy cập chức năng quản trị này.");
    } else {
      setErrorMsg(`[${error.code}] ${error.message}`);
    }
  }

  async function authenticated<T>(identity: AdminSession, request: (token: string) => Promise<AdminApiResult<T>>) {
    let token: string | null;
    try { token = await identity.getToken(); }
    catch (error) {
      const code = (error as { code?: unknown } | null)?.code;
      if (code === "auth/network-request-failed") {
        return { ok: false, status: 0, code: "NETWORK_ERROR", message: "Chưa kết nối được dịch vụ xác thực." } as const;
      }
      token = null;
    }
    if (!token || sessionRef.current !== identity) {
      return { ok: false, status: 401, code: "INVALID_SESSION", message: "Phiên đăng nhập không hợp lệ." } as const;
    }
    return request(token);
  }

  function acceptSession(next: AdminSession) {
    sessionRef.current = next;
    const initial = routeTab();
    const allowed = initial && canAccessTab(next.role, initial);
    setTab(allowed ? initial : canAccessTab(next.role, "overview") ? "overview" : "support");
    if (initial && !allowed) setErrorMsg("Vai trò hiện tại không có quyền truy cập trang này.");
    setLoading(true);
    setSession(next);
  }

  useEffect(() => {
    if (!firebaseSession) return;
    let active = true;
    void firebaseSession.restore().then(result => {
      if (!active) return;
      if (result?.ok) acceptSession(result.data);
      else if (result) setErrorMsg(result.message);
      setRestoring(false);
    });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!session || !canAccessTab(session.role, tab)) return;
    let active = true;
    const request = new AbortController();

    async function load<T>(result: Promise<AdminApiResult<T>>, apply: (data: T) => void) {
      const value = await result;
      if (!active || sessionRef.current !== session) return;
      if (value.ok) {
        apply(value.data);
      } else {
        setLoadFailed(true);
        showError(value);
      }
      setLoading(false);
    }
    function applyPage<T>(data: { items: T[]; nextCursor: string | null }, apply: (items: T[]) => void) {
      apply(Array.isArray(data.items) ? data.items : []);
      setNextCursor(typeof data.nextCursor === "string" ? data.nextCursor : null);
    }

    switch (tab) {
      case "overview": void load(authenticated(session, token => api.getOverview(token, request.signal)), setOverview); break;
      case "banks": void load(api.getPublicConfig(), data => setBanks(Array.isArray(data.banks) ? data.banks : [])); break;
      case "support":
        if (ticketSearch) void load(authenticated(session, token => api.getSupportTicket(token, ticketSearch, request.signal)), data => applyPage({ items: [data], nextCursor: null }, setTickets));
        else void load(authenticated(session, token => api.getSupportTickets(token, cursor, filter, request.signal)), data => applyPage(data, setTickets));
        break;
      case "audit": {
        const from = auditFrom ? Date.parse(`${auditFrom}T00:00:00+07:00`) : undefined;
        const to = auditTo ? Date.parse(`${auditTo}T00:00:00+07:00`) + 86_400_000 : undefined;
        void load(authenticated(session, token => api.getAuditLogs(token, cursor, filter, request.signal, from, to, auditFilters)), data => applyPage(data, setAudits));
        break;
      }
      case "accounts": void load(authenticated(session, token => api.getAccounts(token, cursor, request.signal, accountFilters, accountSearch)), data => applyPage(data, setAccounts)); break;
      case "deletions": void load(authenticated(session, token => api.getDeletions(token, cursor, filter, request.signal)), data => applyPage(data, setDeletions)); break;
      case "system": void load(authenticated(session, token => api.getSystem(token, request.signal)), setSystem); break;
      case "test-accounts": void load(authenticated(session, api.getTestAccounts), data => setTestAccounts(data.items)); break;
    }
    return () => { active = false; request.abort(); };
  }, [reload, session, tab, cursor, filter, auditFrom, auditTo, auditFilters, ticketSearch, accountFilters, accountSearch]);

  function resetAccount() {
    accountRequest.current?.abort();
    accountRequest.current = null;
    setAccount(null);
    setLookupBusy(false);
  }

  function loadTab(target: AdminTab) {
    setLoading(true);
    setLoadFailed(false);
    setErrorMsg(null);
    setStatusMsg(null);
    setMenuOpen(false);
    if (target !== tab) {
      setFilter("");
      setAuditFrom("");
      setAuditTo("");
      setAuditFilters(undefined);
      setTicketSearch("");
      setAccountFilters(undefined);
      setAccountSearch(undefined);
      setCursor(undefined);
      setNextCursor(null);
      resetAccount();
      window.history.replaceState(null, "", `#${target}`);
    }
    setTab(target);
    setReload(current => current + 1);
  }

  function changePage(next?: string, nextFilter = filter) {
    setCursor(next);
    setFilter(nextFilter);
    setNextCursor(null);
    loadTab(tab);
  }

  function applyAccountFilters(form: HTMLFormElement, reset = false) {
    if (reset) form.reset();
    const fields = new FormData(form);
    const text = (key: string) => String(fields.get(key) ?? "").trim();
    const fromDate = text("accountFrom");
    const toDate = text("accountTo");
    if (fromDate && toDate && fromDate > toDate) {
      setErrorMsg("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
      return;
    }
    const from = fromDate ? Math.max(0, Date.parse(`${fromDate}T00:00:00+07:00`)) : undefined;
    const to = toDate ? Date.parse(`${toDate}T00:00:00+07:00`) + 86_400_000 : undefined;
    setAccountFilters({ ...Object.fromEntries(ACCOUNT_COLUMNS.map(({ key }) => [key, text(key)])), from, to });
    const lookup = text("lookup");
    setAccountSearch(lookup ? (text("lookupType") === "email" ? { email: lookup } : { uid: lookup }) : undefined);
    resetAccount();
    changePage();
  }

  async function viewAccount(uid: string) {
    if (!session || !canAccessTab(session.role, "accounts")) return;
    accountRequest.current?.abort();
    const request = new AbortController();
    accountRequest.current = request;
    setAccount(null);
    setErrorMsg(null);
    setLookupBusy(true);
    const result = await authenticated(session, token => api.getAccount(token, uid, request.signal));
    if (request.signal.aborted || sessionRef.current !== session) return;
    setLookupBusy(false);
    if (result.ok) setAccount(result.data);
    else showError(result);
  }

  async function handleSignIn(e: FormEvent) {
    e.preventDefault();
    if (loading || restoring || signingOut || sessionRef.current || !firebaseSession) return;
    const fields = new FormData(e.currentTarget as HTMLFormElement);
    const email = fields.get("email");
    const password = fields.get("password");
    const localIdentity = LOCAL_ADMIN && typeof email === "string" && typeof password === "string" ? { email, password } : undefined;
    setLoading(true);
    setErrorMsg(null);
    setStatusMsg(null);
    const result = await firebaseSession.signIn(localIdentity);
    if (!result.ok) {
      if (result.code !== "AUTH_CANCELLED") setErrorMsg(`[${result.code}] ${result.message}`);
      setLoading(false);
      return;
    }
    acceptSession(result.data);
    setStatusMsg("Đã xác thực với máy chủ quản trị.");
  }

  async function handleUpdateBank(bankId: string, status: "EXPERIMENTAL" | "TEMPORARILY_UNSUPPORTED") {
    if (!session || !canAccessTab(session.role, "banks") || mutationPending) return;
    const reason = bankReason[bankId] ?? "";
    if (!isAdminReason(reason)) { setErrorMsg("Chọn lý do cập nhật ngân hàng."); return; }
    if (!window.confirm("Xác nhận cập nhật trạng thái ngân hàng?")) return;
    setSavingBank(true);
    setErrorMsg(null);
    setStatusMsg(null);
    const res = await authenticated(session, token => api.updateBankMetadata(token, bankId, { status, reason }));
    if (sessionRef.current !== session) return;
    if (!res.ok) {
      showError(res);
    } else {
      setBanks((prev) => prev.map((b) => (b.bankId === bankId ? res.data : b)));
      setBankReason((prev) => ({ ...prev, [bankId]: "" }));
      setStatusMsg(`Đã cập nhật ${bankId} và ghi nhật ký audit.`);
    }
    setSavingBank(false);
  }

  async function handleSupportUpdate(e: FormEvent<HTMLFormElement>, ticket: SupportTicketItem) {
    e.preventDefault();
    if (!session || !canAccessTab(session.role, "support") || mutationPending) return;
    const form = e.currentTarget;
    const fields = new FormData(form);
    const status = SUPPORT_STATUSES.find(value => value === fields.get("status"));
    const reason = fields.get("reason");
    if (!status || typeof reason !== "string") return;
    if (status === ticket.status || !window.confirm("Xác nhận cập nhật trạng thái yêu cầu hỗ trợ?")) return;
    setSavingTicket(ticket.ticketId);
    setErrorMsg(null);
    setStatusMsg(null);
    const result = await authenticated(session, token => api.updateSupportStatus(token, ticket.ticketId, status, reason));
    if (sessionRef.current !== session) return;
    if (result.ok) {
      form.reset();
      setTickets(current => current.flatMap(item => item.ticketId !== ticket.ticketId ? [item]
        : !filter || result.data.status === filter ? [result.data] : []));
      setStatusMsg("Đã lưu trạng thái yêu cầu hỗ trợ.");
    } else {
      showError(result);
    }
    setSavingTicket(null);
  }

  return (
    <div className={`admin-shell min-h-screen ${dark ? "theme-dark" : ""}`}>
      <a href="#admin-content" className="sr-only focus:not-sr-only" onClick={event => {
        event.preventDefault();
        document.getElementById("admin-content")?.focus();
      }}>Đến nội dung quản trị</a>
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-6 py-4">
          <div className="flex items-center gap-3">
            <img src={logo} width="44" height="44" alt="" />
            <div><h1 className="text-lg font-bold text-merchant">Payment Alert · Quản trị</h1>
              {session && <p className="text-xs text-slate-600">{ROLE_LABELS_VI[session.role]}</p>}
              {LOCAL_ADMIN && <p className="text-xs text-slate-600">Firebase Emulator · Dữ liệu tổng hợp</p>}
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2">
          <button type="button" aria-pressed={dark} onClick={() => setDark(current => !current)}
            className="rounded-lg border border-slate-300 px-4 py-1.5 text-sm">Giao diện tối</button>
          {session && (
            <button
              type="button"
              onClick={() => clearSession()}
              className="rounded-lg border border-slate-300 bg-white px-4 py-1.5 text-sm font-medium hover:bg-slate-100"
            >
              Đăng xuất
            </button>
          )}
          </div>
        </div>
      </header>

      <div className={`mx-auto max-w-6xl ${session ? "admin-layout" : ""}`}>
      {session && <aside className="admin-aside">
        <button type="button" className="admin-menu rounded-lg border border-slate-300 px-3 py-2 text-sm"
          aria-controls="admin-nav" aria-expanded={menuOpen} onClick={() => setMenuOpen(open => !open)}>
          {menuOpen ? "Đóng danh mục" : "Danh mục quản trị"}
        </button>
        <nav id="admin-nav" aria-label="Điều hướng quản trị" className={menuOpen ? "admin-nav is-open" : "admin-nav"}>
          {TABS.filter(item => canAccessTab(session.role, item.id)).map(item => (
            <button key={item.id} type="button" onClick={() => { if (tab !== item.id) loadTab(item.id); else setMenuOpen(false); }}
              aria-current={tab === item.id ? "page" : undefined} disabled={mutationPending}
              className="rounded-lg px-3 py-2 text-left text-sm font-medium hover:bg-slate-100">{item.label}</button>
          ))}
        </nav>
      </aside>}
      <main id="admin-content" tabIndex={-1} className="min-w-0 space-y-6 px-4 py-6 sm:px-6">
        {!API_BASE && (
          <div role="alert" className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            Chưa cấu hình <code>VITE_API_BASE_URL</code>. Mọi thao tác quản trị bị chặn theo nguyên tắc fail-closed.
          </div>
        )}

        {errorMsg && (
          <div role="alert" className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-900">
            {errorMsg}
          </div>
        )}

        {statusMsg && (
          <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-900">
            {statusMsg}
          </div>
        )}

        {!session ? (
          <section className="mx-auto max-w-lg rounded-2xl border border-slate-200 bg-white p-6">
            <h2 className="text-lg font-semibold">Đăng nhập quản trị</h2>
            <p className="mt-1 text-sm text-slate-600">
              {LOCAL_ADMIN ? "Firebase Emulator · Chỉ dùng danh tính tổng hợp."
                : firebaseSession ? "Dùng tài khoản Google đã được cấp quyền quản trị."
                  : "Cần cấu hình Firebase và URL HTTPS của API quản trị để đăng nhập."}
            </p>
            <form onSubmit={handleSignIn} className="mt-4 space-y-3">
              {LOCAL_ADMIN && <>
                <label className="grid gap-1 text-sm">Email tổng hợp
                  <input name="email" type="email" autoComplete="username" maxLength={254} required
                    className="rounded-lg border border-slate-300 px-3 py-2" />
                </label>
                <label className="grid gap-1 text-sm">Mật khẩu tổng hợp
                  <input name="password" type="password" autoComplete="current-password" maxLength={128} required
                    className="rounded-lg border border-slate-300 px-3 py-2" />
                </label>
              </>}
              <button
                type="submit"
                disabled={loading || restoring || signingOut || !firebaseSession}
                className="w-full rounded-lg bg-merchant px-4 py-2 text-sm font-semibold text-white hover:opacity-95 disabled:opacity-60"
              >
                {signingOut ? "Đang đăng xuất…" : restoring ? "Đang khôi phục phiên…" : loading ? "Đang xác thực…"
                  : LOCAL_ADMIN ? "Đăng nhập Emulator" : "Tiếp tục với Google"}
              </button>
            </form>
          </section>
        ) : (
          <>
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-2xl font-bold">{TABS.find(item => item.id === tab)?.label}</h2>
              <button type="button" disabled={loading || mutationPending} onClick={() => loadTab(tab)}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">Làm mới</button>
            </div>
            {(tab === "support" || tab === "audit" || tab === "deletions") &&
              <label className="flex flex-wrap items-center gap-2 text-sm">
                {tab === "audit" ? "Hành động" : "Trạng thái"}
                <select className="rounded-lg border border-slate-300 bg-white px-3 py-2" value={filter}
                  disabled={mutationPending || (tab === "support" && Boolean(ticketSearch))}
                  onChange={event => changePage(undefined, event.target.value)}>
                  <option value="">Tất cả</option>
                  {Object.entries(tab === "audit" ? AUDIT_LABELS : tab === "support" ? SUPPORT_LABELS : DELETION_LABELS)
                    .map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
              </label>}
            {tab === "audit" && <div className="flex flex-wrap gap-2">
              <label className="grid gap-1 text-sm">Từ ngày
                <input type="date" className="rounded border border-slate-300 px-2 py-1" value={auditFrom}
                  max={auditTo || undefined} onChange={event => { setAuditFrom(event.target.value); changePage(); }} />
              </label>
              <label className="grid gap-1 text-sm">Đến ngày
                <input type="date" className="rounded border border-slate-300 px-2 py-1" value={auditTo}
                  min={auditFrom || undefined} onChange={event => { setAuditTo(event.target.value); changePage(); }} />
              </label>
            </div>}
            {tab === "audit" && <form className="flex flex-wrap items-end gap-2" onSubmit={event => {
              event.preventDefault();
              const fields = new FormData(event.currentTarget);
              setAuditFilters(Object.fromEntries([...fields].map(([key, value]) => [key, String(value).trim()])));
              changePage();
            }}>
              <label className="grid gap-1 text-sm">Kết quả
                <select name="result" className="rounded border border-slate-300 px-2 py-1">
                  <option value="">Tất cả</option>
                  {Object.entries(AUDIT_RESULT_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
              </label>
              {session.role === "super_admin" && <>
                <label className="grid gap-1 text-sm">UID người thực hiện
                  <input name="actor" maxLength={128} className="rounded border border-slate-300 px-2 py-1" />
                </label>
                <label className="grid gap-1 text-sm">Mã đối tượng
                  <input name="target" maxLength={128} className="rounded border border-slate-300 px-2 py-1" />
                </label>
              </>}
              <button className="rounded border border-slate-300 px-3 py-1">Áp dụng bộ lọc kết quả</button>
            </form>}
            {tab === "support" && <form className="flex flex-wrap items-end gap-2" onSubmit={event => {
              event.preventDefault();
              const id = new FormData(event.currentTarget).get("ticket");
              if (typeof id === "string") { setTicketSearch(id.trim()); changePage(undefined, ""); }
            }}>
              <label className="grid gap-1 text-sm">Mã yêu cầu
                <input className="rounded border border-slate-300 px-2 py-1" name="ticket" maxLength={36}
                  pattern="[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}" required />
              </label>
              <button className="rounded border border-slate-300 px-3 py-1">Tìm</button>
              {ticketSearch && <button type="reset" className="text-sm underline"
                onClick={() => { setTicketSearch(""); changePage(); }}>Xóa tìm kiếm</button>}
            </form>}

            {tab === "accounts" && (
              <form className="flex flex-wrap items-end gap-2" onSubmit={event => {
                event.preventDefault();
                applyAccountFilters(event.currentTarget);
              }}>
                <label className="grid gap-1 text-sm">Tìm theo
                  <select name="lookupType" className="rounded-lg border border-slate-300 px-3 py-2">
                    <option value="uid">UID</option><option value="email">Email</option>
                  </select>
                </label>
                <label className="grid min-w-0 gap-1 text-sm">UID hoặc email
                  <input name="lookup" className="min-w-0 rounded-lg border border-slate-300 bg-white px-3 py-2" maxLength={254} />
                </label>
                {ACCOUNT_COLUMNS.map(({ key, label, values }) => <label className="grid max-w-full gap-1 text-sm" key={key}>
                  {label}
                  <select name={key} className="min-w-0 rounded-lg border border-slate-300 px-3 py-2">
                    <option value="">Tất cả</option>
                    {Object.entries(values).map(([value, title]) => <option key={value} value={value}>{title}</option>)}
                  </select>
                </label>)}
                <label className="grid gap-1 text-sm">Tạo từ ngày
                  <input name="accountFrom" type="date" min="1970-01-01" className="rounded-lg border border-slate-300 px-3 py-2" />
                </label>
                <label className="grid gap-1 text-sm">Tạo đến ngày
                  <input name="accountTo" type="date" min="1970-01-01" className="rounded-lg border border-slate-300 px-3 py-2" />
                </label>
                <button className="rounded-lg bg-merchant px-3 py-2 text-white">Áp dụng bộ lọc</button>
                <button type="button" className="rounded-lg border border-slate-300 px-3 py-2" onClick={event => {
                  if (event.currentTarget.form) applyAccountFilters(event.currentTarget.form, true);
                }}>Đặt lại</button>
              </form>
            )}

            {loading ? (
              <p role="status" className="text-sm text-slate-600">Đang tải dữ liệu từ máy chủ...</p>
            ) : loadFailed ? (
              <button type="button" onClick={() => loadTab(tab)} className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium hover:bg-slate-100">
                Tải lại dữ liệu
              </button>
            ) : tab === "overview" && overview ? (
              <section aria-label="Chỉ số vận hành" className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
                {([
                  ["Tài khoản đã khởi tạo", overview.totalAccounts], ["Đang dùng thử", overview.activeTrials],
                  ["Dùng thử đã hết hạn", overview.expiredTrials], ["Thuê bao còn hiệu lực", overview.activeSubscriptions],
                  ["Thuê bao hết hạn", overview.expiredSubscriptions], ["Thuê bao đã thu hồi", overview.revokedSubscriptions],
                  ["Ticket đang mở", overview.openSupportTickets], ["Yêu cầu xóa chưa hoàn tất", overview.pendingDeletionRequests],
                  ["Ngân hàng đã xác minh", overview.verifiedBanks], ["Ngân hàng đang thử nghiệm", overview.experimentalBanks],
                ] as const).map(([label, value]) => <StatBox key={label} label={label}
                  value={typeof value === "number" ? new Intl.NumberFormat("vi-VN").format(value) : "Chưa có dữ liệu"} />)}
              </section>
            ) : tab === "accounts" ? (
              <section aria-label="Tài khoản đã khởi tạo" className="space-y-4">
                {lookupBusy && <p role="status">Đang tải chi tiết tài khoản…</p>}
                {account && <section className="rounded-xl border border-slate-200 bg-white p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h3 className="font-semibold">Chi tiết tài khoản</h3>
                    <button type="button" className="text-sm underline" onClick={resetAccount}>Đóng chi tiết</button>
                  </div>
                  <p className="break-all font-mono text-sm">{account.uid}</p>
                  {account.identity && <dl className="mt-2 grid gap-2 text-sm sm:grid-cols-2">
                    <div><dt>Tên hiển thị</dt><dd className="break-words">{account.identity.displayName ?? "Chưa có dữ liệu"}</dd></div>
                    <div><dt>Email</dt><dd className="break-all">{account.identity.email ?? "Chưa có dữ liệu"}</dd></div>
                    <div><dt>Trạng thái</dt><dd>{account.identity.disabled ? "Đã vô hiệu hóa" : "Đang hoạt động"}</dd></div>
                  </dl>}
                  {account.deletionStatus && <p>Yêu cầu xóa · {DELETION_LABELS[account.deletionStatus]}</p>}
                  {account.account && <AccountEntitlement account={account.account} />}
                </section>}
                {accounts.length === 0 ? <p>{nextCursor ? "Chưa có kết quả ở trang này. Có thể xem tiếp trang sau." : "Chưa có tài khoản phù hợp."}</p> :
                  <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white" tabIndex={0} role="region" aria-label="Bảng tài khoản">
                    <table className="w-full text-left text-sm">
                      <thead><tr><th className="p-3" scope="col">UID</th><th className="p-3" scope="col">Ngày tạo</th>
                        {ACCOUNT_COLUMNS.map(({ key, label }) => <th key={key} className="p-3" scope="col">{label}</th>)}
                      </tr></thead>
                      <tbody>{accounts.map(row => <tr key={row.uid} className="border-t border-slate-200">
                        <td className="p-3"><button type="button" className="break-all text-left text-merchant underline" onClick={() => void viewAccount(row.uid)}>{row.uid}</button></td>
                        <td className="p-3">{formatDate(row.createdAtMs)}</td>
                        {ACCOUNT_COLUMNS.map(({ key, values }) => {
                          const value = row[key];
                          const labels: Readonly<Record<string, string>> = values;
                          return <td key={key} className="p-3">{value && Object.hasOwn(labels, value) ? labels[value] : "Chưa có dữ liệu"}</td>;
                        })}
                      </tr>)}</tbody>
                    </table>
                  </div>}
              </section>
            ) : tab === "deletions" ? (
              <section aria-label="Tiến độ xóa tài khoản">
                {deletions.length === 0 ? <p>Chưa có yêu cầu phù hợp.</p> :
                  <ul className="space-y-2">{deletions.map(row => <li key={row.uid} className="rounded-xl border border-slate-200 bg-white p-4">
                    <p className="break-all font-mono text-sm">{row.uid}</p><p>{row.status ? DELETION_LABELS[row.status] : "Chưa có trạng thái"}</p>
                    <p className="text-sm text-slate-600">Thời điểm yêu cầu · {formatDate(row.requestedAtMs)}</p>
                    {row.status !== "COMPLETED" && row.lastErrorAtMs != null &&
                      <p className="text-sm">Lần xử lý gần nhất gặp lỗi · {formatDate(row.lastErrorAtMs)}. Máy chủ sẽ thử lại.</p>}
                  </li>)}</ul>}
              </section>
            ) : tab === "system" && system ? (
              <section className="rounded-xl border border-slate-200 bg-white p-4" aria-label="Cấu hình hiện hành">
                <dl className="grid gap-4 sm:grid-cols-2">
                  <div><dt>API</dt><dd>{system.apiVersion} · {system.status === "AVAILABLE" ? "Đang phản hồi" : "Chưa khả dụng"}</dd></div>
                  <div><dt>Môi trường</dt><dd>{system.environment ?? "Chưa có dữ liệu"}</dd></div>
                  <div><dt>Sẵn sàng</dt><dd>{system.ready === null ? "Chưa có dữ liệu" : system.ready ? "Sẵn sàng" : "Chưa sẵn sàng"}</dd></div>
                  <div><dt>Firestore</dt><dd>{system.firestore === "AVAILABLE" ? "Kết nối được" : "Chưa có dữ liệu"}</dd></div>
                  <div><dt>Cấu hình cập nhật</dt><dd>{formatDate(system.configurationUpdatedAtMs)}</dd></div>
                  <div><dt>Phiên bản Android tối thiểu</dt><dd>{system.minSupportedVersionCode}</dd></div>
                  <div><dt>Phiên bản Android mới nhất</dt><dd>{system.latestVersionCode}</dd></div>
                  {Object.entries({ ...system.featureFlags, ...system.capabilities }).map(([name, enabled]) =>
                    <div key={name}><dt className="break-all">{name}</dt><dd>{enabled ? "Đang bật" : "Đang tắt"}</dd></div>)}
                </dl>
              </section>
            ) : tab === "test-accounts" ? (
              <section aria-label="Danh sách tài khoản thử" className="rounded-2xl border border-slate-200 bg-white p-6">
                {testAccounts.length === 0 ? <p>Chưa có tài khoản thử đã khởi tạo.</p> : (
                  <ul className="space-y-4">
                    {testAccounts.map(account => (
                      <li key={account.uid} className="break-words">
                        <p className="font-mono text-sm">{account.uid}</p>
                        <p>{account.hasTrial ? "Đã cấp dùng thử" : "Chưa cấp dùng thử"} · {Object.hasOwn(ENTITLEMENT_LABELS, account.state) ? ENTITLEMENT_LABELS[account.state] : "Quyền chưa xác định"}</p>
                        <p className="text-sm text-slate-600">
                          Phiên bản quyền {account.revision}
                          {account.validUntilMs !== null &&
                            ` · Có hiệu lực đến ${DATE_TIME.format(account.validUntilMs)}`}
                        </p>
                        {account.source && account.source !== "none" &&
                          <p className="text-sm text-slate-600">Nguồn xác minh {account.source === "google_play" ? "Google Play" : "Dùng thử"}</p>}
                        {account.trialStartedAtMs != null && account.trialExpiresAtMs != null &&
                          <p className="text-sm text-slate-600">
                            Dùng thử từ {DATE_TIME.format(account.trialStartedAtMs)} đến {DATE_TIME.format(account.trialExpiresAtMs)}
                          </p>}
                        {account.entitlementUpdatedAtMs != null &&
                          <p className="text-sm text-slate-600">Quyền cập nhật lúc {DATE_TIME.format(account.entitlementUpdatedAtMs)}</p>}
                        {account.history && <details className="mt-2 text-sm">
                          <summary className="cursor-pointer font-medium">Lịch sử quyền gần đây</summary>
                          {account.history.length === 0 ? <p>Chưa có lịch sử revision.</p> : (
                            <ol className="mt-2 space-y-1">
                              {account.history.map(change => (
                                <li key={change.revision}>
                                  {DATE_TIME.format(change.updatedAtMs)} · {Object.hasOwn(ENTITLEMENT_LABELS, change.state)
                                    ? ENTITLEMENT_LABELS[change.state] : "Quyền chưa xác định"}
                                  {change.validUntilMs !== null && ` · Hết hạn ${DATE_TIME.format(change.validUntilMs)}`}
                                </li>
                              ))}
                            </ol>
                          )}
                        </details>}
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            ) : tab === "banks" && banks.length === 0 ? (
              <p className="rounded-2xl border border-slate-200 bg-white p-6 text-sm text-slate-600">Chưa có dữ liệu ngân hàng.</p>
            ) : tab === "banks" ? (
              <section aria-label="Danh sách ngân hàng" tabIndex={0} className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
                {savingBank && <p role="status" className="px-4 py-2 text-sm">Đang lưu thay đổi...</p>}
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-600">
                    <tr>
                      <th scope="col" className="px-4 py-3">Ngân hàng</th>
                      <th scope="col" className="px-4 py-3">Trạng thái</th>
                      <th scope="col" className="px-4 py-3">Lý do cập nhật (audit)</th>
                      <th scope="col" className="px-4 py-3">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody>
                    {banks.map((b) => (
                      <tr key={b.bankId} className="border-b border-slate-100 last:border-0">
                        <td className="px-4 py-3 font-medium">
                          {bankLogo(b.bankId) && <img className="mr-2 inline-block rounded bg-white object-contain" src={bankLogo(b.bankId)}
                            alt="" width="32" height="32" loading="lazy" />}
                          {b.displayName}
                          <span className="block font-mono text-xs text-slate-500">{b.bankId} · {b.parserVersion}</span>
                          <span className="block text-xs text-slate-600">{formatDate(b.updatedAtMs || null)}</span>
                        </td>
                        <td className="px-4 py-3">
                          <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-medium text-amber-900">
                            {b.status}
                          </span>
                        </td>
                        <td className="px-4 py-3">
                          <select
                            aria-label={`Lý do cập nhật ${b.displayName}`}
                            disabled={savingBank}
                            value={bankReason[b.bankId] ?? ""}
                            onChange={(e) => setBankReason((prev) => ({ ...prev, [b.bankId]: e.target.value }))}
                            className="w-full min-w-32 rounded border border-slate-300 px-2 py-1 text-xs"
                          >
                            <option value="">Chọn lý do</option>
                            {REASON_OPTIONS}
                          </select>
                        </td>
                        <td className="px-4 py-3">
                          <div className="flex gap-2">
                            <button
                              type="button"
                              disabled={savingBank || b.status === "DISABLED" || b.status === "TEMPORARILY_UNSUPPORTED"}
                              onClick={() => handleUpdateBank(b.bankId, "TEMPORARILY_UNSUPPORTED")}
                              className="rounded border border-slate-300 px-2 py-1 text-xs hover:bg-slate-100"
                            >
                              Tạm dừng
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </section>
            ) : tab === "support" ? (
              <section className="rounded-2xl border border-slate-200 bg-white p-6">
                <h2 className="text-lg font-semibold">Yêu cầu hỗ trợ</h2>
                {tickets.length === 0 ? (
                  <p className="mt-2 text-sm text-slate-600">Chưa có yêu cầu hỗ trợ nào.</p>
                ) : (
                  <ul className="mt-4 space-y-3">
                    {tickets.map((t) => (
                      <li key={t.ticketId} className="rounded-xl border border-slate-200 p-4 text-sm">
                        <p className="font-semibold">{t.status ? SUPPORT_LABELS[t.status] : "Chưa có trạng thái"}</p>
                        <p className="mt-1 break-words text-slate-700">{t.message}</p>
                        <p className="break-all text-xs text-slate-600">{t.ticketId}</p>
                        <p className="text-xs text-slate-600">Tạo {formatDate(t.createdAtMs)} · Cập nhật {formatDate(t.updatedAtMs)}</p>
                        {t.appVersion && <p className="mt-1 text-xs text-slate-500">App v{t.appVersion}</p>}
                        {t.status && t.status !== "CLOSED" && <form key={t.status} onSubmit={e => void handleSupportUpdate(e, t)}>
                          <fieldset disabled={savingTicket !== null} className="mt-3 grid gap-2 sm:grid-cols-2">
                            <label className="grid gap-1">
                              Trạng thái xử lý
                              <select name="status" defaultValue={t.status} className="rounded border border-slate-300 px-2 py-1">
                                {SUPPORT_STATUSES.filter(status => t.status === "OPEN" || status !== "OPEN")
                                  .map(status => <option key={status} value={status}>{SUPPORT_LABELS[status]}</option>)}
                              </select>
                            </label>
                            <label className="grid gap-1">
                              Lý do cập nhật
                              <select name="reason" required defaultValue="" className="rounded border border-slate-300 px-2 py-1">
                                <option value="" disabled>Chọn lý do</option>
                                {REASON_OPTIONS}
                              </select>
                            </label>
                            <button type="submit" className="justify-self-start rounded border border-slate-300 px-3 py-1 disabled:opacity-60">
                              {savingTicket === t.ticketId ? "Đang lưu..." : "Lưu trạng thái"}
                            </button>
                          </fieldset>
                        </form>}
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            ) : tab === "audit" ? (
              <section className="rounded-2xl border border-slate-200 bg-white p-6">
                <h2 className="text-lg font-semibold">Nhật ký audit (append-only)</h2>
                {audits.length === 0 ? (
                  <p className="mt-2 text-sm text-slate-600">{nextCursor ? "Chưa có kết quả ở trang này. Có thể xem tiếp trang sau." : "Chưa có bản ghi audit phù hợp."}</p>
                ) : (
                  <ul className="mt-4 space-y-3">
                    {audits.map((a) => (
                      <li key={a.eventId} className="rounded-xl border border-slate-200 p-4 text-sm">
                        <details>
                          <summary className="cursor-pointer break-all font-semibold">
                            {Object.hasOwn(AUDIT_LABELS, a.action) ? AUDIT_LABELS[a.action as keyof typeof AUDIT_LABELS] : "Bản ghi cũ"}
                            {a.targetId ? ` · ${a.targetId}` : ""}
                          </summary>
                          <p className="mt-1 break-words text-slate-700">Lý do: {isAdminReason(a.reason) ? ADMIN_REASON_LABELS[a.reason] : "Bản ghi cũ"}</p>
                          <p className="mt-1 break-words text-xs text-slate-500">Người thực hiện · {a.actorRole ?? "Chưa có vai trò"}{a.actorUid && ` (${a.actorUid})`}</p>
                          <p className="mt-1 text-xs text-slate-600">{formatDate(a.createdAtMs)} · {a.result && Object.hasOwn(AUDIT_RESULT_LABELS, a.result) ? AUDIT_RESULT_LABELS[a.result] : "Chưa có kết quả"}</p>
                          {a.correlationId && <p className="break-all text-xs text-slate-600">{a.correlationId}</p>}
                        </details>
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            ) : null}
            {!loading && !loadFailed && (cursor || nextCursor) && <nav aria-label="Phân trang" className="flex gap-2">
              {cursor && <button type="button" className="rounded border border-slate-300 px-3 py-2 text-sm" onClick={() => changePage()}>Trang đầu</button>}
              {nextCursor && <button type="button" className="rounded border border-slate-300 px-3 py-2 text-sm" onClick={() => changePage(nextCursor)}>Trang sau</button>}
            </nav>}
          </>
        )}
      </main>
      </div>
    </div>
  );
}

function AccountEntitlement({ account }: { account: TestAccount }) {
  return <dl className="mt-4 grid gap-3 text-sm sm:grid-cols-2">
    <div><dt>Ngày tạo</dt><dd>{formatDate(account.createdAtMs)}</dd></div>
    <div><dt>Quyền hiện tại</dt><dd>{Object.hasOwn(ENTITLEMENT_LABELS, account.state) ? ENTITLEMENT_LABELS[account.state] : "Chưa có dữ liệu"}</dd></div>
    <div><dt>Hạn quyền</dt><dd>{formatDate(account.validUntilMs)}</dd></div>
    <div><dt>Quyền bắt đầu</dt><dd>{formatDate(account.entitlementStartedAtMs)}</dd></div>
    <div><dt>Phiên bản quyền</dt><dd>{account.revision}</dd></div>
    <div><dt>Nguồn xác minh</dt><dd>{account.source === "google_play" ? "Google Play" : account.source === "trial" ? "Dùng thử" : "Chưa có dữ liệu"}</dd></div>
    <div><dt>Đồng bộ gần nhất</dt><dd>{formatDate(account.entitlementUpdatedAtMs)}</dd></div>
    <div><dt>Dùng thử bắt đầu</dt><dd>{formatDate(account.trialStartedAtMs)}</dd></div>
    <div><dt>Dùng thử hết hạn</dt><dd>{formatDate(account.trialExpiresAtMs)}</dd></div>
    <div className="sm:col-span-2"><dt>Lịch sử quyền gần đây</dt>
      <dd>{account.history?.length ? <ol className="space-y-1">
        {account.history.map(change => <li key={change.revision}>
          v{change.revision} · {formatDate(change.updatedAtMs)} · {Object.hasOwn(ENTITLEMENT_LABELS, change.state)
            ? ENTITLEMENT_LABELS[change.state] : "Chưa có dữ liệu"}
        </li>)}
      </ol> : "Chưa có lịch sử"}</dd></div>
  </dl>;
}

function StatBox({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-5">
      <p className="text-xs font-medium text-slate-500">{label}</p>
      <p className="mt-2 text-2xl font-bold text-slate-900">{value}</p>
    </div>
  );
}
