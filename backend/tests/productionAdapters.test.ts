import assert from "node:assert/strict";
import test from "node:test";
import {
  FirestoreBackendStore,
  GooglePlayDeveloperApiVerifier,
  InMemoryBackendStore,
  createHttpHandler,
  createApiRouter,
  mapPlaySubscriptionState,
  type FirestoreDocSnapshotLike,
  type FirestoreLike,
  type FirestoreQuerySnapshotLike,
  type HttpOutgoingResponse,
} from "../src/index.js";

function createFakeFirestore(rejectAuditWrite = false, rejectHistoryWrite = false) {
  const collections = new Map<string, Map<string, Record<string, unknown>>>();
  const touchedCollections = new Set<string>();
  const auditRefs = new WeakSet<object>();
  const historyRefs = new WeakSet<object>();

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
          const ref = {
            async get() {
              return makeSnap(col.get(id));
            },
            async set(data: Record<string, unknown>, options?: { merge?: boolean }) {
              if (rejectAuditWrite && path === "adminAudit") throw new Error("Audit write failed");
              col.set(id, options?.merge ? { ...(col.get(id) ?? {}), ...data } : { ...data });
            },
          };
          if (path === "adminAudit") auditRefs.add(ref);
          if (path.endsWith("/changes")) historyRefs.add(ref);
          return ref;
        },
        async get() {
          return { docs: Array.from(col.values()).map((d) => makeSnap(d)) };
        },
        where(field, _op, value) {
          return {
            async get() {
              return { docs: Array.from(col.values()).filter(doc => doc[field] === value).map(makeSnap) };
            },
          };
        },
        orderBy(field) {
          return { async get() { return { docs: [...col.values()].map(makeSnap) }; }, limit(count) {
            return { async get() {
              return { docs: [...col.values()].sort((first, second) => Number(second[field]) - Number(first[field]))
                .slice(0, count).map(makeSnap) };
            } };
          } };
        },
      };
    },
    async runTransaction(fn) {
      const writes: Array<() => void> = [];
      const result = await fn({
        async get<T extends FirestoreDocSnapshotLike | FirestoreQuerySnapshotLike>(ref: { get(): Promise<T> }) {
          return ref.get();
        },
        set(ref, data, options) {
          if (rejectAuditWrite && auditRefs.has(ref)) throw new Error("Audit write failed");
          if (rejectHistoryWrite && historyRefs.has(ref)) throw new Error("History write failed");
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

  const first = await store.activateTrial({
    uid: "u1",
    activatedAtMs: 1000,
    expiresAtMs: 2000,
    source: "user_explicit_activation",
  });
  const second = await store.activateTrial({
    uid: "u1",
    activatedAtMs: 5000,
    expiresAtMs: 9000,
    source: "user_explicit_activation",
  });
  assert.equal(first.granted, true);
  assert.equal(second.alreadyActivated, true);
  assert.equal(second.trial?.expiresAtMs, first.trial.expiresAtMs);
  assert.equal(second.entitlement.state, "TRIAL_EXPIRED");
  assert.equal((await store.getEntitlement("u1"))?.validUntilMs, first.trial.expiresAtMs);
  assert.deepEqual(await store.listEntitlementChanges("u1"), [{
    revision: 1, state: "TRIAL_ACTIVE", source: "trial", validUntilMs: 2000, updatedAtMs: 1000,
  }]);

  const stats = await store.getOverviewStats();
  assert.equal(stats.totalTrials, 1);
  assert.ok(!touchedCollections.has("transactions"));
  assert.ok(!touchedCollections.has("rawNotifications"));
});

test("Firestore rolls back purchase and entitlement when the revision write fails", async () => {
  const { db } = createFakeFirestore(false, true);
  const store = new FirestoreBackendStore(db);
  const uid = "synthetic-rollback";
  const purchaseTokenHash = "synthetic-rollback-purchase";
  await assert.rejects(store.applyPurchaseEvent({
    uid, purchaseTokenHash, productId: "paymentalert_monthly", packageName: "vn.paymentalert.app",
    state: "SUBSCRIPTION_ACTIVE", validUntilMs: 5000, acknowledged: true, lastEventTimeMs: 1000, updatedAtMs: 1000,
  }, true), /History write failed/);
  assert.equal(await store.getPurchase(purchaseTokenHash), null);
  assert.equal(await store.getEntitlement(uid), null);
  assert.deepEqual(await store.listEntitlementChanges(uid), []);
});

test("admin bank metadata stays unchanged when its audit write fails", async () => {
  const { db } = createFakeFirestore(true);
  const store = new FirestoreBackendStore(db);
  const router = createApiRouter({
    store,
    purchaseVerifier: { async verifySubscription() { throw new Error("Unexpected Play request"); } },
    expectedPackageName: "vn.paymentalert.app",
    allowedProductIds: new Set(),
  });

  await assert.rejects(router({
    method: "PATCH",
    path: "/v1/admin/banks/mbbank",
    headers: {},
    auth: { uid: "admin-test", role: "product_admin", authTimeSeconds: 0 },
    body: { status: "DISABLED", reason: "CORRECTION" },
    requestId: "audit-failure",
  }), /Audit write failed/);
  assert.equal((await store.getPublicConfig()).banks.find(bank => bank.bankId === "mbbank")?.status, "EXPERIMENTAL");
});

test("GooglePlayDeveloperApiVerifier reads subscriptionsv2 and acknowledges only when explicitly requested", async () => {
  const calls: Array<{ url: string; method: string }> = [];
  const verifier = new GooglePlayDeveloperApiVerifier({
    getAccessToken: async () => "ya29.fake-access-token",
    nowProvider: () => calls.length === 0 ? 1_700_000_000_000 : 1_700_000_000_200,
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
          startTime: "2023-11-01T00:00:00Z",
          linkedPurchaseToken: "synthetic-previous-purchase",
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
  assert.equal(ok.acknowledged, false);
  assert.equal(ok.startedAtMs, Date.UTC(2023, 10, 1));
  assert.match(ok.linkedPurchaseTokenHash ?? "", /^[a-f0-9]{64}$/);
  assert.ok(!JSON.stringify(ok).includes("synthetic-previous-purchase"));
  assert.equal(ok.eventTimeMs, 1_700_000_000_000);
  assert.equal(calls.length, 1);
  assert.ok(calls[0]!.url.includes("purchases/subscriptionsv2/tokens/tok_abc123456789"));
  await verifier.acknowledgeSubscription({
    purchaseToken: "tok_abc123456789", productId: "paymentalert_monthly", packageName: "vn.paymentalert.app",
  });
  assert.equal(calls.length, 2);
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

test("the explicit Play acknowledgement call reports an upstream failure", async () => {
  const verifier = new GooglePlayDeveloperApiVerifier({
    getAccessToken: async () => "synthetic-access-token",
    fetchImpl: async (_url, init) => init?.method === "POST"
      ? { ok: false, status: 503, json: async () => ({}) }
      : { ok: true, status: 200, json: async () => ({
        subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
        acknowledgementState: "ACKNOWLEDGEMENT_STATE_PENDING",
        lineItems: [{ productId: "paymentalert_monthly", expiryTime: "2027-01-19T00:00:00Z" }],
      }) },
  });
  await assert.rejects(verifier.acknowledgeSubscription({ purchaseToken: "synthetic-purchase-token",
    productId: "paymentalert_monthly", packageName: "vn.paymentalert.app" }), /acknowledgement/);
});

test("createHttpHandler verifies bearer tokens, blocks forged RTDN, and guards JSON errors/size", async () => {
  const store = new InMemoryBackendStore(1_700_000_000_000);
  const handler = createHttpHandler({
    store,
    allowedWebOrigins: new Set(["https://admin.example.test"]),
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

test("browser preflight permits only configured origins and never grants admin access", async () => {
  const handler = createHttpHandler({
    store: new InMemoryBackendStore(),
    purchaseVerifier: { async verifySubscription() { throw new Error("Unexpected verification"); } },
    expectedPackageName: "vn.paymentalert.app",
    allowedProductIds: new Set(),
    authVerifier: { async verifyBearerToken() { return null; } },
    rtdnVerifier: { async verifyPushRequest() { return false; } },
    allowedWebOrigins: new Set(["https://admin.example.test"]),
  });
  const origin = "https://admin.example.test";
  const url = "/v1/admin/banks/mb";
  const headers = {
    origin,
    "access-control-request-method": "PATCH",
    "access-control-request-headers": "authorization,content-type",
  };

  const preflight = createMockResponse();
  await handler({ method: "OPTIONS", url, headers }, preflight.res);
  assert.equal(preflight.getStatus(), 204);
  assert.equal(preflight.getHeaders()["access-control-allow-origin"], origin);
  assert.match(preflight.getHeaders()["access-control-allow-headers"] ?? "", /Authorization/i);
  assert.match(preflight.getHeaders()["vary"] ?? "", /Origin/i);

  const denied = createMockResponse();
  await handler({ method: "OPTIONS", url, headers: { ...headers, origin: "https://untrusted.example.test" } }, denied.res);
  assert.equal(denied.getStatus(), 403);
  assert.equal(denied.getHeaders()["access-control-allow-origin"], undefined);

  const actual = createMockResponse();
  await handler({ method: "PATCH", url, headers: { origin } }, actual.res);
  assert.equal(actual.getStatus(), 401);
  assert.equal(actual.getHeaders()["access-control-allow-origin"], origin);
});
