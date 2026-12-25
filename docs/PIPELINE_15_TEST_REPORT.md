# PIPELINE_15_TEST_REPORT.md — Báo cáo kiểm thử Pipeline #15

Ngày chạy lại sau QA lần 3: `2026-12-25` · Branch `aio/job-15` (từ `1d93f8d`) · Node `v22.13.0` · Java `25.0.4` cho Firestore Emulator, JDK `21.0.13.1` cho Gradle.

## 1. Kết quả kiểm thử thực tế

| Hạng mục | Lệnh | Kết quả | Chi tiết |
|---|---|---|---|
| Backend production build (`build:prod`) | `cd backend; npm run build:prod` | **PASS** | Biên dịch sạch `dist/src/standalone.js` không cần `tests/` (đồng bộ với `Dockerfile` và `.dockerignore`) |
| Backend build + unit tests | `cd backend; npm test` | **PASS** | `41/41`, `0` fail, `0` skip. Test đỏ tái hiện IAM trả `401` và profile `emulator` thiếu địa chỉ. Sau sửa, lỗi IAM/credentials trả `503 AUTH_SERVICE_UNAVAILABLE` và phiên bị từ chối vẫn trả `401`. |
| Firestore Emulator integration | `cloud-firestore-emulator-v1.22.0.jar` + `node --test tests/firestoreEmulator.integration.mjs` (`demo-paymentalert-p15`) | **PASS** | `9/9`, `0` fail, `0` skip. Gồm Rules, UID isolation, Auth test double trả `401` khi thu hồi, concurrent trial/audit, xóa tài khoản, purchase superseding, Cloud Functions HTTP và dữ liệu standalone qua restart. |
| Admin Web | `npm run build` và `npm test` | **PASS** | Vitest `9/9`. |
| Landing Web | `npm run build` và `npm test` | **PASS** | Vitest `4/4`. |
| Auth + Firestore Emulator integration | `firebase emulators:exec --project demo-paymentalert-p15 --only auth,firestore` với `tests/authEmulator.integration.mjs` | **BỊ CHẶN** | Thiếu Firebase CLI. Tải `firebase-tools` trả `EACCES`; hệ thống phê duyệt tự động từ chối lượt tải có quyền mạng. |
| Android full build, unit tests và lint | `gradle --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process build lint :engine:test :app:testDebugUnitTest :app:assembleDebug --continue` | **BỊ CHẶN** | Gradle 8.13 và JDK 21 khởi động được. Cache thiếu phần khai báo plugin `com.android.application:8.13.2`; hệ thống phê duyệt tự động từ chối lượt chạy tải phụ thuộc. |
| PowerShell local script syntax | `Parser::ParseFile("backend/scripts/run-local.ps1")` | **PASS** | `0` parse errors |

APK debug từ lượt chạy trước còn ở `android/app/build/outputs/apk/debug/app-debug.apk` (`23.911.767` byte). Lượt sửa này không tạo lại APK.

## 2. Các mục đã xác minh tự động

- **Runtime Config**: 4 profile (`local`, `emulator`, `development`, `production`); dùng `demo-*` cho `local`/`emulator`; yêu cầu cả hai endpoint Auth và Firestore trong `emulator`; từ chối `demo-*`, biến emulator và `http://` ở `development`/`production`; từ chối private key thô trong env.
- **Standalone Server (`/health`, `/v1/*`)**:
  - `/health` chuyển trạng thái `503 starting` → `200 ok` → `503 stopping`, không bị throttle.
  - `/v1/config` khớp giữa standalone và Cloud Functions adapter.
  - Auth fail-closed (`401`), UID isolation (`GET /v1/entitlement`), RBAC (`/v1/admin/overview`).
  - `POST /v1/support` hoạt động trên standalone và chặn dữ liệu ngân hàng nhạy cảm/OTP; dữ liệu tồn tại qua restart trên Firestore Emulator.
  - Các API ghi hạn chế (`trial/activate`, `purchases/verify`, `rtdn`, `admin/banks`, `admin/support`, `account/deletion-requests`) trả `503 CAPABILITY_UNAVAILABLE`, `retryable: false` trước mọi tác dụng phụ.
  - Giới hạn body (`413`), rate limit (`429` + `Retry-After`), graceful shutdown và structured safe logger (cắt query string, không lộ token).
- **Event/Scheduler Adapters**: tách rõ `api` (`portable_http`), `playRtdn` (`requires_event_adapter`), `processAccountDeletions` (`requires_scheduler_adapter`) kèm test doubles (`createInMemoryRtdnEventDouble`, `createManualSchedulerDouble`).
- **Android Client**: giữ nguyên `FirebaseSession.kt` (Google Sign-In Pipeline #14), Room Database và cơ chế fail-closed; bổ sung timeout `15s/20s` và retry có giới hạn chỉ cho `GET` idempotent khi cold start/502/503/504; không retry `POST`, `401/403`, `429` hoặc `503 CAPABILITY_UNAVAILABLE` (`retryable: false`).

## 3. Hạng mục chưa nghiệm thu ngoài môi trường hiện tại

1. **Chờ `@you`**: Giữ quy tắc `AGENTS.md` (chỉ Cloud Functions ghi `entitlements`, `trials`, `purchases`, `adminAudit`) hay phê duyệt mở quyền ghi cho standalone runtime trên Spark.
2. **Firebase Auth/Functions/Pub/Sub Emulator CLI**: Môi trường chưa cài `firebase-tools`; đã kiểm thử đầy đủ qua Firestore Emulator JAR độc lập + Auth/RTDN/Scheduler test doubles.
3. **Docker image build**: Máy hiện tại chưa cài Docker CLI (`docker` không có trên PATH) nên chưa chạy `docker build` thực tế.
4. **Hạ tầng ngoài (B01–B06)**: Chưa chạy thử trên `paymentalert-dfcad` thật, IAM tối thiểu thật, Google Play Billing Lab/RTDN thật, keystore release, thiết bị Android thật có giọng Việt ngoại tuyến và nội dung pháp lý chính thức.
5. **Chưa thực hiện**: Không kích hoạt Blaze, không deploy cloud, không đăng ký dịch vụ trả phí, không giao dịch tiền thật.
