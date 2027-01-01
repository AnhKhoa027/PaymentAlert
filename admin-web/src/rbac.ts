const ADMIN_ROLES = ["super_admin", "support_admin", "product_admin", "readonly_analyst"] as const;

export type AdminRole = (typeof ADMIN_ROLES)[number];

export function isAdminRole(value: unknown): value is AdminRole {
  return ADMIN_ROLES.some(role => role === value);
}

export type AdminTab = "overview" | "banks" | "support" | "audit" | "test-accounts" | "accounts" | "deletions" | "system";

export interface BankMetadata {
  bankId: string;
  displayName: string;
  shortName: string;
  parserVersion: string;
  status: "EXPERIMENTAL" | "VERIFIED" | "TEMPORARILY_UNSUPPORTED" | "DISABLED";
  updatedAtMs?: number;
}

export interface AuditEvent {
  eventId: string;
  actorUid: string | null;
  actorRole: AdminRole | null;
  action: string;
  targetId: string | null;
  result?: string | null;
  correlationId?: string | null;
  reason: string | null;
  createdAtMs: number | null;
}

export function canAccessTab(role: AdminRole, tab: AdminTab): boolean {
  switch (tab) {
    case "test-accounts":
    case "accounts":
    case "deletions":
      return role === "super_admin";
    case "overview":
    case "system":
      return role === "super_admin" || role === "product_admin" || role === "readonly_analyst";
    case "banks":
      return role === "super_admin" || role === "product_admin";
    case "support":
      return role === "super_admin" || role === "support_admin";
    case "audit":
      return role === "super_admin" || role === "readonly_analyst";
  }
}

export const ROLE_LABELS_VI: Record<AdminRole, string> = {
  super_admin: "Quản trị cao cấp (Super Admin)",
  support_admin: "Hỗ trợ khách hàng (Support Admin)",
  product_admin: "Sản phẩm & Parser (Product Admin)",
  readonly_analyst: "Phân tích chỉ đọc (Read-only Analyst)",
};
