# Pipeline #17 · Firebase dev và triển khai standalone

Trạng thái `PARTIALLY_COMPLETE_BLOCKED`. Hồ sơ này áp dụng cho Pipeline #16 tại `cd840d8` và bản sửa index của Pipeline #17. Chỉ dùng `paymentalert-dfcad` sau khi chủ dự án xác nhận phạm vi dev và cấp quyền. Các bước dưới đây dùng tài khoản và dữ liệu tổng hợp.

## Chủ dự án chuẩn bị Firebase dev

| Vị trí | Việc cần làm và lý do |
| --- | --- |
| Firebase Console → Project settings → General và Usage and billing | Xác nhận project ID `paymentalert-dfcad`, môi trường dev và gói Spark. Giữ Firestore Standard Native ở database `(default)` để tương thích với cấu hình hiện tại. |
| Firebase Console → Authentication → Sign-in method | Xác nhận Google provider, support email và cấu hình OAuth consent. Nếu app OAuth đang ở chế độ Testing, thêm tài khoản thử trong Google Auth Platform. |
| Android → `:app:signingReport` | Lấy SHA-1 và SHA-256 từ chứng thư ký chính APK sẽ cài. Đăng ký package `vn.paymentalert.app.debug` cho debug và `vn.paymentalert.app` cho release nếu dùng cả hai. Đối với bản qua Play, lấy fingerprint của app-signing certificate trong Play Console. |
| Firebase Console → Project settings → Your apps → Android | Thêm hai fingerprint vào đúng Android app, rồi tải lại `google-services.json`. Đặt bản debug ở `android/app/src/debug/google-services.json` và bản release ở `android/app/src/release/google-services.json`. Tệp được đọc tại máy build qua kênh riêng. Cấu hình cục bộ đã kiểm tra chỉ có client `vn.paymentalert.app`, một Android OAuth client và một Web OAuth client. Fingerprint cục bộ của debug keystore có cả SHA-1 và SHA-256. Chưa đối chiếu được Console. |
| Google Cloud Console → Google Auth Platform → Clients | Xác nhận Android OAuth client dùng đúng cặp package/SHA-1. Đối chiếu Web OAuth client ID của cùng project với resource `default_web_client_id` do Gradle sinh hoặc `PAYMENTALERT_GOOGLE_WEB_CLIENT_ID` nếu dùng cấu hình môi trường. Android Credential Manager dùng Web client ID để yêu cầu Google ID token. |
| Firebase Console → Firestore Database → Rules và Indexes | Đối chiếu Rules với `backend/firestore/firestore.rules`. Composite index của repo là `support(status ASC, createdAtMs DESC)`. `adminAudit.createdAtMs` dùng cấu hình single-field mặc định. So sánh index hiện có trước khi thay đổi. |
| Google Cloud Console → IAM và danh tính của hosting | Dùng ADC từ danh tính gắn với máy chủ hoặc cấu hình Workload Identity Federation với token ngắn hạn. Gắn danh tính API và worker riêng, giới hạn ở project dev. Cấp quyền kiểm tra Console cho người nghiệm thu riêng với quyền runtime. |

