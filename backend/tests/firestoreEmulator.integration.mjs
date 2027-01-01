import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import test from "node:test";
import { createMockUserToken } from "@firebase/util";
import { deleteApp, getApp, initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { FirestoreBackendStore } from "../dist/src/firestoreStore.js";
import { createStandaloneServer } from "../dist/src/standalone.js";
import { loadRuntimeConfig } from "../dist/src/runtimeConfig.js";
import { hashPurchaseToken } from "../dist/src/validation.js";

const host = process.env.FIRESTORE_EMULATOR_HOST;
const project = process.env.GCLOUD_PROJECT;
if (!/^127\.0\.0\.1:\d+$/.test(host ?? "") || !/^demo-[a-z0-9-]+$/.test(project ?? "")) {
  throw new Error("Set FIRESTORE_EMULATOR_HOST to a loopback address and GCLOUD_PROJECT to a demo project.");
}

const app = initializeApp({ projectId: project }, "firestore-integration");
const firestore = getFirestore(app);
const baseUrl = `http://${host}/v1/projects/${project}/databases/(default)/documents`;

test.after(() => deleteApp(app));

async function requestStatus(path, { uid, role, method = "GET" } = {}) {
  const headers = uid ? { authorization: `Bearer ${createMockUserToken({ sub: uid, role }, project)}` } : {};
  const response = await fetch(`${baseUrl}/${path}`, {
    method,
    headers: { ...headers, "content-type": "application/json" },
    body: method === "PATCH" ? JSON.stringify({ fields: { fixture: { booleanValue: true } } }) : undefined,
  });
  await response.body?.cancel();
  return response.status;
}

test("Firestore account sync grants once atomically and preserves verified Plus", async () => {
  const store = new FirestoreBackendStore(firestore);
  const uid = randomUUID();
  const plusUid = randomUUID();
  const now = 1_700_000_000_000;
  const duration = 7 * 24 * 60 * 60 * 1000;
  const plus = { uid: plusUid, revision: 5, state: "SUBSCRIPTION_ACTIVE", source: "google_play",
    validUntilMs: now + duration, offlineCacheMaxAgeSec: 3600, autoRenewing: true, productId: "paymentalert_monthly",
    updatedAtMs: now, lastEventTimeMs: now };
  try {
    const accounts = await Promise.all([store.readAccount(uid, now, true), store.readAccount(uid, now + 1, true)]);
    const trial = await store.getTrial(uid);
    assert.equal(trial.source, "automatic_account_sync");
    assert.equal(trial.expiresAtMs - trial.activatedAtMs, duration);
    for (const account of accounts) {
      assert.equal(account.entitlement.revision, 1);
      assert.equal(account.entitlement.validUntilMs, trial.expiresAtMs);
    }
    await firestore.doc(`entitlements/${plusUid}`).set(plus);
    assert.deepEqual((await store.readAccount(plusUid, now, true)).entitlement, plus);
    assert.equal(await store.getTrial(plusUid), null);
  } finally {
    await Promise.all([
      firestore.doc(`users/${uid}`).delete(), firestore.doc(`users/${plusUid}`).delete(),
      firestore.doc(`entitlements/${uid}`).delete(), firestore.doc(`entitlements/${plusUid}`).delete(),
      firestore.doc(`trials/${uid}`).delete(),
    ]);
  }
});

test("Firestore rules limit entitlement reads to the owner and deny client writes", async () => {
  const owner = randomUUID();
  const path = `entitlements/${owner}`;
  const ref = firestore.doc(path);
  const history = firestore.doc(`${path}/changes/1`);
  await ref.set({ uid: owner, fixture: true });
  await history.set({ revision: 1 });
  try {
    assert.equal(await requestStatus(path, { uid: owner }), 200);
    assert.equal(await requestStatus(path), 403);
    assert.equal(await requestStatus(path, { uid: "other-user" }), 403);
    assert.equal(await requestStatus(path, { uid: owner, method: "PATCH" }), 403);
    assert.equal(await requestStatus(history.path, { uid: owner }), 403);
    assert.equal(await requestStatus(history.path, { uid: "synthetic-root", role: "super_admin" }), 403);
    assert.equal(await requestStatus(history.path, { uid: owner, method: "PATCH" }), 403);
    assert.equal(await requestStatus(`trials/${owner}`, { uid: owner, method: "PATCH" }), 403);
    assert.equal(await requestStatus("purchases/synthetic", { uid: owner, method: "PATCH" }), 403);
    assert.equal(await requestStatus("adminAudit/synthetic", { uid: owner, role: "super_admin", method: "PATCH" }), 403);
    assert.equal(await requestStatus("transactions/synthetic", { uid: owner, method: "PATCH" }), 403);
    assert.equal(await requestStatus("rawNotifications/synthetic", { uid: owner, method: "PATCH" }), 403);
  } finally {
    await Promise.all([ref.delete(), history.delete()]);
  }
});

test("Firestore rules require admins to read support and audit through the API", async () => {
  const id = randomUUID();
  const support = `support/${id}`;
  const audit = `adminAudit/${id}`;
  const refs = [firestore.doc(support), firestore.doc(audit)];
  await Promise.all(refs.map(ref => ref.set({ fixture: true })));
  try {
    for (const [path, role] of [[support, "support_admin"], [audit, "readonly_analyst"]]) {
      assert.equal(await requestStatus(path, { uid: "synthetic-admin", role }), 403);
      assert.equal(await requestStatus(path, { uid: "synthetic-root", role: "super_admin" }), 403);
    }
  } finally {
    await Promise.all(refs.map(ref => ref.delete()));
  }
});

test("Firestore adapter writes one audit event for concurrent updates to the same ticket status", async () => {
  const store = new FirestoreBackendStore(firestore);
  const ticketId = randomUUID();
  const ticket = firestore.doc(`support/${ticketId}`);
  const auditIds = [randomUUID(), randomUUID()];
  const audits = auditIds.map(id => firestore.doc(`adminAudit/${id}`));
  await ticket.set({ ticketId, status: "OPEN", message: "Synthetic support request" });
  try {
    const results = await Promise.all(auditIds.map(eventId => store.updateSupportStatus("CLOSED", {
      eventId, actorUid: "synthetic-support", actorRole: "support_admin",
      action: "UPDATE_SUPPORT_STATUS", targetType: "support", targetId: ticketId,
      reason: "Synthetic resolution", createdAtMs: Date.now(),
    })));
    assert.deepEqual(results.map(result => result?.status), ["CLOSED", "CLOSED"]);
    const saved = (await ticket.get()).data();
    assert.equal(saved.status, "CLOSED");
    assert.equal(saved.message, "Synthetic support request");
    const events = await Promise.all(audits.map(ref => ref.get()));
    assert.equal(events.filter(event => event.exists).length, 1);
  } finally {
    await Promise.all([ticket, ...audits].map(ref => ref.delete()));
  }
});

test("Firestore adapter commits concurrent trial activation once", async () => {
  const uid = randomUUID();
  const store = new FirestoreBackendStore(firestore);
  const trial = { uid, activatedAtMs: 1000, expiresAtMs: 2000, source: "user_explicit_activation" };
  try {
    const results = await Promise.all([store.activateTrial(trial), store.activateTrial(trial)]);
    assert.deepEqual(results.map(result => result.alreadyActivated).sort(), [false, true]);
    assert.deepEqual(await store.getTrial(uid), trial);
    assert.equal((await store.getEntitlement(uid))?.validUntilMs, trial.expiresAtMs);
  } finally {
    await Promise.all(["trials", "entitlements"].map(collection => firestore.doc(`${collection}/${uid}`).delete()));
  }
});

test("account deletion resumes after an identity error and erases only the synthetic account", async () => {
  const { processAccountDeletion } = await import("../dist/src/accountDeletion.js");
  const uid = "synthetic-" + randomUUID();
  const other = firestore.doc("support/" + randomUUID());
  const refs = [
    ...["users", "trials", "entitlements"].map(collection => firestore.doc(collection + "/" + uid)),
    firestore.doc("purchases/" + randomUUID()),
    firestore.doc("support/" + randomUUID()),
    firestore.doc(`entitlements/${uid}/changes/1`),
  ];
  const request = firestore.doc("deletionRequests/" + uid);
  const store = new FirestoreBackendStore(firestore);
  let failDelete = true;
  let disabled = false;
  let identityPresent = true;
  const auth = {
    async updateUser(id, fields) {
      assert.equal(id, uid);
      assert.equal(fields.disabled, true);
      if (!identityPresent) throw { code: "auth/user-not-found" };
      disabled = true;
    },
    async deleteUser(id) {
      assert.equal(id, uid);
      assert.ok(disabled);
      if (failDelete) throw new Error("Synthetic transient failure");
      if (!identityPresent) throw { code: "auth/user-not-found" };
      identityPresent = false;
    },
  };
  try {
    await Promise.all([...refs.map(ref => ref.set({ uid })), other.set({ uid: "other-" + uid })]);
    await store.saveDeletionRequestIfAbsent({ uid, status: "PENDING", requestedAtMs: 123, reauthenticatedAtSec: 1 });
    assert.equal((await requestStatus(refs[2].path, { uid })), 403);
    await assert.rejects(processAccountDeletion(firestore, auth, uid), /Synthetic transient failure/);
    assert.equal((await request.get()).data().status, "PROCESSING");
    assert.ok(disabled && identityPresent);
    await assert.rejects(store.activateTrial({ uid, activatedAtMs: 1000, expiresAtMs: 2000, source: "user_explicit_activation" }));
    await assert.rejects(store.createSupportTicket({ ticketId: "late-" + uid, uid }));
    assert.equal((await store.applyPurchaseEvent({ uid, purchaseTokenHash: "late-" + uid }, false)).outcome, "deleting");
    failDelete = false;
    await Promise.all([
      processAccountDeletion(firestore, auth, uid),
      processAccountDeletion(firestore, auth, uid),
    ]);
    await processAccountDeletion(firestore, auth, uid);
    assert.equal(identityPresent, false);
    assert.deepEqual((await request.get()).data(), { status: "COMPLETED" });
    assert.ok((await firestore.getAll(...refs)).every(doc => !doc.exists));
    assert.ok((await other.get()).exists);
  } finally {
    await Promise.all([...refs, other, request].map(ref => ref.delete()));
  }
});

test("Firestore purchase updates preserve access from a different valid purchase", async () => {
  const uid = "synthetic-" + randomUUID();
  const store = new FirestoreBackendStore(firestore);
  const monthly = {
    uid, purchaseTokenHash: randomUUID(), packageName: "vn.paymentalert.app",
    productId: "paymentalert_monthly", state: "SUBSCRIPTION_ACTIVE", validUntilMs: 3000,
    acknowledged: true, lastEventTimeMs: 1000, updatedAtMs: 1000,
  };
  const annual = {
    ...monthly, purchaseTokenHash: randomUUID(), productId: "paymentalert_annual",
    validUntilMs: 4000, lastEventTimeMs: 1500, updatedAtMs: 1500,
  };
  try {
    await store.applyPurchaseEvent(monthly, false);
    await store.applyPurchaseEvent(annual, true);
    await store.applyPurchaseEvent({ ...monthly, state: "SUBSCRIPTION_EXPIRED", lastEventTimeMs: 2000, updatedAtMs: 2000 }, false);
    assert.equal((await store.getEntitlement(uid)).productId, annual.productId);
    assert.equal((await store.getEntitlement(uid)).autoRenewing, true);
  } finally {
    await Promise.all([
      firestore.doc("entitlements/" + uid).delete(),
      ...[monthly, annual].map(record => firestore.doc("purchases/" + record.purchaseTokenHash).delete()),
    ]);
  }
});

test("a superseded Play purchase cannot restore access after the replacement is revoked", async () => {
  const uid = "synthetic-" + randomUUID();
  const otherUid = "synthetic-" + randomUUID();
  const store = new FirestoreBackendStore(firestore);
  const old = { uid, purchaseTokenHash: randomUUID(), packageName: "vn.paymentalert.app",
    productId: "paymentalert_monthly", state: "SUBSCRIPTION_ACTIVE", validUntilMs: 6000,
    acknowledged: true, lastEventTimeMs: 1000, updatedAtMs: 1000 };
  const replacement = { ...old, purchaseTokenHash: randomUUID(), linkedPurchaseTokenHash: old.purchaseTokenHash,
    productId: "paymentalert_annual", validUntilMs: 5000, lastEventTimeMs: 2000, updatedAtMs: 2000 };
  try {
    await store.applyPurchaseEvent(old, true);
    const initial = (await store.readEntitlement(uid)).entitlement;
    assert.equal(initial.revision, 1);
    assert.equal((await store.applyPurchaseEvent({ ...replacement, uid: otherUid }, true)).outcome, "conflict");
    await store.applyPurchaseEvent({ ...replacement, state: "SUBSCRIPTION_PENDING", acknowledged: false }, false);
    assert.equal((await store.getEntitlement(uid)).productId, old.productId);
    await store.applyPurchaseEvent({ ...replacement, lastEventTimeMs: 2100 }, true);
    const replaced = (await store.readEntitlement(uid)).entitlement;
    assert.equal(replaced.productId, replacement.productId);
    assert.ok(replaced.revision > initial.revision);
    await store.applyPurchaseEvent({ ...replacement, state: "SUBSCRIPTION_REVOKED", validUntilMs: null,
      lastEventTimeMs: 3000, updatedAtMs: 3000 }, false);
    assert.equal((await store.applyPurchaseEvent({ ...old, lastEventTimeMs: 4000, updatedAtMs: 4000 }, true)).outcome, "stale");
    const revoked = (await store.readEntitlement(uid)).entitlement;
    assert.equal(revoked.state, "SUBSCRIPTION_REVOKED");
    assert.equal(revoked.revision, replaced.revision + 1);
    assert.equal(await store.getEntitlement(otherUid), null);
  } finally {
    await Promise.all([...[uid, otherUid].map(id => firestore.doc("entitlements/" + id).delete()),
      ...[old, replacement].map(record => firestore.doc("purchases/" + record.purchaseTokenHash).delete())]);
  }
});

test("Firestore binds a contested token once and preserves terminal revocation through retries", async () => {
  const firstUid = "synthetic-" + randomUUID();
  const secondUid = "synthetic-" + randomUUID();
  const tokenHash = randomUUID();
  const store = new FirestoreBackendStore(firestore);
  const initial = {
    purchaseTokenHash: tokenHash, productId: "paymentalert_monthly", packageName: "vn.paymentalert.app",
    state: "SUBSCRIPTION_ACTIVE", validUntilMs: 5000, acknowledged: false,
    eventSource: "verification", lastEventTimeMs: 2000, updatedAtMs: 2000,
  };
  try {
    const outcomes = await Promise.all([firstUid, secondUid].map(uid => store.applyPurchaseEvent({ ...initial, uid }, true)));
    assert.deepEqual(outcomes.map(result => result.outcome).sort(), ["applied", "conflict"]);
    const owner = (await store.getPurchase(tokenHash)).uid;
    const other = owner === firstUid ? secondUid : firstUid;
    await store.markPurchaseAcknowledged(tokenHash, other);
    assert.equal((await store.getPurchase(tokenHash)).acknowledged, false);
    await store.markPurchaseAcknowledged(tokenHash, owner);
    const event = { ...initial, uid: owner, state: "SUBSCRIPTION_REVOKED", eventSource: "rtdn",
      lastEventTimeMs: 1000, verifiedAtMs: 1900, updatedAtMs: 2100 };
    assert.equal((await store.applyPurchaseEvent(event, false)).outcome, "applied");
    assert.equal((await store.applyPurchaseEvent(event, false)).outcome, "stale");
    assert.equal((await store.applyPurchaseEvent({ ...initial, uid: owner, lastEventTimeMs: 2300, updatedAtMs: 2300 }, true)).outcome, "stale");
    const revoked = await store.getPurchase(tokenHash);
    assert.equal(revoked.state, "SUBSCRIPTION_REVOKED");
    assert.equal(revoked.acknowledged, true);
    assert.equal(revoked.verifiedAtMs, 2000);
    assert.equal((await store.getEntitlement(owner)).revision, 2);
    assert.equal((await store.getEntitlement(owner)).state, "SUBSCRIPTION_REVOKED");
    assert.deepEqual((await store.listEntitlementChanges(owner)).map(change => [change.revision, change.state]), [
      [2, "SUBSCRIPTION_REVOKED"], [1, "SUBSCRIPTION_ACTIVE"],
    ]);
    assert.deepEqual(await store.listEntitlementChanges(other), []);
    assert.equal(await store.getEntitlement(other), null);
  } finally {
    await Promise.all([firestore.doc(`purchases/${tokenHash}`).delete(),
      ...[firstUid, secondUid].map(uid => firestore.recursiveDelete(firestore.doc(`entitlements/${uid}`)))]);
  }
});

test("Cloud Functions HTTP entry point reads public config from the Firestore Emulator", async () => {
  process.env.FIREBASE_CONFIG = JSON.stringify({ projectId: project });
  const { api } = await import("../dist/src/firebaseFunctions.js");
  const defaultApp = getApp();
  const configRef = firestore.doc("config/public");
  const fixture = await new FirestoreBackendStore(firestore).getPublicConfig();
  await configRef.create({ ...fixture, updatedAtMs: 12345 });
  try {
    let status;
    let json;
    const response = {
      setHeader() {},
      status(value) {
        status = value;
        return this;
      },
      json(body) {
        json = body;
        return this;
      },
    };
    await api({ method: "GET", url: "/v1/config", headers: {} }, response);
    assert.equal(status, 200);
    assert.equal(json.updatedAtMs, 12345);
    assert.equal(json.banks.length, 5);
    assert.ok(json.banks.every(bank => bank.status === "EXPERIMENTAL"));
    assert.ok(Number.isSafeInteger(json.serverTimeMs));
  } finally {
    await Promise.all([configRef.delete(), deleteApp(defaultApp)]);
  }
});

test("standalone HTTP server persists trial and tickets in Firestore across restart", async () => {
  const { createFirebaseAuthVerifier } = await import("../dist/src/runtimeConfig.js");
  const uid = "synthetic-" + randomUUID();
  const otherUid = "synthetic-" + randomUUID();
  const store = new FirestoreBackendStore(firestore);
  const config = loadRuntimeConfig({
    PAYMENTALERT_ENV: "local",
    FIREBASE_PROJECT_ID: project,
    PORT: "0",
    FIRESTORE_EMULATOR_HOST: host,
    PAYMENTALERT_PLAY_PRODUCT_IDS: "paymentalert_monthly",
  });
  const authVerifier = createFirebaseAuthVerifier({
    async getUser(id) {
      assert.equal(id, "admin-" + uid);
      return { customClaims: { role: "super_admin" }, disabled: false };
    },
    async verifyIdToken(token, checkRevoked) {
      assert.equal(checkRevoked, true);
      if (token === "user-a") return { uid, auth_time: 1_700_000_000 };
      if (token === "user-b") return { uid: otherUid, auth_time: 1_700_000_000 };
      if (token === "admin") return { uid: "admin-" + uid, role: "super_admin", auth_time: 1_700_000_000 };
      if (token === "revoked-user-a") {
        throw Object.assign(new Error("revoked"), { code: "auth/id-token-revoked" });
      }
      throw Object.assign(new Error("invalid token"), { code: "auth/invalid-id-token" });
    },
  });
  let ticketId;
  const server1 = createStandaloneServer({ config, store, authVerifier });
  const { port: port1 } = await server1.listen();
  try {
    await store.activateTrial({ uid, activatedAtMs: Date.now() - 1000, expiresAtMs: Date.now() + 60_000, source: "user_explicit_activation" });
    const entA = await (await fetch(`http://127.0.0.1:${port1}/v1/entitlement`, { headers: { authorization: "Bearer user-a" } })).json();
    const entB = await (await fetch(`http://127.0.0.1:${port1}/v1/entitlement`, { headers: { authorization: "Bearer user-b" } })).json();
    assert.equal(entA.uid, uid);
    assert.equal(entA.state, "TRIAL_ACTIVE");
    assert.equal(entB.uid, otherUid);
    assert.equal(entB.state, "TRIAL_ELIGIBLE");

    const revokedRes = await fetch(`http://127.0.0.1:${port1}/v1/entitlement`, {
      headers: { authorization: "Bearer revoked-user-a" },
    });
    assert.equal(revokedRes.status, 401);
    assert.equal((await revokedRes.json()).code, "INVALID_TOKEN");

    // The trial expires seven days after activation, even across another session.
    const trialAttempt = await fetch(`http://127.0.0.1:${port1}/v1/trial/activate`, {
      method: "POST",
      headers: { authorization: "Bearer user-b" },
    });
    assert.equal(trialAttempt.status, 201);
    const { trial } = await trialAttempt.json();
    assert.equal(trial.uid, otherUid);
    assert.equal(trial.expiresAtMs - trial.activatedAtMs, 7 * 86_400_000);

    const deletionAttempt = await fetch(`http://127.0.0.1:${port1}/v1/account/deletion-requests`, {
      method: "POST",
      headers: { authorization: "Bearer user-a" },
    });
    assert.equal(deletionAttempt.status, 503);
    assert.equal(await store.getDeletionRequest(uid), null);

    // Non-privileged support ticket persists across restart
    const supRes = await fetch(`http://127.0.0.1:${port1}/v1/support`, {
      method: "POST",
      headers: { authorization: "Bearer user-a", "content-type": "application/json" },
      body: JSON.stringify({ category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0" }),
    });
    assert.equal(supRes.status, 201);
    ticketId = (await supRes.json()).ticketId;
  } finally {
    await server1.shutdown("emulator_restart");
  }

  // Restarted instance reads persisted ticket from Firestore Emulator
  const server2 = createStandaloneServer({ config, store, authVerifier });
  const { port: port2 } = await server2.listen();
  try {
    const replay = await fetch(`http://127.0.0.1:${port2}/v1/trial/activate`, {
      method: "POST", headers: { authorization: "Bearer user-b" },
    });
    assert.equal(replay.status, 200);
    const replayed = (await replay.json()).trial;
    assert.deepEqual(await store.getTrial(otherUid), replayed);
    const health = await fetch(`http://127.0.0.1:${port2}/health`);
    assert.equal(health.status, 200);
    const listResponse = await fetch(`http://127.0.0.1:${port2}/v1/admin/support?status=OPEN&limit=10`, {
      headers: { authorization: "Bearer admin" },
    });
    assert.equal(listResponse.status, 200);
    const list = await listResponse.json();
    assert.ok(list.items.some(item => item.ticketId === ticketId));
  } finally {
    await server2.shutdown("test_done");
    await Promise.all([
      firestore.doc(`trials/${uid}`).delete(),
      firestore.doc(`entitlements/${uid}`).delete(),
      firestore.doc(`trials/${otherUid}`).delete(),
      firestore.doc(`entitlements/${otherUid}`).delete(),
      ...(ticketId ? [firestore.doc(`support/${ticketId}`).delete()] : []),
    ]);
  }
});

test("standalone applies synthetic subscription states using Firestore, with UID binding and expiry", async () => {
  const config = loadRuntimeConfig({
    PAYMENTALERT_ENV: "emulator",
    FIREBASE_PROJECT_ID: project,
    PORT: "0",
    FIRESTORE_EMULATOR_HOST: host,
    FIREBASE_AUTH_EMULATOR_HOST: "127.0.0.1:9099",
    PAYMENTALERT_PLAY_PRODUCT_IDS: "paymentalert_monthly",
  });
  const owner = randomUUID();
  const other = randomUUID();
  const purchaseToken = `synthetic-${randomUUID()}`;
  const productId = "paymentalert_monthly";
  const packageName = "vn.paymentalert.app";
  let now = Date.now();
  const expiresAt = now + 60_000;
  let state = "SUBSCRIPTION_ACTIVE";
  const store = new FirestoreBackendStore(firestore);
  const handler = createStandaloneServer({
    config,
    store,
    authVerifier: { verifyBearerToken: async uid => [owner, other].includes(uid) ? { uid, authTimeSeconds: 1 } : null },
    purchaseVerifier: {
      verifySubscription: async () => ({
        valid: true, state, validUntilMs: expiresAt, autoRenewing: false, productId, packageName,
        acknowledged: true, eventTimeMs: now,
      }),
    },
    nowProvider: () => now,
  });
  const { port } = await handler.listen();
  const base = `http://127.0.0.1:${port}/v1`;
  const verify = uid => fetch(`${base}/purchases/verify`, {
    method: "POST",
    headers: { authorization: `Bearer ${uid}`, "content-type": "application/json" },
    body: JSON.stringify({ purchaseToken, productId, packageName }),
  });
  const entitlement = async () => {
    const result = await fetch(`${base}/entitlement`, { headers: { authorization: `Bearer ${owner}` } });
    assert.equal(result.status, 200);
    return result.json();
  };
  try {
    const baseline = (await store.getOverviewStats(now)).activeSubscriptions;
    assert.equal((await verify(owner)).status, 200);
    const active = await entitlement();
    assert.equal(active.state, "SUBSCRIPTION_ACTIVE");
    assert.equal((await store.getOverviewStats(now)).activeSubscriptions, baseline + 1);
    assert.equal((await verify(other)).status, 409);
    now = expiresAt;
    assert.equal((await entitlement()).state, "SUBSCRIPTION_EXPIRED");
    assert.equal((await store.getOverviewStats(now)).activeSubscriptions, baseline);
    state = "SUBSCRIPTION_REVOKED";
    now++;
    assert.equal((await verify(owner)).status, 200);
    const revoked = await entitlement();
    assert.equal(revoked.state, "SUBSCRIPTION_REVOKED");
    assert.ok(revoked.revision > active.revision);
  } finally {
    await handler.shutdown("test_done");
    await Promise.all([
      firestore.doc(`entitlements/${owner}`).delete(),
      firestore.doc(`purchases/${hashPurchaseToken(purchaseToken)}`).delete(),
    ]);
  }
});
