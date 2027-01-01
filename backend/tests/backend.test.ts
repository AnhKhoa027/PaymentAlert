import assert from "node:assert/strict";
import test from "node:test";
import {
  TRIAL_DURATION_MS,
  createApiRouter,
  InMemoryBackendStore,
  type PurchaseVerifier,
  type VerifiedPurchaseResult,
} from "../src/index.js";
import { hashPurchaseToken } from "../src/validation.js";

function setupRouter(initialTimeMs = 1_700_000_000_000, verifierResult?: VerifiedPurchaseResult, devTestUids?: ReadonlySet<string>) {
  let now = initialTimeMs;
  const store = new InMemoryBackendStore(now);
  const purchaseVerifier: PurchaseVerifier = {
    async verifySubscription(params) {
      return (
        verifierResult ?? {
          valid: true,
          state: "SUBSCRIPTION_ACTIVE",
          validUntilMs: now + 30 * 24 * 60 * 60 * 1000,
          autoRenewing: true,
          productId: params.productId,
          packageName: params.packageName,
          acknowledged: true,
          eventTimeMs: now,
        }
      );
    },
  };

  const router = createApiRouter({
    store,
    purchaseVerifier,
    expectedPackageName: "vn.paymentalert.app",
    allowedProductIds: new Set(["paymentalert_monthly", "paymentalert_annual"]),
    nowProvider: () => now,
    devTestUids,
  });

  return {
    router,
    store,
    advanceMs(ms: number) {
      now += ms;
    },
    getNow() {
      return now;
    },
  };
}

test("only a super admin can inspect explicitly configured test accounts and their trial", async () => {
  const { router, store, getNow } = setupRouter(undefined, undefined, new Set(["test-uid", "missing-uid"]));
  await store.readAccount("test-uid", getNow(), true);
  await store.readAccount("other-uid", getNow(), true);
  const base = { headers: {}, requestId: "test-accounts", method: "GET", path: "/v1/admin/test-accounts" };
  const auth = { uid: "admin-uid", authTimeSeconds: 1 };
  const superAdmin = { ...auth, role: "super_admin" } as const;

  assert.equal((await router(base)).status, 401);
  assert.equal((await router({ ...base, auth })).status, 403);
  assert.equal((await router({ ...base, auth: { ...auth, role: "readonly_analyst" } })).status, 403);
  assert.equal((await setupRouter().router({ ...base, auth: superAdmin })).status, 404);
  assert.deepEqual((await router({ ...base, auth: superAdmin })).body, { items: [{
    uid: "test-uid", createdAtMs: getNow(), hasTrial: true, state: "TRIAL_ACTIVE",
    validUntilMs: getNow() + TRIAL_DURATION_MS, revision: 1, source: "trial",
    trialStartedAtMs: getNow(), trialExpiresAtMs: getNow() + TRIAL_DURATION_MS, entitlementUpdatedAtMs: getNow(),
    entitlementStartedAtMs: getNow(),
    history: [{ revision: 1, state: "TRIAL_ACTIVE", source: "trial", validUntilMs: getNow() + TRIAL_DURATION_MS,
      updatedAtMs: getNow() }],
  }] });
});

test("account bootstrap rejects non-object JSON and preserves an empty PUT", async () => {
  const { router, store } = setupRouter();
  const base = { headers: {}, requestId: "bootstrap-input", method: "PUT", path: "/v1/account",
    auth: { uid: "test-uid", authTimeSeconds: 1 } };
  for (const body of [null, [], true, 5, "invalid", { autoTrial: null }]) {
    assert.equal((await router({ ...base, body })).status, 400);
  }
  assert.equal(await store.readAccount("test-uid"), null);
  assert.equal((await router(base)).status, 200);
});

test("support agents can update ticket status with an audit entry and retry safely", async () => {
  const { router, store } = setupRouter();
  const base = { headers: {}, requestId: "support-status" };
  const merchant = { uid: "merchant", authTimeSeconds: 1 };
  const created = await router({
    ...base, auth: merchant, method: "POST", path: "/v1/support",
    body: { category: "setup", message: "Cần hướng dẫn cài đặt" },
  });
  assert.equal(created.status, 201);
  const { ticketId } = created.body as { ticketId: string };
  const update = {
    ...base, method: "PATCH", path: `/v1/admin/support/${ticketId}`,
    body: { status: "IN_REVIEW", reason: "INVESTIGATION" },
  };
  const support = { ...merchant, uid: "support", role: "support_admin" as const };
  assert.equal((await router(update)).status, 401);
  assert.equal((await router({ ...update, auth: merchant })).status, 403);
  for (const body of [{ ...update.body, status: "UNKNOWN" }, { status: "CLOSED" },
    { ...update.body, reason: "Nội dung tổng hợp ngoài danh sách" }]) {
    assert.equal((await router({ ...update, auth: support, body })).status, 400);
  }
  assert.equal((await store.listSupportTickets())[0]?.status, "OPEN");
  assert.deepEqual(await store.listAuditEvents(), []);
  const results = await Promise.all([router({ ...update, auth: support }), router({ ...update, auth: support })]);
  assert.deepEqual(results.map(result => result.status), [200, 200]);
  assert.equal((await store.listSupportTickets())[0]?.status, "IN_REVIEW");
  const audits = await store.listAuditEvents();
  assert.equal(audits.length, 1);
  assert.equal(audits[0]?.targetId, ticketId);
  assert.equal(audits[0]?.actorUid, support.uid);
  assert.equal(audits[0]?.action, "UPDATE_SUPPORT_STATUS");
  assert.equal(audits[0]?.reason, "INVESTIGATION");
});

