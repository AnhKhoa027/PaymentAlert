import {
  ADMIN_ENTITLEMENT_HISTORY_LIMIT, entitlementChange, hasPaidEntitlement, planAutomaticTrial,
  planPurchaseEvent, planTrialActivation, resolveEffectiveEntitlement,
} from "./entitlement.js";
import { AccountDeletionRequestedError, canUpdateBankStatus, canUpdateSupportStatus } from "./types.js";
import type {
  AdminAuditEvent,
  AdminCollection,
  AdminPageQuery,
  AdminRecord,
  BackendStore,
  BankMetadata,
  DeletionRequest,
  EntitlementChange,
  EntitlementRecord,
  PublicConfig,
  PurchaseRecord,
  SupportTicket,
  TrialRecord,
} from "./types.js";

/**
 * Minimal Firestore structural interface compatible with `firebase-admin/firestore`
 * and test doubles, keeping unit tests fast and credential-free.
 */
export interface FirestoreDocSnapshotLike {
  exists: boolean;
  id?: string;
  data(): Record<string, unknown> | undefined;
}

export interface FirestoreDocRefLike {
  get(): Promise<FirestoreDocSnapshotLike>;
  set(data: Record<string, unknown>, options?: { merge?: boolean }): Promise<unknown>;
}

export interface FirestoreQuerySnapshotLike {
  docs: FirestoreDocSnapshotLike[];
}

export interface FirestoreQueryLike {
  get(): Promise<FirestoreQuerySnapshotLike>;
  orderBy?(field: string, direction: "asc" | "desc"): FirestoreOrderedQueryLike;
  where?(field: string, op: "==" | ">=" | "<", value: string | number): FirestoreQueryLike;
  select?(...fields: string[]): FirestoreQueryLike;
  count?(): { get(): Promise<{ data(): { count: number } }> };
}

interface FirestoreOrderedQueryLike extends FirestoreQueryLike {
  limit(count: number): FirestoreQueryLike;
  startAfter?(...values: (number | string)[]): FirestoreOrderedQueryLike;
}

export interface FirestoreCollectionRefLike extends FirestoreQueryLike {
  doc(id: string): FirestoreDocRefLike;
  where(field: string, op: "==" | ">=" | "<", value: string | number): FirestoreQueryLike;
  orderBy(field: string, direction: "asc" | "desc"): FirestoreOrderedQueryLike;
}

export interface FirestoreTransactionLike {
  get(ref: FirestoreDocRefLike): Promise<FirestoreDocSnapshotLike>;
  get(query: FirestoreQueryLike): Promise<FirestoreQuerySnapshotLike>;
  set(ref: FirestoreDocRefLike, data: Record<string, unknown>, options?: { merge?: boolean }): void;
}

export interface FirestoreLike {
  collection(path: string): FirestoreCollectionRefLike;
  runTransaction<T>(fn: (tx: FirestoreTransactionLike) => Promise<T>): Promise<T>;
}

async function countRecords(query: FirestoreQueryLike) {
  if (query.count) return (await query.count().get()).data().count;
  return (await query.get()).docs.length;
}

const DEFAULT_BANKS: BankMetadata[] = [
  { bankId: "mbbank", displayName: "MB Bank", shortName: "MB", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: 0 },
  { bankId: "vietcombank", displayName: "Vietcombank", shortName: "VCB", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: 0 },
  { bankId: "techcombank", displayName: "Techcombank", shortName: "TCB", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: 0 },
  { bankId: "bidv", displayName: "BIDV", shortName: "BIDV", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: 0 },
  { bankId: "vietinbank", displayName: "VietinBank", shortName: "CTG", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: 0 },
];

/**
 * Production Firestore adapter for PaymentAlert backend.
 * Stores ONLY account/trial/entitlement/purchase-hash/config/support/deletion/audit docs.
 * Never reads or writes merchant bank transactions or raw notification contents.
 */
export class FirestoreBackendStore implements BackendStore {
  constructor(private readonly db: FirestoreLike) {}

