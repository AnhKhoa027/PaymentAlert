import assert from "node:assert/strict";
import test from "node:test";
import { AuthErrorCode, FirebaseAuthError } from "firebase-admin/auth";
import {
  CLOUD_FUNCTIONS_TRIGGERS,
  InMemoryBackendStore,
  createApiRouter,
  createFirebaseAuthVerifier,
  createHttpHandler,
  createInMemoryRtdnEventDouble,
  createManualSchedulerDouble,
  createPlayRtdnEventAdapter,
  createSafeLogger,
  createStandaloneServer,
  loadRuntimeConfig,
  type AuthContext,
  type HttpOutgoingResponse,
  type PurchaseVerifier,
} from "../src/index.js";

function testConfig(overrides: Partial<NodeJS.ProcessEnv> = {}) {
  return loadRuntimeConfig({
    PAYMENTALERT_ENV: "local",
    FIREBASE_PROJECT_ID: "demo-paymentalert-standalone",
    PORT: "0",
    PAYMENTALERT_ADMIN_WEB_ORIGINS: "http://localhost:5173",
    PAYMENTALERT_PLAY_PRODUCT_IDS: "paymentalert_monthly,paymentalert_annual",
    PAYMENTALERT_RATE_LIMIT_MAX: "50",
    PAYMENTALERT_RATE_LIMIT_WINDOW_MS: "60000",
    PAYMENTALERT_MAX_BODY_BYTES: "4096",
    ...overrides,
  });
}

function makeAuthVerifier(users: Record<string, AuthContext>) {
  return {
    async verifyBearerToken(token: string) {
      return users[token] ?? null;
    },
  };
}

const quietLogger = createSafeLogger({ env: "emulator", sink: () => {} });

test("standalone returns a retryable service error when Firebase Auth is unavailable", async () => {
  const authVerifier = createFirebaseAuthVerifier({
    async getUser() { throw new Error("Unexpected role lookup"); },
    async verifyIdToken() {
      throw Object.assign(new Error("Firebase Auth connection unavailable"), { code: "app/network-error" });
    },
  });
  const handle = createStandaloneServer({
    config: testConfig(),
    store: new InMemoryBackendStore(Date.now()),
    authVerifier,
    logger: quietLogger,
  });
  const { port } = await handle.listen();

  try {
    const response = await fetch(`http://127.0.0.1:${port}/v1/entitlement`, {
      headers: { authorization: "Bearer synthetic-token" },
    });
    const body = await response.json() as { code: string; retryable: boolean };

    assert.equal(response.status, 503, `Received ${body.code} instead of a transient service error`);
    assert.equal(body.retryable, true);
  } finally {
    await handle.shutdown("test_done");
  }
});

test("standalone reports missing Firebase IAM permissions as a server error rather than rejecting the user session", async () => {
  const errors = new Map<string, Error>([
    ["iam", new FirebaseAuthError({
      code: AuthErrorCode.INSUFFICIENT_PERMISSION,
      message: "Firebase service account cannot look up the user",
    })],
    ["credentials", new FirebaseAuthError({
      code: AuthErrorCode.INVALID_CREDENTIAL,
      message: "Synthetic credential detail",
    })],
    ["unknown", new Error("Synthetic unexpected verifier failure")],
  ]);
  const authVerifier = createFirebaseAuthVerifier({
    async getUser() { throw new Error("Unexpected role lookup"); },
    async verifyIdToken(token) {
      throw errors.get(token);
    },
  });
  const handle = createStandaloneServer({
    config: testConfig(),
    store: new InMemoryBackendStore(Date.now()),
    authVerifier,
    logger: quietLogger,
  });
  const { port } = await handle.listen();

  try {
    for (const [token, error] of errors) {
      const response = await fetch(`http://127.0.0.1:${port}/v1/entitlement`, {
        headers: { authorization: `Bearer ${token}` },
      });
      const body = await response.text();
      assert.equal(response.status, 503, `Server-side ${token} failure must return 503`);
      const payload = JSON.parse(body) as { code: string; retryable: boolean };
      assert.equal(payload.code, "AUTH_SERVICE_UNAVAILABLE");
      assert.equal(payload.retryable, true);
      assert.ok(!body.includes(error.message));
    }
  } finally {
    await handle.shutdown("test_done");
  }
});

