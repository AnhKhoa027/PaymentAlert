import {
  ADMIN_ENTITLEMENT_HISTORY_LIMIT, entitlementChange, hasPaidEntitlement, planAutomaticTrial,
  planPurchaseEvent, planTrialActivation,
} from "./entitlement.js";
import { AccountDeletionRequestedError } from "./types.js";
import type {
  AdminAuditEvent,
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
}

export interface FirestoreCollectionRefLike extends FirestoreQueryLike {
  doc(id: string): FirestoreDocRefLike;
  where(field: string, op: "==", value: string): FirestoreQueryLike;
  orderBy(field: string, direction: "desc"): { limit(count: number): FirestoreQueryLike };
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
  ): Promise<BankMetadata | null> {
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

  async updateSupportStatus(status: SupportTicket["status"], audit: AdminAuditEvent) {
    const ticketRef = this.db.collection("support").doc(audit.targetId);
    const auditRef = this.db.collection("adminAudit").doc(audit.eventId);
    return this.db.runTransaction(async tx => {
      const [snapshot, actorDeletion] = await Promise.all([
        tx.get(ticketRef), tx.get(this.db.collection("deletionRequests").doc(audit.actorUid)),
      ]);
      if (actorDeletion.exists) throw new AccountDeletionRequestedError();
      const ticket = snapshot.data() as unknown as SupportTicket | undefined;
      if (!ticket) return null;
      // Legacy tickets without an owner are still visible to authorized support staff.
      if (ticket.uid && (await tx.get(this.db.collection("deletionRequests").doc(ticket.uid))).exists) return null;
      if (ticket.status === status) return ticket;
      tx.set(ticketRef, { status }, { merge: true });
      tx.set(auditRef, { ...audit });
      return { ...ticket, status };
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
    const [trials, ents, support, deletions] = await Promise.all([
      this.db.collection("trials").get(),
      this.db.collection("entitlements").get(),
      this.db.collection("support").get(),
      this.db.collection("deletionRequests").get(),
    ]);
    let activeSubscriptions = 0;
    for (const doc of ents.docs) {
      if (hasPaidEntitlement(doc.data() as unknown as EntitlementRecord, nowMs)) {
        activeSubscriptions++;
      }
    }
    return {
      totalTrials: trials.docs.length,
      activeSubscriptions,
      openSupportTickets: support.docs.filter((d) => d.data()?.status === "OPEN").length,
      pendingDeletionRequests: deletions.docs.filter(d => d.data()?.status !== "COMPLETED").length,
    };
  }
}
