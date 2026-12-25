import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { setTimeout as delay } from "node:timers/promises";
import test from "node:test";
import { deleteApp, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { FirestoreBackendStore } from "../dist/src/firestoreStore.js";
import { createFirebaseAuthVerifier, loadRuntimeConfig } from "../dist/src/runtimeConfig.js";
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
  });

  let ticketId;
  const server1 = createStandaloneServer({
    config,
    store,
    authVerifier: createFirebaseAuthVerifier(auth),
  });
  const { port: port1 } = await server1.listen();
  const base1 = `http://127.0.0.1:${port1}`;

  try {
    const userToken = await signInWithPassword(userEmail, userPassword);
    const adminToken = await signInWithPassword(adminEmail, adminPassword);
    const decodedUser = await auth.verifyIdToken(userToken, true);

    await store.activateTrial({
      uid: user.uid,
      activatedAtMs: Date.now() - 1_000,
      expiresAtMs: Date.now() + 60_000,
      source: "user_explicit_activation",
    });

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
    assert.equal((await fetch(`${base1}/v1/admin/overview`, {
      headers: { authorization: `Bearer ${adminToken}` },
    })).status, 200);

    // Privileged writes fail closed before touching Firestore
    const blockedTrial = await fetch(`${base1}/v1/trial/activate`, {
      method: "POST",
      headers: { authorization: `Bearer ${adminToken}` },
    });
    assert.equal(blockedTrial.status, 503);
    assert.equal((await blockedTrial.json()).code, "CAPABILITY_UNAVAILABLE");
    assert.equal(await store.getTrial(admin.uid), null);

    // Safe support ticket persists to Firestore Emulator
    const supportRes = await fetch(`${base1}/v1/support`, {
      method: "POST",
      headers: { authorization: `Bearer ${userToken}`, "content-type": "application/json" },
      body: JSON.stringify({ category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0" }),
    });
    assert.equal(supportRes.status, 201);
    ticketId = (await supportRes.json()).ticketId;

    // Revoke strictly after auth_time second so revocation check is deterministic
    await waitPastAuthTimeSecond(decodedUser.auth_time);
    await auth.revokeRefreshTokens(user.uid);
    const revokedRes = await fetch(`${base1}/v1/entitlement`, {
      headers: { authorization: `Bearer ${userToken}` },
    });
    assert.equal(revokedRes.status, 401);
    assert.equal((await revokedRes.json()).code, "INVALID_TOKEN");
  } finally {
    await server1.shutdown("emulator_restart");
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
    const supportList = await (await fetch(`http://127.0.0.1:${port2}/v1/admin/support`, {
      headers: { authorization: `Bearer ${adminToken}` },
    })).json();
    assert.ok(supportList.items.some((item) => item.ticketId === ticketId));
  } finally {
    await server2.shutdown("test_done");
    await Promise.all([
      auth.deleteUser(user.uid),
      auth.deleteUser(admin.uid),
      firestore.doc(`trials/${user.uid}`).delete(),
      firestore.doc(`entitlements/${user.uid}`).delete(),
      ...(ticketId ? [firestore.doc(`support/${ticketId}`).delete()] : []),
    ]);
  }
});