test("standalone /health transitions starting -> ready -> stopping and matches Cloud Functions /v1/config", async () => {
  const store = new InMemoryBackendStore(1_700_000_000_000);
  const logs: string[] = [];
  const handle = createStandaloneServer({
    config: testConfig(),
    store,
    authVerifier: makeAuthVerifier({}),
    logger: createSafeLogger({ env: "emulator", sink: (line) => logs.push(line) }),
    nowProvider: () => 1_700_000_000_000,
    initialState: "starting",
  });
  const { port } = await handle.listen();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    const startingHealth = await fetch(`${baseUrl}/health`);
    assert.equal(startingHealth.status, 503);
    assert.equal(((await startingHealth.json()) as { status: string }).status, "starting");

    const startingApi = await fetch(`${baseUrl}/v1/config`);
    assert.equal(startingApi.status, 503);

    handle.setReady();
    const readyHealth = await fetch(`${baseUrl}/health`);
    assert.equal(readyHealth.status, 200);
    const healthJson = (await readyHealth.json()) as {
      status: string;
      capabilities: { privilegedWrites: boolean; accountDeletionQueue: boolean };
    };
    assert.equal(healthJson.status, "ok");
    assert.equal(healthJson.capabilities.privilegedWrites, true);
    assert.equal(healthJson.capabilities.accountDeletionQueue, false);

    // Compare /v1/config response between standalone and shared HTTP handler used by Cloud Functions
    const standaloneCfgRes = await fetch(`${baseUrl}/v1/config`);
    assert.equal(standaloneCfgRes.status, 200);
    const standaloneCfg = await standaloneCfgRes.json();

    let cfStatus = 0;
    let cfBody: unknown;
    const cfHandler = createHttpHandler({
      store,
      purchaseVerifier: { async verifySubscription() { throw new Error("unused"); } },
      expectedPackageName: "vn.paymentalert.app",
      allowedProductIds: new Set(["paymentalert_monthly"]),
      nowProvider: () => 1_700_000_000_000,
      authVerifier: makeAuthVerifier({}),
      rtdnVerifier: { async verifyPushRequest() { return false; } },
      capabilities: { privilegedWrites: true, accountDeletionQueue: true },
    });
    const mockRes: HttpOutgoingResponse = {
      status(code) { cfStatus = code; return mockRes; },
      setHeader() {},
      json(payload) { cfBody = payload; },
    };
    await cfHandler({ method: "GET", url: "/v1/config", headers: {} }, mockRes);
    assert.equal(cfStatus, 200);
    assert.deepEqual(standaloneCfg, cfBody);
  } finally {
    await handle.shutdown("test_done");
  }
  assert.equal(handle.getState(), "stopping");
  assert.ok(logs.some((l) => l.includes("server_listening")));
  assert.ok(logs.some((l) => l.includes("server_stopped")));
});

