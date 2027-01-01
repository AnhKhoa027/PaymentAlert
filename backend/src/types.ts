export type EntitlementState =
  | "TRIAL_ELIGIBLE"
  | "TRIAL_ACTIVE"
  | "TRIAL_EXPIRED"
  | "SUBSCRIPTION_PENDING"
  | "SUBSCRIPTION_ACTIVE"
  | "SUBSCRIPTION_GRACE_PERIOD"
  | "SUBSCRIPTION_ON_HOLD"
  | "SUBSCRIPTION_CANCELED"
  | "SUBSCRIPTION_EXPIRED"
  | "SUBSCRIPTION_REVOKED"
  | "ENTITLEMENT_UNKNOWN";

export type AdminRole =
  | "super_admin"
  | "support_admin"
  | "product_admin"
  | "readonly_analyst";

export type ParserStatus =
  | "EXPERIMENTAL"
  | "VERIFIED"
  | "TEMPORARILY_UNSUPPORTED"
  | "DISABLED";

export interface AuthContext {
  uid: string;
  email?: string;
  role?: AdminRole;
  authTimeSeconds: number;
}

export interface ApiRequest {
  method: string;
  path: string;
  headers: Record<string, string | undefined>;
  body?: unknown;
  auth?: AuthContext | null;
  requestId: string;
}

export interface ApiResponse<T = unknown> {
  status: number;
  body: T | ApiErrorBody;
}

export interface ApiErrorBody {
  code: string;
  message: string;
  requestId: string;
  retryable: boolean;
}

export interface TrialRecord {
  uid: string;
  activatedAtMs: number;
  expiresAtMs: number;
  source: "user_explicit_activation" | "automatic_account_sync";
}

export interface EntitlementRecord {
  uid: string;
  revision?: number;
  state: EntitlementState;
  validUntilMs: number | null;
  startedAtMs?: number;
  autoRenewing: boolean;
  productId: string | null;
  source: "trial" | "google_play" | "none";
  offlineCacheMaxAgeSec: number;
  updatedAtMs: number;
  lastEventTimeMs: number;
}

export interface PurchaseRecord {
  purchaseTokenHash: string;
  linkedPurchaseTokenHash?: string;
  supersededBy?: string;
  uid: string;
  productId: string;
  packageName: string;
  state: EntitlementState;
  validUntilMs: number | null;
  startedAtMs?: number;
  acknowledged: boolean;
  autoRenewing?: boolean;
  eventSource?: "verification" | "rtdn";
  verifiedAtMs?: number;
  lastRtdnEventTimeMs?: number;
  lastEventTimeMs: number;
  updatedAtMs: number;
}

export type EntitlementChange = Pick<EntitlementRecord, "state" | "source" | "validUntilMs" | "updatedAtMs"> & {
  revision: number;
};

export interface BankMetadata {
  bankId: string;
  displayName: string;
  shortName: string;
  parserVersion: string;
  status: ParserStatus;
  updatedAtMs: number;
}

export interface PublicConfig {
  minSupportedVersionCode: number;
  latestVersionCode: number;
  trialDurationDays: number;
  offlineCacheMaxAgeSec: number;
  banks: BankMetadata[];
  featureFlags: Record<string, boolean>;
  updatedAtMs: number;
}

export interface SupportTicket {
  ticketId: string;
  uid: string;
  category: string;
  message: string;
  appVersion: string;
  diagnosticConsent: boolean;
  status: "OPEN" | "IN_REVIEW" | "CLOSED";
  createdAtMs: number;
}

export type DeletionRequest = {
  uid: string;
  requestedAtMs: number;
  reauthenticatedAtSec: number;
  status: "PENDING" | "PROCESSING";
} | { status: "COMPLETED" };

export class AccountDeletionRequestedError extends Error {}

export interface AdminAuditEvent {
  eventId: string;
  actorUid: string;
  actorRole: AdminRole;
  action: string;
  targetType: string;
  targetId: string;
  reason: string;
  createdAtMs: number;
}

export interface VerifiedPurchaseResult {
  valid: boolean;
  linkedPurchaseTokenHash?: string;
  state: EntitlementState;
  validUntilMs: number | null;
  startedAtMs?: number;
  autoRenewing: boolean;
  productId: string;
  packageName: string;
  acknowledged: boolean;
  eventTimeMs: number;
}

export interface PurchaseVerifier {
  verifySubscription(params: {
    purchaseToken: string;
    productId: string;
    packageName: string;
    expectedAccountId?: string;
  }): Promise<VerifiedPurchaseResult>;
  acknowledgeSubscription?(params: {
    purchaseToken: string;
    productId: string;
    packageName: string;
  }): Promise<void>;
}

export interface EntitlementRead {
  entitlement: EntitlementRecord | null;
  hasTrial: boolean;
}

export interface AccountRead extends EntitlementRead {
  createdAtMs: number;
  trial: Pick<TrialRecord, "activatedAtMs" | "expiresAtMs"> | null;
}

export interface BackendStore {
  readEntitlement(uid: string): Promise<EntitlementRead>;
  readAccount(uid: string, initializeAtMs?: number): Promise<(EntitlementRead & { createdAtMs: number }) | null>;
  getTrial(uid: string): Promise<TrialRecord | null>;
  activateTrial(record: TrialRecord): Promise<{
    trial: TrialRecord | null;
    entitlement: EntitlementRecord;
    alreadyActivated: boolean;
    granted: boolean;
  }>;
  getEntitlement(uid: string): Promise<EntitlementRecord | null>;
  listEntitlementChanges(uid: string): Promise<EntitlementChange[]>;
  getPurchase(tokenHash: string): Promise<PurchaseRecord | null>;
  markPurchaseAcknowledged(tokenHash: string, uid: string): Promise<void>;
  applyPurchaseEvent(purchase: PurchaseRecord, autoRenewing: boolean): Promise<{
    outcome: "applied" | "stale" | "conflict" | "deleting";
    entitlement: EntitlementRecord | null;
  }>;
  getPublicConfig(): Promise<PublicConfig>;
  updateBankMetadata(patch: Partial<Pick<BankMetadata, "status" | "parserVersion">>, audit: AdminAuditEvent): Promise<BankMetadata | null>;
  createSupportTicket(ticket: SupportTicket): Promise<SupportTicket>;
  listSupportTickets(): Promise<SupportTicket[]>;
  updateSupportStatus(status: SupportTicket["status"], audit: AdminAuditEvent): Promise<SupportTicket | null>;
  getDeletionRequest(uid: string): Promise<DeletionRequest | null>;
  saveDeletionRequestIfAbsent(req: Exclude<DeletionRequest, { status: "COMPLETED" }>): Promise<DeletionRequest>;
  listAuditEvents(): Promise<AdminAuditEvent[]>;
  getOverviewStats(nowMs?: number): Promise<{
    totalTrials: number;
    activeSubscriptions: number;
    openSupportTickets: number;
    pendingDeletionRequests: number;
  }>;
}
