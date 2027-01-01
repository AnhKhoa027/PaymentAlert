import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { setTimeout as delay } from "node:timers/promises";
import test from "node:test";
import { createMockUserToken } from "@firebase/util";
import { deleteApp, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { createAccountDeletionJobRunner } from "../dist/src/eventAdapters.js";
import { FirestoreBackendStore } from "../dist/src/firestoreStore.js";
import { createAdminIdentityDirectory, createFirebaseAuthVerifier, loadRuntimeConfig } from "../dist/src/runtimeConfig.js";
import { createStandaloneServer } from "../dist/src/standalone.js";

const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
const firestoreHost = process.env.FIRESTORE_EMULATOR_HOST;
const project = process.env.GCLOUD_PROJECT;
if (
  !/^127\.0\.0\.1:\d+$/.test(authHost ?? "") ||
  !/^127\.0\.0\.1:\d+$/.test(firestoreHost ?? "") ||
  !/^demo-[a-z0-9-]+$/.test(project ?? "")
) {
  throw new Error(
    "Set FIREBASE_AUTH_EMULATOR_HOST, FIRESTORE_EMULATOR_HOST to loopback addresses and GCLOUD_PROJECT to a demo-* project.",
  );
}

const app = initializeApp({ projectId: project }, "auth-firestore-emulator-integration");
const auth = getAuth(app);
const firestore = getFirestore(app);
test.after(() => deleteApp(app));

async function signInWithPassword(email, password) {
  const res = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
    {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ email, password, returnSecureToken: true }),
    },
  );
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.ok(typeof body.idToken === "string" && body.idToken.length > 0);
  return body.idToken;
}

async function waitPastAuthTimeSecond(authTimeSec) {
  // Firebase compares tokensValidAfterTime at second granularity; wait until strictly after auth_time.
  while (Math.floor(Date.now() / 1000) <= authTimeSec) {
    await delay(100);
  }
}