test("admin responses omit legacy ticket text and legacy audit reasons", async () => {
  const { router, store } = setupRouter();
  const ticketId = "aaaaaaaa-0000-0000-0000-000000000000";
  const legacy = "Synthetic legacy private text";
  await store.createSupportTicket({ ticketId, uid: "merchant", category: "setup", message: legacy,
    appVersion: "1.0", diagnosticConsent: false, status: "OPEN", createdAtMs: 1 });
  await store.updateSupportStatus("IN_REVIEW", { eventId: "old", actorUid: "admin", actorRole: "super_admin",
    action: "UPDATE_SUPPORT_STATUS", targetType: "support", targetId: ticketId, reason: legacy, createdAtMs: 1 });
  const base = { headers: {}, auth: { uid: "admin", role: "super_admin" as const, authTimeSeconds: 1 }, requestId: "legacy" };
    const adminAudit = await router({ ...base, method: "GET", path: "/v1/admin/audit?action=UPDATE_SUPPORT_STATUS&actor=admin&target=" + ticketId });
    assert.equal(adminAudit.status, 200);
    assert.deepEqual((adminAudit.body as { items: unknown[] }).items, [ {
      eventId: "old", actorUid: "admin", actorRole: "super_admin", action: "UPDATE_SUPPORT_STATUS",
      targetType: "support", targetId: ticketId, createdAtMs: 1, result: null, reason: null, correlationId: null,
    } ]);
    const analyst = { ...base, auth: { ...base.auth, role: "readonly_analyst" as const }, method: "GET" };
    assert.equal((await router({ ...analyst, path: "/v1/admin/audit?actor=admin" })).status, 403);
    const redacted = await router({ ...analyst, path: "/v1/admin/audit" });
    assert.match(JSON.stringify(redacted.body), /"actorUid":null.*"targetId":null/);
    const successes = await router({ ...base, method: "GET", path: "/v1/admin/audit?result=SUCCEEDED" });
    assert.deepEqual(successes.body, { items: [], nextCursor: null });
  for (const result of [await router({ ...base, method: "GET", path: "/v1/admin/support" }),
    await router({ ...base, method: "GET", path: "/v1/admin/audit" }),
    await router({ ...base, method: "PATCH", path: `/v1/admin/support/${ticketId}`,
      body: { status: "IN_REVIEW", reason: "INVESTIGATION" } })]) {
    assert.equal(result.status, 200);
    assert.ok(!JSON.stringify(result.body).includes(legacy));
  }
});

test("GET /v1/config returns public non-sensitive config with 5 experimental banks", async () => {
  const { router } = setupRouter();
  const res = await router({ method: "GET", path: "/v1/config", headers: {}, requestId: "r1" });
  assert.equal(res.status, 200);
  const body = res.body as { banks: Array<{ status: string }>; trialDurationDays: number };
  assert.equal(body.trialDurationDays, 7);
  assert.equal(body.banks.length, 5);
  assert.ok(body.banks.every((b) => b.status === "EXPERIMENTAL"));
});

test("admin metadata cannot promote a bank without verification evidence", async () => {
  const { router, store } = setupRouter();
  const result = await router({
    method: "PATCH", path: "/v1/admin/banks/mbbank", headers: {}, requestId: "bank-promotion",
    auth: { uid: "synthetic-admin", role: "super_admin", authTimeSeconds: 1 },
    body: { status: "VERIFIED", reason: "INVESTIGATION" },
  });
  assert.equal(result.status, 400);
  assert.equal((result.body as { code: string }).code, "BANK_VERIFICATION_REQUIRED");
  assert.equal((await store.getPublicConfig()).banks.find(bank => bank.bankId === "mbbank")?.status, "EXPERIMENTAL");
  assert.deepEqual(await store.listAuditEvents(), []);
});

test("POST /v1/trial/activate is idempotent and prevents reset after expiration", async () => {
  const { router, advanceMs, getNow } = setupRouter();
  const auth = { uid: "merchant-1", authTimeSeconds: Math.floor(getNow() / 1000) };

  const first = await router({ method: "POST", path: "/v1/trial/activate", headers: {}, auth, requestId: "t1" });
  assert.equal(first.status, 201);
  const firstBody = first.body as { entitlement: { state: string; validUntilMs: number } };
  assert.equal(firstBody.entitlement.state, "TRIAL_ACTIVE");
  assert.equal((firstBody.entitlement as { revision?: number }).revision, 1);

  // Repeat activation (e.g. double tap or app reinstall) keeps original expiry timestamp
  advanceMs(2 * 24 * 60 * 60 * 1000);
  const second = await router({ method: "POST", path: "/v1/trial/activate", headers: {}, auth, requestId: "t2" });
  assert.equal(second.status, 200);
  const secondBody = second.body as { alreadyActivated: boolean; entitlement: { validUntilMs: number } };
  assert.equal(secondBody.alreadyActivated, true);
  assert.equal(secondBody.entitlement.validUntilMs, firstBody.entitlement.validUntilMs);
  assert.equal((secondBody.entitlement as { revision?: number }).revision, 1);

  // After 7 days elapse, entitlement reports TRIAL_EXPIRED
  advanceMs(TRIAL_DURATION_MS);
  const entRes = await router({ method: "GET", path: "/v1/entitlement", headers: {}, auth, requestId: "t3" });
  assert.equal(entRes.status, 200);
  assert.equal((entRes.body as { state: string }).state, "TRIAL_EXPIRED");
});

test("simultaneous trial activation creates a single trial and entitlement", async () => {
  const { router, store, getNow } = setupRouter();
  const auth = { uid: "merchant-concurrent", authTimeSeconds: Math.floor(getNow() / 1000) };
  const results = await Promise.all(["t1", "t2"].map(requestId =>
    router({ method: "POST", path: "/v1/trial/activate", headers: {}, auth, requestId }),
  ));
  assert.deepEqual(results.map(r => r.status).sort(), [200, 201]);
  assert.equal((await store.getEntitlement(auth.uid))?.validUntilMs, getNow() + TRIAL_DURATION_MS);
});

