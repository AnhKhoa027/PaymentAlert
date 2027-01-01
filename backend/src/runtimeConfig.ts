import type { Auth } from "firebase-admin/auth";
import type { AuthTokenVerifier } from "./httpHandler.js";
import type { AdminRole } from "./types.js";

export type RuntimeEnv = "local" | "emulator" | "development" | "production";

export const VALID_ADMIN_ROLES: ReadonlySet<AdminRole> = new Set([
  "super_admin",
  "support_admin",
  "product_admin",
  "readonly_analyst",
]);

const VALID_ENVS: ReadonlySet<RuntimeEnv> = new Set([
  "local",
  "emulator",
  "development",
  "production",
]);

const PROJECT_ID_PATTERN = /^[a-z][a-z0-9-]{4,62}$/;
const PACKAGE_NAME_PATTERN = /^[a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z][a-zA-Z0-9_]*)+$/;
const LOCAL_HOSTS = new Set(["localhost", "127.0.0.1"]);
const EMULATOR_VARS = [
  "FIREBASE_AUTH_EMULATOR_HOST",
  "FIRESTORE_EMULATOR_HOST",
  "PUBSUB_EMULATOR_HOST",
] as const;

export class ConfigError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "ConfigError";
  }
}

export interface RuntimeConfig {
  env: RuntimeEnv;
  host: string;
  port: number;
  firebaseProjectId: string;
  apiBaseUrl: string | null;
  allowedWebOrigins: ReadonlySet<string>;
  devTestUids: ReadonlySet<string>;
  expectedPackageName: string;
  allowedProductIds: ReadonlySet<string>;
  rtdnTopic: string;
  rateLimitMaxRequests: number;
  rateLimitWindowMs: number;
  maxBodyBytes: number;
  requestTimeoutMs: number;
  shutdownTimeoutMs: number;
  usesEmulator: boolean;
  authMode: "emulator" | "adc";
  trustProxy: boolean;
  accountDeletionQueue: boolean;
}

export function parseCsvSet(raw: string | undefined): Set<string> {
  if (!raw) return new Set();
  return new Set(
    raw
      .split(",")
      .map((item) => item.trim())
      .filter(Boolean),
  );
}

export function parseAllowedWebOrigins(raw: string | undefined, allowLocalHttp: boolean): Set<string> {
  const result = new Set<string>();
  for (const value of parseCsvSet(raw)) {
    let url: URL;
    try {
      url = new URL(value);
    } catch {
      continue;
    }
    if (url.origin !== value) continue;
    if (url.protocol === "https:") {
      result.add(value);
    } else if (allowLocalHttp && url.protocol === "http:" && LOCAL_HOSTS.has(url.hostname)) {
      result.add(value);
    }
  }
  return result;
}

function parseBoundedInt(
  raw: string | undefined,
  name: string,
  defaultValue: number,
  min: number,
  max: number,
): number {
  if (raw === undefined || raw.trim() === "") return defaultValue;
  if (!/^\d+$/.test(raw.trim())) {
    throw new ConfigError(`${name} must be an integer between ${min} and ${max}.`);
  }
  const value = Number(raw.trim());
  if (!Number.isSafeInteger(value) || value < min || value > max) {
    throw new ConfigError(`${name} must be an integer between ${min} and ${max}.`);
  }
  return value;
}

function validateApiBaseUrl(raw: string | undefined, allowLocalHttp: boolean): string | null {
  if (!raw || raw.trim() === "") return null;
  const trimmed = raw.trim().replace(/\/+$/, "");
  let url: URL;
  try {
    url = new URL(trimmed);
  } catch {
    throw new ConfigError("PAYMENTALERT_API_BASE_URL must be a valid URL.");
  }
  if (url.username || url.password || url.search || url.hash) {
    throw new ConfigError("PAYMENTALERT_API_BASE_URL must not contain credentials, query, or fragment.");
  }
  if (url.protocol === "https:") return trimmed;
  if (
    allowLocalHttp &&
    url.protocol === "http:" &&
    (LOCAL_HOSTS.has(url.hostname) || url.hostname === "10.0.2.2")
  ) {
    return trimmed;
  }
  throw new ConfigError("PAYMENTALERT_API_BASE_URL must use HTTPS outside local/emulator environments.");
}

function rejectEmbeddedPrivateKeys(env: NodeJS.ProcessEnv): void {
  const checkedVars = [
    "FIREBASE_PRIVATE_KEY",
    "GOOGLE_PRIVATE_KEY",
    "GOOGLE_SERVICE_ACCOUNT_JSON",
    "FIREBASE_SERVICE_ACCOUNT_JSON",
    "SERVICE_ACCOUNT_JSON",
  ];
  for (const name of checkedVars) {
    const val = env[name];
    if (val && val.trim().length > 0) {
      throw new ConfigError(
        `${name} is not permitted. Use Application Default Credentials or Workload Identity Federation.`,
      );
    }
  }
}

