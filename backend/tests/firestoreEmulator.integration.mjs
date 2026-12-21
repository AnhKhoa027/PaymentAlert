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

test("account deletion resumes after an identity error and erases only the synthetic account", async () => {
  const { processAccountDeletion } = await import("../dist/src/accountDeletion.js");
  const uid = "synthetic-" + randomUUID();
  const other = firestore.doc("support/" + randomUUID());
  const refs = [
    ...["users", "trials", "entitlements"].map(collection => firestore.doc(collection + "/" + uid)),
    firestore.doc("purchases/" + randomUUID()),
    firestore.doc("support/" + randomUUID()),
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
    await processAccountDeletion(firestore, auth, uid);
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
