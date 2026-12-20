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
  autoAcknowledge?: boolean;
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
 * and optional acknowledgment for new active/grace subscriptions.
 * Fails closed on any API error, missing token, or mismatched productId.
 */
export class GooglePlayDeveloperApiVerifier implements PurchaseVerifier {
  private readonly fetchImpl: FetchLike;
  private readonly autoAcknowledge: boolean;
  private readonly nowProvider: () => number;

  constructor(private readonly options: GooglePlayVerifierOptions) {
    this.fetchImpl = options.fetchImpl ?? ((url, init) => fetch(url, init));
    this.autoAcknowledge = options.autoAcknowledge ?? true;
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
      return this.invalidResult(params);
    }

    const encodedPkg = encodeURIComponent(params.packageName);
    const encodedToken = encodeURIComponent(params.purchaseToken);
    const getUrl = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodedPkg}/purchases/subscriptionsv2/tokens/${encodedToken}`;

    // Order the snapshot by when the read started, before any network or acknowledgement delay.
    const eventTimeMs = this.nowProvider();
    const res = await this.fetchImpl(getUrl, {
      method: "GET",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        Accept: "application/json",
      },
    });
    if (res.status === 429 || res.status >= 500) throw new Error("Play verification temporarily unavailable");
    if (!res.ok) {
      return this.invalidResult(params);
    }

    const payload = (await res.json()) as SubscriptionsV2Response;
    if (params.expectedAccountId !== undefined &&
        payload.externalAccountIdentifiers?.obfuscatedExternalAccountId !== params.expectedAccountId) {
      return this.invalidResult(params);
    }
    const lineItem = payload.lineItems?.find((item) => item.productId === params.productId);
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

    const validUntilMs = lineItem.expiryTime ? Date.parse(lineItem.expiryTime) : null;
    const normalizedValidUntil = validUntilMs !== null && Number.isFinite(validUntilMs) ? validUntilMs : null;
    let acknowledged = payload.acknowledgementState === "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED";

    if (
      this.autoAcknowledge &&
      !acknowledged &&
      (state === "SUBSCRIPTION_ACTIVE" || state === "SUBSCRIPTION_GRACE_PERIOD" ||
        (state === "SUBSCRIPTION_CANCELED" && normalizedValidUntil !== null && normalizedValidUntil > eventTimeMs))
    ) {
      const ackUrl = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodedPkg}/purchases/subscriptions/${encodeURIComponent(params.productId)}/tokens/${encodedToken}:acknowledge`;
      const ackRes = await this.fetchImpl(ackUrl, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({}),
      });
      if (!ackRes.ok) throw new Error("Play purchase acknowledgement failed");
      acknowledged = true;
    }

    return {
      valid: true,
      ...(linkedToken && { linkedPurchaseTokenHash: hashPurchaseToken(linkedToken) }),
      state,
      validUntilMs: normalizedValidUntil,
      autoRenewing: Boolean(lineItem.autoRenewingPlan?.autoRenewEnabled),
      productId: params.productId,
      packageName: params.packageName,
      acknowledged,
      eventTimeMs,
    };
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
