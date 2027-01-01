import type { Auth } from "firebase-admin/auth";
import type { Firestore } from "firebase-admin/firestore";

type DeletionAuth = Pick<Auth, "updateUser" | "deleteUser">;

function ignoreMissingIdentity(error: unknown): void {
  if (!error || typeof error !== "object" || !("code" in error) || error.code !== "auth/user-not-found") {
    throw error;
  }
}

export async function processAccountDeletion(db: Firestore, auth: DeletionAuth, uid: string): Promise<void> {
  const request = db.collection("deletionRequests").doc(uid);
  const shouldProcess = await db.runTransaction(async tx => {
    const snapshot = await tx.get(request);
    const data = snapshot.data();
    if (data?.uid !== uid || (data.status !== "PENDING" && data.status !== "PROCESSING")) return false;
    if (data.status === "PENDING") tx.update(request, { status: "PROCESSING" });
    return true;
  });
  if (!shouldProcess) return;

  // The deletion request also gates authenticated API calls and transactional writes.
  await auth.updateUser(uid, { disabled: true }).catch(ignoreMissingIdentity);
  const records = await Promise.all([
    ...["purchases", "support"].map(collection => db.collection(collection).where("uid", "==", uid).select().get()),
    db.collection(`entitlements/${uid}/changes`).select().get(),
  ]);
  const refs = [
    ...["users", "trials", "entitlements"].map(collection => db.collection(collection).doc(uid)),
    ...records.flatMap(snapshot => snapshot.docs.map(doc => doc.ref)),
  ];
  for (let offset = 0; offset < refs.length; offset += 400) {
    const batch = db.batch();
    for (const ref of refs.slice(offset, offset + 400)) batch.delete(ref);
    await batch.commit();
  }
  await auth.deleteUser(uid).catch(ignoreMissingIdentity);

  // Keep the UID only as the document key to fence off late writes.
  await request.set({ status: "COMPLETED" });
}

export async function processPendingAccountDeletions(db: Firestore, auth: DeletionAuth): Promise<void> {
  const requests = db.collection("deletionRequests")
    .where("status", "in", ["PENDING", "PROCESSING"]).orderBy("__name__").limit(25);
  const deadline = Date.now() + 4 * 60 * 1000;
  let page = await requests.get();
  let failures = 0;
  while (!page.empty) {
    for (const request of page.docs) {
      if (Date.now() >= deadline) throw new Error("Account deletion processing exceeded its time budget.");
      try {
        await processAccountDeletion(db, auth, request.id);
      } catch {
        failures++;
        await db.runTransaction(async tx => {
          const latest = await tx.get(request.ref);
          if (latest.data()?.status === "PROCESSING") tx.update(request.ref, { lastErrorAtMs: Date.now() });
        }).catch(() => undefined);
      }
    }
    page = await requests.startAfter(page.docs[page.docs.length - 1]!).get();
  }
  if (failures > 0) throw new Error("Some account deletions will be retried on the next schedule.");
}