export function loadRuntimeConfig(env: NodeJS.ProcessEnv = process.env): RuntimeConfig {
  rejectEmbeddedPrivateKeys(env);

  const rawEnv = env.PAYMENTALERT_ENV?.trim().toLowerCase();
  const resolvedEnv = (rawEnv || (env.NODE_ENV === "production" ? "production" : "local")) as RuntimeEnv;
  if (!VALID_ENVS.has(resolvedEnv)) {
    throw new ConfigError("PAYMENTALERT_ENV must be one of: local, emulator, development, production.");
  }

  const isLocalOrEmulator = resolvedEnv === "local" || resolvedEnv === "emulator";
  const isRemote = !isLocalOrEmulator;

  const activeEmulatorVars = EMULATOR_VARS.filter((name) => Boolean(env[name]?.trim()));
  const functionsEmulatorFlag = env.FUNCTIONS_EMULATOR === "true";
  const usesAuthEmulator = activeEmulatorVars.includes("FIREBASE_AUTH_EMULATOR_HOST");

  if (isRemote && (activeEmulatorVars.length > 0 || functionsEmulatorFlag)) {
    throw new ConfigError("Emulator environment variables are forbidden in development and production.");
  }
  if (resolvedEnv === "emulator" && (!usesAuthEmulator || !activeEmulatorVars.includes("FIRESTORE_EMULATOR_HOST"))) {
    throw new ConfigError("The emulator profile requires FIREBASE_AUTH_EMULATOR_HOST and FIRESTORE_EMULATOR_HOST.");
  }

  const rawProjectId =
    env.FIREBASE_PROJECT_ID?.trim() ||
    env.GCLOUD_PROJECT?.trim() ||
    env.PAYMENTALERT_FIREBASE_PROJECT_ID?.trim() ||
    "";
  if (!PROJECT_ID_PATTERN.test(rawProjectId)) {
    throw new ConfigError("FIREBASE_PROJECT_ID is missing or invalid.");
  }
  if (isLocalOrEmulator && !rawProjectId.startsWith("demo-")) {
    throw new ConfigError("Local and emulator environments must use a demo-* FIREBASE_PROJECT_ID.");
  }
  if (isRemote && rawProjectId.startsWith("demo-")) {
    throw new ConfigError("Development and production environments must not use a demo-* FIREBASE_PROJECT_ID.");
  }

  const defaultPort = isLocalOrEmulator ? 8787 : 8080;
  const port = parseBoundedInt(env.PORT, "PORT", defaultPort, isLocalOrEmulator ? 0 : 1, 65535);
  const host = env.HOST?.trim() || (isLocalOrEmulator ? "127.0.0.1" : "0.0.0.0");
  const apiBaseUrl = validateApiBaseUrl(env.PAYMENTALERT_API_BASE_URL, isLocalOrEmulator);

  const expectedPackageName = env.PAYMENTALERT_PLAY_PACKAGE?.trim() || "vn.paymentalert.app";
  if (!PACKAGE_NAME_PATTERN.test(expectedPackageName)) {
    throw new ConfigError("PAYMENTALERT_PLAY_PACKAGE is invalid.");
  }

  const allowedProductIds = parseCsvSet(env.PAYMENTALERT_PLAY_PRODUCT_IDS);
  const allowedWebOrigins = parseAllowedWebOrigins(env.PAYMENTALERT_ADMIN_WEB_ORIGINS, isLocalOrEmulator);
  const devTestUids = parseCsvSet(env.PAYMENTALERT_DEV_TEST_UIDS);
  const allowTestAccounts = resolvedEnv === "emulator" ||
    (resolvedEnv === "development" && rawProjectId === "paymentalert-dfcad");
  if (devTestUids.size > 20 || [...devTestUids].some(uid => !/^[A-Za-z0-9][A-Za-z0-9_-]{0,127}$/.test(uid)) ||
      (devTestUids.size > 0 && !allowTestAccounts)) {
    throw new ConfigError("PAYMENTALERT_DEV_TEST_UIDS accepts up to 20 synthetic UIDs in paymentalert-dfcad development or emulator.");
  }
  const rtdnTopic = env.PAYMENTALERT_RTDN_TOPIC?.trim() || "paymentalert-play-rtdn";

  const usesEmulator = isLocalOrEmulator && activeEmulatorVars.length > 0;

  return {
    env: resolvedEnv,
    host,
    port,
    firebaseProjectId: rawProjectId,
    apiBaseUrl,
    allowedWebOrigins,
    devTestUids,
    expectedPackageName,
    allowedProductIds,
    rtdnTopic,
    rateLimitMaxRequests: parseBoundedInt(env.PAYMENTALERT_RATE_LIMIT_MAX, "PAYMENTALERT_RATE_LIMIT_MAX", 120, 1, 10_000),
    rateLimitWindowMs: parseBoundedInt(
      env.PAYMENTALERT_RATE_LIMIT_WINDOW_MS,
      "PAYMENTALERT_RATE_LIMIT_WINDOW_MS",
      60_000,
      1_000,
      3_600_000,
    ),
    maxBodyBytes: parseBoundedInt(env.PAYMENTALERT_MAX_BODY_BYTES, "PAYMENTALERT_MAX_BODY_BYTES", 64 * 1024, 1024, 1024 * 1024),
    requestTimeoutMs: parseBoundedInt(
      env.PAYMENTALERT_REQUEST_TIMEOUT_MS,
      "PAYMENTALERT_REQUEST_TIMEOUT_MS",
      15_000,
      1_000,
      120_000,
    ),
    shutdownTimeoutMs: parseBoundedInt(
      env.PAYMENTALERT_SHUTDOWN_TIMEOUT_MS,
      "PAYMENTALERT_SHUTDOWN_TIMEOUT_MS",
      10_000,
      1_000,
      60_000,
    ),
    usesEmulator,
    authMode: usesAuthEmulator ? "emulator" : "adc",
    trustProxy: env.PAYMENTALERT_TRUST_PROXY === "true",
    accountDeletionQueue: env.PAYMENTALERT_ACCOUNT_DELETION_QUEUE === "true",
  };
}