test("standalone enforces auth, UID isolation, RBAC, and allows safe support tickets", async () => {
  const now = 1_700_000_000_000;
  const store = new InMemoryBackendStore(now);
  await store.activateTrial({
    uid: "uid-a",
    activatedAtMs: now,
    expiresAtMs: now + 7 * 86_400_000,
    source: "user_explicit_activation",
  });

  const handle = createStandaloneServer({
    config: testConfig(),
    store,
    authVerifier: makeAuthVerifier({
      "tok-a": { uid: "uid-a", authTimeSeconds: Math.floor(now / 1000) },
      "tok-b": { uid: "uid-b", authTimeSeconds: Math.floor(now / 1000) },
      "tok-admin": { uid: "uid-admin", role: "super_admin", authTimeSeconds: Math.floor(now / 1000) },
    }),
    logger: quietLogger,
    nowProvider: () => now,
  });
  const { port } = await handle.listen();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    // Missing/invalid/revoked token -> 401
    assert.equal((await fetch(`${baseUrl}/v1/entitlement`)).status, 401);
    assert.equal(
      (await fetch(`${baseUrl}/v1/entitlement`, { headers: { authorization: "Bearer revoked-token" } })).status,
      401,
    );

    // UID isolation
    const entA = (await (
      await fetch(`${baseUrl}/v1/entitlement`, { headers: { authorization: "Bearer tok-a" } })
    ).json()) as { uid: string; state: string; revision: number };
    assert.equal(entA.uid, "uid-a");
    assert.equal(entA.state, "TRIAL_ACTIVE");
    assert.equal(entA.revision, 1);

    const entB = (await (
      await fetch(`${baseUrl}/v1/entitlement`, { headers: { authorization: "Bearer tok-b" } })
    ).json()) as { uid: string; state: string; revision: number };
    assert.equal(entB.uid, "uid-b");
    assert.equal(entB.state, "TRIAL_ELIGIBLE");
    assert.equal(entB.revision, 0);

    // RBAC
    assert.equal(
      (await fetch(`${baseUrl}/v1/admin/overview`, { headers: { authorization: "Bearer tok-a" } })).status,
      403,
    );
    const overviewRes = await fetch(`${baseUrl}/v1/admin/overview`, {
      headers: { authorization: "Bearer tok-admin" },
    });
    assert.equal(overviewRes.status, 200);
    assert.equal(((await overviewRes.json()) as { bankingTransactionsAccessible: boolean }).bankingTransactionsAccessible, false);

    // Support submission allowed (writes only `support`), blocks sensitive data
    const badSupport = await fetch(`${baseUrl}/v1/support`, {
      method: "POST",
      headers: { authorization: "Bearer tok-a", "content-type": "application/json" },
      body: JSON.stringify({ category: "bug", message: "Ma OTP 123456" }),
    });
    assert.equal(badSupport.status, 400);

    const okSupport = await fetch(`${baseUrl}/v1/support`, {
      method: "POST",
      headers: { authorization: "Bearer tok-a", "content-type": "application/json" },
      body: JSON.stringify({ category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0" }),
    });
    assert.equal(okSupport.status, 201);
  } finally {
    await handle.shutdown("test_done");
  }
});

test("standalone authorizes trial and audited writes while unconfigured Play and deletion fail closed", async () => {
  const now = 1_700_000_000_000;
  const store = new InMemoryBackendStore(now);
  await store.createSupportTicket({
    ticketId: "aaaaaaaa-0000-0000-0000-000000000001",
    uid: "uid-a",
    category: "setup",
    message: "Cần hướng dẫn cài đặt",
    appVersion: "0.1.0",
    diagnosticConsent: false,
    status: "OPEN",
    createdAtMs: now,
  });

  let verifierCalls = 0;
  const verifier: PurchaseVerifier = {
    async verifySubscription() {
      verifierCalls++;
      throw new Error("The local profile must never call the injected Play verifier");
    },
  };

  const handle = createStandaloneServer({
    config: testConfig(),
    store,
    purchaseVerifier: verifier,
    authVerifier: makeAuthVerifier({
      "tok-user": { uid: "uid-a", authTimeSeconds: Math.floor(now / 1000) },
      "tok-admin": { uid: "uid-admin", role: "super_admin", authTimeSeconds: Math.floor(now / 1000) },
    }),
    rtdnVerifier: { async verifyPushRequest(h) { return h["x-pubsub-auth"] === "ok"; } },
    logger: quietLogger,
    nowProvider: () => now,
  });
  const { port } = await handle.listen();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    // Unauth / unauthorized still return 401 / 403 first
    assert.equal((await fetch(`${baseUrl}/v1/trial/activate`, { method: "POST" })).status, 401);
    assert.equal(
      (await fetch(`${baseUrl}/v1/admin/banks/mbbank`, {
        method: "PATCH",
        headers: { authorization: "Bearer tok-user", "content-type": "application/json" },
        body: JSON.stringify({ status: "DISABLED", reason: "CORRECTION" }),
      })).status,
      403,
    );
    assert.equal((await fetch(`${baseUrl}/v1/rtdn`, { method: "POST", body: "{}" })).status, 401);

    const calls = [
      fetch(`${baseUrl}/v1/trial/activate`, {
        method: "POST",
        headers: { authorization: "Bearer tok-user" },
      }),
      fetch(`${baseUrl}/v1/purchases/verify`, {
        method: "POST",
        headers: { authorization: "Bearer tok-user", "content-type": "application/json" },
        body: JSON.stringify({
          purchaseToken: "tok_synthetic_1234567890",
          productId: "paymentalert_monthly",
          packageName: "vn.paymentalert.app",
        }),
      }),
      fetch(`${baseUrl}/v1/rtdn`, {
        method: "POST",
        headers: { "x-pubsub-auth": "ok", "content-type": "application/json" },
        body: JSON.stringify({
          purchaseToken: "tok_synthetic_1234567890",
          packageName: "vn.paymentalert.app",
          eventTimeMs: now,
        }),
      }),
      fetch(`${baseUrl}/v1/admin/banks/mbbank`, {
        method: "PATCH",
        headers: { authorization: "Bearer tok-admin", "content-type": "application/json" },
        body: JSON.stringify({ status: "DISABLED", reason: "CORRECTION" }),
      }),
      fetch(`${baseUrl}/v1/admin/support/aaaaaaaa-0000-0000-0000-000000000001`, {
        method: "PATCH",
        headers: { authorization: "Bearer tok-admin", "content-type": "application/json" },
        body: JSON.stringify({ status: "CLOSED", reason: "RESOLUTION" }),
      }),
      fetch(`${baseUrl}/v1/account/deletion-requests`, {
        method: "POST",
        headers: { authorization: "Bearer tok-user" },
      }),
    ];

    const results = await Promise.all(calls);
    assert.deepEqual(results.map(res => res.status), [201, 503, 503, 200, 200, 503]);
    for (const index of [1, 2, 5]) {
      const body = await results[index]!.json() as { code: string; retryable: boolean };
      assert.equal(body.code, "CAPABILITY_UNAVAILABLE");
      assert.equal(body.retryable, false);
    }

    assert.equal(verifierCalls, 0);
    assert.equal((await store.getTrial("uid-a"))?.expiresAtMs, now + 7 * 86_400_000);
    assert.equal(await store.getDeletionRequest("uid-a"), null);
    assert.equal((await store.listAuditEvents()).length, 2);
    assert.equal((await store.listSupportTickets())[0]?.status, "CLOSED");
    assert.equal((await store.getPublicConfig()).banks.find((b) => b.bankId === "mbbank")?.status, "DISABLED");
  } finally {
    await handle.shutdown("test_done");
  }
});

