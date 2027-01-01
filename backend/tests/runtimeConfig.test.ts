import assert from "node:assert/strict";
import test from "node:test";
import {
  AuthServiceUnavailableError,
  ConfigError,
  createFirebaseAuthVerifier,
  createRateLimiter,
  createSafeLogger,
  loadRuntimeConfig,
  parseAllowedWebOrigins,
} from "../src/index.js";

test("loadRuntimeConfig supports local and emulator profiles with demo-* projects only", () => {
  const local = loadRuntimeConfig({
    PAYMENTALERT_ENV: "local",
    FIREBASE_PROJECT_ID: "demo-paymentalert-local",
    PAYMENTALERT_API_BASE_URL: "http://127.0.0.1:8080",
    PAYMENTALERT_ADMIN_WEB_ORIGINS: "http://localhost:5173,https://admin.example.com",
    PAYMENTALERT_PLAY_PRODUCT_IDS: "paymentalert_monthly, paymentalert_annual",
  });
  assert.equal(local.env, "local");
  assert.equal(local.port, 8787);
  assert.equal(local.host, "127.0.0.1");
  assert.equal(local.usesEmulator, false);
  assert.equal(local.allowedWebOrigins.has("http://localhost:5173"), true);
  assert.equal(local.allowedWebOrigins.has("https://admin.example.com"), true);
  assert.deepEqual([...local.allowedProductIds], ["paymentalert_monthly", "paymentalert_annual"]);

  const emulator = loadRuntimeConfig({
    PAYMENTALERT_ENV: "emulator",
    FIREBASE_PROJECT_ID: "demo-paymentalert-test",
    PORT: "0",
    FIREBASE_AUTH_EMULATOR_HOST: "127.0.0.1:9099",
    FIRESTORE_EMULATOR_HOST: "127.0.0.1:8080",
  });
  assert.equal(emulator.env, "emulator");
  assert.equal(emulator.port, 0);
  assert.equal(emulator.usesEmulator, true);
  assert.equal(emulator.authMode, "emulator");

  assert.throws(
    () => loadRuntimeConfig({ PAYMENTALERT_ENV: "local", FIREBASE_PROJECT_ID: "paymentalert-prod" }),
    ConfigError,
  );
  assert.throws(
    () => loadRuntimeConfig({ PAYMENTALERT_ENV: "emulator", FIREBASE_PROJECT_ID: "paymentalert-dev" }),
    ConfigError,
  );
});

test("loadRuntimeConfig enforces HTTPS, real project IDs, and forbids emulators in dev/prod", () => {
  const dev = loadRuntimeConfig({
    PAYMENTALERT_ENV: "development",
    FIREBASE_PROJECT_ID: "paymentalert-dev",
    PORT: "9090",
    PAYMENTALERT_API_BASE_URL: "https://dev-api.paymentalert.example",
    PAYMENTALERT_ADMIN_WEB_ORIGINS: "https://dev-admin.paymentalert.example,http://localhost:5173",
  });
  assert.equal(dev.env, "development");
  assert.equal(dev.host, "0.0.0.0");
  assert.equal(dev.port, 9090);
  assert.equal(dev.authMode, "adc");
  assert.equal(dev.allowedWebOrigins.has("https://dev-admin.paymentalert.example"), true);
  assert.equal(dev.allowedWebOrigins.has("http://localhost:5173"), false);

  const prod = loadRuntimeConfig({
    PAYMENTALERT_ENV: "production",
    FIREBASE_PROJECT_ID: "paymentalert-dfcad",
    PAYMENTALERT_API_BASE_URL: "https://api.paymentalert.example",
  });
  assert.equal(prod.env, "production");
  assert.equal(prod.usesEmulator, false);

  assert.throws(
    () =>
      loadRuntimeConfig({
        PAYMENTALERT_ENV: "production",
        FIREBASE_PROJECT_ID: "paymentalert-dfcad",
        FIRESTORE_EMULATOR_HOST: "127.0.0.1:8080",
      }),
    ConfigError,
  );
  assert.throws(
    () =>
      loadRuntimeConfig({
        PAYMENTALERT_ENV: "production",
        FIREBASE_PROJECT_ID: "paymentalert-dfcad",
        FUNCTIONS_EMULATOR: "true",
      }),
    ConfigError,
  );
  assert.throws(
    () =>
      loadRuntimeConfig({
        PAYMENTALERT_ENV: "development",
        FIREBASE_PROJECT_ID: "demo-paymentalert",
      }),
    ConfigError,
  );
  assert.throws(
    () =>
      loadRuntimeConfig({
        PAYMENTALERT_ENV: "production",
        FIREBASE_PROJECT_ID: "paymentalert-dfcad",
        PAYMENTALERT_API_BASE_URL: "http://api.paymentalert.example",
      }),
    ConfigError,
  );
});

