import type { EntitlementState, PurchaseVerifier, VerifiedPurchaseResult } from "./types.js";
import { hashPurchaseToken, isNonEmptyString } from "./validation.js";

export type FetchLike = (url: string, init?: RequestInit) => Promise<{
  ok: boolean;
  status: number;
  json(): Promise<unknown>;
}>;

interface SubscriptionsV2LineItem {
  productId?: string;
  expiryTime?: string;
  autoRenewingPlan?: { autoRenewEnabled?: boolean };
}

interface SubscriptionsV2Response {
  subscriptionState?: string;
  acknowledgementState?: string;
  startTime?: string;
  linkedPurchaseToken?: string;
  lineItems?: SubscriptionsV2LineItem[];
  externalAccountIdentifiers?: { obfuscatedExternalAccountId?: string };
}

export interface GooglePlayVerifierOptions {
  getAccessToken: () => Promise<string>;
  fetchImpl?: FetchLike;
  nowProvider?: () => number;
}

/**
 * Maps Google Play Developer API `subscriptionsv2` states to PaymentAlert's entitlement state machine.
 */
export function mapPlaySubscriptionState(playState: string | undefined): EntitlementState {
  switch (playState) {
    case "SUBSCRIPTION_STATE_ACTIVE":
      return "SUBSCRIPTION_ACTIVE";
    case "SUBSCRIPTION_STATE_IN_GRACE_PERIOD":
      return "SUBSCRIPTION_GRACE_PERIOD";
    case "SUBSCRIPTION_STATE_ON_HOLD":
      return "SUBSCRIPTION_ON_HOLD";
    case "SUBSCRIPTION_STATE_CANCELED":
      return "SUBSCRIPTION_CANCELED";
    case "SUBSCRIPTION_STATE_EXPIRED":
      return "SUBSCRIPTION_EXPIRED";
    case "SUBSCRIPTION_STATE_PENDING":
    case "SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED":
      return "SUBSCRIPTION_PENDING";
    case "SUBSCRIPTION_STATE_PAUSED":
      return "SUBSCRIPTION_ON_HOLD";
    default:
      return "ENTITLEMENT_UNKNOWN";
  }
}

/**
 * Real Google Play Developer API verifier using `purchases.subscriptionsv2.get`
 * with a separate acknowledgment call after the server has saved the purchase.
 * Fails closed on any API error, missing token, or mismatched productId.
 */
export class GooglePlayDeveloperApiVerifier implements PurchaseVerifier {
  private readonly fetchImpl: FetchLike;
  private readonly nowProvider: () => number;

  constructor(private readonly options: GooglePlayVerifierOptions) {
    this.fetchImpl = options.fetchImpl ?? ((url, init) => fetch(url, init));
    this.nowProvider = options.nowProvider ?? (() => Date.now());
  }

  async verifySubscription(params: {
    purchaseToken: string;
    productId: string;
    packageName: string;
    expectedAccountId?: string;
  }): Promise<VerifiedPurchaseResult> {
    const accessToken = await this.options.getAccessToken();
    if (!accessToken || accessToken.trim().length === 0) {
      throw new Error("Play verification credentials unavailable");
    }

    const encodedPkg = encodeURIComponent(params.packageName);
    const encodedToken = encodeURIComponent(params.purchaseToken);
    const getUrl = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodedPkg}/purchases/subscriptionsv2/tokens/${encodedToken}`;

    // Order the snapshot by when the read started.
    const eventTimeMs = this.nowProvider();
    const res = await this.fetchImpl(getUrl, {
      method: "GET",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        Accept: "application/json",
      },
    });
    if (res.status === 401 || res.status === 403 || res.status === 429 || res.status >= 500) {
      throw new Error("Play verification temporarily unavailable");
    }
    if (!res.ok) {
      return this.invalidResult(params);
    }

    const data = await res.json();
    if (!data || typeof data !== "object" || Array.isArray(data)) return this.invalidResult(params);
    const payload = data as SubscriptionsV2Response;
    if (params.expectedAccountId !== undefined &&
        payload.externalAccountIdentifiers?.obfuscatedExternalAccountId !== params.expectedAccountId) {
      return this.invalidResult(params);
    }
    const lineItem = Array.isArray(payload.lineItems)
      ? payload.lineItems.find((item) => item?.productId === params.productId) : undefined;
    if (!lineItem) {
      return this.invalidResult(params);
    }

    const state = mapPlaySubscriptionState(payload.subscriptionState);
    if (state === "ENTITLEMENT_UNKNOWN") {
      return this.invalidResult(params);
    }
    const linkedToken = payload.linkedPurchaseToken;
    if (linkedToken !== undefined && (!isNonEmptyString(linkedToken, 10, 2048) || linkedToken === params.purchaseToken)) {
      return this.invalidResult(params);
    }

    const validUntilMs = typeof lineItem.expiryTime === "string" ? Date.parse(lineItem.expiryTime) : null;
    const normalizedValidUntil = validUntilMs !== null && Number.isFinite(validUntilMs) ? validUntilMs : null;
    const startedAtMs = typeof payload.startTime === "string" ? Date.parse(payload.startTime) : NaN;
    return {
      valid: true,
      ...(linkedToken && { linkedPurchaseTokenHash: hashPurchaseToken(linkedToken) }),
      state,
      validUntilMs: normalizedValidUntil,
      ...(startedAtMs > 0 && startedAtMs <= eventTimeMs && { startedAtMs }),
      autoRenewing: lineItem.autoRenewingPlan?.autoRenewEnabled === true,
      productId: params.productId,
      packageName: params.packageName,
      acknowledged: payload.acknowledgementState === "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED",
      eventTimeMs,
    };
  }

  async acknowledgeSubscription(params: { purchaseToken: string; productId: string; packageName: string }): Promise<void> {
    const accessToken = await this.options.getAccessToken();
    if (!accessToken?.trim()) throw new Error("Play verification credentials unavailable");
    const packageName = encodeURIComponent(params.packageName);
    const productId = encodeURIComponent(params.productId);
    const token = encodeURIComponent(params.purchaseToken);
    const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${packageName}/purchases/subscriptions/${productId}/tokens/${token}:acknowledge`;
    const result = await this.fetchImpl(url, {
      method: "POST",
      headers: { Authorization: `Bearer ${accessToken}`, "Content-Type": "application/json" },
      body: "{}",
    });
    if (!result.ok) throw new Error("Play purchase acknowledgement failed");
  }

  private invalidResult(params: { productId: string; packageName: string }): VerifiedPurchaseResult {
    return {
      valid: false,
      state: "ENTITLEMENT_UNKNOWN",
      validUntilMs: null,
      autoRenewing: false,
      productId: params.productId,
      packageName: params.packageName,
      acknowledged: false,
      eventTimeMs: this.nowProvider(),
    };
  }
}
