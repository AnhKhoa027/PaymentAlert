import http, { type IncomingMessage, type ServerResponse } from "node:http";
import { randomUUID } from "node:crypto";
import { pathToFileURL } from "node:url";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { createAccountDeletionJobRunner } from "./eventAdapters.js";
import { FirestoreBackendStore } from "./firestoreStore.js";
import {
  createHttpHandler,
  type AuthTokenVerifier,
  type HttpOutgoingResponse,
  type RtdnPushVerifier,
} from "./httpHandler.js";
import { createSafeLogger, type SafeLogger } from "./logger.js";
import { UnconfiguredPlayPurchaseVerifier } from "./memoryStore.js";
import { createRateLimiter } from "./rateLimiter.js";
import {
  createFirebaseAuthVerifier,
  createAdminIdentityDirectory,
  loadRuntimeConfig,
  type RuntimeConfig,
} from "./runtimeConfig.js";
import type { AdminIdentityDirectory, BackendStore, PurchaseVerifier } from "./types.js";
import { errorResponse } from "./validation.js";

export type ServerLifecycleState = "starting" | "ready" | "stopping";

export interface StandaloneServerOptions {
  config: RuntimeConfig;
  store: BackendStore;
  authVerifier: AuthTokenVerifier;
  purchaseVerifier?: PurchaseVerifier;
  rtdnVerifier?: RtdnPushVerifier;
  logger?: SafeLogger;
  nowProvider?: () => number;
  initialState?: ServerLifecycleState;
  onCleanup?: () => Promise<void>;
  checkReadiness?: () => Promise<void>;
  adminIdentities?: AdminIdentityDirectory;
}

export interface StandaloneServerHandle {
  server: http.Server;
  listen(): Promise<{ host: string; port: number }>;
  setReady(): void;
  shutdown(reason?: string): Promise<void>;
  getState(): ServerLifecycleState;
}

class PayloadTooLargeError extends Error {}

