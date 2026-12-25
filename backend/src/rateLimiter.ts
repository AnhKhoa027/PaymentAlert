export interface RateLimitResult {
  allowed: boolean;
  remaining: number;
  retryAfterSec: number;
}

export interface RateLimiter {
  check(key: string, nowMs?: number): RateLimitResult;
  size(): number;
}

interface Bucket {
  count: number;
  resetAtMs: number;
}

/**
 * Bounded single-instance fixed-window rate limiter for standalone HTTP edge protection.
 * Note: For multi-instance deployments, pair with CDN / API gateway rate limiting.
 */
export function createRateLimiter(options: {
  maxRequests: number;
  windowMs: number;
  maxKeys?: number;
}): RateLimiter {
  const maxRequests = Math.max(1, Math.floor(options.maxRequests));
  const windowMs = Math.max(1_000, Math.floor(options.windowMs));
  const maxKeys = Math.max(10, Math.floor(options.maxKeys ?? 10_000));
  const buckets = new Map<string, Bucket>();

  function pruneExpired(nowMs: number): void {
    for (const [k, bucket] of buckets) {
      if (bucket.resetAtMs <= nowMs) {
        buckets.delete(k);
      }
    }
  }

  return {
    check(rawKey: string, nowMs = Date.now()): RateLimitResult {
      const key = rawKey.trim() || "unknown";
      const existing = buckets.get(key);
      if (existing && existing.resetAtMs > nowMs) {
        if (existing.count >= maxRequests) {
          const retryAfterSec = Math.max(1, Math.ceil((existing.resetAtMs - nowMs) / 1_000));
          return { allowed: false, remaining: 0, retryAfterSec };
        }
        existing.count += 1;
        return {
          allowed: true,
          remaining: Math.max(0, maxRequests - existing.count),
          retryAfterSec: 0,
        };
      }

      if (buckets.size >= maxKeys) {
        pruneExpired(nowMs);
        if (buckets.size >= maxKeys) {
          // Evict oldest insertion to keep memory strictly bounded.
          const oldestKey = buckets.keys().next().value;
          if (oldestKey !== undefined) buckets.delete(oldestKey);
        }
      }

      buckets.set(key, { count: 1, resetAtMs: nowMs + windowMs });
      return {
        allowed: true,
        remaining: Math.max(0, maxRequests - 1),
        retryAfterSec: 0,
      };
    },
    size: () => buckets.size,
  };
}