test("explicit and automatic trial activation preserve existing paid and revoked entitlements", async () => {
  const { router, store, getNow } = setupRouter();
  const now = getNow();
  for (const state of ["SUBSCRIPTION_ACTIVE", "SUBSCRIPTION_REVOKED"] as const) {
    const uid = `synthetic-${state}`;
    const auth = { uid, authTimeSeconds: now / 1000 };
    await store.applyPurchaseEvent({
      uid, purchaseTokenHash: uid, packageName: "vn.paymentalert.app", productId: "paymentalert_monthly",
      state, validUntilMs: now + 1000, acknowledged: true, lastEventTimeMs: now, updatedAtMs: now,
    }, false);
    const expected = await store.getEntitlement(uid);
    const request = { headers: {}, auth, requestId: "trial-after-purchase" };
    const results = await Promise.all([
      router({ ...request, method: "POST", path: "/v1/trial/activate" }),
      router({ ...request, method: "PUT", path: "/v1/account", body: { autoTrial: true } }),
    ]);
    for (const result of results) {
      assert.equal(result.status, 200);
      assert.equal((result.body as { trial: unknown }).trial, null);
    }
    assert.deepEqual(await store.getEntitlement(uid), expected);
    assert.equal(await store.getTrial(uid), null);
  }
});

test("automatic trial expires at the exact server deadline and cannot be restarted", async () => {
  const { router, getNow, advanceMs } = setupRouter();
  const start = getNow();
  const auth = { uid: "synthetic-expiry-boundary", authTimeSeconds: start / 1000 };
  const bootstrap = () => router({
    method: "PUT", path: "/v1/account", auth, headers: {}, requestId: "trial-boundary",
    body: { autoTrial: true },
  });
  for (const [elapsed, state] of [
    [0, "TRIAL_ACTIVE"], [TRIAL_DURATION_MS - 1, "TRIAL_ACTIVE"], [1, "TRIAL_EXPIRED"], [1, "TRIAL_EXPIRED"],
  ] as const) {
    advanceMs(elapsed);
    const result = await bootstrap();
    assert.equal(result.status, 200);
    const body = result.body as { trial: unknown; entitlement: { state: string; revision: number } };
    assert.deepEqual(body.trial, { activatedAtMs: start, expiresAtMs: start + 604800000 });
    assert.equal(body.entitlement.state, state);
    assert.equal(body.entitlement.revision, 1);
  }
});

test("POST /v1/purchases/verify rejects invalid inputs and cross-account token reuse", async () => {
  const { router, getNow } = setupRouter();
  const authA = { uid: "user-a", authTimeSeconds: Math.floor(getNow() / 1000) };
  const authB = { uid: "user-b", authTimeSeconds: Math.floor(getNow() / 1000) };

  const badProduct = await router({
    method: "POST",
    path: "/v1/purchases/verify",
    headers: {},
    auth: authA,
    body: { purchaseToken: "tok_1234567890", productId: "unknown_plan", packageName: "vn.paymentalert.app" },
    requestId: "p1",
  });
  assert.equal(badProduct.status, 400);

  const ok = await router({
    method: "POST",
    path: "/v1/purchases/verify",
    headers: {},
    auth: authA,
    body: { purchaseToken: "tok_1234567890", productId: "paymentalert_monthly", packageName: "vn.paymentalert.app" },
    requestId: "p2",
  });
  assert.equal(ok.status, 200);
  assert.equal((ok.body as { entitlement: { state: string } }).entitlement.state, "SUBSCRIPTION_ACTIVE");

  const hijack = await router({
    method: "POST",
    path: "/v1/purchases/verify",
    headers: {},
    auth: authB,
    body: { purchaseToken: "tok_1234567890", productId: "paymentalert_monthly", packageName: "vn.paymentalert.app" },
    requestId: "p3",
  });
  assert.equal(hijack.status, 409);
});

test("POST /v1/rtdn ignores out-of-order events", async () => {
  const { router, getNow, advanceMs } = setupRouter();
  const auth = { uid: "user-rtdn", authTimeSeconds: Math.floor(getNow() / 1000) };
  await router({
    method: "POST",
    path: "/v1/purchases/verify",
    headers: {},
    auth,
    body: { purchaseToken: "tok_rtdn_99999", productId: "paymentalert_annual", packageName: "vn.paymentalert.app" },
    requestId: "rtdn-setup",
  });

  advanceMs(60_000);
  const freshEvent = await router({
    method: "POST",
    path: "/v1/rtdn",
    headers: {},
    body: {
      purchaseToken: "tok_rtdn_99999",
      productId: "paymentalert_annual",
      packageName: "vn.paymentalert.app",
      eventTimeMs: getNow(),
    },
    requestId: "rtdn-new",
  });
  assert.equal(freshEvent.status, 200);
  assert.equal((freshEvent.body as { updated: boolean }).updated, true);

  const staleEvent = await router({
    method: "POST",
    path: "/v1/rtdn",
    headers: {},
    body: {
      purchaseToken: "tok_rtdn_99999",
      productId: "paymentalert_annual",
      packageName: "vn.paymentalert.app",
      eventTimeMs: getNow() - 60_000,
    },
    requestId: "rtdn-old",
  });
  assert.equal(staleEvent.status, 200);
  assert.equal((staleEvent.body as { reason: string }).reason, "out_of_order_event");
});

