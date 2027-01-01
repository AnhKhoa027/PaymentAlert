export type LogLevel = "info" | "warn" | "error";

export interface SafeLogEntry {
  level: LogLevel;
  event: string;
  requestId?: string;
  method?: string;
  path?: string;
  status?: number;
  durationMs?: number;
  code?: string;
  errorName?: string;
  port?: number;
  reason?: string;
}

export interface SafeLogger {
  info(entry: Omit<SafeLogEntry, "level">): void;
  warn(entry: Omit<SafeLogEntry, "level">): void;
  error(entry: Omit<SafeLogEntry, "level">): void;
}

const KNOWN_EXACT_ROUTES: ReadonlySet<string> = new Set([
  "/health",
  "/ready",
  "/v1/account",
  "/v1/config",
  "/v1/entitlement",
  "/v1/trial/activate",
  "/v1/purchases/verify",
  "/v1/rtdn",
  "/v1/support",
  "/v1/account/deletion-requests",
  "/v1/admin/session",
  "/v1/admin/overview",
  "/v1/admin/accounts",
  "/v1/admin/accounts/search",
  "/v1/admin/deletion-requests",
  "/v1/admin/system",
  "/v1/admin/test-accounts",
  "/v1/admin/support",
  "/v1/admin/audit",
]);

const KNOWN_PARAM_ROUTES: ReadonlyArray<readonly [RegExp, string]> = [
  [/^\/v1\/admin\/accounts\/[^/]+$/, "/v1/admin/accounts/:uid"],
  [/^\/v1\/admin\/support\/[^/]+$/, "/v1/admin/support/:ticketId"],
  [/^\/v1\/admin\/banks\/[^/]+$/, "/v1/admin/banks/:bankId"],
];

function sanitizePath(rawPath: string | undefined): string | undefined {
  if (!rawPath) return undefined;
  const clean = (rawPath.split("?")[0]?.split("#")[0] ?? "/").trim();
  if (KNOWN_EXACT_ROUTES.has(clean)) return clean;
  for (const [pattern, template] of KNOWN_PARAM_ROUTES) {
    if (pattern.test(clean)) return template;
  }
  return "/unknown";
}

function sanitizeShortToken(value: string | undefined, maxLen = 64): string | undefined {
  if (!value) return undefined;
  return value.replace(/[^a-zA-Z0-9_.:-]/g, "_").slice(0, maxLen);
}

/**
 * Structured JSON logger with a strict field allowlist.
 * Never logs headers, auth tokens, request/response bodies, emails, purchase tokens, or stack traces.
 */
export function createSafeLogger(options?: {
  env?: string;
  sink?: (line: string) => void;
}): SafeLogger {
  const env = sanitizeShortToken(options?.env, 32);
  const sink = options?.sink ?? ((line: string) => { process.stdout.write(`${line}\n`); });

  function emit(entry: SafeLogEntry): void {
    const payload: Record<string, string | number> = {
      ts: new Date().toISOString(),
      level: entry.level,
      event: sanitizeShortToken(entry.event, 64) ?? "event",
    };
    if (env) payload.env = env;
    if (entry.requestId) payload.requestId = sanitizeShortToken(entry.requestId, 64)!;
    if (entry.method) payload.method = sanitizeShortToken(entry.method, 12)!;
    if (entry.path) payload.path = sanitizePath(entry.path)!;
    if (typeof entry.status === "number" && Number.isFinite(entry.status)) payload.status = entry.status;
    if (typeof entry.durationMs === "number" && Number.isFinite(entry.durationMs)) {
      payload.durationMs = Math.max(0, Math.round(entry.durationMs));
    }
    if (entry.code) payload.code = sanitizeShortToken(entry.code, 64)!;
    if (entry.errorName) payload.errorName = sanitizeShortToken(entry.errorName, 64)!;
    if (typeof entry.port === "number" && Number.isInteger(entry.port)) payload.port = entry.port;
    if (entry.reason) payload.reason = sanitizeShortToken(entry.reason, 64)!;
    sink(JSON.stringify(payload));
  }

  return {
    info: (entry) => emit({ ...entry, level: "info" }),
    warn: (entry) => emit({ ...entry, level: "warn" }),
    error: (entry) => emit({ ...entry, level: "error" }),
  };
}
