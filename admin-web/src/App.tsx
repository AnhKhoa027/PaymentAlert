import { type FormEvent, useEffect, useMemo, useRef, useState } from "react";
import { ADMIN_REASON_LABELS, createAdminApiClient, isAdminReason, SUPPORT_STATUSES, type AdminApiResult, type OverviewStats, type SupportStatus, type SupportTicketItem } from "./api";
import { canAccessTab, type AdminRole, type AdminTab, type AuditEvent, type BankMetadata } from "./rbac";

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? "";
const REASON_OPTIONS = Object.entries(ADMIN_REASON_LABELS).map(([value, label]) =>
  <option key={value} value={value}>{label}</option>);
const SUPPORT_LABELS: Record<SupportStatus, string> = {
  OPEN: "Đang mở",
  IN_REVIEW: "Đang xử lý",
  CLOSED: "Đã đóng",
};
const TABS: { id: AdminTab; label: string }[] = [
  { id: "overview", label: "Tổng quan" },
  { id: "banks", label: "Ngân hàng & Parser" },
  { id: "support", label: "Yêu cầu hỗ trợ" },
  { id: "audit", label: "Nhật ký audit" },
];

interface AdminSession {
  token: string;
  role: AdminRole;
}

export function App() {
  const api = useMemo(() => createAdminApiClient(API_BASE, undefined, import.meta.env.DEV), []);
  // Keep admin session token strictly in memory (never stored in localStorage or logged).
  const sessionRef = useRef<AdminSession | null>(null);
  const [session, setSession] = useState<AdminSession | null>(null);
  const [tokenInput, setTokenInput] = useState("");
  const [tab, setTab] = useState<AdminTab>("overview");
  const [reload, setReload] = useState(0);
  const [loading, setLoading] = useState(false);
  const [loadFailed, setLoadFailed] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const [overview, setOverview] = useState<OverviewStats | null>(null);
  const [banks, setBanks] = useState<BankMetadata[]>([]);
  const [tickets, setTickets] = useState<SupportTicketItem[]>([]);
  const [audits, setAudits] = useState<AuditEvent[]>([]);
  const [bankReason, setBankReason] = useState<Record<string, string>>({});
  const [savingBank, setSavingBank] = useState(false);
  const [savingTicket, setSavingTicket] = useState<string | null>(null);
  const mutationPending = savingBank || savingTicket !== null;

  function clearSession(error: string | null = null) {
    sessionRef.current = null;
    setSession(null);
    setTokenInput("");
    setOverview(null);
    setBanks([]);
    setTickets([]);
    setAudits([]);
    setBankReason({});
    setSavingBank(false);
    setSavingTicket(null);
    setLoading(false);
    setLoadFailed(false);
    setErrorMsg(error);
    setStatusMsg(error ? null : "Đã đăng xuất và xóa phiên trên trình duyệt.");
  }

  function showError(error: { status: number; code: string; message: string }) {
    if (error.status === 401) {
      clearSession("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
    } else {
      setErrorMsg(`[${error.code}] ${error.message}`);
    }
  }

  useEffect(() => {
    if (!session || !canAccessTab(session.role, tab)) return;
    let active = true;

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

    switch (tab) {
      case "overview": void load(api.getOverview(session.token), setOverview); break;
      case "banks": void load(api.getPublicConfig(), data => setBanks(Array.isArray(data.banks) ? data.banks : [])); break;
      case "support": void load(api.getSupportTickets(session.token), data => setTickets(Array.isArray(data.items) ? data.items : [])); break;
      case "audit": void load(api.getAuditLogs(session.token), data => setAudits(Array.isArray(data.items) ? data.items : [])); break;
    }
    return () => { active = false; };
  }, [api, reload, session, tab]);

  function loadTab(target: AdminTab) {
    setLoading(true);
    setLoadFailed(false);
    setErrorMsg(null);
    setStatusMsg(null);
    setTab(target);
    setReload(current => current + 1);
  }

  async function handleSignIn(e: FormEvent) {
    e.preventDefault();
    if (loading || sessionRef.current) return;
    const candidate = tokenInput.trim();
    if (!candidate) {
      setErrorMsg("Vui lòng nhập Firebase Admin ID Token.");
      return;
    }
    setLoading(true);
    setErrorMsg(null);
    setStatusMsg(null);
    const result = await api.getSession(candidate);
    if (!result.ok) {
      setErrorMsg(`[${result.code}] ${result.message}`);
      setLoading(false);
      return;
    }
    const nextSession = { token: candidate, role: result.data.role };
    sessionRef.current = nextSession;
    setTab(canAccessTab(nextSession.role, "overview") ? "overview" : "support");
    setSession(nextSession);
    setTokenInput("");
    setStatusMsg("Đã xác thực với máy chủ quản trị.");
  }

  async function handleUpdateBank(bankId: string, status: "EXPERIMENTAL" | "TEMPORARILY_UNSUPPORTED") {
    if (!session || !canAccessTab(session.role, "banks") || mutationPending) return;
    const reason = bankReason[bankId] ?? "";
    setSavingBank(true);
    setErrorMsg(null);
    setStatusMsg(null);
    const res = await api.updateBankMetadata(session.token, bankId, { status, reason });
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
    setSavingTicket(ticket.ticketId);
    setErrorMsg(null);
    setStatusMsg(null);
    const result = await api.updateSupportStatus(session.token, ticket.ticketId, status, reason);
    if (sessionRef.current !== session) return;
    if (result.ok) {
      form.reset();
      setTickets(current => current.map(item => item.ticketId === ticket.ticketId ? result.data : item));
      setStatusMsg("Đã lưu trạng thái yêu cầu hỗ trợ.");
    } else {
      showError(result);
    }
    setSavingTicket(null);
  }

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-6 py-4">
          <div>
            <h1 className="text-xl font-bold text-merchant">PaymentAlert Admin</h1>
            <p className="text-xs text-slate-600">
              Quyền vai trò (RBAC) được kiểm tra hoàn toàn ở máy chủ — không truy cập lịch sử giao dịch ngân hàng
            </p>
          </div>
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
      </header>

      <main className="mx-auto max-w-6xl space-y-6 px-6 py-6">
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
              Nhập Firebase ID Token của tài khoản quản trị đã được cấp custom claim vai trò phía server. Token chỉ giữ trong bộ nhớ tab hiện tại.
            </p>
            <form onSubmit={handleSignIn} className="mt-4 space-y-3">
              <label htmlFor="admin-token" className="block text-sm font-medium text-slate-700">
                Firebase Admin ID Token
              </label>
              <input
                id="admin-token"
                type="password"
                autoComplete="off"
                required
                disabled={loading}
                value={tokenInput}
                onChange={(e) => setTokenInput(e.target.value)}
                placeholder="Dán ID token..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
              <button
                type="submit"
                disabled={loading}
                className="w-full rounded-lg bg-merchant px-4 py-2 text-sm font-semibold text-white hover:opacity-95 disabled:opacity-60"
              >
                {loading ? "Đang xác thực..." : "Đăng nhập"}
              </button>
            </form>
          </section>
        ) : (
          <>
            <nav aria-label="Điều hướng quản trị" className="flex flex-wrap gap-2">
              {TABS.filter(item => canAccessTab(session.role, item.id)).map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => { if (tab !== item.id) loadTab(item.id); }}
                  aria-current={tab === item.id ? "page" : undefined}
                  disabled={mutationPending}
                  className={`rounded-lg px-4 py-2 text-sm font-medium transition ${
                    tab === item.id
                      ? "bg-merchant text-white"
                      : "border border-slate-200 bg-white text-slate-700 hover:bg-slate-100"
                  }`}
                >
                  {item.label}
                </button>
              ))}
            </nav>

            {loading ? (
              <p role="status" className="text-sm text-slate-600">Đang tải dữ liệu từ máy chủ...</p>
            ) : loadFailed ? (
              <button type="button" onClick={() => loadTab(tab)} className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium hover:bg-slate-100">
                Tải lại dữ liệu
              </button>
            ) : tab === "overview" && overview ? (
              <section className="grid gap-4 md:grid-cols-4">
                <StatBox label="Tổng lượt dùng thử" value={String(overview.totalTrials)} />
                <StatBox label="Thuê bao đang hoạt động" value={String(overview.activeSubscriptions)} />
                <StatBox label="Yêu cầu hỗ trợ đang mở" value={String(overview.openSupportTickets)} />
                <StatBox label="Yêu cầu xóa TK chờ xử lý" value={String(overview.pendingDeletionRequests)} />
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
                          {b.displayName} <span className="font-mono text-xs text-slate-500">({b.parserVersion})</span>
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
                              disabled={savingBank}
                              onClick={() => handleUpdateBank(b.bankId, "TEMPORARILY_UNSUPPORTED")}
                              className="rounded border border-slate-300 px-2 py-1 text-xs hover:bg-slate-100"
                            >
                              Tạm dừng
                            </button>
                            <button
                              type="button"
                              disabled={savingBank}
                              onClick={() => handleUpdateBank(b.bankId, "EXPERIMENTAL")}
                              className="rounded border border-slate-300 px-2 py-1 text-xs hover:bg-slate-100"
                            >
                              Experimental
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
                        <p className="font-semibold">{t.category} • {SUPPORT_LABELS[t.status]}</p>
                        <p className="mt-1 break-words text-slate-700">{t.message}</p>
                        {t.appVersion && <p className="mt-1 text-xs text-slate-500">App v{t.appVersion}</p>}
                        <form key={t.status} onSubmit={e => void handleSupportUpdate(e, t)}>
                          <fieldset disabled={savingTicket !== null} className="mt-3 grid gap-2 sm:grid-cols-2">
                            <label className="grid gap-1">
                              Trạng thái xử lý
                              <select name="status" defaultValue={t.status} className="rounded border border-slate-300 px-2 py-1">
                                {SUPPORT_STATUSES.map(status => <option key={status} value={status}>{SUPPORT_LABELS[status]}</option>)}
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
                        </form>
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            ) : tab === "audit" ? (
              <section className="rounded-2xl border border-slate-200 bg-white p-6">
                <h2 className="text-lg font-semibold">Nhật ký audit (append-only)</h2>
                {audits.length === 0 ? (
                  <p className="mt-2 text-sm text-slate-600">Chưa có bản ghi audit nào.</p>
                ) : (
                  <ul className="mt-4 space-y-3">
                    {audits.map((a) => (
                      <li key={a.eventId} className="rounded-xl border border-slate-200 p-4 text-sm">
                        <p className="font-semibold">{a.action} → {a.targetId}</p>
                        <p className="mt-1 break-words text-slate-700">Lý do: {isAdminReason(a.reason) ? ADMIN_REASON_LABELS[a.reason] : "Bản ghi cũ"}</p>
                        <p className="mt-1 break-words text-xs text-slate-500">Người thực hiện: {a.actorRole} ({a.actorUid})</p>
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            ) : null}
          </>
        )}
      </main>
    </div>
  );
}

function StatBox({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-5">
      <p className="text-xs font-medium text-slate-500">{label}</p>
      <p className="mt-2 text-2xl font-bold text-slate-900">{value}</p>
    </div>
  );
}