test("standalone enforces body limit, rate limit, and preserves state across restart", async () => {
  const sharedStore = new InMemoryBackendStore(1_700_000_000_000);
  const authVerifier = makeAuthVerifier({
    "tok-a": { uid: "uid-a", authTimeSeconds: 1_700_000_000 },
  });

  // Instance 1: write a support ticket, test payload limit & rate limit
  const first = createStandaloneServer({
    config: testConfig({ PAYMENTALERT_RATE_LIMIT_MAX: "4", PAYMENTALERT_MAX_BODY_BYTES: "1024" }),
    store: sharedStore,
    authVerifier,
    logger: quietLogger,
  });
  const addr1 = await first.listen();
  const base1 = `http://127.0.0.1:${addr1.port}`;
  try {
    const oversized = await fetch(`${base1}/v1/support`, {
      method: "POST",
      headers: { authorization: "Bearer tok-a", "content-type": "application/json" },
      body: JSON.stringify({ data: "x".repeat(2048) }),
    });
    assert.equal(oversized.status, 413);

    const created = await fetch(`${base1}/v1/support`, {
      method: "POST",
      headers: { authorization: "Bearer tok-a", "content-type": "application/json" },
      body: JSON.stringify({ category: "speech", message: "Cần hỗ trợ giọng đọc", appVersion: "0.1.0" }),
    });
    assert.equal(created.status, 201);

    assert.equal((await fetch(`${base1}/v1/config`)).status, 200);
    assert.equal((await fetch(`${base1}/v1/config`)).status, 200);
    const limited = await fetch(`${base1}/v1/config`);
    assert.equal(limited.status, 429);
    assert.ok(limited.headers.get("retry-after"));
    // /health is never throttled
    assert.equal((await fetch(`${base1}/health`)).status, 200);
  } finally {
    await first.shutdown("restart");
  }

  // Instance 2 (cold start recovery / restart): ticket still present in backing store
  const second = createStandaloneServer({
    config: testConfig({ PAYMENTALERT_RATE_LIMIT_MAX: "10" }),
    store: sharedStore,
    authVerifier: makeAuthVerifier({
      "tok-support": { uid: "uid-sup", role: "support_admin", authTimeSeconds: 1_700_000_000 },
    }),
    logger: quietLogger,
  });
  const addr2 = await second.listen();
  try {
    const listRes = await fetch(`http://127.0.0.1:${addr2.port}/v1/admin/support`, {
      headers: { authorization: "Bearer tok-support" },
    });
    assert.equal(listRes.status, 200);
    const body = (await listRes.json()) as { items: Array<{ category: string }> };
    assert.equal(body.items.length, 1);
    assert.equal(body.items[0]?.category, "speech");
  } finally {
    await second.shutdown("test_done");
  }
});