test("standalone integrates Auth Emulator and Firestore Emulator across restart and enforces revocation", async () => {
  const userEmail = `synthetic-user-${randomUUID()}@example.invalid`;
  const userPassword = `Synth!${randomUUID()}`;
  const adminEmail = `synthetic-admin-${randomUUID()}@example.invalid`;
  const adminPassword = `Synth!${randomUUID()}`;

  const user = await auth.createUser({ email: userEmail, password: userPassword });
  const admin = await auth.createUser({ email: adminEmail, password: adminPassword });
  await auth.setCustomUserClaims(admin.uid, { role: "super_admin" });

  const store = new FirestoreBackendStore(firestore);
  const config = loadRuntimeConfig({
    PAYMENTALERT_ENV: "emulator",
    FIREBASE_PROJECT_ID: project,
    PORT: "0",
    FIREBASE_AUTH_EMULATOR_HOST: authHost,
    FIRESTORE_EMULATOR_HOST: firestoreHost,
    PAYMENTALERT_ACCOUNT_DELETION_QUEUE: "true",
    PAYMENTALERT_PLAY_PRODUCT_IDS: "paymentalert_monthly",
    PAYMENTALERT_DEV_TEST_UIDS: user.uid,
  });

  const supportKey = randomUUID();
  const supportBody = JSON.stringify({ category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0" });
  let ticketId;
  let auditId;
  const legacyAuditId = `legacy-${randomUUID()}`;
  let originalTrial;
  const server1 = createStandaloneServer({
    config,
    store,
    authVerifier: createFirebaseAuthVerifier(auth),
    adminIdentities: createAdminIdentityDirectory(auth),
  });
  const { port: port1 } = await server1.listen();
  const base1 = `http://127.0.0.1:${port1}`;

  try {
    const userToken = await signInWithPassword(userEmail, userPassword);
    const adminToken = await signInWithPassword(adminEmail, adminPassword);
    const decodedUser = await auth.verifyIdToken(userToken, true);
    const expiredToken = createMockUserToken({
      sub: user.uid, iat: decodedUser.iat - 7200, exp: decodedUser.iat - 3600,
    }, project);
    const expired = await fetch(`${base1}/v1/entitlement`, {
      headers: { authorization: `Bearer ${expiredToken}` },
    });
    assert.equal(expired.status, 401);
    assert.equal((await expired.json()).code, "INVALID_TOKEN");

    const accountHeaders = { authorization: `Bearer ${userToken}`, "content-type": "application/json" };
    const before = await fetch(`${base1}/v1/account`, { headers: accountHeaders });
    assert.equal(before.status, 404);
    const accounts = await Promise.all([1, 2].map(() => fetch(`${base1}/v1/account`, {
      method: "PUT", headers: accountHeaders, body: JSON.stringify({ uid: admin.uid, autoTrial: true }),
    })));
    assert.ok(accounts.every(res => res.status === 200));
    const [a, b] = await Promise.all(accounts.map(res => res.json()));
    assert.equal(a.uid, user.uid);
    assert.equal(a.createdAtMs, b.createdAtMs);
    assert.equal(a.entitlement.state, "TRIAL_ACTIVE");
    assert.equal(a.entitlement.revision, b.entitlement.revision);
    assert.equal((await firestore.doc(`users/${admin.uid}`).get()).exists, false);

    const activations = await Promise.all([1, 2].map(() => fetch(`${base1}/v1/trial/activate`, {
      method: "POST", headers: accountHeaders,
    })));
    assert.deepEqual(activations.map(res => res.status), [200, 200]);
    const trials = await Promise.all(activations.map(res => res.json()));
    originalTrial = trials[0].trial;
    assert.deepEqual(originalTrial, trials[1].trial);
    assert.equal(originalTrial.source, "automatic_account_sync");
    assert.equal(originalTrial.expiresAtMs - originalTrial.activatedAtMs, 7 * 86_400_000);
    const period = { activatedAtMs: originalTrial.activatedAtMs, expiresAtMs: originalTrial.expiresAtMs };
    assert.deepEqual(a.trial, period);
    assert.deepEqual(b.trial, period);
    const restoredAccount = await (await fetch(`${base1}/v1/account`, { headers: accountHeaders })).json();
    assert.deepEqual(restoredAccount.trial, period);

    // UID isolation against real Auth + Firestore Emulator
    const userEnt = await (await fetch(`${base1}/v1/entitlement`, {
      headers: { authorization: `Bearer ${userToken}` },
    })).json();
    const adminEnt = await (await fetch(`${base1}/v1/entitlement`, {
      headers: { authorization: `Bearer ${adminToken}` },
    })).json();
    assert.equal(userEnt.uid, user.uid);
    assert.equal(userEnt.state, "TRIAL_ACTIVE");
    assert.equal(adminEnt.uid, admin.uid);
    assert.equal(adminEnt.state, "TRIAL_ELIGIBLE");

    // RBAC
    assert.equal((await fetch(`${base1}/v1/admin/overview`, {
      headers: { authorization: `Bearer ${userToken}` },
    })).status, 403);
    const adminHeaders = { authorization: `Bearer ${adminToken}`, "content-type": "application/json" };
    const overview = await fetch(`${base1}/v1/admin/overview`, { headers: adminHeaders });
    assert.equal(overview.status, 200);
    assert.deepEqual(await overview.json(), {
      totalAccounts: 1, totalTrials: 1, activeTrials: 1, expiredTrials: 0, activeSubscriptions: 0,
      expiredSubscriptions: 0, revokedSubscriptions: 0, openSupportTickets: 0, pendingDeletionRequests: 0,
      verifiedBanks: 0, experimentalBanks: 5,
      bankingTransactionsAccessible: false,
    });
    const filters = "accountStatus=ACTIVE&trialStatus=ACTIVE&entitlementState=TRIAL_ACTIVE&deletionStatus=NONE";
    const matched = { items: [{ uid: user.uid, createdAtMs: a.createdAtMs, accountStatus: "ACTIVE",
      trialStatus: "ACTIVE", entitlementState: "TRIAL_ACTIVE", deletionStatus: "NONE" }], nextCursor: null };
    const list = await fetch(`${base1}/v1/admin/accounts?${filters}`, { headers: adminHeaders });
    assert.equal(list.status, 200);
    assert.deepEqual(await list.json(), matched);
    const search = await fetch(`${base1}/v1/admin/accounts/search?${filters}`, {
      method: "POST", headers: adminHeaders, body: JSON.stringify({ email: userEmail }),
    });
    assert.equal(search.status, 200);
    assert.deepEqual(await search.json(), matched);
    assert.equal((await fetch(`${base1}/v1/admin/test-accounts`, { headers: accountHeaders })).status, 403);
    const testAccounts = await fetch(`${base1}/v1/admin/test-accounts`, {
      headers: { authorization: `Bearer ${adminToken}` },
    });
    assert.equal(testAccounts.status, 200);
    assert.deepEqual((await testAccounts.json()).items, [{
      uid: user.uid, createdAtMs: a.createdAtMs, hasTrial: true, state: "TRIAL_ACTIVE",
      validUntilMs: originalTrial.expiresAtMs, revision: a.entitlement.revision,
      source: "trial", trialStartedAtMs: originalTrial.activatedAtMs, trialExpiresAtMs: originalTrial.expiresAtMs,
      entitlementStartedAtMs: originalTrial.activatedAtMs,
      entitlementUpdatedAtMs: originalTrial.activatedAtMs,
      history: [{ revision: a.entitlement.revision, state: "TRIAL_ACTIVE", source: "trial",
        validUntilMs: originalTrial.expiresAtMs, updatedAtMs: originalTrial.activatedAtMs }],
    }]);

    // Safe support ticket persists to Firestore Emulator
    const supportRes = await fetch(`${base1}/v1/support`, {
      method: "POST",
      headers: { ...accountHeaders, "idempotency-key": supportKey },
      body: supportBody,
    });
    assert.equal(supportRes.status, 201);
    ticketId = (await supportRes.json()).ticketId;
    const openOverview = await fetch(`${base1}/v1/admin/overview`, { headers: adminHeaders });
    assert.equal((await openOverview.json()).openSupportTickets, 1);
    const updated = await fetch(`${base1}/v1/admin/support/${ticketId}`, {
      method: "PATCH", headers: adminHeaders, body: JSON.stringify({ status: "CLOSED", reason: "RESOLUTION" }),
    });
    assert.equal(updated.status, 200);
    await firestore.doc(`adminAudit/${legacyAuditId}`).set({ action: "UPDATE_SUPPORT_STATUS", reason: "legacy private text" });
    const auditQuery = new URLSearchParams({ action: "UPDATE_SUPPORT_STATUS", actor: admin.uid, target: ticketId, result: "SUCCEEDED" });
    const audit = await fetch(`${base1}/v1/admin/audit?${auditQuery}`, { headers: adminHeaders });
    assert.equal(audit.status, 200);
    const event = (await audit.json()).items.find(item => item.targetId === ticketId);
    assert.equal(event?.actorUid, admin.uid);
    auditId = event.eventId;
    const allAudit = await fetch(`${base1}/v1/admin/audit`, { headers: adminHeaders });
    const legacy = (await allAudit.json()).items.find(item => item.eventId === legacyAuditId);
    assert.equal(legacy?.createdAtMs, null);
    assert.equal(legacy?.result, null);
    assert.equal(legacy?.reason, null);
    auditQuery.set("from", String(a.createdAtMs));
    auditQuery.set("to", String(Date.now() + 1000));
    const datedAudit = await fetch(`${base1}/v1/admin/audit?${auditQuery}`, { headers: adminHeaders });
    assert.equal(datedAudit.status, 200);
    assert.deepEqual((await datedAudit.json()).items.map(item => item.eventId), [auditId]);

    // Revoke strictly after auth_time second so revocation check is deterministic
    await waitPastAuthTimeSecond(decodedUser.auth_time);
    await auth.revokeRefreshTokens(user.uid);
    const revokedRes = await fetch(`${base1}/v1/entitlement`, {
      headers: { authorization: `Bearer ${userToken}` },
    });
    assert.equal(revokedRes.status, 401);
    assert.equal((await revokedRes.json()).code, "INVALID_TOKEN");
    await auth.setCustomUserClaims(admin.uid, { role: "support_admin" });
    assert.equal((await fetch(`${base1}/v1/admin/overview`, { headers: adminHeaders })).status, 403);
    await auth.setCustomUserClaims(admin.uid, { role: "super_admin" });
    await auth.updateUser(admin.uid, { disabled: true });
    const disabled = await fetch(`${base1}/v1/admin/test-accounts`, { headers: adminHeaders });
    assert.equal(disabled.status, 401);
    await auth.updateUser(admin.uid, { disabled: false });
  } finally {
    await server1.shutdown("emulator_restart");
    await firestore.doc(`adminAudit/${legacyAuditId}`).delete();
  }

  // Restart standalone server and verify persisted ticket is readable from Firestore Emulator
  const server2 = createStandaloneServer({
    config,
    store,
    authVerifier: createFirebaseAuthVerifier(auth),
  });
  const { port: port2 } = await server2.listen();
  try {
    const adminToken = await signInWithPassword(adminEmail, adminPassword);
    const userToken = await signInWithPassword(userEmail, userPassword);
    const headers = { authorization: `Bearer ${userToken}` };
    const base2 = `http://127.0.0.1:${port2}`;
    const repeated = await fetch(`${base2}/v1/trial/activate`, { method: "POST", headers });
    assert.equal(repeated.status, 200);
    assert.deepEqual((await repeated.json()).trial, originalTrial);
    const supportList = await (await fetch(`http://127.0.0.1:${port2}/v1/admin/support`, {
      headers: { authorization: `Bearer ${adminToken}` },
    })).json();
    assert.ok(supportList.items.some((item) => item.ticketId === ticketId && item.status === "CLOSED"));
    const replay = await fetch(`${base2}/v1/support`, {
      method: "POST",
      headers: { ...headers, "content-type": "application/json", "idempotency-key": supportKey },
      body: supportBody,
    });
    assert.equal(replay.status, 201);
    assert.deepEqual(await replay.json(), { ticketId, status: "CLOSED" });
    const queued = await fetch(`${base2}/v1/account/deletion-requests`, { method: "POST", headers });
    assert.equal(queued.status, 202);
    assert.equal((await fetch(`${base2}/v1/account`, { headers })).status, 403);
    await createAccountDeletionJobRunner(firestore, auth).runOnce();
    assert.deepEqual(await store.getDeletionRequest(user.uid), { status: "COMPLETED" });
    assert.equal((await firestore.doc(`users/${user.uid}`).get()).exists, false);
    assert.equal((await firestore.doc(`support/${ticketId}`).get()).exists, false);
    assert.equal((await fetch(`${base2}/v1/entitlement`, { headers })).status, 401);
  } finally {
    await server2.shutdown("test_done");
    await Promise.all([
      auth.deleteUser(user.uid).catch(error => { if (error.code !== "auth/user-not-found") throw error; }),
      firestore.doc(`users/${user.uid}`).delete(),
      firestore.doc(`deletionRequests/${user.uid}`).delete(),
      auth.deleteUser(admin.uid),
      firestore.doc(`trials/${user.uid}`).delete(),
      firestore.doc(`entitlements/${user.uid}`).delete(),
      ...(ticketId ? [firestore.doc(`support/${ticketId}`).delete()] : []),
      ...(auditId ? [firestore.doc(`adminAudit/${auditId}`).delete()] : []),
    ]);
  }
});
