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

test("GET /v1/config returns public non-sensitive config with 5 experimental banks", async () => {
  const { router } = setupRouter();
  const res = await router({ method: "GET", path: "/v1/config", headers: {}, requestId: "r1" });
  assert.equal(res.status, 200);
  const body = res.body as { banks: Array<{ status: string }>; trialDurationDays: number };
  assert.equal(body.trialDurationDays, 7);
  assert.equal(body.banks.length, 5);
  assert.ok(body.banks.every((b) => b.status === "EXPERIMENTAL"));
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

test("POST /v1/support blocks OTP and raw incoming bank alerts", async () => {
  const { router, getNow } = setupRouter();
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
  const accepted = await router({ method: "POST", path: "/v1/account/deletion-requests", headers: {}, auth: freshAuth, requestId: "d2" });
  assert.equal(accepted.status, 202);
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