test("a newer pending or expired event for another purchase preserves valid paid access", async () => {
  const { store, getNow } = setupRouter();
  const now = getNow();
  const first = {
    uid: "synthetic-two-purchases", packageName: "vn.paymentalert.app",
    purchaseTokenHash: "synthetic-monthly", productId: "paymentalert_monthly",
    state: "SUBSCRIPTION_ACTIVE" as const, validUntilMs: now + 1000, acknowledged: true,
    lastEventTimeMs: now, updatedAtMs: now,
  };
  const second = {
    ...first, purchaseTokenHash: "synthetic-annual", productId: "paymentalert_annual",
    validUntilMs: now + 2000, lastEventTimeMs: now + 1, updatedAtMs: now + 1,
  };
  await store.applyPurchaseEvent(first, false);
  await store.applyPurchaseEvent({ ...second, state: "SUBSCRIPTION_PENDING", validUntilMs: null }, false);
  assert.equal((await store.getEntitlement(first.uid))?.productId, first.productId);
  await store.applyPurchaseEvent({ ...second, lastEventTimeMs: now + 2 }, true);
  assert.equal((await store.getEntitlement(first.uid))?.productId, second.productId);
  await store.applyPurchaseEvent({ ...first, state: "SUBSCRIPTION_EXPIRED", lastEventTimeMs: now + 3 }, false);
  assert.equal((await store.getEntitlement(first.uid))?.productId, second.productId);
  await store.applyPurchaseEvent({ ...first, lastEventTimeMs: now + 4 }, false);
  await store.applyPurchaseEvent({ ...second, state: "SUBSCRIPTION_REVOKED", lastEventTimeMs: now + 5 }, false);
  assert.equal((await store.getEntitlement(first.uid))?.productId, first.productId);
  assert.equal((await store.getEntitlement(first.uid))?.state, "SUBSCRIPTION_ACTIVE");
  assert.equal((await store.getEntitlement(first.uid))?.autoRenewing, false);
});

test("verification and renewal cannot restore the rights of a revoked token", async () => {
  const { store, router, getNow, advanceMs } = setupRouter();
  const now = getNow();
  const uid = "synthetic-revoked-subscriber";
  const purchaseToken = "synthetic-revoked-token";
  const packageName = "vn.paymentalert.app";
  const productId = "paymentalert_monthly";
  const verify = (token = purchaseToken) => router({
    method: "POST", path: "/v1/purchases/verify", headers: {}, requestId: "restore",
    auth: { uid, authTimeSeconds: now / 1000 },
    body: { purchaseToken: token, packageName, productId },
  });
  assert.equal((await verify()).status, 200);
  const purchase = await store.getPurchase(hashPurchaseToken(purchaseToken));
  assert.ok(purchase);
  advanceMs(1);
  await store.applyPurchaseEvent({
    ...purchase, state: "SUBSCRIPTION_REVOKED", autoRenewing: false,
    eventSource: "rtdn", lastEventTimeMs: getNow(), updatedAtMs: getNow(),
  }, false);
  const revoked = await store.getEntitlement(uid);
  advanceMs(1);
  const restored = await verify();
  assert.equal(restored.status, 200);
  assert.deepEqual((restored.body as { entitlement: unknown }).entitlement, revoked);
  const renewed = await router({
    method: "POST", path: "/v1/rtdn", headers: {}, requestId: "renewal-after-revocation",
    body: { purchaseToken, packageName, eventTimeMs: getNow(), notificationType: 2 },
  });
  assert.equal(renewed.status, 200);
  assert.deepEqual(await store.getEntitlement(uid), revoked);
  assert.equal((await store.getPurchase(hashPurchaseToken(purchaseToken)))?.state, "SUBSCRIPTION_REVOKED");

  assert.equal((await verify("synthetic-independent-new-token")).status, 200);
  assert.equal((await store.getEntitlement(uid))?.state, "SUBSCRIPTION_ACTIVE");
});

test("an RTDN takes precedence over a verification read started in the same millisecond", async () => {
  const { store, getNow } = setupRouter();
  const now = getNow();
  const verified = {
    uid: "synthetic-shared-timestamp", packageName: "vn.paymentalert.app",
    purchaseTokenHash: "synthetic-shared-timestamp", productId: "paymentalert_monthly",
    state: "SUBSCRIPTION_ACTIVE" as const, validUntilMs: now + 1000, acknowledged: true,
    lastEventTimeMs: now, updatedAtMs: now, eventSource: "verification" as const,
  };
  const rtdn = { ...verified, state: "SUBSCRIPTION_REVOKED" as const, eventSource: "rtdn" as const };
  assert.equal((await store.applyPurchaseEvent(verified, true)).outcome, "applied");
  assert.equal((await store.applyPurchaseEvent(rtdn, false)).outcome, "applied");
  assert.equal((await store.applyPurchaseEvent(rtdn, false)).outcome, "stale");
  assert.equal((await store.applyPurchaseEvent(verified, true)).outcome, "stale");
  assert.equal((await store.getEntitlement(verified.uid))?.state, "SUBSCRIPTION_REVOKED");
});