test("account sync grants one server-timed trial and preserves it after expiry", async () => {
  const store = new InMemoryBackendStore();
  const started = 1_700_000_000_000;
  const duration = 7 * 24 * 60 * 60 * 1000;
  let now = started;
  const server = createStandaloneServer({
    config: testConfig(), store, logger: quietLogger, nowProvider: () => now,
    authVerifier: makeAuthVerifier({ token: { uid: "merchant", authTimeSeconds: started / 1000 } }),
  });
  const { port } = await server.listen();
  const sync = (token: string, autoTrial: unknown) => fetch(`http://127.0.0.1:${port}/v1/account`, {
    method: "PUT",
    headers: { authorization: `Bearer ${token}`, "content-type": "application/json" },
    body: JSON.stringify({ autoTrial, uid: "another-user" }),
  });
  try {
    assert.equal((await sync("invalid", true)).status, 401);
    assert.equal((await sync("token", "true")).status, 400);
    const replies = await Promise.all([sync("token", true), sync("token", true)]);
    for (const reply of replies) {
      assert.equal(reply.status, 200);
      const account = await reply.json();
      assert.equal(account.uid, "merchant");
      assert.equal(account.entitlement.state, "TRIAL_ACTIVE");
      assert.equal(account.entitlement.validUntilMs, started + duration);
      assert.equal(account.entitlement.revision, 1);
      assert.deepEqual(account.trial, { activatedAtMs: started, expiresAtMs: started + duration });
    }
    assert.equal(await store.getTrial("another-user"), null);
    now = started + duration;
    const expired = await (await sync("token", true)).json();
    assert.equal(expired.entitlement.state, "TRIAL_EXPIRED");
    assert.equal(expired.entitlement.validUntilMs, started + duration);
    assert.equal(expired.entitlement.revision, 1);
    assert.deepEqual(expired.trial, { activatedAtMs: started, expiresAtMs: started + duration });
  } finally {
    await server.shutdown("test_done");
  }
});

test("account bootstrap and support retries are scoped to the verified UID", async () => {
  const store = new InMemoryBackendStore();
  let now = 1_700_000_000_000;
  const handle = createStandaloneServer({
    config: testConfig(),
    store,
    authVerifier: makeAuthVerifier({
      "tok-a": { uid: "user-a", authTimeSeconds: Math.floor(now / 1000) },
      "tok-b": { uid: "user-b", authTimeSeconds: Math.floor(now / 1000) },
    }),
    logger: quietLogger,
    nowProvider: () => now,
  });
  const { port } = await handle.listen();
  const base = `http://127.0.0.1:${port}`;
  const headers = { authorization: "Bearer tok-a", "content-type": "application/json" };
  try {
    assert.equal((await fetch(`${base}/v1/account`, { headers })).status, 404);
    const init = () => fetch(`${base}/v1/account`, {
      method: "PUT", headers, body: JSON.stringify({ uid: "user-b" }),
    });
    const first = await init();
    assert.equal(first.status, 200);
    const account = await first.json();
    now += 500;
    const replay = await (await init()).json();
    assert.equal(replay.createdAtMs, account.createdAtMs);
    assert.equal(replay.uid, "user-a");
    assert.equal(replay.entitlement.uid, "user-a");
    assert.equal((await fetch(`${base}/v1/account`, {
      headers: { authorization: "Bearer tok-b" },
    })).status, 404);

    const submit = (token: string, appVersion = "0.1.0") => fetch(`${base}/v1/support`, {
      method: "POST",
      headers: {
        ...headers, authorization: `Bearer ${token}`, "idempotency-key": "synthetic-retry-key",
      },
      body: JSON.stringify({ category: "setup", message: "Cần hướng dẫn cài đặt", appVersion }),
    });
    const tickets = await Promise.all([submit("tok-a"), submit("tok-a"), submit("tok-b")]);
    assert.ok(tickets.every(res => res.status === 201));
    const [ticket, duplicate, separate] = await Promise.all(tickets.map(res => res.json()));
    assert.deepEqual(ticket, duplicate);
    assert.notEqual(ticket.ticketId, separate.ticketId);
    assert.equal((await submit("tok-a", "0.2.0")).status, 409);
    assert.equal((await store.listSupportTickets()).length, 2);
  } finally {
    await handle.shutdown("test_done");
  }
});

