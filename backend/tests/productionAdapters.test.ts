import assert from "node:assert/strict";
import test from "node:test";
import {
  FirestoreBackendStore,
  GooglePlayDeveloperApiVerifier,
  InMemoryBackendStore,
  createHttpHandler,
  mapPlaySubscriptionState,
  type FirestoreDocSnapshotLike,
  type FirestoreLike,
  type HttpOutgoingResponse,
} from "../src/index.js";

function createFakeFirestore() {
  const collections = new Map<string, Map<string, Record<string, unknown>>>();
  const touchedCollections = new Set<string>();

  function getCol(path: string) {
    touchedCollections.add(path);
    let col = collections.get(path);
    if (!col) {
      col = new Map();
      collections.set(path, col);
    }
    return col;
  }

  function makeSnap(data: Record<string, unknown> | undefined): FirestoreDocSnapshotLike {
    return { exists: data !== undefined, data: () => (data ? { ...data } : undefined) };
  }

  const db: FirestoreLike = {
    collection(path: string) {
      const col = getCol(path);
      return {
        doc(id: string) {
          return {
            async get() {
              return makeSnap(col.get(id));
            },
            async set(data: Record<string, unknown>, options?: { merge?: boolean }) {
              col.set(id, options?.merge ? { ...(col.get(id) ?? {}), ...data } : { ...data });
            },
          };
        },
        async get() {
          return { docs: Array.from(col.values()).map((d) => makeSnap(d)) };
        },
      };
    },
    async runTransaction(fn) {
      const writes: Array<() => void> = [];
      const result = await fn({
        async get(ref) {
          return ref.get();
        },
        set(ref, data, options) {
          writes.push(() => {
            void ref.set(data, options);
          });
        },
      });
      for (const apply of writes) apply();
      return result;
    },
  };

  return { db, touchedCollections };
}

function createMockResponse() {
  const headers: Record<string, string> = {};
  let statusCode = 200;
  let body: unknown = undefined;
  const res: HttpOutgoingResponse = {
    status(code) {
      statusCode = code;
      return res;
    },
    setHeader(name, value) {
      headers[name.toLowerCase()] = value;
    },
    json(payload) {
      body = payload;
    },
  };
  return { res, getStatus: () => statusCode, getBody: () => body, getHeaders: () => headers };
}

test("FirestoreBackendStore keeps trials idempotent via transaction and never touches bank tx collections", async () => {
  const { db, touchedCollections } = createFakeFirestore();
  const store = new FirestoreBackendStore(db);

  const first = await store.saveTrialIfAbsent({
    uid: "u1",
    activatedAtMs: 1000,
    expiresAtMs: 2000,
    source: "user_explicit_activation",
  });
  const second = await store.saveTrialIfAbsent({
    uid: "u1",
    activatedAtMs: 5000,
    expiresAtMs: 9000,
    source: "user_explicit_activation",
  });
  assert.equal(second.expiresAtMs, first.expiresAtMs);

  const stats = await store.getOverviewStats();
  assert.equal(stats.totalTrials, 1);
  assert.ok(!touchedCollections.has("transactions"));
  assert.ok(!touchedCollections.has("rawNotifications"));
});