test("a delayed RTDN cannot overwrite a newer event already committed for the same purchase", async () => {
  const now = 1_700_000_000_000;
  const store = new InMemoryBackendStore(now);
  const token = "synthetic-purchase-token";
  const productId = "paymentalert_monthly";
  const packageName = "vn.paymentalert.app";
  let releaseOldEvent!: () => void;
  const oldEventCanFinish = new Promise<void>(resolve => { releaseOldEvent = resolve; });
  let notifyOldEventStarted!: () => void;
  const oldEventStarted = new Promise<void>(resolve => { notifyOldEventStarted = resolve; });
  let calls = 0;
  const router = createApiRouter({
    store,
    expectedPackageName: packageName,
    allowedProductIds: new Set([productId]),
    nowProvider: () => now,
    purchaseVerifier: {
      async verifySubscription() {
        const call = ++calls;
        if (call === 2) {
          notifyOldEventStarted();
          await oldEventCanFinish;
        }
        return {
          valid: true, state: call === 3 ? "SUBSCRIPTION_EXPIRED" : "SUBSCRIPTION_ACTIVE",
          validUntilMs: now + TRIAL_DURATION_MS, autoRenewing: call !== 3, acknowledged: true,
          productId, packageName, eventTimeMs: now,
        };
      },
    },
  });
  const auth = { uid: "concurrent-subscriber", authTimeSeconds: now / 1000 };
  const request = { method: "POST", headers: {}, requestId: "synthetic" };
  await router({
    ...request, path: "/v1/purchases/verify", auth,
    body: { purchaseToken: token, packageName, productId },
  });
  const rtdn = (eventTimeMs: number) => router({
    ...request, path: "/v1/rtdn", body: { purchaseToken: token, packageName, eventTimeMs },
  });
  const older = rtdn(now + 1);
  await oldEventStarted;
  try {
    assert.equal((await rtdn(now + 2)).status, 200);
  } finally {
    releaseOldEvent();
  }
  await older;
  assert.equal((await store.getEntitlement(auth.uid))?.state, "SUBSCRIPTION_EXPIRED");
  assert.deepEqual((await rtdn(now + 2)).body, { ignored: true, reason: "out_of_order_event" });
  assert.equal(calls, 3);
});

test("RTDN uses fresh Play snapshots across the lifecycle and deduplicates after a manual sync", async () => {
  const now = 1_700_000_000_000;
  let clock = now;
  const store = new InMemoryBackendStore(now);
  const productId = "paymentalert_monthly";
  const packageName = "vn.paymentalert.app";
  const purchaseToken = "synthetic-lifecycle-token";
  const uid = "synthetic-lifecycle-uid";
  let state: VerifiedPurchaseResult["state"] = "SUBSCRIPTION_ACTIVE";
  let verifierCalls = 0;
  const router = createApiRouter({
    store, expectedPackageName: packageName, allowedProductIds: new Set([productId]), nowProvider: () => clock,
    purchaseVerifier: { async verifySubscription() {
      verifierCalls++;
      return { valid: true, state, productId, packageName, validUntilMs: now + TRIAL_DURATION_MS,
        autoRenewing: state === "SUBSCRIPTION_ACTIVE", acknowledged: true, eventTimeMs: clock };
    } },
  });
  const base = { method: "POST", headers: {}, requestId: "lifecycle" };
  const verify = () => router({
    ...base, path: "/v1/purchases/verify", auth: { uid, authTimeSeconds: now / 1000 },
    body: { purchaseToken, productId, packageName },
  });
  const event = (notificationType: number, eventTimeMs: number) => router({
    ...base, path: "/v1/rtdn", body: { purchaseToken, packageName, notificationType, eventTimeMs },
  });
  assert.equal((await verify()).status, 200);
  for (const [type, verifiedState, effectiveState] of [
    [4, "SUBSCRIPTION_ACTIVE", "SUBSCRIPTION_ACTIVE"],
    [2, "SUBSCRIPTION_ACTIVE", "SUBSCRIPTION_ACTIVE"],
    [3, "SUBSCRIPTION_CANCELED", "SUBSCRIPTION_CANCELED"],
    [6, "SUBSCRIPTION_GRACE_PERIOD", "SUBSCRIPTION_GRACE_PERIOD"],
    [5, "SUBSCRIPTION_ON_HOLD", "SUBSCRIPTION_ON_HOLD"],
    [1, "SUBSCRIPTION_ACTIVE", "SUBSCRIPTION_ACTIVE"],
    [13, "SUBSCRIPTION_EXPIRED", "SUBSCRIPTION_EXPIRED"],
    [12, "SUBSCRIPTION_EXPIRED", "SUBSCRIPTION_REVOKED"],
  ] as const) {
    let eventTime = ++clock;
    if (type === 12) {
      // Delivery puts EXPIRED first, then a manual read, then the older REVOKED.
      eventTime -= 2;
      clock++;
      assert.equal((await verify()).status, 200);
    }
    state = verifiedState;
    const before = verifierCalls;
    assert.deepEqual((await event(type, eventTime)).body, { updated: true, state: effectiveState });
    assert.equal((await store.getEntitlement(uid))?.state, effectiveState);
    assert.equal(verifierCalls, before + 1);
    const revision = (await store.getEntitlement(uid))?.revision;
    assert.equal((await event(type, eventTime)).status, 200);
    assert.equal(verifierCalls, before + 1);
    assert.equal((await store.getEntitlement(uid))?.revision, revision);
  }
});

test("a confirmed revocation commits even if a newer Play read committed first", async () => {
  const { store, getNow } = setupRouter();
  const now = getNow();
  const purchase = {
    uid: "synthetic-revoke-race", purchaseTokenHash: "synthetic-revoke-race",
    packageName: "vn.paymentalert.app", productId: "paymentalert_monthly",
    state: "SUBSCRIPTION_ACTIVE" as const, validUntilMs: now + 1000, acknowledged: true,
    eventSource: "verification" as const, verifiedAtMs: now + 2,
    lastEventTimeMs: now + 2, updatedAtMs: now + 2,
  };
  await store.applyPurchaseEvent(purchase, true);
  const revoked = await store.applyPurchaseEvent({
    ...purchase, state: "SUBSCRIPTION_REVOKED", eventSource: "rtdn",
    verifiedAtMs: now + 1, lastEventTimeMs: now, updatedAtMs: now + 3,
  }, false);
  assert.equal(revoked.outcome, "applied");
  assert.equal(revoked.entitlement?.state, "SUBSCRIPTION_REVOKED");
  assert.equal((await store.getPurchase(purchase.purchaseTokenHash))?.verifiedAtMs, now + 2);
});