test("the standalone test-account list is bounded and disabled in production", () => {
  const env = { FIREBASE_PROJECT_ID: "paymentalert-dfcad", PAYMENTALERT_ENV: "development" };
  const testUids = "test-a,test-b,test-a";
  assert.deepEqual([...loadRuntimeConfig({ ...env, PAYMENTALERT_DEV_TEST_UIDS: testUids }).devTestUids], ["test-a", "test-b"]);
  assert.throws(() => loadRuntimeConfig({ ...env, PAYMENTALERT_ENV: "production", PAYMENTALERT_DEV_TEST_UIDS: testUids }), ConfigError);
  assert.throws(() => loadRuntimeConfig({ ...env, FIREBASE_PROJECT_ID: "other-project", PAYMENTALERT_DEV_TEST_UIDS: testUids }), ConfigError);
  assert.throws(() => loadRuntimeConfig({ ...env, PAYMENTALERT_DEV_TEST_UIDS: "users/test-a" }), ConfigError);
  assert.throws(() => loadRuntimeConfig({ ...env, PAYMENTALERT_DEV_TEST_UIDS: Array.from({ length: 21 }, (_, i) => `test-${i}`).join(",") }), ConfigError);
});

test("the emulator profile requires both Auth and Firestore, while local Auth mode reflects its own endpoint", () => {
  const env = { PAYMENTALERT_ENV: "emulator", FIREBASE_PROJECT_ID: "demo-paymentalert-test" };
  for (const endpoints of [
    {},
    { FIREBASE_AUTH_EMULATOR_HOST: "127.0.0.1:9099" },
    { FIRESTORE_EMULATOR_HOST: "127.0.0.1:8080" },
    { PUBSUB_EMULATOR_HOST: "127.0.0.1:8085" },
  ]) {
    assert.throws(() => loadRuntimeConfig({ ...env, ...endpoints }), ConfigError);
  }
  const local = loadRuntimeConfig({
    ...env,
    PAYMENTALERT_ENV: "local",
    FIRESTORE_EMULATOR_HOST: "127.0.0.1:8080",
  });
  assert.equal(local.usesEmulator, true);
  assert.equal(local.authMode, "adc");
});

test("loadRuntimeConfig rejects invalid env, port, bounds, and embedded private keys", () => {
  assert.throws(() => loadRuntimeConfig({ PAYMENTALERT_ENV: "staging", FIREBASE_PROJECT_ID: "paymentalert-dev" }), ConfigError);
  assert.throws(() => loadRuntimeConfig({ PAYMENTALERT_ENV: "production", FIREBASE_PROJECT_ID: "paymentalert-dfcad", PORT: "0" }), ConfigError);
  assert.throws(() => loadRuntimeConfig({ PAYMENTALERT_ENV: "local", FIREBASE_PROJECT_ID: "demo-pa", PORT: "70000" }), ConfigError);
  assert.throws(() => loadRuntimeConfig({ PAYMENTALERT_ENV: "local", FIREBASE_PROJECT_ID: "demo-pa", PAYMENTALERT_RATE_LIMIT_MAX: "0" }), ConfigError);
  assert.throws(() => loadRuntimeConfig({ PAYMENTALERT_ENV: "local", FIREBASE_PROJECT_ID: "demo-pa", PAYMENTALERT_MAX_BODY_BYTES: "10" }), ConfigError);
  assert.throws(
    () =>
      loadRuntimeConfig({
        PAYMENTALERT_ENV: "production",
        FIREBASE_PROJECT_ID: "paymentalert-dfcad",
        FIREBASE_PRIVATE_KEY: "synthetic-placeholder-must-be-rejected",
      }),
    ConfigError,
  );
});

