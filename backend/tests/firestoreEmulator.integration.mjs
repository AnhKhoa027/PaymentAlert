import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import test from "node:test";
import { createMockUserToken } from "@firebase/util";
import { deleteApp, getApp, initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { FirestoreBackendStore } from "../dist/src/firestoreStore.js";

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

test("Firestore rules limit entitlement reads to the owner and deny client writes", async () => {
  const owner = randomUUID();
  const path = `entitlements/${owner}`;
  const ref = firestore.doc(path);
  await ref.set({ uid: owner, fixture: true });
  try {
    assert.equal(await requestStatus(path, { uid: owner }), 200);
    assert.equal(await requestStatus(path), 403);
    assert.equal(await requestStatus(path, { uid: "other-user" }), 403);
    assert.equal(await requestStatus(path, { uid: owner, method: "PATCH" }), 403);
    assert.equal(await requestStatus("transactions/synthetic", { uid: owner, method: "PATCH" }), 403);
    assert.equal(await requestStatus("rawNotifications/synthetic", { uid: owner, method: "PATCH" }), 403);
  } finally {
    await ref.delete();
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
