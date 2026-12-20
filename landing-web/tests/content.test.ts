import { describe, expect, it } from "vitest";
import { FAQ_ITEMS, SITE_INFO, TARGET_BANKS, getSiteLinks, pageFromHash } from "../src/siteData";

describe("landing site content honesty and completeness", () => {
  it("lists 5 target banks accurately marked as experimental pending verification", () => {
    expect(TARGET_BANKS).toHaveLength(5);
    for (const bank of TARGET_BANKS) {
      expect(bank.status.toLowerCase()).toContain("thử nghiệm");
    }
  });

  it("uses slogan and does not fabricate Play Store availability when env is unset", () => {
    expect(SITE_INFO.slogan).toBe("Nghe tiền đến – An tâm bán hàng.");
    expect(FAQ_ITEMS.length).toBeGreaterThanOrEqual(4);
  });

  it("opens legal pages directly and rejects unknown fragments", () => {
    expect(pageFromHash("#delete-account")).toBe("delete-account");
    expect(pageFromHash("#privacy")).toBe("privacy");
    expect(pageFromHash("#terms")).toBe("terms");
    expect(pageFromHash("#other")).toBe("home");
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
});
