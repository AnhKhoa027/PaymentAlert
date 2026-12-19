import type { EntitlementRecord, EntitlementState } from "./types.js";

export const TRIAL_DURATION_MS = 7 * 24 * 60 * 60 * 1000;
export const DEFAULT_OFFLINE_CACHE_MAX_AGE_SEC = 24 * 60 * 60;
export const REAUTH_MAX_AGE_SECONDS = 15 * 60;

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