test("support endpoint rejects invalid idempotency keys and conflicts on changed category or consent", async () => {
  const store = new InMemoryBackendStore();
  const handle = createStandaloneServer({
    config: testConfig(),
    store,
    authVerifier: makeAuthVerifier({
      "tok-a": { uid: "user-a", authTimeSeconds: 1_700_000_000 },
    }),
    logger: quietLogger,
  });
  const { port } = await handle.listen();
  const base = `http://127.0.0.1:${port}`;
  const submit = (key: string, body: Record<string, unknown>) => fetch(`${base}/v1/support`, {
    method: "POST",
    headers: { authorization: "Bearer tok-a", "content-type": "application/json", "idempotency-key": key },
    body: JSON.stringify(body),
  });
  try {
    const shortKey = await submit("too-short", {
      category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0",
    });
    assert.equal(shortKey.status, 400);
    assert.equal(((await shortKey.json()) as { code: string }).code, "INVALID_IDEMPOTENCY_KEY");

    const badCharsKey = await submit("valid-len-but-bad-char!", {
      category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0",
    });
    assert.equal(badCharsKey.status, 400);
    assert.equal(((await badCharsKey.json()) as { code: string }).code, "INVALID_IDEMPOTENCY_KEY");

    const key = "synthetic-idempotency-key-01";
    const first = await submit(key, {
      category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0", diagnosticConsent: false,
    });
    assert.equal(first.status, 201);

    const diffCategory = await submit(key, {
      category: "speech", message: "Cần hỗ trợ giọng đọc", appVersion: "0.1.0", diagnosticConsent: false,
    });
    assert.equal(diffCategory.status, 409);
    assert.equal(((await diffCategory.json()) as { code: string }).code, "IDEMPOTENCY_CONFLICT");

    const diffConsent = await submit(key, {
      category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0", diagnosticConsent: true,
    });
    assert.equal(diffConsent.status, 409);
    assert.equal(((await diffConsent.json()) as { code: string }).code, "IDEMPOTENCY_CONFLICT");
  } finally {
    await handle.shutdown("test_done");
  }
});

