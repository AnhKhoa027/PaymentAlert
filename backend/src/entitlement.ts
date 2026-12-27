import type { EntitlementRecord, EntitlementState, PurchaseRecord, TrialRecord } from "./types.js";

export const TRIAL_DURATION_MS = 7 * 24 * 60 * 60 * 1000;
export const DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC = 24 * 60 * 60;
export const REAUTH_MAX_AGE_SECONDS = 15 * 60;

function nextRevision(current: EntitlementRecord | null): number {
  const revision = (current?.revision ?? 0) + 1;
  if (!Number.isSafeInteger(revision) || revision < 1) throw new Error("Invalid entitlement revision");
  return revision;
}

export function planAutomaticTrial(uid: string, now: number) {
  return planTrialActivation({
    uid,
    activatedAtMs: now,
    expiresAtMs: now + TRIAL_DURATION_MS,
    source: "automatic_account_sync",
  }, null, null);
}

export function planTrialActivation(
  requested: TrialRecord,
  existing: TrialRecord | null,
  current: EntitlementRecord | null,
) {
  const trial = existing ?? requested;
  const now = requested.activatedAtMs;
  const effective = resolveEffectiveEntitlement(current, now, existing !== null);
  const granted = trial.expiresAtMs > now && !hasPaidEntitlement(effective, now) && (!existing || !current);
  const entitlement: EntitlementRecord = granted ? {
    uid: trial.uid,
    revision: nextRevision(current),
    state: "TRIAL_ACTIVE",
    validUntilMs: trial.expiresAtMs,
    autoRenewing: false,
    productId: null,
    source: "trial",
    offlineCacheMaxAgeSec: DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC,
    updatedAtMs: now,
    lastEventTimeMs: trial.activatedAtMs,
  } : effective;
  return { trial, entitlement, alreadyActivated: existing !== null, granted };
}

export function resolveEffectiveEntitlement(
  record: EntitlementRecord | null,
  nowMs: number,
  hasExistingTrial: boolean,
): EntitlementRecord {
  if (!record) {
    return {
      uid: "",
      revision: 0,
      state: hasExistingTrial ? "TRIAL_EXPIRED" : "TRIAL_ELIGIBLE",
      validUntilMs: null,
      autoRenewing: false,
      productId: null,
      source: hasExistingTrial ? "trial" : "none",
      offlineCacheMaxAgeSec: DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC,
      updatedAtMs: nowMs,
      lastEventTimeMs: 0,
    };
  }

  let effectiveState: EntitlementState = record.state;
  if (
    (record.state === "TRIAL_ACTIVE" ||
      record.state === "SUBSCRIPTION_ACTIVE" ||
      record.state === "SUBSCRIPTION_GRACE_PERIOD" ||
      record.state === "SUBSCRIPTION_CANCELED") &&
    (record.validUntilMs === null || nowMs >= record.validUntilMs)
  ) {
    effectiveState = record.state === "TRIAL_ACTIVE" ? "TRIAL_EXPIRED" : "SUBSCRIPTION_EXPIRED";
  }

  return {
    ...record,
    revision: record.revision ?? 0,
    state: effectiveState,
  };
}

export function hasPaidEntitlement(record: EntitlementRecord | null, nowMs: number): boolean {
  return record?.source === "google_play" && record.validUntilMs !== null && record.validUntilMs > nowMs &&
    (record.state === "SUBSCRIPTION_ACTIVE" || record.state === "SUBSCRIPTION_GRACE_PERIOD" ||
      record.state === "SUBSCRIPTION_CANCELED");
}

/**
 * Protects against out-of-order RTDN / webhook delivery:
 * only applies an incoming event when its timestamp is strictly newer than or equal
 * to the last recorded event timestamp (and never downgrades a newer state).
 */
export function shouldApplyEvent(existingLastEventTimeMs: number, incomingEventTimeMs: number): boolean {
  return incomingEventTimeMs >= existingLastEventTimeMs;
}