  async listAdminRecords(collection: AdminCollection, page: AdminPageQuery): Promise<AdminRecord[]> {
    const ref = this.db.collection(collection);
    let filtered: FirestoreQueryLike | undefined = page.filter ? ref.where(page.filter.field, "==", page.filter.value) : ref;
    if (page.from !== undefined) filtered = filtered?.where?.("createdAtMs", ">=", page.from);
    if (page.to !== undefined) filtered = filtered?.where?.("createdAtMs", "<", page.to);
    if (page.chronological) filtered = filtered?.orderBy?.("createdAtMs", "desc");
    const ordered = filtered?.orderBy?.("__name__", page.chronological ? "desc" : "asc");
    const query = page.after
      ? ordered?.startAfter?.(...(page.afterTime === undefined ? [page.after] : [page.afterTime, page.after])) : ordered;
    if (!query) throw new Error("Firestore pagination is unavailable.");
    const snapshot = await query.limit(page.limit).get();
    return snapshot.docs.flatMap(doc => doc.id ? [{ id: doc.id, data: doc.data() ?? {} }] : []);
  }

  async getAdminUser(uid: string): Promise<AdminRecord | null> {
    const snap = await this.db.collection("users").doc(uid).get();
    return snap.exists ? { id: uid, data: snap.data() ?? {} } : null;
  }

  async getTrial(uid: string): Promise<TrialRecord | null> {
    const snap = await this.db.collection("trials").doc(uid).get();
    return snap.exists ? (snap.data() as unknown as TrialRecord) : null;
  }

  async readEntitlement(uid: string) {
    return this.db.runTransaction(async tx => {
      const [entitlement, trial, deletion] = await Promise.all([
        tx.get(this.db.collection("entitlements").doc(uid)),
        tx.get(this.db.collection("trials").doc(uid)),
        tx.get(this.db.collection("deletionRequests").doc(uid)),
      ]);
      if (deletion.exists) throw new AccountDeletionRequestedError();
      return {
        entitlement: entitlement.exists ? entitlement.data() as unknown as EntitlementRecord : null,
        hasTrial: trial.exists,
      };
    });
  }

  async readAccount(uid: string, initializeAtMs?: number, autoTrial = false) {
    const accountRef = this.db.collection("users").doc(uid);
    const entitlementRef = this.db.collection("entitlements").doc(uid);
    const trialRef = this.db.collection("trials").doc(uid);
    return this.db.runTransaction(async tx => {
      const [account, entitlement, trial, deletion] = await Promise.all([
        tx.get(accountRef), tx.get(entitlementRef), tx.get(trialRef),
        tx.get(this.db.collection("deletionRequests").doc(uid)),
      ]);
      if (deletion.exists) throw new AccountDeletionRequestedError();
      const stored = account.data()?.createdAtMs;
      const knownCreatedAt = typeof stored === "number" && Number.isSafeInteger(stored) && stored >= 0;
      const createdAtMs = knownCreatedAt ? stored : initializeAtMs;
      if (createdAtMs === undefined) return null;
      if (!knownCreatedAt) tx.set(accountRef, { createdAtMs }, { merge: true });
      if (autoTrial && initializeAtMs !== undefined && !trial.exists && !entitlement.exists) {
        const result = planAutomaticTrial(uid, initializeAtMs);
        tx.set(trialRef, { ...result.trial });
        this.writeEntitlement(tx, entitlementRef, result.entitlement);
        return { createdAtMs, entitlement: result.entitlement, hasTrial: true, trial: result.trial };
      }
      return {
        createdAtMs,
        entitlement: entitlement.exists ? entitlement.data() as unknown as EntitlementRecord : null,
        hasTrial: trial.exists,
        trial: trial.exists ? trial.data() as unknown as TrialRecord : null,
      };
    });
  }

  async activateTrial(record: TrialRecord) {
    const trialRef = this.db.collection("trials").doc(record.uid);
    const entitlementRef = this.db.collection("entitlements").doc(record.uid);
    return this.db.runTransaction(async (tx) => {
      const [trial, entitlement, deletion] = await Promise.all([
        tx.get(trialRef), tx.get(entitlementRef), tx.get(this.db.collection("deletionRequests").doc(record.uid)),
      ]);
      if (deletion.exists) throw new AccountDeletionRequestedError();
      const result = planTrialActivation(
        record,
        trial.exists ? trial.data() as unknown as TrialRecord : null,
        entitlement.exists ? entitlement.data() as unknown as EntitlementRecord : null,
      );
      if (result.granted) {
        tx.set(trialRef, { ...result.trial });
        this.writeEntitlement(tx, entitlementRef, result.entitlement);
      }
      return result;
    });
  }

