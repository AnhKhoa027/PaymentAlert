# Vận hành PaymentAlert standalone

## Chạy cục bộ

Cần Node.js 22, JDK 25 và Firebase CLI 15.39.0. Mở hai terminal PowerShell tại thư mục `backend`.

```powershell
npx.cmd firebase-tools@15.39.0 emulators:start --project demo-paymentalert-local --only auth,firestore
```

```powershell
.\scripts\run-local.ps1
```

Mở terminal khác để kiểm tra `Invoke-RestMethod http://127.0.0.1:8787/ready` và chạy test. Cả hai emulator sử dụng cùng project demo.

```powershell
$env:GCLOUD_PROJECT = 'demo-paymentalert-local'
$env:FIREBASE_AUTH_EMULATOR_HOST = '127.0.0.1:9099'
$env:FIRESTORE_EMULATOR_HOST = '127.0.0.1:8080'
npm.cmd test
npm.cmd run test:auth
npm.cmd run test:firestore
```

Docker Compose cung cấp cùng ba địa chỉ loopback. Dữ liệu tổng hợp sống trong Firestore Emulator suốt vòng đời emulator. Có thể khởi động lại riêng API bằng `docker compose restart api`.

```powershell
docker compose up --build -d
docker compose ps
Invoke-RestMethod http://127.0.0.1:8787/ready
```

Để thử xóa tài khoản trên Compose, đặt `$env:PAYMENTALERT_ACCOUNT_DELETION_QUEUE='true'` trước khi tạo API. Chạy job bằng `docker compose --profile deletions run --rm deletion-worker`. Khi chạy trực tiếp, dùng `run-local.ps1 -EnableDeletionQueue`. Trong terminal worker, đặt `PAYMENTALERT_ENV=emulator`, `FIREBASE_PROJECT_ID=demo-paymentalert-local` và hai biến emulator như trên, rồi chạy `npm run worker:deletions`. Worker đọc yêu cầu đã xác thực lại trong Firestore và chạy một lượt.

Để mở Admin Web cục bộ, chạy từ `admin-web` với `VITE_API_BASE_URL=http://127.0.0.1:8787`.

```powershell
npm.cmd ci
$env:VITE_API_BASE_URL = 'http://127.0.0.1:8787'
npm.cmd run dev
```

Để tạo APK Emulator, dùng worktree không chứa `google-services.json`. Auth Emulator, Firestore Emulator và standalone dùng project `demo-paymentalert-local`.

```powershell
Set-Location android
$env:PAYMENTALERT_AUTH_EMULATOR = 'true'
$env:PAYMENTALERT_FIREBASE_PROJECT_ID = 'demo-paymentalert-local'
$env:PAYMENTALERT_FIREBASE_APP_ID = '1:123456789:android:0123456789abcdef'
$env:PAYMENTALERT_FIREBASE_API_KEY = 'fake-api-key'
$env:PAYMENTALERT_API_BASE_URL = 'http://10.0.2.2:8787'
.\gradlew.bat :app:assembleDebug
```

Build APK dev trong phiên PowerShell riêng với các biến Firebase demo bỏ trống. Cấp `android/app/src/debug/google-services.json` đúng package debug, đặt `PAYMENTALERT_API_BASE_URL` thành HTTPS API dev rồi chạy `.\gradlew.bat :app:processDebugGoogleServices :app:signingReport :app:assembleDebug -PpaymentalertRequireGoogleServices=true` từ `android`. Kiểm tra tài nguyên `default_web_client_id` được sinh ra và chạy `apksigner verify --verbose --print-certs` trên APK. Dùng AVD riêng cho mỗi môi trường để cô lập trạng thái ứng dụng.

## Cấu hình và kiểm tra trước khi đưa lên máy chủ dev

Máy chủ Node.js 22 có thể cài bằng `npm ci`, build bằng `npm run build:prod` và chạy `npm start` trong `backend`. Với container, chạy `docker build --target runtime -t paymentalert-backend:dev .` từ `backend`. Đặt biến trong `.env.example` qua hosting và gắn ADC/WIF. Chạy `npm run worker:deletions` ở job riêng. Cho proxy kiểm tra `GET /health` và `GET /ready` trước khi chuyển lưu lượng.