Tham khảo [Google Sign-In trên Android](https://firebase.google.com/docs/auth/android/google-signin), [Firebase Admin SDK](https://firebase.google.com/docs/admin/setup), [Workload Identity Federation](https://docs.cloud.google.com/iam/docs/workload-identity-federation) và [Firestore Indexes](https://firebase.google.com/docs/firestore/query-data/index-overview).

### Phạm vi quyền runtime

- API cần `firebaseauth.users.get` để kiểm tra thu hồi ID token và readiness. Bắt đầu với Firestore `datastore.entities.get`, `datastore.entities.list`, `datastore.entities.create`, `datastore.entities.update` và `datastore.databases.get` cho đọc, ghi và giao dịch. Đối chiếu thao tác thực tế bằng đúng danh tính runtime. Quyền tạo index và sửa IAM thuộc danh tính triển khai.
- Worker cần `firebaseauth.users.update` và `firebaseauth.users.delete`. Cấp cùng nhóm quyền Firestore của API và thêm `datastore.entities.delete` để đọc hàng đợi, xóa dữ liệu và cập nhật trạng thái. Giữ một worker mỗi lần chạy và kiểm thử việc xóa trên tài khoản tổng hợp. Firestore Admin SDK dùng IAM. Firestore Rules áp dụng cho client còn API kiểm tra UID và vai trò cho từng thao tác.
- Cấp tài khoản user, admin thử và một UID thử thứ hai để kiểm tra cách ly. Chủ dự án đặt custom claim `role` cho admin, dùng quyền phù hợp với từng thao tác. Sau khi thu quyền, thu hồi phiên và xác nhận token cũ bị từ chối. Giữ cấu hình ADC/WIF ngoài Git và các gói client. Dùng kênh quản lý cấu hình của môi trường cho danh tính ngắn hạn.

Tham khảo [quyền IAM của Firestore](https://docs.cloud.google.com/firestore/native/docs/security/iam) và [quản lý phiên Firebase](https://firebase.google.com/docs/auth/admin/manage-sessions).

Chủ dự án có thể đối chiếu metadata với Firebase CLI từ `backend` sau khi xác nhận dự án. Lệnh cuối cần phê duyệt thay đổi Rules và indexes trên dev. Dừng nếu CLI đề xuất xóa index ngoài phạm vi bản này. [Firebase CLI](https://firebase.google.com/docs/cli#deploy_to_a_firebase_project)

```powershell
$project = 'paymentalert-dfcad'
firebase.cmd firestore:databases:get '(default)' --project $project
firebase.cmd firestore:indexes --project $project
firebase.cmd deploy --only firestore --project $project
```

## Chạy local và đưa API lên máy dev

1. Dùng Node.js 22. Tại `backend`, khởi động Auth và Firestore Emulator rồi chạy `scripts/run-local.ps1` theo [hướng dẫn vận hành](HOSTING_DEPLOYMENT_GUIDE.md). Script cấu hình project `demo-*` và cổng API `8787`.
2. Trên hosting Node.js hoặc Docker đã được cấp quyền, dùng build command `npm ci && npm run build:prod` và start command `npm start`. Với Docker, chạy `docker build --target runtime -t paymentalert-api:dev .` tại `backend`. Cài restart policy theo hệ thống vận hành hiện có. Firestore giữ dữ liệu khi API khởi động lại.
3. Truyền các biến dưới đây qua môi trường của tiến trình. Bỏ toàn bộ `*_EMULATOR_HOST` và `FUNCTIONS_EMULATOR`. Cung cấp ADC/WIF theo hạ tầng. Chỉ bật `PAYMENTALERT_ACCOUNT_DELETION_QUEUE=true` sau khi worker và quyền xóa đã được kiểm tra. Có thể cấu hình worker riêng bằng `npm run worker:deletions` trên nguồn Pipeline #16 đã được duyệt.

   ```dotenv
   NODE_ENV=production
   PAYMENTALERT_ENV=development
   FIREBASE_PROJECT_ID=paymentalert-dfcad
   HOST=127.0.0.1
   PORT=8080
   PAYMENTALERT_API_BASE_URL=https://api-dev.example.invalid
   PAYMENTALERT_ADMIN_WEB_ORIGINS=https://admin-dev.example.invalid
   PAYMENTALERT_TRUST_PROXY=false
   PAYMENTALERT_REQUEST_TIMEOUT_MS=15000
   PAYMENTALERT_SHUTDOWN_TIMEOUT_MS=10000
   ```

4. Dùng reverse proxy HTTPS. Nếu API và proxy cùng chạy trực tiếp trên một máy, bind API vào loopback. Nếu chỉ API chạy trong Docker, dùng `HOST=0.0.0.0` trong container và ánh xạ `127.0.0.1:8080:8080` trên máy proxy. Nếu hai container dùng chung mạng Docker riêng, giữ cổng API trong mạng riêng. Kiểm tra ACL chặn truy cập API trực tiếp. Giữ đường truyền proxy tới API trong mạng tin cậy hoặc dùng HTTPS tới điểm terminates TLS ở phía API. Áp rate limit theo IP, deadline và giới hạn body tại proxy. Chỉ bật `PAYMENTALERT_TRUST_PROXY=true` khi proxy là đường vào duy nhất và ghi đè `X-Forwarded-For` theo kết nối đã xác thực. Deadline HTTP của Node có thể kết thúc sau khi giao dịch Firestore đã bắt đầu. Khi nhận lỗi tạm thời lúc ghi, kiểm tra trạng thái và dùng lại idempotency key ở các thao tác hỗ trợ.
5. Chặn `/health` và `/ready` tại proxy công khai và xác minh từ bên ngoài. Probe `/health` cho liveness và `/ready` cho readiness qua mạng vận hành. Một replica probe `/ready` mỗi 30 giây sẽ thực hiện khoảng 2.880 lượt probe mỗi ngày. Theo dõi thêm lượt đọc từ màn quản trị và worker. Chỉ đưa lưu lượng vào khi HTTPS, CORS, 401/403, xử lý quá hạn và phục hồi sau restart đều đạt.

## Kết nối ứng dụng và nghiệm thu

- Android đặt `PAYMENTALERT_API_BASE_URL` thành HTTPS dev và `PAYMENTALERT_AUTH_EMULATOR=false`. Từ `android`, chạy `./gradlew.bat :app:assembleDebug -PpaymentalertRequireGoogleServices=true`. Xác nhận package và SHA chứng thư của APK build mới trước khi cài. Dùng cùng URL HTTPS cho bản release dev. Android dùng Firebase Auth để khôi phục phiên và gửi Firebase ID token cho API.
- Admin Web build với `VITE_API_BASE_URL` là HTTPS dev và origin trùng allowlist. Luồng hiện tại nhận Firebase ID token thủ công. Nghiệm thu đăng nhập Google trên trình duyệt và quản lý theo từng tài khoản còn mở. Các luồng overview, ticket, vai trò và audit có thể kiểm tra ở biên API bằng tài khoản thử. Giữ ID token ngoài log và ảnh chụp.
- Landing Web build static. Đặt `VITE_SUPPORT_EMAIL` và `VITE_PLAY_STORE_URL` theo giá trị chủ dự án duyệt. Site dùng liên kết công khai và nội dung hướng dẫn xóa tài khoản. API ghi dữ liệu chỉ dành cho client có phiên xác thực.

| Kịch bản E2E dev | Bằng chứng cần ghi |
| --- | --- |
| Cài APK, đăng nhập bằng Google, bootstrap tài khoản và kích hoạt trial | Package, dấu vân tay chứng thư, commit, kết quả xác minh Firebase ID token, mã trạng thái API, UID tổng hợp và hạn trial đúng 7 ngày. |
| Đăng xuất, đăng nhập lại, thử mất mạng và khởi động lại API | Hạn trial giữ nguyên. Sau restart, dữ liệu tài khoản và ticket còn trong Firestore. Thử cache còn hạn, cache hết hạn, thu hồi quyền và TTS khi điều kiện bị hủy. |
| Quản trị và hỗ trợ | User nhận `403` ở admin route. Thử thao tác bằng từng vai trò phù hợp. Một lần cập nhật ticket tạo một bản ghi audit. Kiểm tra UID thứ hai không đọc hoặc sửa được dữ liệu của UID thứ nhất. |
| Xóa tài khoản thử | Xác thực lại, gửi yêu cầu, kiểm tra hàng đợi và worker. Xác nhận UID mục tiêu mất phiên và dữ liệu thuộc phạm vi xóa, tài khoản đối chứng giữ dữ liệu, nhật ký đáp ứng chính sách lưu giữ. |

## Theo dõi, sao lưu và rollback

- Bắt đầu trên hạ tầng sẵn có với một replica API, 1 vCPU và 512 MiB RAM để đo tải dev. Đây là ước tính cho nhóm thử nhỏ. Theo dõi RSS, CPU, p95, số `429`, `503`, `504`, restart, backlog xóa và Firestore Usage trước khi đổi cấu hình. Ghi mã yêu cầu và mã lỗi. Loại khỏi log header xác thực, request body và thông tin ngân hàng.
- Spark có một database miễn phí mỗi project. Dùng project dev tổng hợp với hạn mức 50.000 lượt đọc, 20.000 lượt ghi và 20.000 lượt xóa mỗi ngày. Sao lưu/khôi phục được quản lý cần billing. Với Spark, giữ fixture và script tái tạo dữ liệu tổng hợp đã duyệt. Tạo và thử phục hồi snapshot Emulator cục bộ khi cần kiểm tra quy trình. [Hạn mức Firestore](https://firebase.google.com/docs/firestore/quotas#free_quota)
- Lưu image digest, cấu hình không bí mật và phiên bản Rules của lần triển khai đã duyệt. Khi rollback, chuyển proxy về image tương thích dữ liệu hiện tại, dừng worker lỗi, giữ hàng đợi trong Firestore và chạy lại `/ready`, trial, RBAC và audit. Nếu cần rollback Rules, rà soát Rules cũ trước khi áp lại để tránh tái mở quyền đã thu hồi.

Xem [bằng chứng kiểm thử](TEST_RESULTS.md) và [các điều kiện còn mở](../BLOCKERS.md).