test("support idempotent replay returns current ticket status after admin closes ticket", async () => {
  const store = new InMemoryBackendStore();
  const handle = createStandaloneServer({
    config: testConfig(),
    store,
    authVerifier: makeAuthVerifier({
      "tok-user": { uid: "user-a", authTimeSeconds: 1_700_000_000 },
      "tok-admin": { uid: "admin-a", role: "support_admin", authTimeSeconds: 1_700_000_000 },
    }),
    logger: quietLogger,
  });
  const { port } = await handle.listen();
  const base = `http://127.0.0.1:${port}`;
  const key = "synthetic-replay-after-close";
  const payload = { category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0" };
  try {
    const first = await fetch(`${base}/v1/support`, {
      method: "POST",
      headers: { authorization: "Bearer tok-user", "content-type": "application/json", "idempotency-key": key },
      body: JSON.stringify(payload),
    });
    assert.equal(first.status, 201);
    const { ticketId } = (await first.json()) as { ticketId: string };

    const closed = await fetch(`${base}/v1/admin/support/${ticketId}`, {
      method: "PATCH",
      headers: { authorization: "Bearer tok-admin", "content-type": "application/json" },
      body: JSON.stringify({ status: "CLOSED", reason: "RESOLUTION" }),
    });
    assert.equal(closed.status, 200);

    const replay = await fetch(`${base}/v1/support`, {
      method: "POST",
      headers: { authorization: "Bearer tok-user", "content-type": "application/json", "idempotency-key": key },
      body: JSON.stringify(payload),
    });
    const replayBody = (await replay.json()) as { ticketId: string; status: string };
    assert.equal(replayBody.ticketId, ticketId);
    assert.equal(replayBody.status, "CLOSED");
  } finally {
    await handle.shutdown("test_done");
  }
});

test("admin bank update rejects empty patches without writing an audit event", async () => {
  const store = new InMemoryBackendStore();
  const handle = createStandaloneServer({
    config: testConfig(),
    store,
    authVerifier: makeAuthVerifier({
      "tok-admin": { uid: "admin-a", role: "product_admin", authTimeSeconds: 1_700_000_000 },
    }),
    logger: quietLogger,
  });
  const { port } = await handle.listen();
  try {
    const response = await fetch(`http://127.0.0.1:${port}/v1/admin/banks/mbbank`, {
      method: "PATCH",
      headers: { authorization: "Bearer tok-admin", "content-type": "application/json" },
      body: JSON.stringify({ reason: "CORRECTION" }),
    });
    assert.equal(response.status, 400);
    assert.equal(((await response.json()) as { code: string }).code, "EMPTY_BANK_UPDATE");
    assert.deepEqual(await store.listAuditEvents(), []);
  } finally {
    await handle.shutdown("test_done");
  }
});

test("readiness depends on Firebase and an expired HTTP deadline prevents late routing", async () => {
  const store = new InMemoryBackendStore();
  let ready = false;
  let probes = 0;
  let finishAuth!: (context: AuthContext) => void;
  const blockedAuth = new Promise<AuthContext>(resolve => { finishAuth = resolve; });
  const handle = createStandaloneServer({
    config: testConfig({ PAYMENTALERT_REQUEST_TIMEOUT_MS: "1000" }),
    store,
    authVerifier: { verifyBearerToken: () => blockedAuth },
    checkReadiness: async () => {
      probes++;
      if (!ready) throw new Error("Firebase unavailable");
    },
    logger: quietLogger,
  });
  const { port } = await handle.listen();
  const base = `http://127.0.0.1:${port}`;
  try {
    assert.equal((await fetch(`${base}/health`)).status, 200);
    const checks = await Promise.all([fetch(`${base}/ready`), fetch(`${base}/ready`)]);
    assert.deepEqual(checks.map(res => res.status), [503, 503]);
    assert.equal(probes, 1);
    ready = true;
    await new Promise(resolve => setTimeout(resolve, 1_000));
    assert.equal((await fetch(`${base}/ready`)).status, 200);
    const result = await fetch(`${base}/v1/trial/activate`, {
      method: "POST", headers: { authorization: "Bearer synthetic" },
    });
    assert.equal(result.status, 504);
    finishAuth({ uid: "user-a", authTimeSeconds: 1 });
    await new Promise(resolve => setImmediate(resolve));
    assert.equal(await store.getTrial("user-a"), null);
  } finally {
    finishAuth({ uid: "user-a", authTimeSeconds: 1 });
    await handle.shutdown("test_done");
  }
});

test("an allowed browser origin can read the standalone rate-limit response", async () => {
  const origin = "http://localhost:5173";
  const handle = createStandaloneServer({
    config: testConfig({ PAYMENTALERT_RATE_LIMIT_MAX: "1" }),
    store: new InMemoryBackendStore(),
    authVerifier: makeAuthVerifier({}),
    logger: quietLogger,
  });
  const { port } = await handle.listen();
  try {
    const endpoint = `http://127.0.0.1:${port}/v1/config`;
    const first = await fetch(endpoint, { headers: { Origin: origin } });
    assert.equal(first.status, 200);
    assert.equal(first.headers.get("access-control-allow-origin"), origin);
    await first.text();

    const limited = await fetch(endpoint, { headers: { Origin: origin } });

    assert.equal(limited.status, 429);
    assert.equal((await limited.json()).code, "RATE_LIMITED");
    assert.equal(limited.headers.get("access-control-allow-origin"), origin);
  } finally {
    await handle.shutdown("test_done");
  }
});

test("standalone logs omit sensitive values from unknown request paths", async () => {
  const logs: string[] = [];
  const sensitiveValue = "synthetic_private_value_7f84";
  const handle = createStandaloneServer({
    config: testConfig(),
    store: new InMemoryBackendStore(),
    authVerifier: makeAuthVerifier({}),
    logger: createSafeLogger({ sink: (line) => logs.push(line) }),
  });
  const { port } = await handle.listen();
  try {
    const response = await fetch(`http://127.0.0.1:${port}/unknown/${sensitiveValue}`);
    await response.text();

    assert.ok(logs.some((line) => JSON.parse(line).event === "http_request"));
    assert.ok(logs.every((line) => !line.includes(sensitiveValue)));
  } finally {
    await handle.shutdown("test_done");
  }
});

test("event and scheduler adapters separate Pub/Sub and cron triggers from HTTP server", async () => {
  assert.equal(CLOUD_FUNCTIONS_TRIGGERS.find((t) => t.name === "api")?.portability, "portable_http");
  assert.equal(CLOUD_FUNCTIONS_TRIGGERS.find((t) => t.name === "playRtdn")?.portability, "requires_event_adapter");
  assert.equal(CLOUD_FUNCTIONS_TRIGGERS.find((t) => t.name === "processAccountDeletions")?.portability, "requires_scheduler_adapter");

  const store = new InMemoryBackendStore(1_700_000_000_000);
  const router = createApiRouter({
    store,
    purchaseVerifier: { async verifySubscription() { throw new Error("unused"); } },
    expectedPackageName: "vn.paymentalert.app",
    allowedProductIds: new Set(["paymentalert_monthly"]),
  });
  const eventDouble = createInMemoryRtdnEventDouble(createPlayRtdnEventAdapter(router));
  await eventDouble.publish({
    eventId: "evt_1",
    data: {
      packageName: "vn.paymentalert.app",
      eventTimeMillis: "1700000000000",
      subscriptionNotification: { notificationType: 2, purchaseToken: "tok_synthetic_unknown" },
    },
  });
  assert.deepEqual(eventDouble.processed, ["evt_1"]);
  assert.deepEqual(eventDouble.failed, []);

  let deleted = 0;
  const schedulerDouble = createManualSchedulerDouble({
    async runOnce() { deleted++; },
  });
  await schedulerDouble.trigger();
  await schedulerDouble.trigger();
  assert.equal(schedulerDouble.getRuns(), 2);
  assert.equal(deleted, 2);
});

test("standalone attaches allowlisted CORS headers on early 429, 413, and 503 responses and redacts unknown URLs in logs", async () => {
  const logs: string[] = [];
  const handle = createStandaloneServer({
    config: testConfig({
      PAYMENTALERT_ADMIN_WEB_ORIGINS: "http://localhost:5173",
      PAYMENTALERT_RATE_LIMIT_MAX: "2",
      PAYMENTALERT_MAX_BODY_BYTES: "1024",
    }),
    store: new InMemoryBackendStore(1_700_000_000_000),
    authVerifier: makeAuthVerifier({}),
    logger: createSafeLogger({ env: "emulator", sink: (line) => logs.push(line) }),
    initialState: "starting",
  });
  const { port } = await handle.listen();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    // 503 starting with allowed origin
    const startingAllowed = await fetch(`${baseUrl}/v1/config`, {
      headers: { origin: "http://localhost:5173" },
    });
    assert.equal(startingAllowed.status, 503);
    assert.equal(startingAllowed.headers.get("access-control-allow-origin"), "http://localhost:5173");
    assert.match(startingAllowed.headers.get("vary") ?? "", /Origin/i);

    // 503 starting with untrusted origin must NOT reflect ACAO
    const startingDenied = await fetch(`${baseUrl}/v1/config`, {
      headers: { origin: "http://evil.example.test" },
    });
    assert.equal(startingDenied.status, 503);
    assert.equal(startingDenied.headers.get("access-control-allow-origin"), null);

    handle.setReady();

    // 413 payload too large with allowed origin
    const tooLarge = await fetch(`${baseUrl}/v1/support`, {
      method: "POST",
      headers: { origin: "http://localhost:5173", "content-type": "application/json" },
      body: JSON.stringify({ data: "x".repeat(2048) }),
    });
    assert.equal(tooLarge.status, 413);
    assert.equal(tooLarge.headers.get("access-control-allow-origin"), "http://localhost:5173");
    assert.match(tooLarge.headers.get("vary") ?? "", /Origin/i);

    // Hit unknown route with sensitive value in URL path
    const unknownRes = await fetch(`${baseUrl}/v1/SYNTHETIC_SECRET_VALUE_99999`, {
      headers: { origin: "http://localhost:5173" },
    });
    assert.equal(unknownRes.status, 404);

    // 429 rate limited with allowed origin
    const limitedAllowed = await fetch(`${baseUrl}/v1/config`, {
      headers: { origin: "http://localhost:5173" },
    });
    assert.equal(limitedAllowed.status, 429);
    assert.equal(limitedAllowed.headers.get("access-control-allow-origin"), "http://localhost:5173");
    assert.match(limitedAllowed.headers.get("vary") ?? "", /Origin/i);
    assert.ok(limitedAllowed.headers.get("retry-after"));

    // 429 rate limited with untrusted origin must NOT reflect ACAO
    const limitedDenied = await fetch(`${baseUrl}/v1/config`, {
      headers: { origin: "http://evil.example.test" },
    });
    assert.equal(limitedDenied.status, 429);
    assert.equal(limitedDenied.headers.get("access-control-allow-origin"), null);

    const joinedLogs = logs.join("\n");
    assert.ok(!joinedLogs.includes("SYNTHETIC_SECRET_VALUE_99999"));
    assert.ok(joinedLogs.includes('"/unknown"'));
  } finally {
    await handle.shutdown("test_done");
  }
});
