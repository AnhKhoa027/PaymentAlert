import assert from "node:assert/strict";
import test from "node:test";
import {
  TRIAL_DURATION_MS,
  createApiRouter,
  InMemoryBackendStore,
  type PurchaseVerifier,
  type VerifiedPurchaseResult,
} from "../src/index.js";

function setupRouter(initialTimeMs = 1_700_000_000_000, verifierResult?: VerifiedPurchaseResult) {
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

test("support agents can update ticket status with an audit entry and retry safely", async () => {
  const { router, store } = setupRouter();
  const base = { headers: {}, requestId: "support-status" };
  const merchant = { uid: "merchant", authTimeSeconds: 1 };
  const created = await router({
    ...base, auth: merchant, method: "POST", path: "/v1/support",
    body: { category: "other", message: "Cần hướng dẫn cài đặt." },
  });
  assert.equal(created.status, 201);
  const { ticketId } = created.body as { ticketId: string };
  const update = {
    ...base, method: "PATCH", path: `/v1/admin/support/${ticketId}`,
    body: { status: "IN_REVIEW", reason: "Đang kiểm tra yêu cầu" },
  };
  const support = { ...merchant, uid: "support", role: "support_admin" as const };
  assert.equal((await router(update)).status, 401);
  assert.equal((await router({ ...update, auth: merchant })).status, 403);
  for (const body of [{ ...update.body, status: "UNKNOWN" }, { status: "CLOSED" }]) {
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
    body: { status: "VERIFIED", reason: "Synthetic promotion request" },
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

  // Repeat activation (e.g. double tap or app reinstall) keeps original expiry timestamp
  advanceMs(2 * 24 * 60 * 60 * 1000);
  const second = await router({ method: "POST", path: "/v1/trial/activate", headers: {}, auth, requestId: "t2" });
  assert.equal(second.status, 200);
  const secondBody = second.body as { alreadyActivated: boolean; entitlement: { validUntilMs: number } };
  assert.equal(secondBody.alreadyActivated, true);
  assert.equal(secondBody.entitlement.validUntilMs, firstBody.entitlement.validUntilMs);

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

  const safeRes = await router({
    method: "POST",
    path: "/v1/support",
    headers: {},
    auth,
    body: { category: "speech", message: "Loa doc hoi nho tren may cua toi.", appVersion: "0.1.0", diagnosticConsent: true },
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
    body: { status: "TEMPORARILY_UNSUPPORTED", reason: "Tam dung theo doi loi dinh dang" },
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