test("RTDN retries acknowledgement after committing a verified purchase once", async () => {
  const now = 1_700_000_000_000;
  let clock = now;
  let state: VerifiedPurchaseResult["state"] = "SUBSCRIPTION_PENDING";
  const store = new InMemoryBackendStore(now);
  const uid = "synthetic-ack-owner";
  const productId = "paymentalert_monthly";
  const packageName = "vn.paymentalert.app";
  const purchaseToken = "synthetic-ack-token";
  const tokenHash = hashPurchaseToken(purchaseToken);
  let ackCalls = 0;
  const router = createApiRouter({
    store, expectedPackageName: packageName, allowedProductIds: new Set([productId]), nowProvider: () => clock,
    purchaseVerifier: {
      async verifySubscription() {
        return { valid: true, state, packageName, productId, validUntilMs: now + 1000,
          autoRenewing: true, acknowledged: false, eventTimeMs: clock };
      },
      async acknowledgeSubscription() {
        assert.equal((await store.getPurchase(tokenHash))?.uid, uid);
        assert.equal((await store.getEntitlement(uid))?.state, "SUBSCRIPTION_ACTIVE");
        if (++ackCalls === 1) throw new Error("synthetic-upstream-failure");
      },
    },
  });
  const request = { method: "POST", headers: {}, requestId: "ack-retry" };
  assert.equal((await router({
    ...request, path: "/v1/purchases/verify", auth: { uid, authTimeSeconds: now / 1000 },
    body: { purchaseToken, packageName, productId },
  })).status, 200);
  assert.equal(ackCalls, 0);
  state = "SUBSCRIPTION_ACTIVE";
  const event = { ...request, path: "/v1/rtdn", body: { purchaseToken, packageName, eventTimeMs: ++clock, notificationType: 4 } };
  assert.equal((await router(event)).status, 503);
  const revision = (await store.getEntitlement(uid))?.revision;
  assert.equal((await router(event)).status, 200);
  assert.equal((await router(event)).status, 200);
  assert.equal((await store.getEntitlement(uid))?.revision, revision);
  assert.equal((await store.getPurchase(tokenHash))?.acknowledged, true);
  assert.equal(ackCalls, 2);
});

test("verify returns the current denial when revocation commits during Play acknowledgement", async () => {
  const now = 1_700_000_000_000;
  const store = new InMemoryBackendStore(now);
  const purchaseToken = "synthetic-revoked-during-ack";
  const uid = "synthetic-ack-race-owner";
  const productId = "paymentalert_monthly";
  const packageName = "vn.paymentalert.app";
  const router = createApiRouter({
    store, expectedPackageName: packageName, allowedProductIds: new Set([productId]), nowProvider: () => now,
    purchaseVerifier: {
      async verifySubscription() {
        return { valid: true, state: "SUBSCRIPTION_ACTIVE", validUntilMs: now + 1000,
          acknowledged: false, autoRenewing: true, productId, packageName, eventTimeMs: now };
      },
      async acknowledgeSubscription() {
        const purchase = await store.getPurchase(hashPurchaseToken(purchaseToken));
        assert.ok(purchase);
        await store.applyPurchaseEvent({
          ...purchase, state: "SUBSCRIPTION_REVOKED", eventSource: "rtdn",
          lastEventTimeMs: now + 1, verifiedAtMs: now + 1, updatedAtMs: now + 1,
        }, false);
      },
    },
  });
  const response = await router({
    method: "POST", path: "/v1/purchases/verify", headers: {}, requestId: "ack-race",
    auth: { uid, authTimeSeconds: now / 1000 }, body: { purchaseToken, productId, packageName },
  });
  assert.equal(response.status, 200);
  assert.equal((response.body as { entitlement: { state: string } }).entitlement.state, "SUBSCRIPTION_REVOKED");
});

test("POST /v1/support blocks OTP and raw incoming bank alerts", async () => {
  const { router, getNow, store } = setupRouter();
  const auth = { uid: "user-sup", authTimeSeconds: Math.floor(getNow() / 1000) };

  const otpRes = await router({
    method: "POST",
    path: "/v1/support",
    headers: {},
    auth,
    body: { category: "bug", message: "Ma OTP cua toi la 654321", appVersion: "0.1.0" },
    requestId: "s1",
  });
  assert.equal(otpRes.status, 400);
  assert.equal((otpRes.body as { code: string }).code, "SENSITIVE_DATA_REJECTED");

  const rawAlertRes = await router({
    method: "POST",
    path: "/v1/support",
    headers: {},
    auth,
    body: { category: "bank_format_feedback", message: "TK +150,000 VND khong doc duoc", appVersion: "0.1.0" },
    requestId: "s2",
  });
  assert.equal(rawAlertRes.status, 400);

  const ungroupedAlert = await router({
    method: "POST", path: "/v1/support", headers: {}, auth, requestId: "s-ungrouped",
    body: { category: "bank_format_feedback", message: "TK +150000 VND, giao dịch thử nghiệm" },
  });
  assert.equal((ungroupedAlert.body as { code: string }).code, "SENSITIVE_DATA_REJECTED");

  for (const message of [
    "Bạn vừa nhận được 150.000 đồng.",
    "Thông báo số dư: 1.800.000 VND.",
    "Ghi nợ: 150 USD.",
    "Số tài khoản: 1234567890.",
  ]) {
    const alert = await router({
      method: "POST", path: "/v1/support", headers: {}, auth, requestId: "s-sensitive",
      body: { category: "bank_format_feedback", message },
    });
    assert.equal((alert.body as { code: string }).code, "SENSITIVE_DATA_REJECTED");
  }

  const invalidConsent = await router({
    method: "POST", path: "/v1/support", headers: {}, auth, requestId: "s-consent",
    body: { category: "speech", message: "Giọng đọc thử hơi nhỏ.", diagnosticConsent: "false" },
  });
  assert.equal((invalidConsent.body as { code: string }).code, "INVALID_DIAGNOSTIC_CONSENT");

  const invalidVersion = await router({
    method: "POST", path: "/v1/support", headers: {}, auth, requestId: "s-version",
    body: { category: "speech", message: "Giọng đọc thử hơi nhỏ.", appVersion: "TK +150000 VND" },
  });
  assert.equal(invalidVersion.status, 400);
  assert.equal((await store.listSupportTickets()).length, 0);

  const freeText = await router({
    method: "POST", path: "/v1/support", headers: {}, auth, requestId: "s-free-text",
    body: { category: "speech", message: "Thông tin tổng hợp từ một thông báo mẫu" },
  });
  assert.equal(freeText.status, 400);
  assert.equal((await store.listSupportTickets()).length, 0);

  const safeRes = await router({
    method: "POST",
    path: "/v1/support",
    headers: {},
    auth,
    body: { category: "speech", message: "Cần hỗ trợ giọng đọc", appVersion: "0.1.0", diagnosticConsent: true },
    requestId: "s3",
  });
  assert.equal(safeRes.status, 201);
});