- [ ] Chuẩn bị Firebase project dev, Firestore database và Google provider. Cấp `google-services.json` cho biến thể Android dev qua kênh cấu hình ngoài Git. Đăng ký Android package và SHA-1/SHA-256 của chứng thư dev. Xác nhận OAuth web client ID khớp cấu hình Firebase Auth.
- [ ] Gắn danh tính ADC/WIF riêng cho API và worker. Cấp quyền Firestore ở database dev và quyền Firebase Auth theo thao tác cần thiết. Chạy bộ kiểm thử IAM với đúng danh tính sẽ vận hành. [Tích hợp Firebase](FIREBASE_INTEGRATION.md)
- [ ] Đặt `PAYMENTALERT_ENV=development`, `FIREBASE_PROJECT_ID` dev và `PAYMENTALERT_API_BASE_URL=https://<api-dev>`. Đặt cùng HTTPS URL qua `PAYMENTALERT_API_BASE_URL` khi build Android dev và `VITE_API_BASE_URL` khi build Admin Web. Đặt origin HTTPS của Admin Web trong `PAYMENTALERT_ADMIN_WEB_ORIGINS`. Production dùng profile `production` và danh tính, project, origin riêng.
- [ ] Dùng reverse proxy TLS. Nếu bật `PAYMENTALERT_TRUST_PROXY=true`, chỉ cho proxy cuối kết nối API và ghi đè `X-Forwarded-For` bằng IP đã xác thực. Bảo vệ `/health` và `/ready` bằng mạng vận hành. Áp dụng giới hạn theo IP tại proxy với nhiều replica.
- [ ] Dùng `GET /health` cho liveness và `GET /ready` cho readiness. Readiness đọc Firestore và kiểm tra quyền đọc Firebase Auth. Các probe đồng thời dùng chung một lượt kiểm tra với cache một giây. Khi `SIGTERM` hoặc `SIGINT`, server ngừng nhận kết nối mới và chờ trong `PAYMENTALERT_SHUTDOWN_TIMEOUT_MS`.
- [ ] Lên lịch worker một tiến trình có khóa bên ngoài trên máy chủ, ví dụ mỗi 15 phút. Kiểm tra quyền vô hiệu hóa/xóa Auth và xóa Firestore bằng tài khoản tổng hợp. Bật `PAYMENTALERT_ACCOUNT_DELETION_QUEUE=true` trên API sau khi xác nhận worker chạy và có cảnh báo backlog/lỗi.
- [ ] Chạy E2E Android và trình duyệt Admin Web bằng dữ liệu tổng hợp. Khi hạ vai trò admin, cập nhật custom claim rồi thu hồi phiên. Xác nhận token cũ bị từ chối. Xác nhận log từ proxy, API và worker không chứa header xác thực, body hoặc dữ liệu cá nhân.
- [ ] Gắn tag hoặc digest cho image sau khi test. Lưu cấu hình và digest lần triển khai trước. Việc triển khai dev, thay đổi IAM hay bật dịch vụ có chi phí cần do chủ dự án cấp quyền.

Backend giới hạn kích thước JSON mặc định 64 KiB và 120 yêu cầu/phút/IP theo tiến trình. Deadline HTTP có thể trả `504` khi một transaction đã bắt đầu. Kiểm tra lại trạng thái server khi thử lại thao tác; trial, bootstrap tài khoản, xóa tài khoản và ticket có `Idempotency-Key` có cơ chế xử lý lại. Android retry giới hạn cho GET và PUT trên lỗi tạm thời. Cache quyền offline chịu TTL và hạn quyền trên thiết bị.

## Sao lưu, khôi phục và rollback

- **Trước khi triển khai** Ưu tiên snapshot Firestore dev theo yêu cầu lưu giữ của dự án. Dùng export/backup được quản lý khi chủ dự án đã bật dịch vụ tương ứng và phê duyệt chi phí. Với demo, dùng Firebase Emulator `emulators:export` rồi khởi động lại với `--import` ở thư mục snapshot đã kiểm soát. Mã hóa và giới hạn quyền truy cập snapshot vì chúng chứa dữ liệu tài khoản. [Firestore export/import](https://firebase.google.com/docs/firestore/manage-data/export-import)
- **Khôi phục** Thử trên project cô lập. Kiểm tra số lượng bản ghi, UID, quyền hết hạn/thu hồi, tombstone xóa và audit. Đối soát tombstone và thu hồi phát sinh sau thời điểm sao lưu trước khi nối lại lưu lượng để tránh cấp lại quyền hoặc khôi phục tài khoản đã xóa. Kiểm tra Firebase Auth và Firestore theo cùng mốc.
- **Rollback** Ngừng chuyển lưu lượng sang image lỗi, giữ snapshot để điều tra và chuyển proxy về digest đã xác minh tương thích schema. Dừng worker lỗi và giữ hàng đợi Firestore để phiên bản worker tương thích tiếp tục xử lý. Kiểm tra `/ready`, API tài khoản, trial, RBAC, audit, mã lỗi và log trước khi mở lại lưu lượng.
