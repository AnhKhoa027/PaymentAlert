# API_SPECIFICATION.md — Hợp đồng API Backend `/v1`

Tất cả phản hồi lỗi dùng định dạng thống nhất:
```json
{
  "code": "STRING_ERROR_CODE",
  "message": "Thông điệp an toàn bằng tiếng Việt",
  "requestId": "req_...",
  "retryable": false
}
```
Không trả về stack trace hay thông tin nhạy cảm.

## Endpoint người dùng
- `GET /v1/entitlement` (Firebase ID token) → trả trạng thái entitlement hiện tại, `validUntil`, `offlineCacheMaxAgeSec`, `serverTimeMs`.
- `POST /v1/trial/activate` (Firebase ID token) → cấp trial 604800000 ms theo giờ server một lần mỗi UID. Trả `trial: null` nếu UID có entitlement và chưa từng được cấp trial.
- `POST /v1/purchases/verify` (Firebase ID token, body `{ purchaseToken, productId, packageName }`) phục vụ cả mua và khôi phục. `verified: true` xác nhận bản đọc Play hợp lệ. Client quyết định theo `entitlement` có UID, revision, trạng thái, `validUntilMs`, `offlineCacheMaxAgeSec` và `serverTimeMs` ở cấp gốc. `startedAtMs` có khi Play cung cấp ngày bắt đầu. Backend xác nhận giao dịch với Play sau khi ghi purchase hợp lệ. HTTP 409 khi token đã gắn UID khác.
- `POST /v1/rtdn` (Pub/Sub push đã xác thực) → xử lý sự kiện Google Play Real-time Developer Notifications, chống trùng và chống sự kiện cũ ghi đè sự kiện mới.
- `GET /v1/config` (công khai) → trả metadata ngân hàng, phiên bản tối thiểu, feature flags, không chứa bí mật.
- `POST /v1/support` (Firebase ID token, body gồm `category`, `message`, `appVersion`, `diagnosticConsent`) chỉ chấp nhận cặp chủ đề và nhãn hỗ trợ cố định. Client có thể gửi `Idempotency-Key` gồm 16–128 ký tự ASCII `[A-Za-z0-9_-]`. Tạo mới trả `201` với `ticketId` và `status: OPEN`. Gửi lại cùng UID và nội dung trả `201` với cùng `ticketId` và trạng thái hiện tại (`OPEN`, `IN_REVIEW` hoặc `CLOSED`). Dùng lại khóa cho nội dung khác trả `409`.
- `PUT /v1/account` khởi tạo hồ sơ theo UID từ token. Android gửi `{"autoTrial":true}` khi đồng bộ. Nếu UID chưa có bản ghi trial hay entitlement, backend cấp 7 ngày theo thời gian server trong cùng giao dịch Firestore. Yêu cầu cũ không gửi trường này giữ hành vi khởi tạo hồ sơ. `GET /v1/account` trả `404 ACCOUNT_NOT_INITIALIZED` khi chưa có hồ sơ. Thành công trả `uid`, `createdAtMs`, `serverTimeMs` và `entitlement`; client dùng `revision` của entitlement khi cập nhật cache.
- `POST /v1/account/deletion-requests` (Firebase ID token yêu cầu `auth_time` gần đây) → tạo yêu cầu xóa tài khoản idempotent.

## Endpoint quản trị (kiểm tra vai trò RBAC phía server + ghi `adminAudit`)
- `GET /v1/admin/session` trả vai trò quản trị hiệu lực. Backend đối chiếu custom claim của token với vai trò hiện hành.
- `GET /v1/admin/overview` (`super_admin`, `product_admin`, `readonly_analyst`)
- `GET /v1/admin/system` (`super_admin`, `product_admin`, `readonly_analyst`)
- `GET /v1/admin/accounts`, `GET /v1/admin/accounts/{uid}`, `POST /v1/admin/accounts/search` và `GET /v1/admin/deletion-requests` dành cho `super_admin`. Tra cứu email nhận body `{ email }`.
- `GET /v1/admin/support` (`super_admin`, `support_admin`)
- `GET /v1/admin/support/{ticketId}` đọc một ticket theo cùng quyền và DTO giới hạn như danh sách.
- `PATCH /v1/admin/support/{ticketId}` (`super_admin`, `support_admin`) nhận `{ status, reason }`. Trạng thái là `OPEN`, `IN_REVIEW` hoặc `CLOSED`. Thay đổi và audit được ghi trong một giao dịch. Gửi lại trạng thái hiện tại trả `200` với ticket hiện tại.
- `PATCH /v1/admin/banks/{bankId}` (`super_admin`, `product_admin`). Gửi `VERIFIED` qua endpoint này trả `BANK_VERIFICATION_REQUIRED`.
- `GET /v1/admin/audit` (`super_admin`, `readonly_analyst`)
- Hai endpoint `PATCH` yêu cầu `reason` có giá trị `INVESTIGATION`, `RESOLUTION` hoặc `CORRECTION`. Audit cũ trả `reason: null` nếu chưa dùng mã. Ticket cũ hiển thị nhãn chủ đề cố định.
- Không có endpoint nào truy xuất lịch sử giao dịch ngân hàng hoặc thông báo thô của người bán.

Danh sách tài khoản, yêu cầu xóa, ticket và audit trả `{ items, nextCursor }`. `limit` mặc định 25 và tối đa 100. Dùng `cursor` với chính bộ lọc đã nhận cursor. Ticket và yêu cầu xóa nhận `status`. Audit nhận `action`, `from` bao gồm điểm đầu, `to` loại trừ điểm cuối, theo epoch milliseconds. Chuyển trạng thái ticket ngược workflow trả `409 INVALID_SUPPORT_TRANSITION`. [Ma trận quyền](ADMIN_PERMISSION_MATRIX.md)

## Pipeline #20 · API tài khoản thử

`GET /v1/admin/test-accounts` chỉ có trên standalone development/emulator khi `PAYMENTALERT_DEV_TEST_UIDS` chứa các UID tổng hợp đã được cấp phép. Yêu cầu Firebase bearer token còn hiệu lực với vai trò `super_admin`. HTTP 200 trả `items` với `uid`, `createdAtMs`, `hasTrial`, `state`, `validUntilMs`, `revision`, `source`, `trialStartedAtMs`, `trialExpiresAtMs`, `entitlementUpdatedAtMs` và `history` (tối đa 10 revision theo thứ tự mới nhất). HTTP 401/403 khi thiếu xác thực/phân quyền và 404 khi route chưa bật. Tài khoản đang xóa được bỏ khỏi kết quả.
