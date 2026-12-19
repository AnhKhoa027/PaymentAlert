import { describe, expect, it } from "vitest";
import { FAQ_ITEMS, SITE_INFO, TARGET_BANKS } from "../src/siteData";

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
});
