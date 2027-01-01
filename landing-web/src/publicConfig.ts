const BANK_STATES = {
  VERIFIED: "Đã xác minh",
  EXPERIMENTAL: "Đang thử nghiệm",
  TEMPORARILY_UNSUPPORTED: "Tạm ngừng",
  DISABLED: "Đã tắt",
} as const;

export interface SiteConfig {
  latestVersionCode: number;
  trialDurationDays: number;
  banks: { id: string; name: string; status: string }[];
}

export function parsePublicConfig(input: unknown): SiteConfig {
  if (!input || typeof input !== "object") throw new Error("Invalid configuration");
  const config = input as Record<string, unknown>;
  const { latestVersionCode, trialDurationDays } = config;
  if (typeof latestVersionCode !== "number" || !Number.isSafeInteger(latestVersionCode) || latestVersionCode < 1 ||
      typeof trialDurationDays !== "number" || !Number.isSafeInteger(trialDurationDays) || trialDurationDays < 1 ||
      !Array.isArray(config.banks) || config.banks.length > 100) throw new Error("Invalid configuration");
  const ids = new Set<string>();
  const banks = config.banks.map((item: unknown) => {
    if (!item || typeof item !== "object") throw new Error("Invalid bank");
    const { bankId, displayName, status } = item as Record<string, unknown>;
    if (typeof bankId !== "string" || !/^[a-z0-9_]{1,40}$/.test(bankId) || ids.has(bankId) ||
        typeof displayName !== "string" || !displayName.trim() || displayName.length > 80 ||
        typeof status !== "string" || !Object.hasOwn(BANK_STATES, status)) throw new Error("Invalid bank");
    ids.add(bankId);
    return { id: bankId, name: displayName, status: BANK_STATES[status as keyof typeof BANK_STATES] };
  });
  return { latestVersionCode, trialDurationDays, banks };
}

export async function loadPublicConfig(base: string, signal: AbortSignal, allowLocal: boolean): Promise<SiteConfig> {
  const url = new URL(base);
  const loopback = allowLocal && url.protocol === "http:" && /^(localhost|127\.0\.0\.1)$/.test(url.hostname);
  if ((url.protocol !== "https:" && !loopback) || url.username || url.password || url.hash || url.search) {
    throw new Error("Invalid configuration URL");
  }
  const response = await fetch(`${url.href.replace(/\/+$/, "")}/v1/config`, {
    credentials: "omit", redirect: "error", signal: AbortSignal.any([signal, AbortSignal.timeout(8000)]),
  });
  if (!response.ok) throw new Error("Configuration unavailable");
  return parsePublicConfig(await response.json());
}
