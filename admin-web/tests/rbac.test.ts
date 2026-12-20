import { describe, expect, it, vi } from "vitest";
import { createAdminApiClient } from "../src/api";
import { canAccessTab } from "../src/rbac";

describe("admin RBAC & authenticated API client", () => {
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
    expect(mockFetch).not.toHaveBeenCalled();
  });
});