function readBoundedBody(req: IncomingMessage, maxBytes: number): Promise<Buffer | undefined> {
  const method = (req.method ?? "GET").toUpperCase();
  if (method === "GET" || method === "HEAD" || method === "OPTIONS") {
    return Promise.resolve(undefined);
  }
  const declared = req.headers["content-length"];
  if (typeof declared === "string" && /^\d+$/.test(declared)) {
    if (Number(declared) > maxBytes) {
      return Promise.reject(new PayloadTooLargeError());
    }
  }

  return new Promise((resolve, reject) => {
    const chunks: Buffer[] = [];
    let total = 0;
    let settled = false;

    const fail = (err: Error) => {
      if (settled) return;
      settled = true;
      req.removeAllListeners("data");
      req.removeAllListeners("end");
      req.removeAllListeners("error");
      reject(err);
    };

    req.on("data", (chunk: Buffer) => {
      total += chunk.byteLength;
      if (total > maxBytes) {
        fail(new PayloadTooLargeError());
        req.resume();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      if (settled) return;
      settled = true;
      resolve(chunks.length > 0 ? Buffer.concat(chunks) : undefined);
    });
    req.on("error", (err) => fail(err));
  });
}

function writeJsonResponse(res: ServerResponse, status: number, payload: unknown): void {
  if (res.headersSent) return;
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Cache-Control", "no-store");
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.statusCode = status;
  if (status === 204) {
    res.end();
    return;
  }
  res.end(JSON.stringify(payload));
}

function createNodeResponseAdapter(res: ServerResponse): HttpOutgoingResponse {
  const adapter: HttpOutgoingResponse = {
    status(code) {
      if (!res.headersSent) res.statusCode = code;
      return adapter;
    },
    setHeader(name, value) {
      if (!res.headersSent) res.setHeader(name, value);
    },
    json(payload) {
      writeJsonResponse(res, res.statusCode || 200, payload);
    },
  };
  return adapter;
}

function applyCorsHeaders(
  req: IncomingMessage,
  res: ServerResponse,
  allowedWebOrigins: ReadonlySet<string>,
): void {
  const originHeader = req.headers.origin;
  const origin = Array.isArray(originHeader) ? originHeader[0] : originHeader;
  res.setHeader("Vary", "Origin");
  if (origin && allowedWebOrigins.has(origin)) {
    res.setHeader("Access-Control-Allow-Origin", origin);
  }
}

function resolveClientKey(req: IncomingMessage, trustProxy: boolean): string {
  if (trustProxy) {
    const forwarded = req.headers["x-forwarded-for"];
    const first = Array.isArray(forwarded) ? forwarded[0] : forwarded;
    // One trusted proxy appends the address of its peer.
    const ip = first?.split(",").at(-1)?.trim();
    if (ip) return ip;
  }
  return req.socket.remoteAddress ?? "unknown";
}

/** Trusted HTTP runtime sharing the authenticated `/v1` router with Cloud Functions. */
export function createStandaloneServer(options: StandaloneServerOptions): StandaloneServerHandle {
  const { config } = options;
  const logger = options.logger ?? createSafeLogger({ env: config.env });
  const startedAtMs = Date.now();
  let state: ServerLifecycleState = options.initialState ?? "ready";
  let shutdownPromise: Promise<void> | null = null;
  const activeRequests = new Set<Promise<void>>();
  let readinessProbe: Promise<boolean> | undefined;
  let lastReadiness: { ok: boolean; checkedAt: number } | undefined;

  function checkReadiness(): Promise<boolean> {
    if (lastReadiness && Date.now() - lastReadiness.checkedAt < 1_000) {
      return Promise.resolve(lastReadiness.ok);
    }
    readinessProbe ??= Promise.resolve()
      .then(() => options.checkReadiness?.())
      .then(() => true, () => false)
      .then(ok => {
        lastReadiness = { ok, checkedAt: Date.now() };
        readinessProbe = undefined;
        return ok;
      });
    return readinessProbe;
  }

  const rateLimiter = createRateLimiter({
    maxRequests: config.rateLimitMaxRequests,
    windowMs: config.rateLimitWindowMs,
  });

  const playEvents = config.env === "emulator" && options.purchaseVerifier !== undefined;
  const capabilities = { privilegedWrites: true, accountDeletionQueue: config.accountDeletionQueue };
  const apiHandler = createHttpHandler({
    store: options.store,
    environment: config.env,
    readiness: options.checkReadiness ? checkReadiness : undefined,
    adminIdentities: options.adminIdentities,
    purchaseVerifier: options.purchaseVerifier ?? new UnconfiguredPlayPurchaseVerifier(),
    expectedPackageName: config.expectedPackageName,
    allowedProductIds: config.allowedProductIds,
    nowProvider: options.nowProvider,
    allowedWebOrigins: config.allowedWebOrigins,
    devTestUids: config.devTestUids,
    maxBodyBytes: config.maxBodyBytes,
    authVerifier: options.authVerifier,
    rtdnVerifier: options.rtdnVerifier ?? { verifyPushRequest: async () => false },
    capabilities: { ...capabilities, playEvents },
    onRequestComplete: (event) => {
      if (event.status >= 500) {
        logger.error({ event: "http_request", ...event });
      } else {
        logger.info({ event: "http_request", ...event });
      }
    },
  });

  const server = http.createServer(async (req, res) => {
    const method = (req.method ?? "GET").toUpperCase();
    const path = (req.url ?? "/").split("?")[0] ?? "/";

    if (method === "GET" && path === "/health") {
      const uptimeSec = Math.max(0, Math.floor((Date.now() - startedAtMs) / 1_000));
      const body = {
        status: state === "ready" ? "ok" : state,
        env: config.env,
        projectId: config.firebaseProjectId,
        runtime: "standalone-node",
        capabilities,
        uptimeSec,
      };
      writeJsonResponse(res, state === "ready" ? 200 : 503, body);
      return;
    }

    if (method === "GET" && path === "/ready") {
      const timer = setTimeout(() => writeJsonResponse(res, 503, { status: "unavailable" }),
        Math.min(config.requestTimeoutMs, 3_000));
      try {
        if (state !== "ready") {
          writeJsonResponse(res, 503, { status: state });
          return;
        }
        const servicesReady = await checkReadiness();
        const ready = servicesReady && handle.getState() === "ready";
        writeJsonResponse(res, ready ? 200 : 503, { status: ready ? "ready" : "unavailable" });
      } finally {
        clearTimeout(timer);
      }
      return;
    }

    // Apply allowlisted CORS headers before any early error response (503/429/413/400)
    // so allowed browser origins can read error payloads.
    applyCorsHeaders(req, res, config.allowedWebOrigins);

    if (state !== "ready") {
      const reqId = `req_${randomUUID()}`;
      const err = errorResponse(
        503,
        "SERVER_UNAVAILABLE",
        state === "stopping"
          ? "Máy chủ đang tạm dừng để bảo trì."
          : "Máy chủ đang khởi động. Vui lòng thử lại sau.",
        reqId,
        state === "starting",
      );
      writeJsonResponse(res, err.status, err.body);
      return;
    }

    const clientKey = resolveClientKey(req, config.trustProxy);
    const limit = rateLimiter.check(clientKey);
    if (!limit.allowed) {
      const reqId = `req_${randomUUID()}`;
      res.setHeader("Retry-After", String(limit.retryAfterSec));
      const err = errorResponse(
        429,
        "RATE_LIMITED",
        "Quá nhiều yêu cầu. Vui lòng thử lại sau.",
        reqId,
        true,
      );
      writeJsonResponse(res, err.status, err.body);
      logger.warn({ event: "rate_limited", requestId: reqId, method, path, status: 429, code: "RATE_LIMITED" });
      return;
    }

    let rawBody: Buffer | undefined;
    try {
      rawBody = await readBoundedBody(req, config.maxBodyBytes);
    } catch (err) {
      const reqId = `req_${randomUUID()}`;
      if (err instanceof PayloadTooLargeError) {
        const resp = errorResponse(413, "PAYLOAD_TOO_LARGE", "Dữ liệu gửi lên vượt giới hạn cho phép.", reqId);
        writeJsonResponse(res, resp.status, resp.body);
        logger.warn({ event: "payload_too_large", requestId: reqId, method, path, status: 413, code: "PAYLOAD_TOO_LARGE" });
        return;
      }
      const resp = errorResponse(400, "INVALID_REQUEST", "Không thể đọc nội dung yêu cầu.", reqId);
      writeJsonResponse(res, resp.status, resp.body);
      return;
    }

    const deadline = new AbortController();
    const timer = setTimeout(() => {
      deadline.abort();
      const err = errorResponse(504, "REQUEST_TIMEOUT", "Máy chủ xử lý quá lâu. Vui lòng thử lại.", `req_${randomUUID()}`, true);
      writeJsonResponse(res, err.status, err.body);
      logger.warn({ event: "http_request", requestId: err.body.requestId, method, path, status: 504, code: "REQUEST_TIMEOUT" });
    }, config.requestTimeoutMs);
    const work = apiHandler(
      { method, url: req.url ?? "/", headers: req.headers, rawBody, signal: deadline.signal },
      createNodeResponseAdapter(res),
    );
    activeRequests.add(work);
    try {
      await work;
    } finally {
      activeRequests.delete(work);
      clearTimeout(timer);
    }
  });

  server.requestTimeout = config.requestTimeoutMs;
  server.headersTimeout = Math.min(config.requestTimeoutMs, 10_000);
  server.keepAliveTimeout = 5_000;

  const handle: StandaloneServerHandle = {
    server,
    getState: () => state,
    setReady: () => {
      if (state === "starting") state = "ready";
    },
    listen: () =>
      new Promise((resolve, reject) => {
        const onError = (err: Error) => {
          server.removeListener("listening", onListening);
          reject(err);
        };
        const onListening = () => {
          server.removeListener("error", onError);
          const addr = server.address();
          if (addr && typeof addr === "object") {
            logger.info({ event: "server_listening", port: addr.port });
            resolve({ host: config.host, port: addr.port });
          } else {
            resolve({ host: config.host, port: config.port });
          }
        };
        server.once("error", onError);
        server.once("listening", onListening);
        server.listen(config.port, config.host);
      }),
    shutdown: (reason = "signal") => {
      if (shutdownPromise) return shutdownPromise;
      state = "stopping";
      logger.info({ event: "server_stopping", reason });
      shutdownPromise = (async () => {
        await new Promise<void>((resolve) => {
          const timer = setTimeout(() => {
            server.closeAllConnections?.();
            resolve();
          }, config.shutdownTimeoutMs);
          timer.unref();
          server.close(() => {
            void Promise.allSettled(activeRequests).then(() => {
              clearTimeout(timer);
              resolve();
            });
          });
        });
        if (options.onCleanup) {
          await options.onCleanup();
        }
        logger.info({ event: "server_stopped", reason });
      })();
      return shutdownPromise;
    },
  };
  return handle;
}

async function runMain(): Promise<void> {
  const config = loadRuntimeConfig(process.env);
  const logger = createSafeLogger({ env: config.env });
  if (config.env === "local" && (!process.env.FIREBASE_AUTH_EMULATOR_HOST || !process.env.FIRESTORE_EMULATOR_HOST)) {
    throw new Error("The local runtime requires both Firebase emulator endpoints.");
  }

  const app: App = initializeApp({ projectId: config.firebaseProjectId });
  const db = getFirestore(app);
  const auth = getAuth(app);
  if (process.argv[2] === "--process-deletions") {
    try {
      await createAccountDeletionJobRunner(db, auth).runOnce();
      logger.info({ event: "deletion_job_completed" });
    } finally {
      await deleteApp(app);
    }
    return;
  }
  const store = new FirestoreBackendStore(db);
  const handle = createStandaloneServer({
    config,
    store,
    authVerifier: createFirebaseAuthVerifier(auth),
    adminIdentities: createAdminIdentityDirectory(auth),
    logger,
    initialState: "starting",
    checkReadiness: async () => {
      const results = await Promise.allSettled([
        store.getPublicConfig(),
        auth.getUser("paymentalert-readiness-probe").catch((error: unknown) => {
          if ((error as { code?: string } | null)?.code !== "auth/user-not-found") throw error;
        }),
      ]);
      if (results.some(result => result.status === "rejected")) throw new Error("Firebase unavailable");
    },
    onCleanup: async () => {
      await deleteApp(app);
    },
  });

  await handle.listen();
  handle.setReady();

  const onSignal = (signal: string) => {
    void handle.shutdown(signal).finally(() => {
      process.exit(0);
    });
  };
  process.once("SIGTERM", () => onSignal("SIGTERM"));
  process.once("SIGINT", () => onSignal("SIGINT"));
}

const isMain = process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;
if (isMain) {
  runMain().catch((error: unknown) => {
    const logger = createSafeLogger({ env: process.env.PAYMENTALERT_ENV });
    logger.error({
      event: "server_fatal",
      errorName: error instanceof Error ? error.name : "UnknownError",
    });
    process.exit(1);
  });
}
