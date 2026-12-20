import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { defineString } from "firebase-functions/params";
import { onRequest } from "firebase-functions/v2/https";
import { onMessagePublished } from "firebase-functions/v2/pubsub";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { GoogleAuth } from "google-auth-library";
import { processPendingAccountDeletions } from "./accountDeletion.js";
import { FirestoreBackendStore } from "./firestoreStore.js";
import { createApiRouter, type RouterDependencies } from "./handlers.js";
import { createHttpHandler } from "./httpHandler.js";
import { GooglePlayDeveloperApiVerifier } from "./playVerifier.js";
import { createPlayRtdnHandler } from "./playRtdn.js";
import type { AdminRole } from "./types.js";

initializeApp();

const region = "asia-southeast1";
const topic = defineString("PAYMENTALERT_RTDN_TOPIC", { default: "paymentalert-play-rtdn" });
const packageName = defineString("PAYMENTALERT_PLAY_PACKAGE", { default: "vn.paymentalert.app" });
const products = defineString("PAYMENTALERT_PLAY_PRODUCT_IDS", { default: "" });
const webOrigins = defineString("PAYMENTALERT_ADMIN_WEB_ORIGINS", { default: "" });
const roles: ReadonlySet<AdminRole> = new Set(["super_admin", "support_admin", "product_admin", "readonly_analyst"]);
const playAuth = new GoogleAuth({ scopes: ["https://www.googleapis.com/auth/androidpublisher"] });

function dependencies(): RouterDependencies {
  return {
    store: new FirestoreBackendStore(getFirestore()),
    purchaseVerifier: new GooglePlayDeveloperApiVerifier({
      getAccessToken: async () => (await playAuth.getAccessToken()) ?? "",
    }),
    expectedPackageName: packageName.value(),
    allowedProductIds: new Set(products.value().split(",").map(id => id.trim()).filter(Boolean)),
  };
}

export const api = onRequest({ region }, async (req, res) => {
  const handler = createHttpHandler({
    ...dependencies(),
    allowedWebOrigins: new Set(webOrigins.value().split(",").map(value => value.trim()).filter(value => {
      try {
        const url = new URL(value);
        return url.origin === value && (url.protocol === "https:" ||
          (process.env.FUNCTIONS_EMULATOR === "true" && url.protocol === "http:" &&
            ["localhost", "127.0.0.1"].includes(url.hostname)));
      } catch {
        return false;
      }
    })),
    authVerifier: {
      async verifyBearerToken(token) {
        try {
          const decoded = await getAuth().verifyIdToken(token, true);
          const role = roles.has(decoded.role as AdminRole) ? decoded.role as AdminRole : undefined;
          return { uid: decoded.uid, email: decoded.email, role, authTimeSeconds: decoded.auth_time };
        } catch {
          return null;
        }
      },
    },
    // Google Play events enter through the IAM-controlled Pub/Sub trigger.
    rtdnVerifier: { verifyPushRequest: async () => false },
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
  await createPlayRtdnHandler(createApiRouter(dependencies()))(event.id, data);
});

export const processAccountDeletions = onSchedule(
  { schedule: "every 15 minutes", region, timeoutSeconds: 300, maxInstances: 1 },
  async () => processPendingAccountDeletions(getFirestore(), getAuth()),
);
