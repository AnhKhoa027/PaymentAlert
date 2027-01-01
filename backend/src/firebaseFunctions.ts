import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { defineString } from "firebase-functions/params";
import { onRequest } from "firebase-functions/v2/https";
import { onMessagePublished } from "firebase-functions/v2/pubsub";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { GoogleAuth } from "google-auth-library";
import {
  createAccountDeletionJobRunner,
  createPlayRtdnEventAdapter,
} from "./eventAdapters.js";
import { FirestoreBackendStore } from "./firestoreStore.js";
import { createApiRouter, type RouterDependencies } from "./handlers.js";
import { createHttpHandler } from "./httpHandler.js";
import { createSafeLogger } from "./logger.js";
import { GooglePlayDeveloperApiVerifier } from "./playVerifier.js";
import {
  createFirebaseAuthVerifier,
  createAdminIdentityDirectory,
  parseAllowedWebOrigins,
  parseCsvSet,
} from "./runtimeConfig.js";

initializeApp();

const region = "asia-southeast1";
const topic = defineString("PAYMENTALERT_RTDN_TOPIC", { default: "paymentalert-play-rtdn" });
const packageName = defineString("PAYMENTALERT_PLAY_PACKAGE", { default: "vn.paymentalert.app" });
const products = defineString("PAYMENTALERT_PLAY_PRODUCT_IDS", { default: "" });
const webOrigins = defineString("PAYMENTALERT_ADMIN_WEB_ORIGINS", { default: "" });
const playAuth = new GoogleAuth({ scopes: ["https://www.googleapis.com/auth/androidpublisher"] });
const logger = createSafeLogger({ env: process.env.PAYMENTALERT_ENV ?? "functions" });

function dependencies(): RouterDependencies {
  const allowedProductIds = parseCsvSet(products.value());
  return {
    store: new FirestoreBackendStore(getFirestore()),
    environment: process.env.FUNCTIONS_EMULATOR === "true" ? "emulator" : "functions",
    adminIdentities: createAdminIdentityDirectory(getAuth()),
    purchaseVerifier: new GooglePlayDeveloperApiVerifier({
      getAccessToken: async () => (await playAuth.getAccessToken()) ?? "",
    }),
    expectedPackageName: packageName.value(),
    allowedProductIds,
    capabilities: {
      privilegedWrites: true,
      accountDeletionQueue: true,
      playEvents: process.env.FUNCTIONS_EMULATOR !== "true" && allowedProductIds.size > 0,
    },
  };
}

export const api = onRequest({ region }, async (req, res) => {
  const allowLocalHttp = process.env.FUNCTIONS_EMULATOR === "true";
  const handler = createHttpHandler({
    ...dependencies(),
    allowedWebOrigins: parseAllowedWebOrigins(webOrigins.value(), allowLocalHttp),
    authVerifier: createFirebaseAuthVerifier(getAuth()),
    // Google Play events enter through the IAM-controlled Pub/Sub trigger.
    rtdnVerifier: { verifyPushRequest: async () => false },
    onRequestComplete: (event) => {
      if (event.status >= 500) {
        logger.error({ event: "http_request", ...event });
      } else {
        logger.info({ event: "http_request", ...event });
      }
    },
  });
  await handler(req, res);
});

export const playRtdn = onMessagePublished({ topic, region, retry: true }, async event => {
  let data: unknown;
  try {
    data = event.data.message.json;
  } catch {
    return;
  }
  const adapter = createPlayRtdnEventAdapter(createApiRouter(dependencies()));
  await adapter.handleEvent({ eventId: event.id, data });
});

export const processAccountDeletions = onSchedule(
  { schedule: "every 15 minutes", region, timeoutSeconds: 300, maxInstances: 1 },
  async () => {
    const runner = createAccountDeletionJobRunner(getFirestore(), getAuth());
    await runner.runOnce();
  },
);
