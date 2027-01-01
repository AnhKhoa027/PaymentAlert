export const DELETION_STATES = {
  PENDING: "Đã tiếp nhận. Yêu cầu đang chờ xử lý.",
  PROCESSING: "Yêu cầu đang được xử lý.",
  COMPLETED: "Máy chủ đã hoàn tất yêu cầu.",
};

export async function requestDeletion(base: string, token: string, allowLocal: boolean) {
  const url = new URL(base);
  const loopback = allowLocal && url.protocol === "http:" && /^(localhost|127\.0\.0\.1)$/.test(url.hostname);
  if ((url.protocol !== "https:" && !loopback) || url.username || url.password || url.hash || url.search || !token) {
    throw new Error("Không thể xác nhận kết nối an toàn.");
  }
  const response = await fetch(`${url.href.replace(/\/+$/, "")}/v1/account/deletion-requests`, {
    method: "POST", credentials: "omit", redirect: "error", cache: "no-store",
    headers: { Authorization: `Bearer ${token}`, Accept: "application/json" },
    signal: AbortSignal.timeout(10_000),
  });
  if (!response.ok) return { ok: false, status: response.status } as const;
  const payload: unknown = await response.json();
  if (!payload || typeof payload !== "object" || !("status" in payload) ||
    typeof payload.status !== "string" || !Object.hasOwn(DELETION_STATES, payload.status)) {
    return { ok: false, status: 0 } as const;
  }
  return { ok: true, status: payload.status as keyof typeof DELETION_STATES } as const;
}
