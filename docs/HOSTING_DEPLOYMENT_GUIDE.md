# HOSTING_DEPLOYMENT_GUIDE.md — Chuẩn bị triển khai Standalone Backend

Tài liệu này mô tả cách vận hành `backend` dưới dạng tiến trình Node.js 22 độc lập (Docker, VPS, hoặc PaaS tương thích Node.js như Render) mà **không cần nâng cấp Firebase Blaze** trong giai đoạn phát triển.

> [!IMPORTANT]
> Chưa triển khai production hay đăng ký dịch vụ trả phí khi chưa có phê duyệt từ chủ dự án. Theo `AGENTS.md` quy tắc 5, standalone runtime mặc định **chặn** các thao tác ghi vào `entitlements`, `trials`, `purchases`, `adminAudit` và hàng đợi xóa tài khoản (`503 CAPABILITY_UNAVAILABLE`, `retryable: false`).

## 1. Lệnh build và chạy

```bash
cd backend
npm ci
npm run build
npm start
```

Trên Docker Desktop, khởi động Auth và Firestore Emulator trên máy chủ Docker với project `demo-paymentalert-local`. Hai emulator cần lắng nghe trên địa chỉ mà container truy cập được qua `host.docker.internal`, lần lượt ở cổng `9099` và `8080`. Chỉ dùng dữ liệu tổng hợp và giới hạn truy cập emulator trong môi trường phát triển. Chạy các lệnh Docker từ thư mục gốc của repo.

```bash
docker build -t paymentalert-backend:local ./backend
docker run --rm -p 127.0.0.1:8787:8787 \
  -e PAYMENTALERT_ENV=emulator \
  -e FIREBASE_PROJECT_ID=demo-paymentalert-local \
  -e FIREBASE_AUTH_EMULATOR_HOST=host.docker.internal:9099 \
  -e FIRESTORE_EMULATOR_HOST=host.docker.internal:8080 \
  -e HOST=0.0.0.0 \
  -e PORT=8787 \
  paymentalert-backend:local
```

Kiểm tra backend bằng `curl http://127.0.0.1:8787/health`. Profile `emulator` yêu cầu cả hai biến địa chỉ emulator khi khởi động.

## 2. Health check & Graceful shutdown

- `GET /health`:
  - Trả `503` (`status: "starting"` hoặc `"stopping"`) khi khởi động hoặc đang tắt.
  - Trả `200` (`status: "ok"`) kèm `capabilities: { privilegedWrites: false, accountDeletionQueue: false }` khi sẵn sàng.
  - Không bị giới hạn bởi rate limiter.
- Khi nhận `SIGTERM` / `SIGINT`, server chuyển `/health` sang `503`, ngừng nhận kết nối mới, đợi tối đa `PAYMENTALERT_SHUTDOWN_TIMEOUT_MS` để hoàn tất request đang chạy, đóng Firebase Admin app rồi thoát `0`.

## 3. Giới hạn bảo vệ biên

- Body streaming giới hạn kích thước trước khi parse JSON (`PAYMENTALERT_MAX_BODY_BYTES`, mặc định `64 KiB`). Vượt quá trả `413 PAYLOAD_TOO_LARGE`.
- Rate limiter nội bộ đơn tiến trình (`PAYMENTALERT_RATE_LIMIT_MAX` / `PAYMENTALERT_RATE_LIMIT_WINDOW_MS`, mặc định `120 req / 60s` mỗi IP) với giới hạn bộ nhớ (`10.000` khóa). Khi chạy nhiều replica, cần kết hợp rate limit ở CDN/API gateway/reverse proxy.
- `PAYMENTALERT_TRUST_PROXY=true` chỉ bật khi đứng sau proxy tin cậy có ghi đè `X-Forwarded-For`.
- Timeout HTTP: `requestTimeout = PAYMENTALERT_REQUEST_TIMEOUT_MS`, `headersTimeout <= 10s`, `keepAliveTimeout = 5s`.
- Structured JSON logging chỉ xuất allowlist trường an toàn (`ts`, `level`, `event`, `requestId`, `method`, `path` đã cắt query, `status`, `durationMs`, `code`, `errorName`). Không ghi header, token, body, email, purchase token hay stack trace.

## 4. Không dùng local filesystem làm database

- Toàn bộ dữ liệu cloud lưu trên Cloud Firestore.
- Lịch sử thông báo giao dịch và chống trùng trên thiết bị lưu bằng Room Database (Android).
- Raw bank notifications không bao giờ được gửi lên server hay lưu vào Firestore.

## 5. Giới hạn hosting miễn phí & cold start

- Các gói miễn phí (như Render Free) thường tự ngủ (spin down) sau 15 phút không có request và mất **15–50 giây** để khởi động lại (cold start).
- Hệ quả:
  - Request đầu tiên có thể gặp `SocketTimeoutException` hoặc `502`/`503`/`504`.
  - Android client (`EntitlementApiClient`) đã cấu hình timeout `15s connect / 20s read` và retry có giới hạn (tối đa 2 lần) **chỉ cho `GET` idempotent** (không retry `POST`, `401/403`, `429`, hoặc `503 CAPABILITY_UNAVAILABLE`).
  - Xử lý thông báo ngân hàng trên Android **không** gọi backend theo từng giao dịch; thiết bị tiếp tục dùng Room + cache offline có thời hạn và cơ chế fail-closed.
- Gói miễn phí không phù hợp làm kênh nhận Pub/Sub push độ trễ thấp hoặc cron job quan trọng nếu không có lịch chạy ngoài tin cậy.

## 6. Phụ thuộc Cloud Functions không tự động thay thế bởi HTTP server

| Trigger | Loại | Chuyển sang standalone? | Adapter |
|---|---|---|---|
| `api` | `https.onRequest` | Có (đọc + `POST /v1/support`; ghi hạn chế chờ duyệt chính sách) | `backend/src/standalone.ts` |
| `playRtdn` | `pubsub.onMessagePublished` | Không tự động | `createPlayRtdnEventAdapter` (cần Pub/Sub push có OIDC + IAM hoặc Cloud Functions) |
| `processAccountDeletions` | `scheduler.onSchedule` | Không tự động | `createAccountDeletionJobRunner` (cần Cloud Scheduler hoặc cron ngoài có IAM tối thiểu) |

## 7. Xác thực server-side (IAM / ADC)

- **Ưu tiên** Application Default Credentials (ADC) qua Workload Identity Federation (WIF) nếu nền tảng hosting hỗ trợ.
- **Không** commit JSON service account hay đặt private key thô trong biến môi trường (`FIREBASE_PRIVATE_KEY`, `GOOGLE_PRIVATE_KEY`, `*_SERVICE_ACCOUNT_JSON` đều bị `loadRuntimeConfig` từ chối).
- Vì Admin SDK bỏ qua Firestore Security Rules, toàn bộ UID isolation và RBAC được cưỡng chế trong `createApiRouter` ở biên API.
