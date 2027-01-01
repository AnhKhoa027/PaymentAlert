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
  PurchaseVerifier,
  SupportTicket,
  TrialRecord,
} from "./types.js";

/**
 * Fail-closed verifier used when Google Play Developer API credentials are not yet configured.
 */
export class UnconfiguredPlayPurchaseVerifier implements PurchaseVerifier {
  async verifySubscription(): Promise<never> {
    throw new Error("Google Play Developer API credentials are not configured (see BLOCKERS.md B03).");
  }
}

/**
 * In-memory store strictly for unit tests and local dry-run verification.
 */
export class InMemoryBackendStore implements BackendStore {
  private accounts = new Map<string, number>();
  private trials = new Map<string, TrialRecord>();
  private entitlements = new Map<string, EntitlementRecord>();
  private entitlementChanges = new Map<string, EntitlementChange[]>();
  private purchases = new Map<string, PurchaseRecord>();
  private tickets: SupportTicket[] = [];
  private deletions = new Map<string, DeletionRequest>();
  private audits: AdminAuditEvent[] = [];
  private config: PublicConfig;

  constructor(nowMs = Date.now()) {
    this.config = {
      minSupportedVersionCode: 1,
      latestVersionCode: 1,
      trialDurationDays: 7,
      offlineCacheMaxAgeSec: 24 * 60 * 60,
      updatedAtMs: nowMs,
      featureFlags: {
        safeTestMode: true,
        orderAmountMatching: true,
      },
      banks: [
        { bankId: "mbbank", displayName: "MB Bank", shortName: "MB", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: nowMs },
        { bankId: "vietcombank", displayName: "Vietcombank", shortName: "VCB", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: nowMs },
        { bankId: "techcombank", displayName: "Techcombank", shortName: "TCB", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: nowMs },
        { bankId: "bidv", displayName: "BIDV", shortName: "BIDV", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: nowMs },
        { bankId: "vietinbank", displayName: "VietinBank", shortName: "CTG", parserVersion: "0.1.0-exp", status: "EXPERIMENTAL", updatedAtMs: nowMs },
      ],
    };
  }

  async listAdminRecords(collection: AdminCollection, page: AdminPageQuery): Promise<AdminRecord[]> {
    const records: AdminRecord[] = {
      users: () => [...this.accounts].map(([id, createdAtMs]) => ({ id, data: { createdAtMs } })),
      support: () => this.tickets.map(ticket => ({ id: ticket.ticketId, data: { ...ticket } })),
      adminAudit: () => this.audits.map(event => ({ id: event.eventId, data: { ...event } })),
      deletionRequests: () => [...this.deletions].map(([id, request]) => ({ id, data: { ...request } })),
    }[collection]();
    const { after, afterTime, filter, from, to, chronological } = page;
    const compareId = (left: string, right: string) => Buffer.compare(Buffer.from(left), Buffer.from(right));
    return records.filter(row => {
      const time = Number(row.data.createdAtMs);
      const direction = chronological ? -1 : 1;
      const afterCursor = !after || (afterTime === undefined || time === afterTime
        ? direction * compareId(row.id, after) > 0 : time < afterTime);
      return afterCursor && (!filter || row.data[filter.field] === filter.value) &&
        (from === undefined || time >= from) && (to === undefined || time < to);
    })
      .sort((left, right) => (chronological ? Number(right.data.createdAtMs) - Number(left.data.createdAtMs) : 0) ||
        (chronological ? -1 : 1) * compareId(left.id, right.id))
      .slice(0, page.limit);
  }

  async getAdminUser(uid: string): Promise<AdminRecord | null> {
    const createdAtMs = this.accounts.get(uid);
    return createdAtMs === undefined ? null : { id: uid, data: { createdAtMs } };
  }

