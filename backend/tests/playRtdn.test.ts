import assert from "node:assert/strict";
import test from "node:test";
import { createPlayRtdnHandler } from "../src/playRtdn.js";
import { GooglePlayDeveloperApiVerifier } from "../src/playVerifier.js";
import type { ApiRequest } from "../src/types.js";

test("routes Play Pub/Sub renewals without a product ID and drops malformed or test events", async () => {
  const requests: ApiRequest[] = [];
  const dispatch = createPlayRtdnHandler(async request => {
    requests.push(request);
    return { status: 200, body: {} };
  });
  const event = {
    packageName: "vn.paymentalert.app",
    eventTimeMillis: "1700000000000",
    subscriptionNotification: { notificationType: 2, purchaseToken: "synthetic-token" },
  };
  await dispatch("test", { ...event, subscriptionNotification: undefined, testNotification: {} });
  await dispatch("invalid", { ...event, eventTimeMillis: "not-time" });
  await dispatch("renewal", event);
  assert.equal(requests.length, 1);
  assert.deepEqual(requests[0]?.body, {
    packageName: event.packageName, eventTimeMs: 1700000000000,
    notificationType: 2, purchaseToken: "synthetic-token",
  });
});

test("rejects a Play account mismatch before acknowledging a purchase", async () => {
  let calls = 0;
  const verifier = new GooglePlayDeveloperApiVerifier({
    getAccessToken: async () => "synthetic-access-token",
    fetchImpl: async () => {
      calls++;
      return {
        ok: true, status: 200,
        async json() {
          return {
            subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
            externalAccountIdentifiers: { obfuscatedExternalAccountId: "different-account" },
            lineItems: [{ productId: "monthly", expiryTime: "2030-01-01T00:00:00Z" }],
          };
        },
      };
    },
  });
  const result = await verifier.verifySubscription({
    packageName: "vn.paymentalert.app", productId: "monthly",
    purchaseToken: "synthetic-token", expectedAccountId: "current-account",
  });
  assert.equal(result.valid, false);
  assert.equal(calls, 1);
});

test("RTDN retry sanitizes sensitive errors from upstream services", async () => {
  const dispatch = createPlayRtdnHandler(async () => { throw new Error("synthetic-private-token"); });
  await assert.rejects(dispatch("retry", {
    packageName: "vn.paymentalert.app", eventTimeMillis: "1700000000000",
    subscriptionNotification: { notificationType: 2, purchaseToken: "synthetic-private-token" },
  }), { message: "RTDN processing failed" });
});
