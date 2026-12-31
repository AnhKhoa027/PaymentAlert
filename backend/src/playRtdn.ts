import type { ApiRequest, ApiResponse } from "./types.js";
import { isNonEmptyString } from "./validation.js";

export function createPlayRtdnHandler(route: (req: ApiRequest) => Promise<ApiResponse>) {
  return async (requestId: string, data: unknown): Promise<void> => {
    if (!data || typeof data !== "object") return;
    const body = data as Record<string, unknown>;
    const notification = body.subscriptionNotification;
    if (!notification || typeof notification !== "object") return;
    const { purchaseToken, notificationType } = notification as Record<string, unknown>;
    const eventTimeMs = typeof body.eventTimeMillis === "string" && /^\d{13}$/.test(body.eventTimeMillis)
      ? Number(body.eventTimeMillis) : NaN;
    if (!Number.isSafeInteger(eventTimeMs) || eventTimeMs > Date.now() + 60_000 ||
        !isNonEmptyString(body.packageName, 3, 255) ||
        !isNonEmptyString(purchaseToken, 10, 2048) || !Number.isInteger(notificationType)) return;

    try {
      const result = await route({
        method: "POST",
        path: "/v1/rtdn",
        headers: {},
        requestId,
        body: { packageName: body.packageName, purchaseToken, eventTimeMs, notificationType },
      });
      if (result.status < 500) return;
    } catch {
      // The trigger reports failures to Cloud Logging. Keep upstream errors out of it.
    }
    throw new Error("RTDN processing failed");
  };
}
