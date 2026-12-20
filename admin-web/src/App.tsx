import { type FormEvent, useEffect, useMemo, useState } from "react";
import { createAdminApiClient, SUPPORT_STATUSES, type OverviewStats, type SupportStatus, type SupportTicketItem } from "./api";
import type { AdminTab, AuditEvent, BankMetadata } from "./rbac";

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? "";
const SUPPORT_LABELS: Record<SupportStatus, string> = {
  OPEN: "Đang mở",
  IN_REVIEW: "Đang xử lý",
  CLOSED: "Đã đóng",
};

export function App() {
  const api = useMemo(() => createAdminApiClient(API_BASE, undefined, import.meta.env.DEV), []);
  // Keep admin session token strictly in memory (never stored in localStorage or logged).
  const [idToken, setIdToken] = useState<string | null>(null);
  const [tokenInput, setTokenInput] = useState("");
  const [tab, setTab] = useState<AdminTab>("overview");
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const [overview, setOverview] = useState<OverviewStats | null>(null);
  const [banks, setBanks] = useState<BankMetadata[]>([]);
  const [tickets, setTickets] = useState<SupportTicketItem[]>([]);
  const [audits, setAudits] = useState<AuditEvent[]>([]);
  const [bankReason, setBankReason] = useState<Record<string, string>>({});
  const [savingTicket, setSavingTicket] = useState<string | null>(null);

  async function loadTabData(targetTab: AdminTab, token: string) {
    setLoading(true);
    setErrorMsg(null);
    setStatusMsg(null);

    if (targetTab === "overview") {
      const res = await api.getOverview(token);
      if (!res.ok) {
        setOverview(null);
        setErrorMsg(`[${res.code}] ${res.message}`);
      } else {
        setOverview(res.data);
      }
    } else if (targetTab === "banks") {
      const res = await api.getPublicConfig();
      if (!res.ok) {
        setBanks([]);
        setErrorMsg(`[${res.code}] ${res.message}`);
      } else {
        setBanks(Array.isArray(res.data.banks) ? res.data.banks : []);
      }
    } else if (targetTab === "support") {
      const res = await api.getSupportTickets(token);
      if (!res.ok) {
        setTickets([]);
        setErrorMsg(`[${res.code}] ${res.message}`);
      } else {
        setTickets(Array.isArray(res.data.items) ? res.data.items : []);
      }
    } else if (targetTab === "audit") {
      const res = await api.getAuditLogs(token);
      if (!res.ok) {
        setAudits([]);
        setErrorMsg(`[${res.code}] ${res.message}`);
      } else {
        setAudits(Array.isArray(res.data.items) ? res.data.items : []);
      }
    }
    setLoading(false);
  }

  useEffect(() => {
    if (!idToken) return;
    void loadTabData(tab, idToken);
  }, [tab, idToken]);

  async function handleSignIn(e: FormEvent) {
    e.preventDefault();
    const candidate = tokenInput.trim();
    if (!candidate) {
      setErrorMsg("Vui lòng nhập Firebase Admin ID Token.");
      return;
    }
    setLoading(true);
    setErrorMsg(null);
    const probe = await api.getOverview(candidate);
    if (probe.ok) {
      setTab("overview");
      setOverview(probe.data);
    } else {
      const supportProbe = probe.status === 403 ? await api.getSupportTickets(candidate) : probe;
      if (!supportProbe.ok) {
        setErrorMsg(`[${supportProbe.code}] ${supportProbe.message}`);
        setLoading(false);
        return;
      }
      setTab("support");
    }
    setIdToken(candidate);
    setTokenInput("");
    setStatusMsg("Đã xác thực với máy chủ quản trị.");
    setLoading(false);
  }

  function handleSignOut() {
    setIdToken(null);
    setTokenInput("");
    setOverview(null);
    setBanks([]);
    setTickets([]);
    setAudits([]);
    setErrorMsg(null);
    setStatusMsg("Đã đăng xuất và xóa phiên trên trình duyệt.");
  }

  async function handleUpdateBank(bankId: string, status: BankMetadata["status"]) {
    if (!idToken) return;
    const reason = bankReason[bankId] ?? "";
    setLoading(true);
    setErrorMsg(null);
    setStatusMsg(null);
    const res = await api.updateBankMetadata(idToken, bankId, { status, reason });
    if (!res.ok) {
      setErrorMsg(`[${res.code}] ${res.message}`);
    } else {
      setBanks((prev) => prev.map((b) => (b.bankId === bankId ? res.data : b)));
      setBankReason((prev) => ({ ...prev, [bankId]: "" }));
      setStatusMsg(`Đã cập nhật ${bankId} và ghi nhật ký audit.`);
    }
    setLoading(false);
  }

  async function handleSupportUpdate(e: FormEvent<HTMLFormElement>, ticket: SupportTicketItem) {
    e.preventDefault();
    if (!idToken || savingTicket) return;
    const form = e.currentTarget;
    const fields = new FormData(form);
    const status = SUPPORT_STATUSES.find(value => value === fields.get("status"));
    const reason = fields.get("reason");
    if (!status || typeof reason !== "string") return;
    setSavingTicket(ticket.ticketId);
    setErrorMsg(null);
    setStatusMsg(null);
    try {
      const result = await api.updateSupportStatus(idToken, ticket.ticketId, status, reason);
      if (result.ok) {
        form.reset();
        setTickets(current => current.map(item => item.ticketId === ticket.ticketId ? result.data : item));
        setStatusMsg("Đã lưu trạng thái yêu cầu hỗ trợ.");
      } else {
        setErrorMsg(result.message);
      }
    } finally {
      setSavingTicket(null);
    }
  }

  const tabs: { id: AdminTab; label: string }[] = [
    { id: "overview", label: "Tổng quan" },
    { id: "banks", label: "Ngân hàng & Parser" },
    { id: "support", label: "Yêu cầu hỗ trợ" },
    { id: "audit", label: "Nhật ký audit" },
  ];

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
          {idToken && (
            <button
              type="button"
              onClick={handleSignOut}
              disabled={savingTicket !== null}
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

        {!idToken ? (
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
              {tabs.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setTab(item.id)}
                  aria-current={tab === item.id ? "page" : undefined}
                  disabled={savingTicket !== null}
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
            ) : tab === "overview" && overview ? (
              <section className="grid gap-4 md:grid-cols-4">
                <StatBox label="Tổng lượt dùng thử" value={String(overview.totalTrials)} />
                <StatBox label="Thuê bao đang hoạt động" value={String(overview.activeSubscriptions)} />
                <StatBox label="Yêu cầu hỗ trợ đang mở" value={String(overview.openSupportTickets)} />
                <StatBox label="Yêu cầu xóa TK chờ xử lý" value={String(overview.pendingDeletionRequests)} />
              </section>
            ) : tab === "banks" ? (
              <section className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-600">
                    <tr>
                      <th className="px-4 py-3">Ngân hàng</th>
                      <th className="px-4 py-3">Trạng thái</th>
                      <th className="px-4 py-3">Lý do cập nhật (audit)</th>
                      <th className="px-4 py-3">Thao tác</th>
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
                          <input
                            type="text"
                            aria-label={`Lý do cập nhật ${b.displayName}`}
                            value={bankReason[b.bankId] ?? ""}
                            onChange={(e) => setBankReason((prev) => ({ ...prev, [b.bankId]: e.target.value }))}
                            placeholder="Nhập lý do (tối thiểu 5 ký tự)"
                            className="w-full rounded border border-slate-300 px-2 py-1 text-xs"
                          />
                        </td>
                        <td className="px-4 py-3">
                          <div className="flex gap-2">
                            <button
                              type="button"
                              onClick={() => handleUpdateBank(b.bankId, "TEMPORARILY_UNSUPPORTED")}
                              className="rounded border border-slate-300 px-2 py-1 text-xs hover:bg-slate-100"
                            >
                              Tạm dừng
                            </button>
                            <button
                              type="button"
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
                        <p className="mt-1 text-slate-700">{t.message}</p>
                        <p className="mt-1 text-xs text-slate-500">App v{t.appVersion}</p>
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
                              <input name="reason" required minLength={5} maxLength={300} className="rounded border border-slate-300 px-2 py-1" />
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
                        <p className="mt-1 text-slate-700">Lý do: {a.reason}</p>
                        <p className="mt-1 text-xs text-slate-500">Actor: {a.actorRole} ({a.actorUid})</p>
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
