# DATABASE_DESIGN.md — Thiết kế cơ sở dữ liệu

## 1. Android Room Database (chỉ trên thiết bị)
- `transactions`: `id` (PK), `bankId` (indexed), `amountVnd` (`Long`), `transactionReference` (nullable), `maskedAccountIdentifier` (nullable), `eventAtUtc` (indexed), `recordedAtUtc`, `sessionId` (nullable, indexed), `parserVersion`, `recognitionStatus`, `announcementStatus`.
- `dedup_keys`: `dedupKey` (PK), `transactionId` (indexed), `bankId`, `createdAtUtc`. Ghi cùng transaction Room với `transactions` và `announcements` để đảm bảo nguyên tử và idempotent.
- `merchant_sessions`: `sessionId` (PK), `startedAtUtc`, `endedAtUtc` (nullable), `status` (`ACTIVE`/`PAUSED`/`ENDED`).
- `announcements`: `announcementId` (PK), `transactionId` (indexed), `status` (`QUEUED`/`SPEAKING`/`COMPLETED`/`FAILED`/`SKIPPED`), `attemptCount`, `createdAtUtc`, `completedAtUtc` (nullable).
- `bank_preferences`: `bankId` (PK), `enabled`, `configVersion`.
- Không có bảng lưu nội dung thông báo thô, mật khẩu, PIN hay OTP.
- Android backup bị tắt (`android:allowBackup="false"` và `dataExtractionRules` loại trừ DB/DataStore).

## 2. Cloud Firestore (không chứa dữ liệu giao dịch ngân hàng)
- `users/{uid}`: metadata tài khoản, `createdAt`, `updatedAt`, `deletionStatus`.
- `trials/{uid}`: `activatedAt`, `expiresAt`, `source`. Chỉ server ghi; đảm bảo mỗi UID không thể reset trial khi cài lại app.
- `entitlements/{uid}`: `state` (11 trạng thái chuẩn), `validUntil`, `source`, `productId`, `autoRenewing`, `updatedAt`, `offlineCacheMaxAgeSec`.
- `purchases/{purchaseTokenHash}`: `uid`, `productId`, `packageName`, `purchaseState`, `acknowledged`, `lastEventTimeMs`, `updatedAt`. Dùng hash SHA-256 của purchaseToken làm khóa để chống trùng và hạn chế lộ token gốc.
- `config/public`: `minSupportedVersionCode`, `latestVersionCode`, `banks[]` (metadata công khai + trạng thái `EXPERIMENTAL`/`VERIFIED`), `featureFlags`, `updatedAt`.
- `support/{ticketId}`: `uid`, `category`, `message`, `appVersion`, `createdAt`, `status`.
- `deletionRequests/{uid}`: `uid`, `requestedAt`, `status`, `reauthenticatedAt`.
- `adminAudit/{eventId}`: `actorUid`, `actorRole`, `action`, `targetType`, `targetId`, `reason`, `createdAt`. Chỉ thêm (append-only).
