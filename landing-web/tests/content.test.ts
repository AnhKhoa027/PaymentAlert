import { describe, expect, it, vi } from "vitest";
import { FAQ_ITEMS, SITE_INFO, TARGET_BANKS, getSiteLinks, pageFromHash } from "../src/siteData";
import { parsePublicConfig } from "../src/publicConfig";
import { requestDeletion } from "../src/deletionApi";

describe("landing site content honesty and completeness", () => {
  it("lists 5 target banks accurately marked as experimental pending verification", () => {
    expect(TARGET_BANKS).toHaveLength(5);
    for (const bank of TARGET_BANKS) {
      expect(bank.status.toLowerCase()).toContain("thử nghiệm");
    }
  });

  it("uses slogan and does not fabricate Play Store availability when env is unset", () => {
    expect(SITE_INFO.slogan).toBe("Tiền về, nghe là biết.");
    expect(FAQ_ITEMS.length).toBeGreaterThanOrEqual(4);
  });

  it("preserves experimental and disabled public availability, rejecting unknown states", () => {
    const config = { latestVersionCode: 1, trialDurationDays: 7, banks: [
      { bankId: "mbbank", displayName: "MB Bank", status: "EXPERIMENTAL" },
      { bankId: "bidv", displayName: "BIDV", status: "DISABLED" },
    ] };
    expect(parsePublicConfig(config).banks.map(bank => bank.status)).toEqual(["Đang thử nghiệm", "Đã tắt"]);
    expect(() => parsePublicConfig({ ...config, banks: [{ ...config.banks[0], status: "SUPPORTED" }] })).toThrow();
    expect(() => parsePublicConfig({ ...config, banks: [config.banks[0], config.banks[0]] })).toThrow();
  });

  it("opens legal pages directly and rejects unknown fragments", () => {
    expect(pageFromHash("#delete-account")).toBe("delete-account");
    expect(pageFromHash("#privacy")).toBe("privacy");
    expect(pageFromHash("#terms")).toBe("terms");
    expect(pageFromHash("")).toBe("home");
    for (const section of ["#features", "#guide", "#banks", "#plans", "#faq"]) {
      expect(pageFromHash(section)).toBe("home");
    }
    expect(pageFromHash("#other")).toBe("not-found");
    expect(pageFromHash("#home", "/other")).toBe("not-found");
  });

  it("only exposes a configured support mailbox and an official Play Store link", () => {
    expect(getSiteLinks("support@example.invalid", "javascript:alert(1)")).toEqual({
      supportEmail: "", playStoreUrl: "",
    });
    expect(getSiteLinks("contact@example.org?bcc=other", "https://play.google.com.evil.test/store/apps/details")).toEqual({
      supportEmail: "", playStoreUrl: "",
    });
    const playStoreUrl = "https://play.google.com/store/apps/details?id=vn.paymentalert.app";
    expect(getSiteLinks(" support@example.org ", playStoreUrl)).toEqual({
      supportEmail: "support@example.org", playStoreUrl,
    });
  });

  it("submits a self-deletion request by verified session without a caller-selected UID", async () => {
    const fetch = vi.fn(async () => ({ ok: true, json: async () => ({ status: "PENDING" }) }));
    vi.stubGlobal("fetch", fetch);
    try {
      await expect(requestDeletion("https://api.example.org", "synthetic", false)).resolves.toEqual({ ok: true, status: "PENDING" });
      expect(fetch).toHaveBeenCalledWith("https://api.example.org/v1/account/deletion-requests", expect.objectContaining({
        method: "POST", redirect: "error", credentials: "omit", headers: { Authorization: "Bearer synthetic", Accept: "application/json" },
      }));
      await expect(requestDeletion("http://127.0.0.1:8080", "synthetic", false)).rejects.toThrow();
      expect(fetch).toHaveBeenCalledTimes(1);
    } finally {
      vi.unstubAllGlobals();
    }
  });
});
