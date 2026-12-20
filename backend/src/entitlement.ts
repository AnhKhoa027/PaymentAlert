import type { EntitlementRecord, EntitlementState, PurchaseRecord, TrialRecord } from "./types.js";

export const TRIAL_DURATION_MS = 7 * 24 * 60 * 60 * 1000;
export const DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC = 24 * 60 * 60;
export const REAUTH_MAX_AGE_SECONDS = 15 * 60;

export function planTrialActivation(
  requested: TrialRecord,
  existing: TrialRecord | null,
  current: EntitlementRecord | null,
) {
  const trial = existing ?? requested;
  const now = requested.activatedAtMs;
  const effective = resolveEffectiveEntitlement(current, now, existing !== null);
  const hasPaidAccess = effective.source === "google_play" &&
    (effective.state === "SUBSCRIPTION_ACTIVE" ||
      effective.state === "SUBSCRIPTION_GRACE_PERIOD" ||
      effective.state === "SUBSCRIPTION_CANCELED");
  const granted = trial.expiresAtMs > now && !hasPaidAccess && (!existing || !current);
  const entitlement: EntitlementRecord = granted ? {
    uid: trial.uid,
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
    state: effectiveState,
  };
}

/**
 * Protects against out-of-order RTDN / webhook delivery:
 * only applies an incoming event when its timestamp is strictly newer than or equal
 * to the last recorded event timestamp (and never downgrades a newer state).
 */
export function shouldApplyEvent(existingLastEventTimeMs: number, incomingEventTimeMs: number): boolean {
  return incomingEventTimeMs >= existingLastEventTimeMs;
}

export function planPurchaseEvent(
  purchase: PurchaseRecord,
  autoRenewing: boolean,
  existing: PurchaseRecord | null,
  current: EntitlementRecord | null,
) {
  if (existing && existing.uid !== purchase.uid) {
    return { outcome: "conflict", entitlement: current, updateEntitlement: false } as const;
  }
  if (existing && purchase.lastEventTimeMs <= existing.lastEventTimeMs) {
    return { outcome: "stale", entitlement: current, updateEntitlement: false } as const;
  }
  const updateEntitlement = current?.source !== "google_play" ||
    shouldApplyEvent(current.lastEventTimeMs, purchase.lastEventTimeMs);
  const entitlement: EntitlementRecord | null = updateEntitlement ? {
    uid: purchase.uid,
    state: purchase.state,
    validUntilMs: purchase.validUntilMs,
    autoRenewing,
    productId: purchase.productId,
    source: "google_play",
    offlineCacheMaxAgeSec: DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC,
    updatedAtMs: purchase.updatedAtMs,
    lastEventTimeMs: purchase.lastEventTimeMs,
  } : current;
  return { outcome: "applied", entitlement, updateEntitlement } as const;
}