  async getTrial(uid: string) { return this.trials.get(uid) ?? null; }
  async readEntitlement(uid: string) {
    if (this.deletions.has(uid)) throw new AccountDeletionRequestedError();
    return { entitlement: this.entitlements.get(uid) ?? null, hasTrial: this.trials.has(uid) };
  }
  async readAccount(uid: string, initializeAtMs?: number, autoTrial = false) {
    if (this.deletions.has(uid)) throw new AccountDeletionRequestedError();
    const createdAtMs = this.accounts.get(uid) ?? initializeAtMs;
    if (createdAtMs === undefined) return null;
    this.accounts.set(uid, createdAtMs);
    if (autoTrial && initializeAtMs !== undefined && !this.trials.has(uid) && !this.entitlements.has(uid)) {
      const result = planAutomaticTrial(uid, initializeAtMs);
      this.trials.set(uid, result.trial);
      this.writeEntitlement(result.entitlement);
    }
    const trial = this.trials.get(uid) ?? null;
    return { createdAtMs, entitlement: this.entitlements.get(uid) ?? null, hasTrial: trial !== null, trial };
  }
  async activateTrial(record: TrialRecord) {
    if (this.deletions.has(record.uid)) throw new AccountDeletionRequestedError();
    const result = planTrialActivation(record, this.trials.get(record.uid) ?? null, this.entitlements.get(record.uid) ?? null);
    if (result.granted) {
      this.trials.set(record.uid, result.trial);
      this.writeEntitlement(result.entitlement);
    }
    return result;
  }
  async getEntitlement(uid: string) { return this.entitlements.get(uid) ?? null; }
  async listEntitlementChanges(uid: string) {
    if (this.deletions.has(uid)) throw new AccountDeletionRequestedError();
    return [...(this.entitlementChanges.get(uid) ?? [])];
  }
  private writeEntitlement(record: EntitlementRecord) {
    const change = entitlementChange(record);
    const changes = this.entitlementChanges.get(record.uid) ?? [];
    this.entitlements.set(record.uid, record);
    this.entitlementChanges.set(record.uid, [change, ...changes].slice(0, ADMIN_ENTITLEMENT_HISTORY_LIMIT));
  }
  async getPurchase(hash: string) { return this.purchases.get(hash) ?? null; }
  async markPurchaseAcknowledged(hash: string, uid: string) {
    const purchase = this.purchases.get(hash);
    if (purchase?.uid === uid && !this.deletions.has(uid)) {
      this.purchases.set(hash, { ...purchase, acknowledged: true });
    }
  }
  async applyPurchaseEvent(record: PurchaseRecord, autoRenewing: boolean) {
    if (this.deletions.has(record.uid)) return { outcome: "deleting" as const, entitlement: null };
    const result = planPurchaseEvent(
      record, autoRenewing,
      this.purchases.get(record.purchaseTokenHash) ?? null,
      this.entitlements.get(record.uid) ?? null,
      Array.from(this.purchases.values()).filter(purchase => purchase.uid === record.uid),
      record.linkedPurchaseTokenHash ? this.purchases.get(record.linkedPurchaseTokenHash) ?? null : null,
    );
    if (result.outcome === "applied") {
      if (result.superseded) this.purchases.set(result.superseded.purchaseTokenHash, result.superseded);
      this.purchases.set(record.purchaseTokenHash, result.savedPurchase);
    }
    if (result.updateEntitlement) this.writeEntitlement(result.entitlement);
    return result;
  }
  async getPublicConfig() { return { ...this.config, banks: this.config.banks.map((b) => ({ ...b })) }; }
  async updateBankMetadata(patch: Partial<Pick<BankMetadata, "status" | "parserVersion">>, audit: AdminAuditEvent) {
    if (this.deletions.has(audit.actorUid)) throw new AccountDeletionRequestedError();
    const { targetId: bankId, createdAtMs } = audit;
    const idx = this.config.banks.findIndex((b) => b.bankId === bankId);
    if (idx === -1) return null;
    const bank = this.config.banks[idx]!;
    if (patch.status && !canUpdateBankStatus(bank.status, patch.status)) return "conflict" as const;
    if (bank.status === "VERIFIED" && !patch.status && patch.parserVersion !== bank.parserVersion) return "conflict" as const;
    if ((patch.status ?? bank.status) === bank.status &&
        (patch.parserVersion ?? bank.parserVersion) === bank.parserVersion) return bank;
    const updated: BankMetadata = { ...bank, ...patch, updatedAtMs: createdAtMs };
    this.config.banks[idx] = updated;
    this.config.updatedAtMs = createdAtMs;
    this.audits.unshift(audit);
    return updated;
  }
  async createSupportTicket(ticket: SupportTicket) {
    if (this.deletions.has(ticket.uid)) throw new AccountDeletionRequestedError();
    const existing = this.tickets.find(item => item.ticketId === ticket.ticketId);
    if (existing) return existing;
    this.tickets.unshift(ticket);
    return ticket;
  }
  async listSupportTickets() { return [...this.tickets]; }
  async getSupportTicket(ticketId: string) {
    const ticket = this.tickets.find(item => item.ticketId === ticketId);
    return ticket && !this.deletions.has(ticket.uid) ? ticket : null;
  }
  async updateSupportStatus(status: SupportTicket["status"], audit: AdminAuditEvent) {
    if (this.deletions.has(audit.actorUid)) throw new AccountDeletionRequestedError();
    const index = this.tickets.findIndex(ticket => ticket.ticketId === audit.targetId);
    const ticket = this.tickets[index];
    if (!ticket || this.deletions.has(ticket.uid)) return null;
    if (!canUpdateSupportStatus(ticket.status, status)) return "conflict" as const;
    if (ticket.status === status) return ticket;
    const updated = { ...ticket, status, updatedAtMs: audit.createdAtMs };
    this.tickets[index] = updated;
    this.audits.unshift(audit);
    return updated;
  }
  async getDeletionRequest(uid: string) { return this.deletions.get(uid) ?? null; }
  async saveDeletionRequestIfAbsent(req: Exclude<DeletionRequest, { status: "COMPLETED" }>) {
    const existing = this.deletions.get(req.uid);
    if (existing) return existing;
    this.deletions.set(req.uid, req);
    return req;
  }
  async listAuditEvents() { return [...this.audits]; }
  async getOverviewStats(nowMs = Date.now()) {
    let activeSubscriptions = 0;
    let expiredSubscriptions = 0;
    let revokedSubscriptions = 0;
    for (const ent of this.entitlements.values()) {
      if (hasPaidEntitlement(ent, nowMs)) activeSubscriptions++;
      const { state } = resolveEffectiveEntitlement(ent, nowMs, false);
      if (state === "SUBSCRIPTION_EXPIRED") expiredSubscriptions++;
      if (state === "SUBSCRIPTION_REVOKED") revokedSubscriptions++;
    }
    const activeTrials = [...this.trials.values()].filter(trial => trial.expiresAtMs > nowMs).length;
    return {
      totalTrials: this.trials.size,
      totalAccounts: this.accounts.size,
      activeTrials,
      expiredTrials: this.trials.size - activeTrials,
      activeSubscriptions,
      expiredSubscriptions,
      revokedSubscriptions,
      openSupportTickets: this.tickets.filter((t) => t.status === "OPEN").length,
      pendingDeletionRequests: Array.from(this.deletions.values()).filter(d => d.status !== "COMPLETED").length,
    };
  }
}