test("parseAllowedWebOrigins drops malformed URLs and paths", () => {
  const origins = parseAllowedWebOrigins(
    "https://admin.example.com,https://admin.example.com/path,not-a-url,http://127.0.0.1:5173,http://evil.example.com",
    true,
  );
  assert.deepEqual([...origins].sort(), ["http://127.0.0.1:5173", "https://admin.example.com"]);
});

test("createSafeLogger outputs strict allowlisted JSON without leaking query strings, path params, or unknown routes", () => {
  const lines: string[] = [];
  const logger = createSafeLogger({ env: "local", sink: (line) => lines.push(line) });
  logger.info({
    event: "http_request",
    requestId: "req_123",
    method: "GET",
    path: "/v1/entitlement?token=secret-token&otp=123456",
    status: 200,
    durationMs: 12.7,
    code: "OK",
  });
  logger.warn({
    event: "http_request",
    requestId: "req_124",
    method: "GET",
    path: "/v1/secret-path/SYNTHETIC_OTP_987654",
    status: 404,
  });
  logger.info({
    event: "http_request",
    requestId: "req_125",
    method: "PATCH",
    path: "/v1/admin/banks/mbbank_synthetic_secret",
    status: 403,
  });
  logger.info({
    event: "http_request",
    requestId: "req_126",
    method: "PATCH",
    path: "/v1/admin/support/aaaaaaaa-0000-0000-0000-000000000001",
    status: 503,
  });
  assert.equal(lines.length, 4);
  const joined = lines.join("\n");
  assert.ok(!joined.includes("secret-token"));
  assert.ok(!joined.includes("123456"));
  assert.ok(!joined.includes("SYNTHETIC_OTP_987654"));
  assert.ok(!joined.includes("mbbank_synthetic_secret"));
  assert.ok(!joined.includes("aaaaaaaa-0000-0000-0000-000000000001"));
  assert.equal((JSON.parse(lines[0]!) as { path: string }).path, "/v1/entitlement");
  assert.equal((JSON.parse(lines[0]!) as { durationMs: number }).durationMs, 13);
  assert.equal((JSON.parse(lines[1]!) as { path: string }).path, "/unknown");
  assert.equal((JSON.parse(lines[2]!) as { path: string }).path, "/v1/admin/banks/:bankId");
  assert.equal((JSON.parse(lines[3]!) as { path: string }).path, "/v1/admin/support/:ticketId");
});