  async getEntitlement(uid: string): Promise<EntitlementRecord | null> {
    const snap = await this.db.collection("entitlements").doc(uid).get();
    return snap.exists ? (snap.data() as unknown as EntitlementRecord) : null;
  }

  async listEntitlementChanges(uid: string): Promise<EntitlementChange[]> {
    return this.db.runTransaction(async tx => {
      const query = this.db.collection(`entitlements/${uid}/changes`).orderBy("revision", "desc")
        .limit(ADMIN_ENTITLEMENT_HISTORY_LIMIT);
      const [changes, deletion] = await Promise.all([
        tx.get(query), tx.get(this.db.collection("deletionRequests").doc(uid)),
      ]);
      if (deletion.exists) throw new AccountDeletionRequestedError();
      return changes.docs.map(doc => doc.data() as unknown as EntitlementChange);
    });
  }

  private writeEntitlement(tx: FirestoreTransactionLike, ref: FirestoreDocRefLike, record: EntitlementRecord) {
    const change = entitlementChange(record);
    const historyRef = this.db.collection(`entitlements/${record.uid}/changes`).doc(String(change.revision));
    tx.set(ref, { ...record });
    tx.set(historyRef, { ...change });
  }

  async getPurchase(tokenHash: string): Promise<PurchaseRecord | null> {
    const snap = await this.db.collection("purchases").doc(tokenHash).get();
    return snap.exists ? (snap.data() as unknown as PurchaseRecord) : null;
  }

  async markPurchaseAcknowledged(tokenHash: string, uid: string): Promise<void> {
    const ref = this.db.collection("purchases").doc(tokenHash);
    await this.db.runTransaction(async tx => {
      const [purchase, deletion] = await Promise.all([
        tx.get(ref), tx.get(this.db.collection("deletionRequests").doc(uid)),
      ]);
      if (!deletion.exists && purchase.data()?.uid === uid && purchase.data()?.acknowledged !== true) {
        tx.set(ref, { acknowledged: true }, { merge: true });
      }
    });
  }

  async applyPurchaseEvent(record: PurchaseRecord, autoRenewing: boolean) {
    const purchases = this.db.collection("purchases");
    const purchaseRef = purchases.doc(record.purchaseTokenHash);
    const entitlementRef = this.db.collection("entitlements").doc(record.uid);
    return this.db.runTransaction(async tx => {
      const [purchase, entitlement, deletion] = await Promise.all([
        tx.get(purchaseRef), tx.get(entitlementRef), tx.get(this.db.collection("deletionRequests").doc(record.uid)),
      ]);
      if (deletion.exists) return { outcome: "deleting" as const, entitlement: null };
      const [accountPurchases, linked] = await Promise.all([
        tx.get(purchases.where("uid", "==", record.uid)),
        record.linkedPurchaseTokenHash ? tx.get(purchases.doc(record.linkedPurchaseTokenHash)) : null,
      ]);
      const result = planPurchaseEvent(
        record, autoRenewing,
        purchase.exists ? purchase.data() as unknown as PurchaseRecord : null,
        entitlement.exists ? entitlement.data() as unknown as EntitlementRecord : null,
        accountPurchases.docs.map(doc => doc.data() as unknown as PurchaseRecord),
        linked?.exists ? linked.data() as unknown as PurchaseRecord : null,
      );
      if (result.outcome === "applied") {
        if (result.superseded) tx.set(purchases.doc(result.superseded.purchaseTokenHash), { ...result.superseded });
        tx.set(purchaseRef, { ...result.savedPurchase });
      }
      if (result.updateEntitlement) this.writeEntitlement(tx, entitlementRef, result.entitlement);
      return result;
    });
  }

