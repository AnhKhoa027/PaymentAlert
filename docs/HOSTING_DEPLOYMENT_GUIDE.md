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

Để tạo APK Emulator, dùng một phiên PowerShell riêng. Profile này bỏ qua các tệp Google Services thật và dùng thư mục build `android/app/build/emulator`. Auth Emulator, Firestore Emulator và standalone dùng project `demo-paymentalert-local`.

```powershell
Set-Location android
$env:PAYMENTALERT_AUTH_EMULATOR = 'true'
$env:PAYMENTALERT_FIREBASE_PROJECT_ID = 'demo-paymentalert-local'
$env:PAYMENTALERT_FIREBASE_APP_ID = '1:123456789:android:0123456789abcdef'
$env:PAYMENTALERT_FIREBASE_API_KEY = 'fake-api-key'
$env:PAYMENTALERT_API_BASE_URL = 'http://10.0.2.2:8787'
.\gradlew.bat :app:assembleDebug
```

Build APK dev trong một phiên PowerShell khác theo [README](../README.md). Dùng AVD riêng cho mỗi môi trường để cô lập trạng thái ứng dụng.

## Chọn hosting HTTPS cho development

| Phương án | Tiến trình, giới hạn và chi phí |
| --- | --- |
| Máy chủ dev sẵn có đã được phép dùng | Chạy Node.js 22 hoặc container dưới trình giám sát tiến trình, khởi động lại tự động và chuyển tiếp qua reverse proxy HTTPS. Giới hạn RAM/CPU ở mức phù hợp với máy chủ. API không ngủ khi máy chủ hoạt động. Chi phí biên có thể bằng 0 nếu tài nguyên, tên miền và danh tính runtime đã có. |
| Render Free Web Service | Đóng gói Node.js standalone và có HTTPS quản lý. Dùng chung 750 giờ/tháng mỗi workspace, filesystem tạm, tạm dừng sau 15 phút không có truy cập và có thể mất khoảng một phút để mở lại. API Android đọc mỗi lần tối đa 20 giây, nên phải đo lần gọi đầu sau khi ngủ và xử lý hạn mức băng thông/build trước khi chọn. Cần xác nhận cách cấp ADC ngắn hạn tại runtime và kiểm soát truy cập `/ready` trước khi triển khai. [Render Free](https://render.com/docs/free) |
| Cloud Run trong project hosting riêng đã có billing | Container Node.js nhận HTTPS và dùng danh tính dịch vụ gắn vào runtime. Có thể scale về 0 và gặp cold start. Giới hạn số instance, RAM và CPU theo ngân sách đã duyệt. Tính phí theo mức dùng sau hạn mức miễn phí, gồm chi phí triển khai liên quan. Ràng buộc IAM từ project hosting đến Firebase dev Spark cần được phê duyệt. [Cloud Run tính phí](https://cloud.google.com/run/pricing), [Danh tính Cloud Run](https://cloud.google.com/run/docs/securing/service-identity) |

Ưu tiên máy chủ dev sẵn có nếu chủ dự án có DNS, TLS và ADC phù hợp. Firebase Auth và Firestore trong hạn mức Spark chạy độc lập với nơi đặt Node.js. Giữ `paymentalert-dfcad` ở Spark. Hạ tầng chạy ngoài Google Cloud cần nguồn danh tính máy đã được cấp phép để cấu hình WIF. [Firebase Spark](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans), [Thiết lập WIF](https://cloud.google.com/iam/docs/workload-identity-federation-with-other-providers)

### Chạy trên máy chủ đã được cấp phép

1. Từ `backend/`, chạy `npm ci --no-audit --no-fund`, `npm test`, `npm run build:prod`. Dùng `npm start` với Node.js 22. Với Docker, build bằng `docker build --target runtime -t paymentalert-backend:<revision> .` và lưu digest. Docker context dùng danh sách tệp cho phép.
2. Cấu hình `NODE_ENV=production`, `PAYMENTALERT_ENV=development`, `FIREBASE_PROJECT_ID=paymentalert-dfcad`, `PORT=8080`, `PAYMENTALERT_API_BASE_URL=https://<api-dev>` và `PAYMENTALERT_ADMIN_WEB_ORIGINS=https://<admin-dev>`. Trên máy chủ trực tiếp đặt `HOST=127.0.0.1`. Trong container đặt `HOST=0.0.0.0` và chuyển cổng chỉ về `127.0.0.1:8080` của máy chủ hoặc mạng riêng của proxy. Giữ các biến emulator trống. Dùng `PAYMENTALERT_TRUST_PROXY=false` nếu proxy chưa ghi đè an toàn IP nguồn. Giới hạn lưu lượng ở proxy bằng IP kết nối.
3. Gắn danh tính API với ADC. Kiểm tra startup và gọi `http://127.0.0.1:8080/health` và `/ready` trên máy chủ. Đặt giới hạn probe tại mạng vận hành để bảo vệ hạn mức Firebase. Ví dụ Caddy nhận TLS cho tên miền đã trỏ DNS về máy chủ và dành probe cho loopback.

   ```caddyfile
   api-dev.example.invalid {
       @probes path /health /ready
       respond @probes 404
       reverse_proxy 127.0.0.1:8080
   }
   ```

   Khi Node chạy với `PAYMENTALERT_TRUST_PROXY=false`, các kết nối đi qua Caddy dùng chung hạn mức IP của proxy. Bật `PAYMENTALERT_TRUST_PROXY=true` chỉ khi origin chỉ mở trên loopback hoặc mạng riêng, Caddy là edge duy nhất và tạo `X-Forwarded-For` từ địa chỉ kết nối đã xác minh. [Cách Caddy xử lý header](https://caddyserver.com/docs/caddyfile/directives/reverse_proxy#defaults)

4. Kiểm tra HTTPS đúng hostname/chứng thư, `GET /v1/config`, yêu cầu thiếu token trả 401, CORS đúng origin, rồi chạy luồng Android/Admin Web bằng tài khoản tổng hợp. Dùng thử lần đầu để kiểm quyền ghi thực tế. Khởi động lại riêng API và kiểm tra cùng UID, trial và revision còn nguyên. Ghi thời gian phản hồi cold/warm nếu hosting có chế độ ngủ.
5. Khi rollback, dừng chuyển lưu lượng đến phiên bản lỗi và chuyển lại digest đã kiểm chứng với cùng môi trường. Chạy `/ready`, API tổng hợp và kiểm tra trial lại trước khi mở lưu lượng. Giữ Workload Identity/ADC ngoài image và frontend.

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
