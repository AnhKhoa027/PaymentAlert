# Cấu hình môi trường

Dùng [mẫu cấu hình gốc](../.env.example) làm bảng tham chiếu. Standalone đọc biến của tiến trình qua [runtimeConfig.ts](../backend/src/runtimeConfig.ts). Cấp chúng qua môi trường của dịch vụ hoặc công cụ nạp tệp đã được phê duyệt.

| Môi trường | Giá trị cần có |
| --- | --- |
| Cục bộ / Emulator | `PAYMENTALERT_ENV=emulator`, project `demo-*`, Auth và Firestore Emulator, CORS chỉ origin thử đã chọn. |
| Development / production | `PAYMENTALERT_ENV` tương ứng, project thật có phân tách môi trường, HTTPS cho URL công khai, allowlist origin HTTPS chính xác, ADC hoặc workload identity của môi trường. Xóa các biến địa chỉ Emulator khỏi cấu hình dịch vụ. |
| Standalone | `HOST`, `PORT`, `PAYMENTALERT_REQUEST_TIMEOUT_MS`, `PAYMENTALERT_MAX_BODY_BYTES` và giới hạn request theo tải thử. Chỉ bật `PAYMENTALERT_TRUST_PROXY` khi ingress tin cậy kiểm soát forwarded headers và đường truy cập trực tiếp. |
| Xóa tài khoản | Bật `PAYMENTALERT_ACCOUNT_DELETION_QUEUE` khi lịch worker đã được xác minh. Dùng cùng project với API. |
| Web | Biến `VITE_*` là công khai trong bundle. Đặt `VITE_API_BASE_URL`, project ID, Auth domain và Firebase API key đúng đích. Đặt origin của cả Admin lẫn Landing trong allowlist khi dùng API từ hai origin. |

Android Firebase dùng `PAYMENTALERT_FIREBASE_CONFIG_DIR` hoặc `-PpaymentalertFirebaseConfigDir=…`. Ghim một thư mục riêng ngoài Git trên D, có `debug/google-services.json` và `release/google-services.json` theo từng biến thể. Profile `dev` yêu cầu backend HTTPS. `firebase-only` dùng cấu hình Firebase với API URL rỗng. Preview và Emulator dùng cấu hình riêng.

Từ Pipeline #34, dùng lại thư mục chính thức `D:\PaymentAlert-Config` trong các phiên build. Gradle đọc `D:\PaymentAlert-Config\debug\google-services.json` cho Debug. Tệp Release được cung cấp riêng tại `release\google-services.json` khi cần build Release. Đặt `TEMP`, `TMP` và cache ghi Gradle trên D trước khi chạy lệnh. Từ thư mục `android`, với signer Debug đã đăng ký và JDK 21:

```powershell
$env:PAYMENTALERT_FIREBASE_CONFIG_DIR = 'D:\PaymentAlert-Config'
$env:PAYMENTALERT_API_BASE_URL = ''
$env:PAYMENTALERT_AUTH_EMULATOR = 'false'
.\gradlew.bat '-PpaymentalertBuildProfile=firebase-only' :app:preflightDebugFirebase
```

Cấu hình thật hiện chỉ chấp nhận project development `paymentalert-dfcad` cho Android, Admin và Landing. Hai Web còn kiểm Auth domain `paymentalert-dfcad.firebaseapp.com`. Project staging và production riêng cần cập nhật chính sách allowlist và kiểm tra đăng nhập Admin, xóa tài khoản Landing và đăng nhập Android trước nghiệm thu #32.

Đặt bí mật ký, danh tính runtime và token vận hành trong cơ chế quản lý bí mật của môi trường. Giới hạn người được truy cập theo vai trò, thu hồi quyền khi đổi nhiệm vụ và lọc các giá trị này khỏi log.