  async getPublicConfig(): Promise<PublicConfig> {
    const snap = await this.db.collection("config").doc("public").get();
    if (!snap.exists) {
      return {
        minSupportedVersionCode: 1,
        latestVersionCode: 1,
        trialDurationDays: 7,
        offlineCacheMaxAgeSec: 24 * 60 * 60,
        banks: DEFAULT_BANKS.map((b) => ({ ...b })),
        featureFlags: { safeTestMode: true, orderAmountMatching: true },
        updatedAtMs: 0,
      };
    }
    return snap.data() as unknown as PublicConfig;
  }

  async updateBankMetadata(
    patch: Partial<Pick<BankMetadata, "status" | "parserVersion">>,
    audit: AdminAuditEvent,
  ): Promise<BankMetadata | "conflict" | null> {
    const { targetId: bankId, createdAtMs: nowMs } = audit;
    const ref = this.db.collection("config").doc("public");
    const auditRef = this.db.collection("adminAudit").doc(audit.eventId);
    return this.db.runTransaction(async (tx) => {
      const [snap, deletion] = await Promise.all([
        tx.get(ref), tx.get(this.db.collection("deletionRequests").doc(audit.actorUid)),
      ]);
      if (deletion.exists) throw new AccountDeletionRequestedError();
      const current: PublicConfig = snap.exists
        ? (snap.data() as unknown as PublicConfig)
        : {
            minSupportedVersionCode: 1,
            latestVersionCode: 1,
            trialDurationDays: 7,
            offlineCacheMaxAgeSec: 24 * 60 * 60,
            banks: DEFAULT_BANKS.map((b) => ({ ...b })),
            featureFlags: { safeTestMode: true, orderAmountMatching: true },
            updatedAtMs: nowMs,
          };
      const idx = current.banks.findIndex((b) => b.bankId === bankId);
      if (idx === -1) return null;
      const bank = current.banks[idx]!;
      if (patch.status && !canUpdateBankStatus(bank.status, patch.status)) return "conflict" as const;
      if (bank.status === "VERIFIED" && !patch.status && patch.parserVersion !== bank.parserVersion) return "conflict" as const;
      if ((patch.status ?? bank.status) === bank.status &&
          (patch.parserVersion ?? bank.parserVersion) === bank.parserVersion) return bank;
      const updated: BankMetadata = { ...bank, ...patch, updatedAtMs: nowMs };
      const banks = current.banks.slice();
      banks[idx] = updated;
      tx.set(ref, { ...current, banks, updatedAtMs: nowMs } as unknown as Record<string, unknown>);
      tx.set(auditRef, { ...audit });
      return updated;
    });
  }

  async createSupportTicket(ticket: SupportTicket): Promise<SupportTicket> {
    const ticketRef = this.db.collection("support").doc(ticket.ticketId);
    return this.db.runTransaction(async tx => {
      const [deletion, existing] = await Promise.all([
        tx.get(this.db.collection("deletionRequests").doc(ticket.uid)), tx.get(ticketRef),
      ]);
      if (deletion.exists) throw new AccountDeletionRequestedError();
      if (existing.exists) return existing.data() as unknown as SupportTicket;
      tx.set(ticketRef, { ...ticket });
      return ticket;
    });
  }

  async listSupportTickets(): Promise<SupportTicket[]> {
    const snap = await this.db.collection("support").get();
    return snap.docs
      .map((d) => d.data() as unknown as SupportTicket)
      .sort((a, b) => b.createdAtMs - a.createdAtMs);
  }

  async getSupportTicket(ticketId: string) {
    return this.db.runTransaction(async tx => {
      const snapshot = await tx.get(this.db.collection("support").doc(ticketId));
      const ticket = snapshot.data() as SupportTicket | undefined;
      if (!ticket) return null;
      if (ticket.uid && (await tx.get(this.db.collection("deletionRequests").doc(ticket.uid))).exists) return null;
      return ticket;
    });
  }

