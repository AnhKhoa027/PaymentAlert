# BLOCKERS.md — PaymentAlert

## Pipeline #8

| ID | Kết quả kiểm tra trên `aio/job-8` |
|---|---|
| B01–B06 | Còn chờ bằng chứng ngân hàng, cấu hình Firebase/OAuth dev và Play sandbox, thiết bị thật, ký release và thông tin pháp lý/liên hệ. |
| B07 | Cài sạch hai web báo `ENOTCACHED` cho Vitest 2.1.8. Yêu cầu quyền tải bị hệ thống phê duyệt tự động trả `approval request failed`. Build và test chạy với phụ thuộc cục bộ từ Pipeline #7. |
| B08 | Firebase CLI và SDK Firebase Web không cài được từ cache. Firestore Emulator chạy được. Còn thiếu xác minh Auth, Functions và Pub/Sub qua Emulator Suite. |
| B10 | Gradle dùng bản 8.13 và cache cục bộ trong worktree. Full build/lint còn thiếu `lint-gradle:31.13.2` và bốn artifact `debugAndroidTestCompileClasspath`. Yêu cầu quyền tải bị hệ thống phê duyệt tự động trả `approval request failed`. |
| B11 | API vẫn tiếp nhận yêu cầu xóa ở trạng thái `PENDING`. Còn xử lý yêu cầu phía server, Firebase re-auth thực tế và nghiệm thu luồng xóa. |
| B12 | Quality gate còn thiếu review độc lập. |
| B13 | Hai web preview trả HTTP 200. Trình duyệt UI không khả dụng trong công cụ Computer Use, còn Chrome headless lỗi khởi động tiến trình GPU trong sandbox. Còn kiểm tra responsive và thao tác web trên trình duyệt. |
| B14 | Chưa tạo commit checkpoint. Git bị từ chối tạo `index.lock` ở `D:/PaymentAlert/.git/worktrees/PaymentAlert-job8`, ngoài vùng ghi. Lượt xin quyền ghi nhận `approval request failed`. Thay đổi vẫn nằm trong worktree `aio/job-8`. |

## Pipeline #7

| ID | Phần bị chặn | Bằng chứng và điều kiện tiếp tục |
|---|---|---|
| B07 | Cài sạch Admin Web và Landing Web | `npm ci --offline` báo `ENOTCACHED` cho Vitest 2.1.8. Truy cập npm registry báo `EACCES`, yêu cầu quyền tải trả `approval request failed`. Cả hai web đã build và test đạt với phụ thuộc có sẵn. Còn xác minh cài sạch theo lockfile. |
| B08 | Firebase Emulator đầy đủ | Firebase CLI chưa có bản chạy. `npm exec --offline` báo `ENOTCACHED`. Firestore Emulator độc lập đạt 4/4, có một ca gọi adapter Cloud Functions. Còn tích hợp Auth, Functions và Pub/Sub qua Emulator Suite. |
| B09 | Kiểm tra trên thiết bị | Emulator Android API 36 đã khởi động và chạy APK debug. Còn nghiệm thu OAuth, Billing, mẫu ngân hàng được phép, loa và thiết bị thật theo ma trận. |
| B10 | Android lint và build đầy đủ | `build lint --continue` dừng ở các task lint vì thiếu `com.android.tools.lint:lint-gradle:31.13.2` và bốn artifact từ `debugAndroidTestCompileClasspath` trong cache. Hệ thống phê duyệt tự động trả `approval request failed` khi yêu cầu quyền tải các gói Gradle. |
| B11 | Nghiệm thu gửi yêu cầu xóa từ Android | JVM kiểm tra phản hồi của API bằng kết nối tổng hợp. Luồng xác thực lại Google thật và gửi qua Firebase còn chờ B02/B08. API chỉ xác nhận tiếp nhận. Xử lý xóa phía server là hạng mục triển khai mở. |

| ID | Blocker bên ngoài | Yêu cầu bị ảnh hưởng | Lý do | Hành động cần con người | Phần độc lập đã hoàn thành | Hướng dẫn tiếp tục |
|---|---|---|---|---|---|---|
| B01 | Mẫu thông báo ngân hàng thật (đã ẩn danh, được phép sử dụng) & package/cert ký đã xác minh | FR04, FR05, FR14 | Chính sách nghiêm cấm bịa package name, chứng thư ký và định dạng ngân hàng | Cung cấp mẫu thông báo ẩn danh được phép và xác minh danh tính app cho MB, VCB, TCB, BIDV, VietinBank | Kiến trúc registry, parser contract, kiểm tra danh tính fail-closed, trạng thái `EXPERIMENTAL`, bộ test synthetic | Cập nhật `BankRegistry`, chạy regression tests, chuyển trạng thái từng ngân hàng sang `VERIFIED` |
| B02 | Dự án Firebase thật, `google-services.json`, OAuth Client ID, kích hoạt Blaze (Cloud Functions) | FR02, FR17, Backend deploy | Không có credential production và cần phê duyệt kích hoạt gói trả phí | Tạo Firebase project, bật Auth (Google), Firestore, Cloud Functions (Blaze), cấp cấu hình qua kênh bí mật | Code backend `/v1`, Firestore Security Rules, unit tests, emulator config, `.env.example` | Điền `.env`, chạy Firebase Emulator để kiểm thử tích hợp, sau đó deploy khi được duyệt |
| B03 | Google Play Console, product ID thuê bao, Play Developer API service account, RTDN Pub/Sub, tài khoản license tester | FR17, Billing sandbox | Yêu cầu tài khoản Play Console hợp lệ và phê duyệt thương mại | Tạo app trên Play Console, khai báo `paymentalert_monthly` / `paymentalert_annual`, bật RTDN, cấp service account tối thiểu | Entitlement state machine, verifier interface fail-closed, Google Play Billing 9.2.1 integration scaffold, API `/v1/purchases/verify` & `/v1/rtdn` | Triển khai verifier thật với credentials, test qua Play Billing Lab |
| B04 | Keystore ký bản release Android (`*.jks`) | Release APK/AAB | Tạo/quản lý khóa ký production cần phê duyệt chủ sở hữu | Tạo upload keystore an toàn, cấu hình CI secrets (`ANDROID_KEYSTORE_*`) | Debug APK build, Gradle signing config đọc từ env | Đặt env và chạy `gradlew :app:bundleRelease` |
| B05 | Thiết bị Android thật (Samsung, Xiaomi, OPPO, Vivo...) & emulator online | FR08, FR09, FR19, NFR real-device | Hiện `adb devices` trống; không có máy thật/Bluetooth speaker trong môi trường này | Kết nối thiết bị thật và thực hiện ma trận kiểm thử | Unit tests, JVM pipeline tests, ma trận kiểm thử `REAL_DEVICE_TEST_MATRIX.md` | Thực thi từng kịch bản và ghi nhận kết quả thật |
| B06 | Thông tin pháp nhân, email hỗ trợ thật, tên miền website & rà soát pháp lý Việt Nam / Play Data Safety | Landing, Privacy, Terms, Store listing | Không được bịa thông tin doanh nghiệp hoặc tuyên bố tuân thủ pháp lý khi chưa thẩm định | Cung cấp thông tin liên hệ, tên miền và thuê rà soát pháp lý | Template chính sách bảo mật, điều khoản, hướng dẫn xóa tài khoản, landing web placeholder rõ ràng | Cập nhật biến `VITE_*`, rà soát pháp lý trước khi công bố |
