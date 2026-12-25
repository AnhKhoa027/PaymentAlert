import type { Auth } from "firebase-admin/auth";
import type { Firestore } from "firebase-admin/firestore";
import { processPendingAccountDeletions } from "./accountDeletion.js";
import { createPlayRtdnHandler } from "./playRtdn.js";
import type { ApiRequest, ApiResponse } from "./types.js";

export type TriggerPortability =
  | "portable_http"
  | "requires_event_adapter"
  | "requires_scheduler_adapter";

export interface TriggerDescriptor {
  name: string;
  firebaseTrigger: string;
  portability: TriggerPortability;
  writesRestrictedCollections: boolean;
  notes: string;
}

/**
 * Inventory of backend entry points distinguishing portable HTTP routes from
 * Cloud Functions-specific Pub/Sub and Scheduler triggers.
 */
export const CLOUD_FUNCTIONS_TRIGGERS: readonly TriggerDescriptor[] = [
  {
    name: "api",
    firebaseTrigger: "https.onRequest",
    portability: "portable_http",
    writesRestrictedCollections: true,
    notes: "HTTP /v1/* routes run on both Cloud Functions and standalone Node.js. Privileged writes stay disabled on standalone until AGENTS.md policy approval.",
  },
  {
    name: "playRtdn",
    firebaseTrigger: "pubsub.onMessagePublished",
    portability: "requires_event_adapter",
    writesRestrictedCollections: true,
    notes: "Google Play RTDN requires Pub/Sub push with OIDC verification or Cloud Functions Pub/Sub trigger. Standalone HTTP does not replace Pub/Sub delivery.",
  },
  {
    name: "processAccountDeletions",
    firebaseTrigger: "scheduler.onSchedule",
    portability: "requires_scheduler_adapter",
    writesRestrictedCollections: true,
    notes: "Account deletion runs every 15 minutes via Cloud Scheduler or an external cron/worker invoking the deletion job runner with least-privilege IAM.",
  },
];

export interface PubSubMessageEvent {
  eventId: string;
  data: unknown;
}

export interface PlayRtdnEventAdapter {
  handleEvent(event: PubSubMessageEvent): Promise<void>;
}

export function createPlayRtdnEventAdapter(
  route: (req: ApiRequest) => Promise<ApiResponse>,
): PlayRtdnEventAdapter {
  const dispatch = createPlayRtdnHandler(route);
  return {
    async handleEvent(event) {
      await dispatch(event.eventId, event.data);
    },
  };
}

export interface AccountDeletionSchedulerAdapter {
  runOnce(): Promise<void>;
}

export function createAccountDeletionJobRunner(
  db: Firestore,
  auth: Pick<Auth, "updateUser" | "deleteUser">,
): AccountDeletionSchedulerAdapter {
  return {
    async runOnce() {
      await processPendingAccountDeletions(db, auth);
    },
  };
}

/**
 * Test double for RTDN Pub/Sub event delivery when Pub/Sub emulator or Cloud Pub/Sub is unavailable.
 */
export function createInMemoryRtdnEventDouble(adapter: PlayRtdnEventAdapter) {
  const processed: string[] = [];
  const failed: Array<{ eventId: string; errorName: string }> = [];
  return {
    processed,
    failed,
    async publish(event: PubSubMessageEvent): Promise<void> {
      try {
        await adapter.handleEvent(event);
        processed.push(event.eventId);
      } catch (err) {
        failed.push({
          eventId: event.eventId,
          errorName: err instanceof Error ? err.name : "Error",
        });
        throw err;
      }
    },
  };
}

/**
 * Test double for Cloud Scheduler invocation in standalone/local tests.
 */
export function createManualSchedulerDouble(job: AccountDeletionSchedulerAdapter) {
  let runs = 0;
  return {
    getRuns: () => runs,
    async trigger(): Promise<void> {
      runs += 1;
      await job.runOnce();
    },
  };
}