test("POST /v1/account/deletion-requests enforces recent re-authentication", async () => {
  const { router, getNow } = setupRouter();
  const staleAuth = { uid: "user-del", authTimeSeconds: Math.floor(getNow() / 1000) - 3600 };
  const denied = await router({ method: "POST", path: "/v1/account/deletion-requests", headers: {}, auth: staleAuth, requestId: "d1" });
  assert.equal(denied.status, 401);
  assert.equal((denied.body as { code: string }).code, "REAUTH_REQUIRED");

  const freshAuth = { uid: "user-del", authTimeSeconds: Math.floor(getNow() / 1000) };
  for (const authTimeSeconds of [NaN, freshAuth.authTimeSeconds + 1, freshAuth.authTimeSeconds - 0.5]) {
    const invalid = await router({
      method: "POST", path: "/v1/account/deletion-requests", headers: {},
      auth: { ...freshAuth, authTimeSeconds }, requestId: "d-invalid",
    });
    assert.equal(invalid.status, 401);
  }
  const accepted = await router({ method: "POST", path: "/v1/account/deletion-requests", headers: {}, auth: freshAuth, requestId: "d2" });
  assert.equal(accepted.status, 202);
  assert.equal((accepted.body as { status: string }).status, "PENDING");
  const repeated = await router({ method: "POST", path: "/v1/account/deletion-requests", headers: {}, auth: freshAuth, requestId: "d3" });
  assert.deepEqual(repeated.body, accepted.body);
  const deniedAfterRequest = await router({ method: "POST", path: "/v1/trial/activate", headers: {}, auth: freshAuth, requestId: "d4" });
  assert.equal(deniedAfterRequest.status, 403);
});

test("closed support tickets cannot be reopened or create another audit event", async () => {
  const store = new InMemoryBackendStore();
  const ticketId = "12345678-1234-1234-1234-123456789abc";
  await store.createSupportTicket({
    ticketId, uid: "synthetic-user", category: "legacy", message: "OTP 981236",
    appVersion: "0.1.0", diagnosticConsent: false, status: "CLOSED", createdAtMs: 100,
  });
  const router = createApiRouter({
    store, expectedPackageName: "vn.paymentalert.app", allowedProductIds: new Set(),
    purchaseVerifier: { verifySubscription: async () => { throw new Error("Unused"); } },
  });
  const request = {
    path: `/v1/admin/support/${ticketId}`, headers: {}, requestId: "synthetic",
    auth: { uid: "synthetic-admin", role: "support_admin" as const, authTimeSeconds: 1 },
  };
  const rejected = await router({ ...request, method: "PATCH", body: { status: "OPEN", reason: "CORRECTION" } });
  assert.equal(rejected.status, 409);
  const detail = await router({ ...request, method: "GET" });
  assert.equal(detail.status, 200);
  assert.equal((detail.body as { status: string }).status, "CLOSED");
  assert.ok(!JSON.stringify(detail.body).includes("981236"));
  assert.equal((await store.listAuditEvents()).length, 0);
});

test("account pagination is bounded, role-gated and scoped to initialized accounts", async () => {
  const store = new InMemoryBackendStore();
  await store.readAccount("synthetic-a", 100, true);
  await store.readAccount("synthetic-b", 200);
  const router = createApiRouter({
    store, expectedPackageName: "vn.paymentalert.app", allowedProductIds: new Set(),
    purchaseVerifier: { verifySubscription: async () => { throw new Error("Unused"); } },
  });
  const request = { method: "GET", path: "/v1/admin/accounts?limit=1", headers: {}, requestId: "synthetic" };
  assert.equal((await router(request)).status, 401);
  assert.equal((await router({ ...request, auth: { uid: "analyst", role: "readonly_analyst", authTimeSeconds: 1 } })).status, 403);
  const auth = { uid: "synthetic-admin", role: "super_admin" as const, authTimeSeconds: 1 };
  const first = await router({ ...request, auth });
  assert.equal(first.status, 200);
  const page = first.body as { items: { uid: string }[]; nextCursor: string };
  assert.deepEqual(page.items.map(row => row.uid), ["synthetic-a"]);
  const second = await router({ ...request, auth, path: `${request.path}&cursor=${page.nextCursor}` });
  assert.deepEqual(second.body, { items: [{ uid: "synthetic-b", createdAtMs: 200,
    accountStatus: null, trialStatus: "NONE", entitlementState: "TRIAL_ELIGIBLE", deletionStatus: "NONE",
  }], nextCursor: null });
  assert.equal((await router({ ...request, auth, path: `/v1/admin/audit?cursor=${page.nextCursor}` })).status, 400);
  assert.equal((await router({ ...request, auth, path: "/v1/admin/accounts?limit=101" })).status, 400);
  assert.equal((await router({ ...request, auth, path: "/v1/admin/accounts/%2F" })).status, 400);
  assert.equal((await router({ ...request, auth, path: "/v1/admin/accounts/uninitialized" })).status, 404);
});