export function shouldApplyPurchaseEvent(
  existing: PurchaseRecord,
  incomingEventTimeMs: number,
  incomingSource: PurchaseRecord["eventSource"],
): boolean {
  return shouldApplyEvent(existing.lastEventTimeMs, incomingEventTimeMs) &&
    (existing.lastEventTimeMs !== incomingEventTimeMs ||
      (incomingSource === "rtdn" && existing.eventSource === "verification"));
}

function grantsPaidAccess(purchase: PurchaseRecord, nowMs: number): boolean {
  return purchase.validUntilMs !== null && purchase.validUntilMs > nowMs &&
    (purchase.state === "SUBSCRIPTION_ACTIVE" || purchase.state === "SUBSCRIPTION_GRACE_PERIOD" ||
      purchase.state === "SUBSCRIPTION_CANCELED");
}

export function planPurchaseEvent(
  purchase: PurchaseRecord,
  autoRenewing: boolean,
  existing: PurchaseRecord | null,
  current: EntitlementRecord | null,
  accountPurchases: readonly PurchaseRecord[],
  linked: PurchaseRecord | null,
) {
  const linkedHash = purchase.linkedPurchaseTokenHash;
  if ((existing && existing.uid !== purchase.uid) || (linked && linked.uid !== purchase.uid) ||
      linkedHash === purchase.purchaseTokenHash) {
    return { outcome: "conflict", entitlement: current, updateEntitlement: false } as const;
  }
  if (existing && (existing.supersededBy || !shouldApplyPurchaseEvent(existing, purchase.lastEventTimeMs, purchase.eventSource))) {
    return { outcome: "stale", entitlement: current, updateEntitlement: false } as const;
  }
  // Reserve even an unseen predecessor so an event arriving later cannot bind or grant it.
  const superseded: PurchaseRecord | null = linkedHash && purchase.acknowledged && purchase.state !== "SUBSCRIPTION_PENDING"
    ? { ...(linked ?? { ...purchase, purchaseTokenHash: linkedHash, validUntilMs: null, state: "SUBSCRIPTION_REVOKED" }),
      supersededBy: linked?.supersededBy ?? purchase.purchaseTokenHash }
    : null;
  const candidates = accountPurchases.filter(record => !record.supersededBy &&
    record.purchaseTokenHash !== purchase.purchaseTokenHash && record.purchaseTokenHash !== superseded?.purchaseTokenHash);
  candidates.push({ ...purchase, autoRenewing });
  const eligible = candidates.filter(record => grantsPaidAccess(record, purchase.updatedAtMs));
  const latest = (a: PurchaseRecord, b: PurchaseRecord) => b.lastEventTimeMs - a.lastEventTimeMs;
  eligible.sort((a, b) => b.validUntilMs! - a.validUntilMs! || latest(a, b));
  const selected = eligible[0] ?? candidates.sort(latest)[0]!;
  if (eligible.length === 0 && current?.state === "TRIAL_ACTIVE" &&
      current.validUntilMs !== null && current.validUntilMs > purchase.updatedAtMs) {
    return { outcome: "applied", entitlement: current, updateEntitlement: false, superseded } as const;
  }
  const selectedAutoRenewing = selected.autoRenewing ??
    (current?.productId === selected.productId && current.lastEventTimeMs === selected.lastEventTimeMs
      ? current.autoRenewing : false);
  const entitlement: EntitlementRecord = {
    uid: purchase.uid,
    revision: nextRevision(current),
    state: selected.state,
    validUntilMs: selected.validUntilMs,
    autoRenewing: selectedAutoRenewing,
    productId: selected.productId,
    source: "google_play",
    offlineCacheMaxAgeSec: DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC,
    updatedAtMs: purchase.updatedAtMs,
    lastEventTimeMs: selected.lastEventTimeMs,
  };
  return { outcome: "applied", entitlement, updateEntitlement: true, superseded } as const;
}
