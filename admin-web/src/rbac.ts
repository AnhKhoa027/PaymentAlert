export type AdminRole =
  | "super_admin"
  | "support_admin"
  | "product_admin"
  | "readonly_analyst";

export type AdminTab = "overview" | "banks" | "support" | "audit";

export interface BankMetadata {
  bankId: string;
  displayName: string;
  shortName: string;
  parserVersion: string;
  status: "EXPERIMENTAL" | "VERIFIED" | "TEMPORARILY_UNSUPPORTED" | "DISABLED";
}

export interface AuditEvent {
  eventId: string;
  actorUid: string;
  actorRole: AdminRole;
  action: string;
  targetId: string;
  reason: string;
  createdAtMs: number;
}

export function canAccessTab(role: AdminRole, tab: AdminTab): boolean {
  switch (tab) {
    case "overview":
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
