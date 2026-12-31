import type { EntitlementChange, EntitlementRecord, EntitlementState, PurchaseRecord, TrialRecord } from "./types.js";

export const TRIAL_DURATION_MS = 7 * 24 * 60 * 60 * 1000;
export const DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC = 24 * 60 * 60;
export const REAUTH_MAX_AGE_SECONDS = 15 * 60;
export const ADMIN_ENTITLEMENT_HISTORY_LIMIT = 10;

export function entitlementChange(record: EntitlementRecord): EntitlementChange {
  const { revision, state, source, validUntilMs, updatedAtMs } = record;
  if (revision === undefined) throw new Error("Missing entitlement revision");
  return { revision, state, source, validUntilMs, updatedAtMs };
}

function nextRevision(current: EntitlementRecord | null): number {
  const revision = (current?.revision ?? 0) + 1;
  if (!Number.isSafeInteger(revision) || revision < 1) throw new Error("Invalid entitlement revision");
  return revision;
}

export function planAutomaticTrial(uid: string, now: number) {
  return grantTrial({
    uid,
    activatedAtMs: now,
    expiresAtMs: now + TRIAL_DURATION_MS,
    source: "automatic_account_sync",
  });
}

export function planTrialActivation(
  requested: TrialRecord,
  existing: TrialRecord | null,
  current: EntitlementRecord | null,
) {
  const now = requested.activatedAtMs;
  if (!existing && !current && requested.expiresAtMs > now) return grantTrial(requested);
  return {
    trial: existing,
    entitlement: { ...resolveEffectiveEntitlement(current, now, existing !== null), uid: requested.uid },
    alreadyActivated: existing !== null,
    granted: false,
  } as const;
}

function grantTrial(trial: TrialRecord) {
  const entitlement: EntitlementRecord = {
    uid: trial.uid,
    revision: 1,
    state: "TRIAL_ACTIVE",
    validUntilMs: trial.expiresAtMs,
    autoRenewing: false,
    productId: null,
    source: "trial",
    offlineCacheMaxAgeSec: DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC,
    updatedAtMs: trial.activatedAtMs,
    lastEventTimeMs: trial.activatedAtMs,
  };
  return { trial, entitlement, alreadyActivated: false, granted: true } as const;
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

function lastRtdnEventTime(existing: PurchaseRecord): number {
  return existing.lastRtdnEventTimeMs ?? (existing.eventSource === "rtdn" ? existing.lastEventTimeMs : 0);
}

export function shouldProcessRtdn(existing: PurchaseRecord, eventTimeMs: number, revocation = false): boolean {
  return !existing.supersededBy && existing.state !== "SUBSCRIPTION_REVOKED" &&
    (revocation || eventTimeMs > lastRtdnEventTime(existing));
}

function purchaseVerificationTime(record: PurchaseRecord): number {
  return record.verifiedAtMs ?? record.lastEventTimeMs;
}

export function grantsPaidAccess(purchase: Pick<PurchaseRecord, "state" | "validUntilMs">, nowMs: number): boolean {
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
  const fromRtdn = purchase.eventSource === "rtdn";
  const verifiedAtMs = purchaseVerificationTime(purchase);
  const confirmedRevocation = fromRtdn && purchase.state === "SUBSCRIPTION_REVOKED";
  const previousVerificationTime = existing ? purchaseVerificationTime(existing) : 0;
  const previousRtdnTime = existing ? lastRtdnEventTime(existing) : 0;
  if (existing) {
    const terminal = existing.supersededBy || existing.state === "SUBSCRIPTION_REVOKED";
    const newerSnapshot = verifiedAtMs > previousVerificationTime ||
      (fromRtdn && verifiedAtMs === previousVerificationTime);
    if (terminal || (!confirmedRevocation &&
        (!newerSnapshot || (fromRtdn && purchase.lastEventTimeMs <= previousRtdnTime)))) {
      return { outcome: "stale", entitlement: current, updateEntitlement: false } as const;
    }
  }
  const savedPurchase = {
    ...purchase,
    acknowledged: purchase.acknowledged || existing?.acknowledged === true,
    autoRenewing,
    verifiedAtMs: Math.max(previousVerificationTime, verifiedAtMs),
    lastRtdnEventTimeMs: Math.max(previousRtdnTime, fromRtdn ? purchase.lastEventTimeMs : 0),
  };
  // Reserve even an unseen predecessor so an event arriving later cannot bind or grant it.
  const superseded: PurchaseRecord | null = linkedHash && purchase.state !== "SUBSCRIPTION_PENDING" &&
    (purchase.acknowledged || grantsPaidAccess(purchase, purchase.updatedAtMs))
    ? { ...(linked ?? { ...purchase, purchaseTokenHash: linkedHash, validUntilMs: null, state: "SUBSCRIPTION_REVOKED" }),
      supersededBy: linked?.supersededBy ?? purchase.purchaseTokenHash }
    : null;
  const candidates = accountPurchases.filter(record => !record.supersededBy &&
    record.purchaseTokenHash !== purchase.purchaseTokenHash && record.purchaseTokenHash !== superseded?.purchaseTokenHash);
  candidates.push(savedPurchase);
  const eligible = candidates.filter(record => grantsPaidAccess(record, purchase.updatedAtMs));
  const latest = (a: PurchaseRecord, b: PurchaseRecord) => purchaseVerificationTime(b) - purchaseVerificationTime(a);
  eligible.sort((a, b) => b.validUntilMs! - a.validUntilMs! || latest(a, b));
  const selected = eligible[0] ?? candidates.sort(latest)[0]!;
  if (eligible.length === 0 && current?.state === "TRIAL_ACTIVE" &&
      current.validUntilMs !== null && current.validUntilMs > purchase.updatedAtMs) {
    return { outcome: "applied", entitlement: current, updateEntitlement: false, superseded, savedPurchase } as const;
  }
  const selectedAutoRenewing = selected.autoRenewing ??
    (current?.productId === selected.productId && current.lastEventTimeMs === selected.lastEventTimeMs
      ? current.autoRenewing : false);
  const entitlement: EntitlementRecord = {
    uid: purchase.uid,
    revision: nextRevision(current),
    state: selected.state,
    validUntilMs: selected.validUntilMs,
    ...(selected.startedAtMs !== undefined && { startedAtMs: selected.startedAtMs }),
    autoRenewing: selectedAutoRenewing,
    productId: selected.productId,
    source: "google_play",
    offlineCacheMaxAgeSec: DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC,
    updatedAtMs: purchase.updatedAtMs,
    lastEventTimeMs: selected.lastEventTimeMs,
  };
  return { outcome: "applied", entitlement, updateEntitlement: true, superseded, savedPurchase } as const;
}