test("admin account filters join identity, trial and deletion without skipping empty scan pages", async () => {
  const store = new InMemoryBackendStore();
  for (let index = 0; index < 100; index++) {
    await store.readAccount(`a-${String(index).padStart(3, "0")}`, 100);
  }
  await store.readAccount("member", 200, true);
  const member = { uid: "member", disabled: true, email: "member@example.test", displayName: null };
  const router = createApiRouter({
    store, expectedPackageName: "vn.paymentalert.app", allowedProductIds: new Set(),
    purchaseVerifier: { verifySubscription: async () => { throw new Error("Unused"); } },
    nowProvider: () => 250,
    adminIdentities: {
      byUid: async uid => uid === member.uid ? member : null,
      byEmail: async email => email === member.email ? member : null,
    },
  });
  const auth = { uid: "synthetic-admin", role: "super_admin" as const, authTimeSeconds: 1 };
  const base = { method: "GET", headers: {}, requestId: "synthetic", auth };
  const path = "/v1/admin/accounts?limit=1&accountStatus=DISABLED&trialStatus=ACTIVE&entitlementState=TRIAL_ACTIVE&deletionStatus=NONE&from=100&to=201";
  const first = await router({ ...base, path });
  assert.equal(first.status, 200);
  const page = first.body as { items: unknown[]; nextCursor: string };
  assert.deepEqual(page.items, []);
  assert.ok(page.nextCursor);
  const expected = { items: [{
    uid: "member", createdAtMs: 200, accountStatus: "DISABLED", trialStatus: "ACTIVE",
    entitlementState: "TRIAL_ACTIVE", deletionStatus: "NONE",
  }], nextCursor: null };
  assert.deepEqual((await router({ ...base, path: `${path}&cursor=${page.nextCursor}` })).body, expected);
  assert.equal((await router({ ...base, path: `${path.replace("DISABLED", "ACTIVE")}&cursor=${page.nextCursor}` })).status, 400);
  for (const body of [{ uid: "member" }, { email: member.email }]) {
    assert.deepEqual((await router({ ...base, method: "POST", path: "/v1/admin/accounts/search?accountStatus=DISABLED", body })).body, expected);
  }
  assert.equal((await router({ ...base, path: "/v1/admin/accounts?accountStatus=TRIAL_ACTIVE" })).status, 400);
  assert.equal((await router({ ...base, method: "POST", path: "/v1/admin/accounts/search", body: { uid: "member", email: member.email } })).status, 400);
});

test("admin session reports only the role of the verified identity", async () => {
  const { router } = setupRouter();
  const base = { method: "GET", path: "/v1/admin/session", headers: {}, requestId: "admin-session" };
  assert.equal((await router(base)).status, 401);
  const auth = { uid: "synthetic-admin", authTimeSeconds: 1 };
  assert.equal((await router({ ...base, auth })).status, 403);
  for (const role of ["super_admin", "support_admin", "product_admin", "readonly_analyst"] as const) {
    assert.deepEqual(await router({ ...base, auth: { ...auth, role } }), { status: 200, body: { role } });
  }
});

test("Admin endpoints enforce RBAC and write append-only audit logs", async () => {
  const { router, getNow } = setupRouter();
  const userAuth = { uid: "regular", authTimeSeconds: Math.floor(getNow() / 1000) };
  const adminAuth = { uid: "admin-1", role: "product_admin" as const, authTimeSeconds: Math.floor(getNow() / 1000) };
  const superAdmin = { uid: "super-1", role: "super_admin" as const, authTimeSeconds: Math.floor(getNow() / 1000) };

  const forbidden = await router({ method: "GET", path: "/v1/admin/overview", headers: {}, auth: userAuth, requestId: "a1" });
  assert.equal(forbidden.status, 403);

  const missingReason = await router({
    method: "PATCH",
    path: "/v1/admin/banks/mbbank",
    headers: {},
    auth: adminAuth,
    body: { status: "TEMPORARILY_UNSUPPORTED" },
    requestId: "a2",
  });
  assert.equal(missingReason.status, 400);

  const sensitiveReason = await router({
    method: "PATCH",
    path: "/v1/admin/banks/mbbank",
    headers: {},
    auth: adminAuth,
    body: { status: "TEMPORARILY_UNSUPPORTED", reason: "TK +150 000 ₫" },
    requestId: "a-sensitive",
  });
  assert.equal(sensitiveReason.status, 400);

  const updated = await router({
    method: "PATCH",
    path: "/v1/admin/banks/mbbank",
    headers: {},
    auth: adminAuth,
    body: { status: "TEMPORARILY_UNSUPPORTED", reason: "INVESTIGATION" },
    requestId: "a3",
  });
  assert.equal(updated.status, 200);

  const auditRes = await router({ method: "GET", path: "/v1/admin/audit", headers: {}, auth: superAdmin, requestId: "a4" });
  assert.equal(auditRes.status, 200);
  const items = (auditRes.body as { items: Array<{ action: string; targetId: string }> }).items;
  assert.equal(items.length, 1);
  assert.equal(items[0]!.action, "UPDATE_BANK_METADATA");
  assert.equal(items[0]!.targetId, "mbbank");

  const overview = await router({ method: "GET", path: "/v1/admin/overview", headers: {}, auth: superAdmin, requestId: "a5" });
  assert.equal((overview.body as { bankingTransactionsAccessible: boolean }).bankingTransactionsAccessible, false);
});
