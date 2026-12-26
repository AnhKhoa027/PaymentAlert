# SYSTEM_ARCHITECTURE.md — Kiến trúc hệ thống PaymentAlert

## Tổng quan
PaymentAlert sử dụng mô hình **local-first**: ứng dụng Android xử lý toàn bộ thông báo ngân hàng trên thiết bị; Firebase Auth xác thực danh tính và backend Node.js standalone quản lý tài khoản, dùng thử, quyền thuê bao, cấu hình, hỗ trợ và quản trị. Cloud Functions là adapter tương thích dùng cùng router và repository.

```mermaid
flowchart TD
    BankApp["Ứng dụng ngân hàng (chỉ ngân hàng đã chọn)"] --> NLS["NotificationListenerService"]
    NLS --> Consent["Kiểm tra đồng ý & quyền thuê bao"]
    Consent --> Identity["Xác minh package + chữ ký SHA-256"]
    Identity --> Registry["BankRegistry (EXPERIMENTAL/VERIFIED)"]
    Registry --> Parser["BankNotificationParser (JVM)"]
    Parser --> Classifier["Phân loại & xác thực giao dịch đến"]
    Classifier --> Dedup["Chống trùng bền vững (Room transaction)"]
    Dedup --> DB[("Room DB cục bộ")]
    Dedup --> Queue["SpeechQueueCoordinator"]
    Queue --> TTS["Android Text-to-Speech (vi-VN)"]
    App["Android App"] <-->|"HTTPS /v1 + Firebase ID Token"| Backend["Node.js standalone hoặc Cloud Functions adapter"]
    Backend <--> Firestore[("Firestore: users, trials, entitlements, purchases, config, support, deletionRequests, adminAudit")]
    Backend <--> Play["Google Play Developer API & RTDN"]
    Admin["Admin Web (RBAC)"] <-->|"/v1/admin/*"| Backend
    Landing["Landing Web"] -->|"GET /v1/config"| Backend
```

## Quyền ghi phía máy chủ

Backend tin cậy ghi dữ liệu đặc quyền bằng Firebase Admin SDK. Router xác minh ID token và trạng thái thu hồi, lấy UID từ token và kiểm tra vai trò theo thao tác. Firestore Security Rules tiếp tục chặn client ghi trực tiếp `entitlements`, `trials`, `purchases` và `adminAudit`. Các cập nhật quản trị ghi audit nối tiếp cùng transaction dữ liệu.

## Ranh giới dữ liệu & quyền riêng tư
- **Chỉ lưu trên thiết bị**: `transactions`, `dedup_keys`, `merchant_sessions`, `announcements`, `bank_preferences`, cấu hình QR cục bộ.
- **Không lưu nội dung thô**: Thông báo ngân hàng thô không được lưu vào Room, không ghi log, không gửi Crashlytics/Analytics/Backend.
- **Chỉ lưu trên backend**: thông tin tài khoản Firebase, trạng thái trial/thuê bao, bản ghi xác minh purchase token (đã băm), metadata ngân hàng công khai, yêu cầu hỗ trợ (đã lọc dữ liệu tài chính thô), yêu cầu xóa tài khoản, nhật ký audit quản trị.

## Quy ước kỹ thuật
- Tiền tệ VND: `Long` (số nguyên, không dùng `Float`/`Double`).
- Thời gian: lưu UTC epoch milliseconds; tổng hợp thống kê theo múi giờ `Asia/Ho_Chi_Minh`.
- Offline entitlement cache: có thời hạn tối đa (`maxOfflineTtlMs`), khi quá hạn thì ngắt xử lý thông báo mới (fail-closed) nhưng giữ nguyên lịch sử cho phép xem/xuất/xóa.
- Billing: Google Play Billing Library 9.2.1 trực tiếp (không qua RevenueCat).