test("createFirebaseAuthVerifier checks revocation, drops unknown roles, and only rejects confirmed invalid sessions", async () => {
  const checkedArgs: Array<{ token: string; checkRevoked?: boolean }> = [];
  const verifier = createFirebaseAuthVerifier({
    async getUser() { throw new Error("Unexpected role lookup"); },
    async verifyIdToken(token: string, checkRevoked?: boolean) {
      checkedArgs.push({ token, checkRevoked });
      if (token === "revoked") {
        throw Object.assign(new Error("revoked"), { code: "auth/id-token-revoked" });
      }
      if (token === "expired") {
        throw Object.assign(new Error("expired"), { code: "auth/id-token-expired" });
      }
      if (token === "disabled") {
        throw Object.assign(new Error("disabled"), { code: "auth/user-disabled" });
      }
      if (token === "deleted") {
        throw Object.assign(new Error("deleted"), { code: "auth/user-not-found" });
      }
      if (token === "malformed") {
        throw Object.assign(new Error("malformed"), { code: "auth/argument-error" });
      }
      if (token === "invalid") {
        throw Object.assign(new Error("invalid"), { code: "auth/invalid-id-token" });
      }
      if (token === "unknown-error") {
        throw new Error("unexpected verification failure");
      }
      if (token === "network-outage") {
        throw Object.assign(new Error("network down"), { code: "app/network-error" });
      }
      if (token === "timeout") {
        throw Object.assign(new Error("timed out"), { name: "AbortError" });
      }
      return {
        uid: "uid-synthetic",
        email: "synthetic@example.invalid",
        auth_time: 1_700_000_000,
        role: token === "admin" ? "super_admin" : "unknown_role",
      } as never;
    },
  });

  assert.equal(await verifier.verifyBearerToken("revoked"), null);
  assert.equal(await verifier.verifyBearerToken("expired"), null);
  assert.equal(await verifier.verifyBearerToken("disabled"), null);
  assert.equal(await verifier.verifyBearerToken("deleted"), null);
  assert.equal(await verifier.verifyBearerToken("malformed"), null);
  assert.equal(await verifier.verifyBearerToken("invalid"), null);
  await assert.rejects(verifier.verifyBearerToken("unknown-error"), AuthServiceUnavailableError);
  await assert.rejects(verifier.verifyBearerToken("network-outage"), AuthServiceUnavailableError);
  await assert.rejects(verifier.verifyBearerToken("timeout"), AuthServiceUnavailableError);
  const admin = await verifier.verifyBearerToken("admin");
  assert.equal(admin?.role, "super_admin");
  const user = await verifier.verifyBearerToken("user");
  assert.equal(user?.role, undefined);
  assert.ok(checkedArgs.every((entry) => entry.checkRevoked === true));
});

test("admin authorization invalidates a stale role and fails closed when current claims cannot be read", async () => {
  let currentRole: string | undefined = "super_admin";
  const verifier = createFirebaseAuthVerifier({
    async verifyIdToken() {
      return { uid: "synthetic-admin", role: "super_admin", auth_time: 1_700_000_000 } as never;
    },
    async getUser(uid) {
      assert.equal(uid, "synthetic-admin");
      if (currentRole === "unavailable") throw new Error("unavailable");
      return { customClaims: { role: currentRole } } as never;
    },
  });
  assert.equal((await verifier.verifyBearerToken("synthetic", true))?.role, "super_admin");
  currentRole = "support_admin";
  assert.equal((await verifier.verifyBearerToken("synthetic", true))?.role, undefined);
  currentRole = undefined;
  assert.equal((await verifier.verifyBearerToken("synthetic", true))?.role, undefined);
  currentRole = "unavailable";
  await assert.rejects(verifier.verifyBearerToken("synthetic", true), AuthServiceUnavailableError);
});

test("createFirebaseAuthVerifier rejects invalid or Firestore-reserved UID claims", async () => {
  const invalidUids = new Map<string, unknown>([
    ["empty", ""],
    ["whitespace", "   "],
    ["non-string", 12345],
    ["slash", "parent/child"],
    ["dot", "."],
    ["double-dot", ".."],
    ["reserved", "__name__"],
    ["too-long-utf8", "é".repeat(257)],
  ]);
  const verifier = createFirebaseAuthVerifier({
    async verifyIdToken(token: string) {
      return { uid: invalidUids.get(token), auth_time: 1_700_000_000 } as never;
    },
    async getUser() { throw new Error("Unexpected role lookup"); },
  });

  for (const token of invalidUids.keys()) {
    assert.equal(await verifier.verifyBearerToken(token), null, `Expected null for ${token} UID`);
  }
});

test("createRateLimiter enforces maxRequests, resets after window, and caps memory", () => {
  const limiter = createRateLimiter({ maxRequests: 2, windowMs: 10_000, maxKeys: 10 });
  assert.equal(limiter.check("ip-1", 1_000).allowed, true);
  assert.equal(limiter.check("ip-1", 2_000).allowed, true);
  const blocked = limiter.check("ip-1", 3_000);
  assert.equal(blocked.allowed, false);
  assert.equal(blocked.remaining, 0);
  assert.equal(blocked.retryAfterSec, 8);
  assert.equal(limiter.check("ip-1", 11_001).allowed, true);

  for (let i = 0; i < 25; i++) {
    limiter.check(`ip-extra-${i}`, 20_000);
  }
  assert.ok(limiter.size() <= 10);
});
