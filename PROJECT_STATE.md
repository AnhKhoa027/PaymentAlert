# PROJECT_STATE.md — PaymentAlert

## Pipeline #37

`OWNER_ACTION_REQUIRED` · Baseline cục bộ `520c5ab69a53feb4607182700b6bbc002804ad82`. Android nhận VND phân nhóm bằng khoảng trắng và chặn thêm thông báo hoàn tiền, phí, thất bại hoặc đang xử lý. Giọng đọc yêu cầu audio focus. Chẩn đoán phân biệt nguồn chưa xác minh với nguồn chưa bật. Registry có 5 nguồn EXPERIMENTAL, 7 DISABLED. B01–B03 còn mở. [Kết quả](docs/TEST_RESULTS.md#pipeline-37) · [Checklist](docs/OWNER_ACTION_CHECKLIST.md#pipeline-37)

## Pipeline #36

OWNER_ACTION_REQUIRED · Dev LAN APK đã build và xác minh package Debug, project paymentalert-dfcad, endpoint https://192.168.1.203:8443 và signer #34. HTTPS host và Firebase readiness đã đạt theo chủ dự án và probe agent. Bàn giao trên D tại build/pipeline36/handoff/. B02 mở để nghiệm thu Google Sign-In, kết nối Android, phiên Firebase và đồng bộ UID/trial qua Firestore/Admin live. B01 và B03 giữ nguyên. [Kết quả](docs/TEST_RESULTS.md#pipeline-36) · [Checklist](docs/OWNER_ACTION_CHECKLIST.md#pipeline-36)

## Pipeline #35

`PARTIALLY_COMPLETE_BLOCKED` · `OWNER_ACTION_REQUIRED`. Baseline cục bộ `af44ac4f670cfdf629119fcb896370580818cd13` có đủ 9 Markdown của #34. Mã chạy và lockfile khớp #32. Backend build đạt, 67/67 test, `/health` 200 trên loopback và `/ready` 503. Admin Web và Landing Web build đạt, lần lượt 16/16 và 6/6 test. ADC/Auth gặp `EACCES`, Firestore hết thời gian chờ và Caddy báo `Access is denied`. B01–B03 đều mở. Bàn giao ở `build/pipeline35/handoff/` trên D. [Kết quả](docs/TEST_RESULTS.md#pipeline-35) · [Checklist](docs/OWNER_ACTION_CHECKLIST.md#pipeline-35)

## Pipeline #34

`PARTIALLY_COMPLETE_BLOCKED` · `OWNER_ACTION_REQUIRED`. Firebase Debug preflight và APK Firebase-only đạt. APK dùng đúng signer #32 và có `default_web_client_id` từ cấu hình ổn định trên D. Hồ sơ bàn giao tại `build/pipeline34/handoff/` trên D do đường dẫn bàn giao chỉ định bị từ chối quyền ghi. Audit advisory, xác minh PR #27 từ xa và nghiệm thu trên thiết bị/HTTPS còn mở. B01–B03 tiếp tục mở. [Kết quả kiểm thử](docs/TEST_RESULTS.md#pipeline-34) · [Checklist nghiệm thu](docs/OWNER_ACTION_CHECKLIST.md)

## Pipeline #33

`OWNER_ACTION_REQUIRED` · Gate bắt buộc còn thiếu bằng chứng, trạng thái kỹ thuật `PARTIALLY_COMPLETE_BLOCKED`. Mã chạy v1.0 khớp #32 và 13/13 checksum bàn giao đạt. Hồi quy JVM phạm vi quyền và TTS đạt 23/23. Cấu hình Firebase Debug, audit advisory, E2E thiết bị và review bàn giao còn mở. B01–B03 chờ nghiệm thu được phê duyệt. [Nghiệm thu #33](docs/PIPELINE_33_ACCEPTANCE.md) · [Việc chủ dự án cần làm](docs/OWNER_ACTION_CHECKLIST.md)

## Pipeline #31

`PARTIALLY_COMPLETE_BLOCKED`. Build và unit hai Web chạy trên Node 24. Đã nâng toolchain Web, giảm warning lint Android và kiểm chứng Auth/Firestore trên Emulator. [Nghiệm thu #31](docs/PIPELINE_31_ACCEPTANCE.md). B01–B03 tiếp tục mở.

## Pipeline #30

`PARTIALLY_COMPLETE_BLOCKED`. Pipeline #30 tiếp tục từ `692c12c8cdabe55f16dbbe4349b75016959c0ec1`. Bộ lọc tài khoản, audit và trang 404 đã được triển khai. Android Auth Emulator đã đăng nhập và cấp quyền dùng thử 7 ngày qua Backend và Firestore trên AVD. B01–B03 còn mở. [Hồ sơ nghiệm thu](docs/PIPELINE_30_ACCEPTANCE.md)

## Pipeline #29 · Admin Web và Landing Web

**`PARTIALLY_COMPLETE_BLOCKED`**. Portal quản trị dùng Firebase Auth và API đã kiểm quyền, có tài khoản và thuê bao, nguồn ngân hàng, ticket, audit, theo dõi xóa và cấu hình vận hành. Landing dùng thương hiệu Payment Alert, cấu hình công khai và luồng tự yêu cầu xóa bằng Google. Baseline cục bộ `4a9a3ff` chứa đủ 37 tệp #28. Kiểm chứng remote PR #22 và gate Android còn mở. [Kết quả kiểm thử](docs/TEST_RESULTS.md) · [Kiến trúc Admin](docs/ADMIN_PORTAL_ARCHITECTURE.md) · [Hướng dẫn Landing](docs/LANDING_WEB_GUIDE.md)

## Pipeline #28 · Trial và Payment Alert Plus

**`PARTIALLY_COMPLETE_BLOCKED`**. Backend giữ trial 7 ngày theo UID, khóa token thu hồi và đồng bộ RTDN theo trạng thái Play đã xác minh. Android gắn callback Billing với phiên. Admin hiển thị metadata và 10 revision gần nhất được ghi kể từ Pipeline #28 cho mỗi UID tổng hợp được phép. B03 chờ nghiệm thu Play sandbox. [Kết quả test](docs/TEST_RESULTS.md) · [Kiến trúc](docs/SUBSCRIPTION_ARCHITECTURE.md)

## Pipeline #27 · Notification Engine

**`IMPLEMENTATION_COMPLETE_EXTERNAL_VALIDATION_REQUIRED`**. Android build/lint, các bộ test JVM, ba ca instrumentation và hồi quy backend/Firestore Emulator đạt. Nghiệm thu nguồn và thiết bị thật còn mở.

- Nhánh `aio/job-27`, baseline `05335dc`. Listener xác minh nguồn và quyền trước khi mở nội dung. Room ghi chống trùng theo UID, gán ca tại lúc ghi. TTS và Motion kiểm lại phiên trước khi sử dụng sự kiện.
- Room v2 bảo toàn hàng v1 chưa xác định chủ sở hữu. Lịch sử, ca và trạng thái tạm dừng mới gắn với UID.
- B01 ngân hàng và B02 Firebase development theo dõi riêng. [Kết quả kiểm thử](docs/TEST_RESULTS.md) · [Ma trận nguồn](docs/BANK_VERIFICATION_MATRIX.md)

## Pipeline #25 · Backend development

- `PARTIALLY_COMPLETE_BLOCKED` trên `aio/job-26`. Baseline `19b0560828672f81a809ecb45388267510ac15e1` chứa cây Android và hồ sơ Counter Motion Final của `6d110fe`. Đã đối chiếu APK Motion Fix trong kho bàn giao #24. PR #19 và `main` từ xa chờ đối chiếu khi GitHub truy cập được.
- Dev LAN lấy địa chỉ từ giao diện do người vận hành chọn. Probe HTTPS, API URL Android và cấu hình TLS Debug dùng cùng địa chỉ. Android lấy ngày bắt đầu trial từ bản ghi do backend trả về, cùng hạn từ entitlement, trong ticket Dùng thử và thẻ Tài khoản.
- B02 còn chờ Caddy, ADC/IAM, Google Sign-In trên điện thoại và phiên Admin Web development. Chưa bàn giao `PaymentAlert-P25-Dev.apk`. [Kết quả kiểm thử](docs/TEST_RESULTS.md) · [Hướng dẫn Dev LAN](docs/PIPELINE_21_DEV_LAN.md)

## Pipeline #23 · Emerald Studio V2

- `PARTIALLY_COMPLETE_BLOCKED` trên `aio/job-23`, baseline `c76e29d`. Đã cập nhật Android Compose, theme sáng/tối, logo PA, splash và ảnh ngân hàng cục bộ.
- Chưa có APK mới hoặc nghiệm thu hình ảnh. [Nghiệm thu UI](docs/PIPELINE_23_UI_ACCEPTANCE.md)

## Pipeline #20 · Firebase development

- `COMPLETED_AND_VERIFIED` · Cây mã nguồn `main` cục bộ tại `a4d8490` trùng cây `ed62cab` trong bundle #19, bao gồm 40 tệp thay đổi trên nền Pipeline #18. Chi tiết kiểm thử và APK ở [TEST_RESULTS.md](docs/TEST_RESULTS.md).
- `LOCAL_PASS` · Phục hồi JSON Debug của `paymentalert-dfcad` và kiểm tra OAuth/chứng thư khi build. Backend standalone, Auth/Firestore Emulator và test web là bằng chứng cục bộ. Admin Web dùng Firebase Auth qua API và có danh sách các UID tổng hợp được cấp quyền xem.
- `EXTERNAL_BLOCKED` · B02 chờ URL HTTPS dev và danh tính runtime. Google Sign-In trên thiết bị, Firebase Auth/Firestore dev, trial live và Admin Web live chờ nghiệm thu bằng tài khoản thử. [BLOCKERS.md](BLOCKERS.md)

## Pipeline #18 · nghiệm thu cục bộ

QA lượt 2 đã đóng lỗi replay ticket và callback lặp khi chọn tài khoản Emulator. Cây `e7e9704` chứa cả hai ref #16/#17 cục bộ và đã được đối chiếu với worktree, gồm ba tệp Git chưa theo dõi. Quality Gate còn BLOCKED. APK Emulator dùng `vn.paymentalert.app.debug` và standalone Node.js tại `http://10.0.2.2:8787`. Bản Firebase development chờ cấu hình đúng package và HTTPS. [Kết quả #18](docs/TEST_RESULTS.md#pipeline-18--nghiệm-thu-cục-bộ)

## Pipeline #16 · `aio/job-16` từ `7f5b7ee`

- Node.js standalone thực hiện nghiệp vụ tài khoản, trial, quyền thuê bao, metadata ngân hàng, ticket và audit trên Firestore. Worker xóa tài khoản dùng chung với Functions adapter. Quy tắc Firestore client giữ nguyên.
- Android khởi tạo và đồng bộ tài khoản theo UID đã xác thực. Luồng cache quyền và dừng TTS tiếp tục kiểm tra UID, thế hệ đăng nhập và revision.
- Quality Gate **chưa đạt**. Xem [kết quả kiểm thử](docs/TEST_RESULTS.md), [blocker](BLOCKERS.md) và [hướng dẫn máy chủ dev](docs/HOSTING_DEPLOYMENT_GUIDE.md).

## Pipeline #12 · `aio/job-12`

- Trạng thái nghiệm thu `PARTIALLY_COMPLETE_BLOCKED`.
- Android có bộ nhận diện PaymentAlert, Welcome với Google Sign-In, thiết lập tiếp tục theo tài khoản, chẩn đoán quyền và TTS, Cài đặt theo nhóm, thẻ Pro và giá theo gói Google Play. Trang chủ dùng cùng tiêu chí xác minh ứng dụng ngân hàng như Chẩn đoán.
- Nghiệm thu Google OAuth, license tester Google Play và thiết bị thật phụ thuộc môi trường được cấp phép. Xem [hướng dẫn nghiệm thu](docs/PIPELINE_12_ACCEPTANCE.md) và [báo cáo kiểm thử](docs/TEST_RESULTS.md).

## Pipeline #11 · `aio/job-11`

- Mốc bàn giao `bc87987d94b9ca6550fc51f1f2613c5d5a794bd5`. Tiếp tục từ worktree có bản sửa đang thực hiện và log Pipeline #11.
- Backend cập nhật revision thuê bao trong giao dịch Firestore. Android chặn phản hồi khác phiên và giữ quyền offline theo giờ máy chủ, đồng hồ đơn điệu và cùng lần khởi động thiết bị. TTS dừng lượt đang đọc, xóa hàng đợi và bỏ callback cũ khi điều kiện sử dụng bị thu hồi.
- Trạng thái `PARTIALLY_COMPLETE_BLOCKED`. Xem [kết quả kiểm thử](docs/TEST_RESULTS.md), [nghiệm thu](docs/ALPHA_ACCEPTANCE.md) và [blocker](BLOCKERS.md).

## Pipeline #10 · `aio/job-10`

- Mốc nghiệm thu `66f47d7d7cd44e2deeb9b0ea073cef7927dbe955`. Cây Git trùng `origin/aio/job-9` và đã chứa mã tác vụ xóa tài khoản cùng các tệp build. Không có thay đổi mã sản phẩm trong Pipeline #10.
- Trạng thái `PARTIALLY_COMPLETE_BLOCKED`. Android JVM 60/60, Node 23/23, Firestore Emulator 8/8 và APK debug đã chạy trên AVD API 36. Cả năm ngân hàng giữ `EXPERIMENTAL`.
- Full build/lint Android, hai web và Firebase Emulator Suite còn chặn bởi môi trường. Review độc lập ghi nhận rủi ro cache thuê bao áp dụng phản hồi cũ và lượt TTS đang phát có thể tiếp tục sau khi tắt đồng ý.
- Xem [kết quả theo lệnh](docs/TEST_RESULTS.md), [nghiệm thu theo luồng](docs/ALPHA_ACCEPTANCE.md) và [blocker](BLOCKERS.md).

## Pipeline #9 · `aio/job-9`

- Bắt đầu từ `5f21cf2`, cùng commit với `main` sau Pipeline #8. Trạng thái `PARTIALLY_COMPLETE_BLOCKED`.
- API chỉ lưu nhãn hỗ trợ và mã lý do audit có sẵn. Phản hồi quản trị lọc nội dung tự do từ dữ liệu cũ. Admin Web lấy vai trò từ server và chặn phản hồi đến sau khi phiên kết thúc.
- Tác vụ Firebase xử lý xóa tài khoản theo lịch. Yêu cầu đã nhận chặn đọc và ghi dữ liệu tài khoản, các ca lỗi giữa chừng được thử lại. Tác vụ giữ dấu trạng thái tối thiểu và giữ nhật ký quản trị theo mô hình audit hiện hành.
- Backend tổng hợp quyền thuê bao, loại gói Play đã bị thay thế và thử lại khi xác nhận Play lỗi. Android chống ghi đè cache theo mốc server và xóa cache khi phiên bị từ chối hoặc yêu cầu xóa được tiếp nhận.
- Android giới hạn giọng đọc ở tiếng Việt ngoại tuyến đã cài, sửa điều hướng ở cỡ chữ lớn và che số tiền trên kết quả đối soát khi bật riêng tư. Cả năm ngân hàng vẫn `EXPERIMENTAL`.
- Xem [kết quả build và test](docs/TEST_RESULTS.md), [review bảo mật](docs/SECURITY_REVIEW_ALPHA.md), [checklist nghiệm thu](docs/ALPHA_ACCEPTANCE.md) và [blocker](BLOCKERS.md). Các kết quả Alpha không xác nhận sẵn sàng phát hành.

## Pipeline #8 · `aio/job-8`

- Bắt đầu từ `86dd6eb` sau khi Pipeline #7 merge, với worktree sạch. Trạng thái `PARTIALLY_COMPLETE_BLOCKED`.
- Android gửi yêu cầu hỗ trợ theo chủ đề chọn sẵn. Backend và Admin Web cập nhật trạng thái ticket có phân quyền và audit nguyên tử. API quản lý ngân hàng chặn yêu cầu chuyển sang `VERIFIED` khi chưa có quy trình xác minh bằng chứng.
- Android có màn hình chọn, hiển thị và xóa ảnh QR trong bộ nhớ riêng của ứng dụng. Đối soát giữ số tiền khi Activity được tạo lại và báo lỗi khi dữ liệu nhập không phải số nguyên VND dương.
- Notification Engine từ chối điểm tin cậy ngoài khoảng hợp lệ, kể cả `NaN`. Bộ kiểm thử mô phỏng kết nối lại, dựng lại pipeline với cùng kho chống trùng và nhận hai thông báo riêng có cùng số tiền.
- Landing có liên kết trực tiếp đến các trang pháp lý và hướng dẫn yêu cầu xóa. Chỉ hiển thị liên kết liên hệ hoặc tải khi cấu hình hợp lệ.
- Backend 18/18, Firestore Emulator 5/5, Admin Web 7/7, Landing Web 4/4, Android engine 34/34 và app debug 11/11. APK debug đã tạo lại. Full build và lint Android vẫn lỗi do thiếu phụ thuộc offline. Xem [kết quả kiểm thử](docs/TEST_RESULTS.md) và [blocker](BLOCKERS.md).
- Lượt tích hợp cuối xác nhận thêm App Release 11/11 và backend build/test từ bản cài sạch. Admin Web xác nhận quyền hỗ trợ với API trước khi mở tab ticket nếu tổng quan trả `403`. Nghiệm thu đăng nhập thực tế còn chờ cấu hình Firebase dev.

## Pipeline #7 · checkpoint trên `aio/job-7`

- Lượt kiểm tra ghép nối trên `6ed028e`: backend cài sạch và build đạt, 16/16 test Node và 4/4 test Firestore Emulator. Gradle chạy lại toàn bộ 51 tác vụ của nhánh debug, đạt 32/32 test engine và 7/7 test app, tạo APK mới. Hai web build production và đạt Vitest (Admin 6/6, Landing 2/2) với phụ thuộc cục bộ có sẵn. Lượt chạy vẫn còn B07, B08 và B10. Chi tiết ở `docs/TEST_RESULTS.md`.
- Trạng thái `PARTIALLY_COMPLETE_BLOCKED`. Mốc Git `6ed028e`. Worktree đã có thay đổi backend khi nhận bàn giao.
- Backend Node 22.13.0: `npm ci --offline --no-audit --no-fund` cài 208 gói, `npm run build` thành công và `npm test` đạt 16/16. Đầu ra `backend/dist/src/firebaseFunctions.js` nạp được và export `api`, `playRtdn`. Log lượt cuối nằm trong `backend/pipeline7-backend-build.log`, `backend/pipeline7-backend-test.log` và `backend/pipeline7-firestore-test.log`.
- Preflight Admin Web trả 404 trước khi sửa. Kiểm thử hiện xác nhận origin cấu hình được phép và RBAC vẫn chạy ở request thật. Cấu hình danh sách origin bằng `PAYMENTALERT_ADMIN_WEB_ORIGINS`, phân cách bằng dấu phẩy. Yêu cầu xóa tài khoản từ chối mốc xác thực không hợp lệ, mốc trong tương lai hoặc quá hạn. Phản hồi `202/PENDING` xác nhận đã tiếp nhận.
- Trial, cập nhật thuê bao và cập nhật cấu hình ngân hàng dùng giao dịch Firestore. Test hồi quy xác nhận cấu hình không đổi khi audit thất bại và sự kiện RTDN cũ không ghi đè sự kiện mới.
- Firestore Emulator v1.22.0 chạy trên loopback với project `demo-paymentalert-recovery`. `npm run test:firestore` đạt 4/4, gồm 2 test Rules, 1 test tranh chấp khi kích hoạt trial và 1 test entry point Cloud Functions đọc cấu hình từ Firestore Emulator.
- Android dùng Gradle 8.13, Microsoft JDK 21.0.13.1 và SDK 36. Test engine 32/32 và test app debug 7/7 đạt. APK `android/app/build/outputs/apk/debug/app-debug.apk` đã tạo lại và cài trên emulator API 36. Gradle đầy đủ và lint bị chặn ở B10.
- Android đã nối yêu cầu xóa tài khoản với xác thực lại cùng UID. Unit test API xác nhận `202/PENDING` được nhận và phản hồi sai bị từ chối. Còn nghiệm thu với Firebase Auth Emulator hoặc OAuth dev được phép và triển khai quy trình xử lý xóa ở backend.
- Admin Web và Landing Web đều dừng khi cài sạch bản khóa Vitest 2.1.8. Cả lệnh build lẫn test của hai web thoát mã 1 do thiếu công cụ cục bộ. Các số liệu Pipeline #6 bên dưới chỉ dùng để tham khảo.

- **Cập nhật**: 2026-12-19
- **Nhánh Git**: `aio/job-6`
- **Trạng thái tổng thể**: `PARTIALLY_COMPLETE_BLOCKED`. Các tích hợp Google/Firebase, Play Billing và kiểm thử với mẫu ngân hàng và thiết bị thật được ghi nhận tại `BLOCKERS.md`.
- **Kiểm chứng sau khi sửa lỗi Pipeline #6**: Assertion kiểm tra kho rỗng chạy ngay sau các ca từ chối. Ca hợp lệ kiểm tra đúng một bản ghi với số tiền từ nguồn đọc trì hoãn.
  - Android: Tái hiện lỗi JUnit (29/30 engine đạt), sau sửa đạt 35/35 test JVM (30 engine, 5 app). Lệnh Gradle đầy đủ bị chặn bởi quyền truy cập cache và lỗi biên dịch mã Gradle sinh ra. APK debug chưa được build lại.
  - Backend: 12/12 test Node đạt khi chạy đầu ra TypeScript trong thư mục tạm. Lệnh `npm test` vẫn lỗi build do thiếu `firebase-admin`, `firebase-functions` và `google-auth-library` trong khai báo phụ thuộc.
  - Admin Web: Vitest đạt 4/4.
  - Landing Web: Vitest đạt 2/2 với `--no-cache` do thư mục cache không ghi được.
- **Quyết định kiến trúc đã chốt**:
  - Local-first Android (`minSdk 26`, `compileSdk 36`, `targetSdk 36`), VND `Long`, UTC storage / `Asia/Ho_Chi_Minh` reporting.
  - Google Play Billing Library `9.2.1` trực tiếp + xác minh server-side qua Play Developer API & RTDN.
  - 5 ngân hàng mục tiêu (MB Bank, Vietcombank, Techcombank, BIDV, VietinBank) giữ trạng thái `EXPERIMENTAL`, không bịa package/chữ ký/mẫu thông báo.
- **Việc tiếp theo khi mở khóa blocker**:
  1. Bổ sung Google Sign-In/Firebase Auth SDK thật (`google-services.json`, `B02`).
  2. Triển khai Firestore adapter & Play Developer API verifier thật (`B02`, `B03`).
  3. Chạy Firebase Emulator tests cho `firestore.rules`.
  4. Bổ sung màn QR config/display & FAQ/Support trong app và kiểm thử thiết bị thật (`B05`).
  5. Cập nhật `BankRegistry` sau khi có mẫu ẩn danh & chữ ký ứng dụng thật (`B01`).

## Pipeline #17 · `aio/job-17`

- Trạng thái `PARTIALLY_COMPLETE_BLOCKED`. `main` cục bộ ở `7f5b7ee`. Pipeline #16 được kiểm tra trên cây từ commit `cd840d8`.
- Sửa khai báo Firestore index của `adminAudit` và bổ sung test hồi quy. Hai vai trò đã review độc lập. Còn nghiệm thu Google Sign-In, IAM/Firestore dev, Docker và thiết bị thật.
- Xem [hồ sơ sẵn sàng triển khai](docs/PIPELINE_17_READINESS.md), [kết quả kiểm thử](docs/TEST_RESULTS.md) và [blocker](BLOCKERS.md).

## Pipeline #19

Cây làm việc `aio/job-19` đã nhập thay đổi của Pipeline #18 tại `1889771779adab667222b408594de5aa0e2008b1`. Android đồng bộ trial qua Node.js standalone và Firestore. Các màn hình hướng dẫn, tài khoản, Plus, giọng đọc và QR dùng Compose và dữ liệu cục bộ theo luồng hiện tại.

B02 **EXTERNAL_BLOCKED** với điện thoại thật. Kết quả cục bộ và bước kiểm thử thiết bị nằm trong [TEST_RESULTS.md](docs/TEST_RESULTS.md) và [BLOCKERS.md](BLOCKERS.md).
