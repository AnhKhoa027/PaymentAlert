# API_CONFIGURATION.md — Hướng dẫn cấu hình API theo môi trường

## 1. Bốn profile môi trường backend

| Biến môi trường | `local` | `emulator` | `development` | `production` |
|---|---|---|---|---|
| `PAYMENTALERT_ENV` | `local` | `emulator` | `development` | `production` |
| `HOST` (mặc định) | `127.0.0.1` | `127.0.0.1` | `0.0.0.0` | `0.0.0.0` |
| `PORT` | `0..65535` (mặc định `8787`) | `0..65535` (mặc định `8787`) | `1..65535` (mặc định `8080`) | `1..65535` (mặc định `8080`) |
| `FIREBASE_PROJECT_ID` | **Bắt buộc** `demo-*` | **Bắt buộc** `demo-*` | Cấm `demo-*` | Cấm `demo-*` |
| Biến Emulator (`*_EMULATOR_HOST`, `FUNCTIONS_EMULATOR`) | Tùy chọn | Bắt buộc `FIREBASE_AUTH_EMULATOR_HOST` và `FIRESTORE_EMULATOR_HOST` | **Bị từ chối** | **Bị từ chối** |
| `PAYMENTALERT_API_BASE_URL` | `https://` hoặc `http://` loopback | `https://` hoặc `http://` loopback | **Bắt buộc** `https://` | **Bắt buộc** `https://` |
| `PAYMENTALERT_ADMIN_WEB_ORIGINS` | `https://` hoặc `http://localhost` / `127.0.0.1` | `https://` hoặc `http://localhost` / `127.0.0.1` | Chỉ `https://` | Chỉ `https://` |
| Xác thực Firebase Admin | `emulator` (hoặc ADC) | `emulator` | **ADC / WIF** | **ADC / WIF** |

Các biến chứa private key thô (`FIREBASE_PRIVATE_KEY`, `GOOGLE_PRIVATE_KEY`, `*_SERVICE_ACCOUNT_JSON`) luôn bị từ chối khi khởi động.

API trả `503 AUTH_SERVICE_UNAVAILABLE` khi Firebase Auth gặp lỗi quyền IAM, credentials của máy chủ hoặc lỗi dịch vụ. Android có thể dùng cache thuê bao còn hạn theo chính sách offline. API trả `401 INVALID_TOKEN` khi Firebase từ chối phiên đăng nhập.

## 2. Biến tùy chọn bảo vệ biên

- `PAYMENTALERT_RATE_LIMIT_MAX` (mặc định `120`, biên `1..10000`)
- `PAYMENTALERT_RATE_LIMIT_WINDOW_MS` (mặc định `60000`, biên `1000..3600000`)
- `PAYMENTALERT_MAX_BODY_BYTES` (mặc định `65536`, biên `1024..1048576`)
- `PAYMENTALERT_REQUEST_TIMEOUT_MS` (mặc định `15000`, biên `1000..120000`)
- `PAYMENTALERT_SHUTDOWN_TIMEOUT_MS` (mặc định `10000`, biên `1000..60000`)
- `PAYMENTALERT_TRUST_PROXY` (`false` mặc định)
- `PAYMENTALERT_PLAY_PACKAGE` (mặc định `vn.paymentalert.app`)
- `PAYMENTALERT_PLAY_PRODUCT_IDS` (CSV)
- `PAYMENTALERT_RTDN_TOPIC` (mặc định `paymentalert-play-rtdn`)

## 3. Chạy nhanh trên Windows (PowerShell)

```powershell
# Kết nối Firestore/Auth Emulator cục bộ với project demo-* (cổng standalone mặc định 8787, tránh trùng Firestore Emulator 8080)
.\backend\scripts\run-local.ps1 -Mode emulator -ProjectId demo-paymentalert-local -Port 8787
```

## 4. Cấu hình API Base URL trên Android & Admin Web

- **Android (`android/app/build.gradle.kts`)**: đặt biến môi trường `PAYMENTALERT_API_BASE_URL` trước khi build:
  - Emulator Android debug: `http://10.0.2.2:8787` (chỉ được phép ở `BuildConfig.DEBUG`)
  - Development / Production: `https://<api-domain>` (bắt buộc HTTPS, không chứa query/fragment/credentials)
- **Admin Web**: đặt `VITE_API_BASE_URL` trong `.env` (HTTPS ở production).
- Xem hợp đồng endpoint `/v1/*` chi tiết tại [API_SPECIFICATION.md](API_SPECIFICATION.md).