export class AuthServiceUnavailableError extends Error {
  constructor(message = "Firebase Auth service is temporarily unavailable.") {
    super(message);
    this.name = "AuthServiceUnavailableError";
  }
}

const INVALID_SESSION_ERROR_CODES: ReadonlySet<string> = new Set([
  "auth/argument-error", // Firebase Admin uses this for malformed tokens and invalid signatures.
  "auth/invalid-id-token",
  "auth/id-token-expired",
  "auth/id-token-revoked",
  "auth/user-disabled",
  "auth/user-not-found",
]);

export function createAdminIdentityDirectory(auth: Pick<Auth, "getUser" | "getUserByEmail">) {
  async function lookup(getUser: () => ReturnType<Auth["getUser"]>) {
    try {
      const user = await getUser();
      return { uid: user.uid, email: user.email ?? null, displayName: user.displayName ?? null, disabled: user.disabled };
    } catch (error) {
      if ((error as { code?: unknown } | null)?.code === "auth/user-not-found") return null;
      throw new AuthServiceUnavailableError();
    }
  }
  return {
    byUid: (uid: string) => lookup(() => auth.getUser(uid)),
    byEmail: (email: string) => lookup(() => auth.getUserByEmail(email)),
  };
}

/**
 * Checks revocation and matches admin token claims against the current account role.
 * Transient Firebase errors return HTTP 503 through the HTTP adapter.
 */
export function createFirebaseAuthVerifier(
  auth: Pick<Auth, "verifyIdToken" | "getUser">,
): AuthTokenVerifier {
  return {
    async verifyBearerToken(token, requireCurrentRole = false) {
      try {
        const decoded = await auth.verifyIdToken(token, true);
        if (typeof decoded.uid !== "string" || decoded.uid.trim().length === 0 ||
            Buffer.byteLength(decoded.uid, "utf8") > 512 || decoded.uid.includes("/") ||
            decoded.uid === "." || decoded.uid === ".." || /^__.*__$/.test(decoded.uid)) return null;
        const rawRole = decoded.role;
        let role =
          typeof rawRole === "string" && VALID_ADMIN_ROLES.has(rawRole as AdminRole)
            ? (rawRole as AdminRole)
            : undefined;
        if (requireCurrentRole && role) {
          const user = await auth.getUser(decoded.uid);
          if (user.disabled) return null;
          if (user.customClaims?.role !== role) role = undefined;
        }
        return {
          uid: decoded.uid,
          email: decoded.email,
          role,
          authTimeSeconds: decoded.auth_time,
        };
      } catch (error) {
        const code = error && typeof error === "object" ? (error as { code?: unknown }).code : undefined;
        if (typeof code === "string" && INVALID_SESSION_ERROR_CODES.has(code)) {
          return null;
        }
        throw new AuthServiceUnavailableError();
      }
    },
  };
}
