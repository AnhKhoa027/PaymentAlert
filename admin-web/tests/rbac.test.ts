import { describe, expect, it, vi } from "vitest";
import { createAdminApiClient } from "../src/api";
import { canAccessTab } from "../src/rbac";

describe("admin RBAC & authenticated API client", () => {
  it("keeps exact account identifiers in the POST body and scopes pagination to the filters", async () => {
    const mockFetch = vi.fn(async () => ({ ok: true, status: 200, json: async () => ({ items: [], nextCursor: null }) }));
    const client = createAdminApiClient("https://api.example.com", mockFetch);
    const filters = { accountStatus: "DISABLED", trialStatus: "EXPIRED", from: 100, to: 200 };
    const signal = new AbortController().signal;
    await client.getAccounts("synthetic-token", "page", signal, filters);
    await client.getAccounts("synthetic-token", undefined, signal, filters, { email: "user@example.test" });
    expect(mockFetch).toHaveBeenNthCalledWith(1,
      "https://api.example.com/v1/admin/accounts?cursor=page&accountStatus=DISABLED&trialStatus=EXPIRED&from=100&to=200",
      expect.objectContaining({ signal: expect.any(AbortSignal) }));
    expect(mockFetch).toHaveBeenNthCalledWith(2,
      "https://api.example.com/v1/admin/accounts/search?accountStatus=DISABLED&trialStatus=EXPIRED&from=100&to=200",
      expect.objectContaining({ method: "POST", body: JSON.stringify({ email: "user@example.test" }), signal: expect.any(AbortSignal) }));
  });
  it("accepts only server-confirmed admin roles for the current session", async () => {
    const mockFetch = vi.fn(async () => ({ ok: true, status: 200, json: async () => ({ role: "support_admin" }) }));
    const client = createAdminApiClient("https://api.example.com", mockFetch);

    expect(await client.getSession(null)).toMatchObject({ ok: false, code: "UNAUTHENTICATED" });
    expect(mockFetch).not.toHaveBeenCalled();
    expect(await client.getSession("synthetic-token")).toEqual({ ok: true, data: { role: "support_admin" } });
    expect(mockFetch).toHaveBeenCalledWith(
      "https://api.example.com/v1/admin/session",
      expect.objectContaining({ headers: expect.objectContaining({ Authorization: "Bearer synthetic-token" }) }),
    );
    mockFetch.mockResolvedValueOnce({ ok: true, status: 200, json: async () => ({ role: "unknown" }) });
    expect(await client.getSession("synthetic-token")).toMatchObject({ ok: false, code: "INVALID_SESSION" });
  });

  it("preserves unauthorized status when an intermediary returns a non-JSON response", async () => {
    const client = createAdminApiClient("https://api.example.com", async () => ({
      ok: false, status: 401, json: async () => { throw new SyntaxError(); },
    }));

    expect(await client.getSession("synthetic-token")).toMatchObject({ ok: false, status: 401, code: "HTTP_401" });
  });

  it("never sends bearer tokens to an unsafe API base", async () => {
    for (const base of [
      "http://admin.example.com",
      "http://127.0.0.1:5001",
      "https://user@api.example.com",
      "https://api.example.com?path=other",
      "https://api.example.com#fragment",
    ]) {
      const mockFetch = vi.fn();
      const result = await createAdminApiClient(base, mockFetch).getOverview("synthetic-token");
      expect(result).toMatchObject({ ok: false, code: "INVALID_API_URL" });
      expect(mockFetch).not.toHaveBeenCalled();
    }
  });

  it("allows loopback HTTP only when explicitly configured for development", async () => {
    const mockFetch = vi.fn(async () => ({ ok: true, status: 200, json: async () => ({}) }));
    const client = createAdminApiClient("http://127.0.0.1:5001/demo/api", mockFetch, true);
    expect((await client.getOverview("synthetic-token")).ok).toBe(true);
    expect(mockFetch).toHaveBeenCalledWith(
      "http://127.0.0.1:5001/demo/api/v1/admin/overview",
      expect.objectContaining({ redirect: "error" }),
    );
  });

  it("restricts tabs accurately by role", () => {
    expect(canAccessTab("super_admin", "overview")).toBe(true);
    expect(canAccessTab("super_admin", "audit")).toBe(true);
    expect(canAccessTab("support_admin", "support")).toBe(true);
    expect(canAccessTab("support_admin", "banks")).toBe(false);
    expect(canAccessTab("product_admin", "banks")).toBe(true);
    expect(canAccessTab("product_admin", "audit")).toBe(false);
    expect(canAccessTab("readonly_analyst", "overview")).toBe(true);
    expect(canAccessTab("readonly_analyst", "audit")).toBe(true);
    expect(canAccessTab("readonly_analyst", "banks")).toBe(false);
    expect(canAccessTab("super_admin", "test-accounts")).toBe(true);
    expect(canAccessTab("support_admin", "test-accounts")).toBe(false);
    expect(canAccessTab("product_admin", "test-accounts")).toBe(false);
    expect(canAccessTab("readonly_analyst", "test-accounts")).toBe(false);
  });

  it("requests test accounts through the authenticated backend", async () => {
    const mockFetch = vi.fn(async () => ({ ok: true, status: 200, json: async (): Promise<unknown> => ({ items: [] }) }));
    const client = createAdminApiClient("https://api.example.com", mockFetch);
    expect(await client.getTestAccounts(null)).toMatchObject({ status: 401 });
    expect(mockFetch).not.toHaveBeenCalled();
    expect(await client.getTestAccounts("synthetic-token")).toEqual({ ok: true, data: { items: [] } });
    expect(mockFetch).toHaveBeenCalledWith("https://api.example.com/v1/admin/test-accounts",
      expect.objectContaining({ headers: expect.objectContaining({ Authorization: "Bearer synthetic-token" }) }));
    mockFetch.mockResolvedValueOnce({ ok: true, status: 200, json: async () => ({ items: [null] }) });
    expect(await client.getTestAccounts("synthetic-token")).toMatchObject({ ok: false, code: "INVALID_RESPONSE" });
    const account = { uid: "fixture-uid", hasTrial: false, state: "SUBSCRIPTION_REVOKED", validUntilMs: null,
      revision: 3, source: "google_play", entitlementUpdatedAtMs: 1000,
      history: [{ revision: 3, state: "SUBSCRIPTION_REVOKED", source: "google_play", validUntilMs: null, updatedAtMs: 1000 }] };
    mockFetch.mockResolvedValueOnce({ ok: true, status: 200, json: async () => ({ items: [account] }) });
    expect(await client.getTestAccounts("synthetic-token")).toEqual({ ok: true, data: { items: [account] } });
    mockFetch.mockResolvedValueOnce({ ok: true, status: 200, json: async () =>
      ({ items: [{ ...account, history: [{ ...account.history[0], updatedAtMs: "1000" }] }] }) });
    expect(await client.getTestAccounts("synthetic-token")).toMatchObject({ ok: false, code: "INVALID_RESPONSE" });
  });

  it("blocks admin API calls when unauthenticated without invoking fetch", async () => {
    const mockFetch = vi.fn();
    const client = createAdminApiClient("https://api.example.com", mockFetch);

    const res = await client.getOverview(null);
    expect(res.ok).toBe(false);
    if (!res.ok) {
      expect(res.status).toBe(401);
      expect(res.code).toBe("UNAUTHENTICATED");
    }
    expect(mockFetch).not.toHaveBeenCalled();
  });

  it("fails closed when server returns 403 for wrong admin role", async () => {
    const mockFetch = vi.fn(async () => ({
      ok: false,
      status: 403,
      json: async () => ({ code: "FORBIDDEN", message: "Không có quyền." }),
    }));
    const client = createAdminApiClient("https://api.example.com", mockFetch);

    const res = await client.getAuditLogs("token-support-only");
    expect(res.ok).toBe(false);
    if (!res.ok) {
      expect(res.status).toBe(403);
      expect(res.code).toBe("FORBIDDEN");
    }
    expect(mockFetch).toHaveBeenCalledWith(
      "https://api.example.com/v1/admin/audit",
      expect.objectContaining({
        headers: expect.objectContaining({ Authorization: "Bearer token-support-only" }),
      }),
    );
  });

  it("requires audit reason before patching bank metadata", async () => {
    const mockFetch = vi.fn();
    const client = createAdminApiClient("https://api.example.com", mockFetch);

    const res = await client.updateBankMetadata("tok-admin", "mbbank", {
      status: "TEMPORARILY_UNSUPPORTED",
      reason: "no",
    });
    expect(res.ok).toBe(false);
    if (!res.ok) {
      expect(res.code).toBe("REASON_REQUIRED");
    }
    expect(await client.updateBankMetadata("tok-admin", "../audit", {
      status: "EXPERIMENTAL", reason: "RESOLUTION",
    })).toMatchObject({ ok: false, code: "INVALID_BANK_ID" });
    expect(await client.updateBankMetadata("tok-admin", "mbbank", {
      status: "EXPERIMENTAL", reason: "a".repeat(301),
    })).toMatchObject({ ok: false, code: "REASON_REQUIRED" });
    expect(mockFetch).not.toHaveBeenCalled();
  });

  it("validates the ticket ID and audit reason before sending an authenticated status update", async () => {
    const mockFetch = vi.fn(async () => ({ ok: true, status: 200, json: async () => ({ status: "CLOSED" }) }));
    const client = createAdminApiClient("https://api.example.com", mockFetch);
    const ticketId = "c4a40a54-f398-4316-baa9-2a4d8054eb45";
    expect(await client.updateSupportStatus("synthetic-token", "../audit", "CLOSED", "RESOLUTION")).toMatchObject({
      ok: false, code: "INVALID_TICKET_ID",
    });
    expect(await client.updateSupportStatus("synthetic-token", ticketId, "CLOSED", "Nội dung tổng hợp ngoài danh sách")).toMatchObject({
      ok: false, code: "REASON_REQUIRED",
    });
    expect(mockFetch).not.toHaveBeenCalled();
    expect(await client.updateSupportStatus("synthetic-token", ticketId, "CLOSED", "RESOLUTION")).toMatchObject({
      ok: true, data: { status: "CLOSED" },
    });
    expect(mockFetch).toHaveBeenCalledWith(
      `https://api.example.com/v1/admin/support/${ticketId}`,
      expect.objectContaining({
        method: "PATCH",
        headers: expect.objectContaining({ Authorization: "Bearer synthetic-token" }),
        body: JSON.stringify({ status: "CLOSED", reason: "RESOLUTION" }),
      }),
    );
  });
});