test("GooglePlayDeveloperApiVerifier queries subscriptionsv2, acknowledges active purchase, and fails closed", async () => {
  const calls: Array<{ url: string; method: string }> = [];
  const verifier = new GooglePlayDeveloperApiVerifier({
    getAccessToken: async () => "ya29.fake-access-token",
    nowProvider: () => 1_700_000_000_000,
    fetchImpl: async (url, init) => {
      calls.push({ url, method: init?.method ?? "GET" });
      if (url.includes(":acknowledge")) {
        return { ok: true, status: 204, json: async () => ({}) };
      }
      return {
        ok: true,
        status: 200,
        json: async () => ({
          subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
          acknowledgementState: "ACKNOWLEDGEMENT_STATE_PENDING",
          lineItems: [
            {
              productId: "paymentalert_monthly",
              expiryTime: "2027-01-19T00:00:00Z",
              autoRenewingPlan: { autoRenewEnabled: true },
            },
          ],
        }),
      };
    },
  });

  const ok = await verifier.verifySubscription({
    purchaseToken: "tok_abc123456789",
    productId: "paymentalert_monthly",
    packageName: "vn.paymentalert.app",
  });
  assert.equal(ok.valid, true);
  assert.equal(ok.state, "SUBSCRIPTION_ACTIVE");
  assert.equal(ok.acknowledged, true);
  assert.equal(calls.length, 2);
  assert.ok(calls[0]!.url.includes("purchases/subscriptionsv2/tokens/tok_abc123456789"));
  assert.ok(calls[1]!.url.includes(":acknowledge"));

  // Fail closed when Play API returns error
  const failingVerifier = new GooglePlayDeveloperApiVerifier({
    getAccessToken: async () => "ya29.fake-access-token",
    fetchImpl: async () => ({ ok: false, status: 404, json: async () => ({}) }),
  });
  const bad = await failingVerifier.verifySubscription({
    purchaseToken: "tok_invalid",
    productId: "paymentalert_monthly",
    packageName: "vn.paymentalert.app",
  });
  assert.equal(bad.valid, false);
  assert.equal(bad.state, "ENTITLEMENT_UNKNOWN");
  assert.equal(mapPlaySubscriptionState("SUBSCRIPTION_STATE_CANCELED"), "SUBSCRIPTION_CANCELED");
  assert.equal(mapPlaySubscriptionState("SUBSCRIPTION_STATE_IN_GRACE_PERIOD"), "SUBSCRIPTION_GRACE_PERIOD");
});

test("createHttpHandler verifies bearer tokens, blocks forged RTDN, and guards JSON errors/size", async () => {
  const store = new InMemoryBackendStore(1_700_000_000_000);
  const handler = createHttpHandler({
    store,
    purchaseVerifier: {
      async verifySubscription(p) {
        return {
          valid: true,
          state: "SUBSCRIPTION_ACTIVE",
          validUntilMs: 1_800_000_000_000,
          autoRenewing: true,
          productId: p.productId,
          packageName: p.packageName,
          acknowledged: true,
          eventTimeMs: 1_700_000_000_000,
        };
      },
    },
    expectedPackageName: "vn.paymentalert.app",
    allowedProductIds: new Set(["paymentalert_monthly"]),
    authVerifier: {
      async verifyBearerToken(token) {
        if (token === "valid-admin") return { uid: "adm1", role: "super_admin", authTimeSeconds: 1_700_000_000 };
        return null;
      },
    },
    rtdnVerifier: {
      async verifyPushRequest(headers) {
        return headers["x-pubsub-auth"] === "verified";
      },
    },
  });

  // Bad JSON -> 400 with safe envelope
  const badJson = createMockResponse();
  await handler({ method: "POST", url: "/v1/trial/activate", headers: {}, rawBody: "{broken" }, badJson.res);
  assert.equal(badJson.getStatus(), 400);
  assert.equal((badJson.getBody() as { code: string }).code, "INVALID_JSON");
  assert.equal(badJson.getHeaders()["x-content-type-options"], "nosniff");

  // Oversized body -> 413
  const big = createMockResponse();
  await handler({ method: "POST", url: "/v1/support", headers: {}, rawBody: "x".repeat(70 * 1024) }, big.res);
  assert.equal(big.getStatus(), 413);

  // Forged RTDN -> 401
  const forgedRtdn = createMockResponse();
  await handler({ method: "POST", url: "/v1/rtdn", headers: {}, body: {} }, forgedRtdn.res);
  assert.equal(forgedRtdn.getStatus(), 401);

  // Invalid Bearer token -> 401
  const invalidTok = createMockResponse();
  await handler({ method: "GET", url: "/v1/admin/overview", headers: { authorization: "Bearer bad" } }, invalidTok.res);
  assert.equal(invalidTok.getStatus(), 401);

  // Valid admin Bearer token -> 200
  const okAdmin = createMockResponse();
  await handler({ method: "GET", url: "/v1/admin/overview", headers: { authorization: "Bearer valid-admin" } }, okAdmin.res);
  assert.equal(okAdmin.getStatus(), 200);
});