  async updateSupportStatus(status: SupportTicket["status"], audit: AdminAuditEvent) {
    const ticketRef = this.db.collection("support").doc(audit.targetId);
    const auditRef = this.db.collection("adminAudit").doc(audit.eventId);
    return this.db.runTransaction(async tx => {
      const [snapshot, actorDeletion, existingAudit] = await Promise.all([
        tx.get(ticketRef), tx.get(this.db.collection("deletionRequests").doc(audit.actorUid)), tx.get(auditRef),
      ]);
      if (actorDeletion.exists) throw new AccountDeletionRequestedError();
      const ticket = snapshot.data() as unknown as SupportTicket | undefined;
      if (!ticket) return null;
      // Legacy tickets without an owner are still visible to authorized support staff.
      if (ticket.uid && (await tx.get(this.db.collection("deletionRequests").doc(ticket.uid))).exists) return null;
      if (!canUpdateSupportStatus(ticket.status, status)) return "conflict" as const;
      if (ticket.status === status) return ticket;
      const update = { status, updatedAtMs: audit.createdAtMs };
      tx.set(ticketRef, update, { merge: true });
      if (existingAudit.exists) throw new Error("Duplicate audit event ID.");
      tx.set(auditRef, { ...audit });
      return { ...ticket, ...update };
    });
  }

  async getDeletionRequest(uid: string): Promise<DeletionRequest | null> {
    const snap = await this.db.collection("deletionRequests").doc(uid).get();
    return snap.exists ? (snap.data() as unknown as DeletionRequest) : null;
  }

  async saveDeletionRequestIfAbsent(req: Exclude<DeletionRequest, { status: "COMPLETED" }>): Promise<DeletionRequest> {
    const ref = this.db.collection("deletionRequests").doc(req.uid);
    return this.db.runTransaction(async (tx) => {
      const existing = await tx.get(ref);
      if (existing.exists) {
        return existing.data() as unknown as DeletionRequest;
      }
      tx.set(ref, req as unknown as Record<string, unknown>);
      return req;
    });
  }

  async listAuditEvents(): Promise<AdminAuditEvent[]> {
    const snap = await this.db.collection("adminAudit").get();
    return snap.docs
      .map((d) => d.data() as unknown as AdminAuditEvent)
      .sort((a, b) => b.createdAtMs - a.createdAtMs);
  }

  async getOverviewStats(nowMs = Date.now()) {
    const trialsRef = this.db.collection("trials");
    const entitlementRef = this.db.collection("entitlements");
    const deletionRef = this.db.collection("deletionRequests");
    const [trials, ents, openSupportTickets, pendingDeletionRequests, processingDeletionRequests, totalAccounts] = await Promise.all([
      (trialsRef.select?.("expiresAtMs") ?? trialsRef).get(),
      (entitlementRef.select?.("state", "source", "validUntilMs") ?? entitlementRef).get(),
      countRecords(this.db.collection("support").where("status", "==", "OPEN")),
      countRecords(deletionRef.where("status", "==", "PENDING")),
      countRecords(deletionRef.where("status", "==", "PROCESSING")),
      countRecords(this.db.collection("users")),
    ]);
    let activeSubscriptions = 0;
    let expiredSubscriptions = 0;
    let revokedSubscriptions = 0;
    for (const doc of ents.docs) {
      const entitlement = doc.data() as unknown as EntitlementRecord;
      if (hasPaidEntitlement(entitlement, nowMs)) activeSubscriptions++;
      const { state } = resolveEffectiveEntitlement(entitlement, nowMs, false);
      if (state === "SUBSCRIPTION_EXPIRED") expiredSubscriptions++;
      if (state === "SUBSCRIPTION_REVOKED") revokedSubscriptions++;
    }
    return {
      totalTrials: trials.docs.length,
      totalAccounts,
      activeTrials: trials.docs.filter(doc => {
        const expiresAtMs = doc.data()?.expiresAtMs;
        return typeof expiresAtMs === "number" && expiresAtMs > nowMs;
      }).length,
      expiredTrials: trials.docs.filter(doc => {
        const expiresAtMs = doc.data()?.expiresAtMs;
        return typeof expiresAtMs === "number" && expiresAtMs <= nowMs;
      }).length,
      activeSubscriptions,
      expiredSubscriptions,
      revokedSubscriptions,
      openSupportTickets,
      pendingDeletionRequests: pendingDeletionRequests + processingDeletionRequests,
    };
  }
}
