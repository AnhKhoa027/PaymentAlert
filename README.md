# PaymentAlert

**Nghe tiền đến – An tâm bán hàng.**

PaymentAlert là ứng dụng Android hỗ trợ tiểu thương nhận diện thông báo chuyển khoản đến và đọc số tiền bằng tiếng Việt, theo hướng **local-first**, **privacy-first** và không yêu cầu thông tin đăng nhập ngân hàng.

> Lưu ý: PaymentAlert không phải ngân hàng, không phải đơn vị trung gian thanh toán và không xác nhận quyết toán giao dịch chính thức. Các bộ phân tích ngân hàng mặc định đang ở trạng thái `EXPERIMENTAL` cho đến khi xác minh mẫu thông báo ẩn danh được phép sử dụng (xem [BLOCKERS.md](BLOCKERS.md)).

## Cấu trúc monorepo

- `android/` — Ứng dụng Android native (Kotlin, Jetpack Compose, Material 3, Room, DataStore, TTS, NotificationListenerService, Google Play Billing 9.2.1):
  - `android/engine/` — Lõi nghiệp vụ pure JVM (parser, phân loại, chống trùng, chuyển số VND sang tiếng Việt, state machine thuê bao, đối soát đơn hàng, xuất CSV, pipeline).
  - `android/app/` — Ứng dụng Android, Room DB, DataStore, NotificationListenerService, TTS engine và giao diện tiếng Việt.
- `backend/` — Firebase Cloud Functions (`/v1`, TypeScript), Firestore Security Rules, xác minh trial/thuê bao, RBAC quản trị và nhật ký audit.
- `admin-web/` — Web quản trị (React, TypeScript, Vite, Tailwind CSS). Không có quyền truy cập lịch sử giao dịch ngân hàng của người dùng.
- `landing-web/` — Website công khai tiếng Việt (React, TypeScript, Vite, Tailwind CSS) gồm giới thiệu, giá tham khảo, FAQ, chính sách bảo mật, điều khoản và hướng dẫn xóa tài khoản.
- `docs/` — Tài liệu kiến trúc, DB, API, bảo mật, threat model, kiểm thử và triển khai.
- `.github/workflows/ci.yml` — Pipeline CI build & test tự động.

## Chạy cục bộ

Sao chép `.env.example` thành `.env` (không commit `.env`).

Gradle dùng JDK 21 để chạy daemon. Trên Windows x64, nếu máy chưa có JDK 21, Gradle tải Microsoft OpenJDK 21 ở lần chạy đầu. Khi chạy ngoại tuyến hoặc trên nền tảng khác, cài JDK 21 và đặt `JAVA_HOME` trỏ đến thư mục cài đặt trước khi chạy wrapper.

Trên Windows, `gradlew.bat` tự tìm SDK trong `%LOCALAPPDATA%\Android\Sdk` khi worktree chưa có `android/local.properties` và cả `ANDROID_HOME` lẫn `ANDROID_SDK_ROOT` đều chưa đặt. Nếu Gradle báo `SDK location not found`, lấy SDK Location từ Android Studio và đặt `sdk.dir` trong `android/local.properties` của worktree đó. Ví dụ bên dưới dùng vị trí cài mặc định. Git bỏ qua tệp này.

```powershell
$sdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
if (-not (Test-Path -LiteralPath (Join-Path $sdk 'platforms/android-36/android.jar') -PathType Leaf)) {
    throw 'Chưa tìm thấy Android SDK Platform 36. Kiểm tra SDK Location trong Android Studio.'
}
if (-not (Test-Path -LiteralPath 'android/local.properties')) {
    Set-Content -LiteralPath 'android/local.properties' -Value ('sdk.dir=' + $sdk.Replace('\', '/')) -Encoding ascii
}
```

```powershell
# Android (cần JDK 21 và Android SDK 36; thiết lập ANDROID_HOME hoặc android/local.properties)
cd android
.\gradlew.bat build lint :engine:test :app:testDebugUnitTest :app:assembleDebug

# Backend
cd backend
npm ci
npm run build
npm test

# Admin Web
cd admin-web
npm ci
npm run build
npm test

# Landing Web
cd landing-web
npm ci
npm run build
npm test
```

Khi chạy Admin Web và Functions Emulator trên hai origin khác nhau, đặt `PAYMENTALERT_ADMIN_WEB_ORIGINS` ở backend thành origin của web dev. Ví dụ `http://127.0.0.1:5173`. Bản web production yêu cầu URL API HTTPS. Build Android với `--offline` bỏ metadata ánh xạ stack trace riêng của Compose để dùng các gói đã có trong cache. Bản build online tạo metadata này.

Xem thêm [PROJECT_STATE.md](PROJECT_STATE.md), [TASK_BOARD.md](TASK_BOARD.md), [BLOCKERS.md](BLOCKERS.md) và [docs/TEST_RESULTS.md](docs/TEST_RESULTS.md).
