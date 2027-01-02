# BLOCKERS.md — PaymentAlert

## Pipeline #37

- **B01 mở · BANK_SAMPLE_VALIDATION_REQUIRED.** Cần package và signer hiện tại có bằng chứng, mẫu thật ẩn danh được phép dùng, ca dương và ca âm, nghiệm thu thiết bị và xác nhận Security Reviewer cho từng nguồn.
- **B02 mở.** HTTPS Development /health và /ready đã trả 200 từ host với CA #35. Còn thiếu Android HTTPS, Google Sign-In, Firebase Auth, UID/trial 7 ngày và đồng bộ Admin Web trên thiết bị thật. Độ trễ thu hồi quyền và dừng âm thanh cần đo riêng.
- **B03 mở.** Cần Play Billing sandbox được duyệt. Review độc lập và kiểm tra advisory cũng đang chờ. [Checklist](docs/OWNER_ACTION_CHECKLIST.md#pipeline-37)

## Pipeline #36

- **B02 mở · OWNER_ACTION_REQUIRED.** HTTPS backend và readiness đã đạt trên host. APK Dev LAN đã xác minh. Chờ Google Sign-In/Firebase Auth thực tế, Android TLS, UID/trial Cloud Firestore và Admin live, xác minh IAM/Rules/indexes đã triển khai, cùng vòng đời phiên và âm thanh TTS thật. Xóa tài khoản đã thử với UID tổng hợp trên Emulator. Hàng đợi Development tiếp tục tắt, xóa live cần môi trường cô lập và UID được duyệt riêng.
- Advisory npm cho cả ba lockfile và review độc lập còn mở. [Checklist](docs/OWNER_ACTION_CHECKLIST.md#pipeline-36)

## Pipeline #35

- **B01 mở.** Giữ trạng thái các nguồn ngân hàng hiện hành. Cần mẫu ẩn danh được phép, package và signer đã xác minh.
- **B02 mở.** Backend Development qua kiểm tra HTTP trên loopback. Còn thiếu Google Sign-In, Firebase Auth của tài khoản thử, Caddy/TLS trên host và thiết bị, ADC/IAM, Firestore đọc/ghi, ID token thật, tạo tài khoản, đồng bộ trial và đối chiếu Admin Web. APK #35 chờ gate HTTPS.
- **B03 mở.** Chờ Billing sandbox đã được duyệt.
- **`DEPENDENCY_AUDIT_EXTERNAL_BLOCKED`.** Ba lockfile khớp #32. Cần advisory từ runner được phép. GitHub #35 và probe Firebase ngoài sandbox nhận `approval request failed`. [Việc cần chủ dự án](docs/OWNER_ACTION_CHECKLIST.md#pipeline-35)

## Pipeline #34

- `FIREBASE_DEBUG_CONFIG_BLOCKED` **đóng**. Preflight và APK Firebase-only khớp project, OAuth, tài nguyên và chữ ký tại chỗ.
- `DEPENDENCY_AUDIT_EXTERNAL_BLOCKED` **mở**. Chờ dữ liệu advisory bao phủ Backend, Admin Web và Landing Web.
- **B02 mở**. Google Sign-In, Firebase Auth, xác minh ID token ở Backend và Firestore ghi dữ liệu còn chờ bằng chứng riêng. Thiếu HTTPS đã xác minh, thiết bị thử và giọng `vi-VN` được xác nhận. Dev APK, E2E B và ma trận thiết bị đang chờ.
- **B01 và B03 mở**. Cần bằng chứng nguồn ngân hàng được phép và Play Billing sandbox. Xác minh GitHub PR #27/HEAD và review độc lập còn mở. [Điều kiện nghiệm thu](docs/FINAL_RELEASE_BLOCKERS.md)

## Pipeline #33

`OWNER_ACTION_REQUIRED`. Firebase Debug và audit chưa đạt. E2E B còn thiếu mốc Android áp dụng revision và xác nhận âm thanh thực tế. B01, B02 và B03 tiếp tục mở. Xem [trạng thái và bằng chứng còn thiếu](docs/FINAL_RELEASE_BLOCKERS.md) và [checklist theo thứ tự mở khóa](docs/OWNER_ACTION_CHECKLIST.md).

## Pipeline #31

Audit npm registry, đối chiếu GitHub, Firebase Debug và các ca nghiệm thu liên module/thiết bị còn mở. B01–B03 tiếp tục ở trạng thái `EXTERNAL_BLOCKED`. [Ma trận RC](docs/RELEASE_BLOCKER_MATRIX.md).

## Pipeline #30

B01, B02 và B03 tiếp tục ở trạng thái `EXTERNAL_BLOCKED`. B02 bao gồm HTTPS development, danh tính Firebase và E2E môi trường thật. [Ma trận chặn RC](docs/RELEASE_BLOCKER_MATRIX.md)

## Pipeline #29

| Mã | Trạng thái | Phạm vi |
| --- | --- | --- |
| P29-01 | Chờ đối chiếu | PR #22 và `origin/main` từ xa chưa xác minh. Ref cục bộ chậm 40 commit. |
| P29-02 | Gate Android bị chặn | Gradle ngoại tuyến thiếu Android Gradle Plugin `8.13.2`. Yêu cầu chạy tải phụ thuộc ngoài sandbox trả `approval request failed`. |
| P29-03 | Cần duyệt trước khi công bố | Privacy, Terms, đầu mối hỗ trợ và liên kết phát hành của Landing. |

B01–B03 tiếp tục theo dõi mẫu ngân hàng, nghiệm thu Firebase thật và Billing SDK thật, gồm các ca sau reconnect và khởi động lại tiến trình.

## Pipeline #28

| Mã | Trạng thái | Phạm vi |
| --- | --- | --- |
| B01 | EXTERNAL_VALIDATION_REQUIRED | Mẫu ngân hàng được cấp phép và cặp package–signer. [Ma trận ngân hàng](docs/BANK_VERIFICATION_MATRIX.md) |
| B02 | EXTERNAL_VALIDATION_REQUIRED | Firebase development, ADC/IAM, Caddy, HTTPS Dev LAN và Google Sign-In trên thiết bị. |
| B03 | EXTERNAL_VALIDATION_REQUIRED | Play Console sandbox, license tester, Android Publisher API và RTDN. [Checklist thanh toán](docs/BILLING_EXTERNAL_VALIDATION.md) |
| Baseline từ xa | Chưa xác minh | PR #21 và HEAD hiện tại trên GitHub. |

## Pipeline #27

| Mã | Trạng thái | Bằng chứng còn thiếu |
| --- | --- | --- |
| B01 | EXTERNAL_VALIDATION_REQUIRED | 12 nguồn chưa có mẫu được cấp phép và cặp package–signer đã xác minh. [Theo dõi từng nguồn](docs/BANK_VERIFICATION_MATRIX.md) |
| B02 | EXTERNAL_VALIDATION_REQUIRED | Chưa nghiệm thu Firebase development, HTTPS LAN, Caddy, ADC/IAM và Google Sign-In trên thiết bị thật. |
| Baseline từ xa | EXTERNAL_VALIDATION_REQUIRED | GitHub bị chặn và yêu cầu mở quyền thất bại. Kho Git thiếu object `29c4552` và `a68024b`. [Đối chiếu cục bộ](docs/NOTIFICATION_ENGINE_VALIDATION.md) |
| Thiết bị và Play | EXTERNAL_VALIDATION_REQUIRED | Quyền Android, TTS tiếng Việt ngoại tuyến, Motion và Play Billing trên thiết bị thật. [Checklist](docs/EXTERNAL_VALIDATION_CHECKLIST.md) |

## Pipeline #25 · B02 và nghiệm thu

| Mục | Bằng chứng còn thiếu |
|---|---|
| B02 · HTTPS và Firebase dev | Caddy bị `Access is denied` ở bước `validate`. Cơ chế phê duyệt trả `approval request failed` khi chạy ngoài sandbox. Tệp ADC impersonation hiện diện. Quyền Auth/Firestore của runtime, HTTP 200 qua HTTPS và ghi UID trial trên Firebase dev chưa được xác minh. Chạy `start-dev-lan.ps1 -LanAddress <IPv4-riêng>` và `test-dev-lan.ps1` bằng PowerShell đã cấp quyền. [Hướng dẫn](docs/PIPELINE_21_DEV_LAN.md) |
| OAuth và Android | Đã tìm lại JSON Debug của `paymentalert-dfcad` có client cho `vn.paymentalert.app.debug`. Cần đối chiếu đăng ký SHA-256 trên Console, CA từ Caddy development và điện thoại ADB để chủ dự án chọn tài khoản thử trực tiếp. |
| Admin Web | Cần Firebase Web app dev, origin HTTPS đã duyệt, trình duyệt tin CA LAN và tài khoản thử có vai trò quản trị. |
| Hồ sơ phát hành | PR #19 và ref GitHub live chưa đối chiếu được. Có 7 ảnh AVD fixture trong thư mục tạm. Quyền ghi kho bàn giao bị từ chối. Ảnh luồng dev, APK bàn giao, review code và review bảo mật độc lập còn mở. |
| B01 | Theo dõi ở Pipeline #26. Các ngân hàng tiếp tục `EXPERIMENTAL` và trạng thái lắng nghe thực từ ngân hàng chờ dữ liệu được xác minh. |

## Pipeline #23 · Blocker nghiệm thu UI

| Mục | Bằng chứng còn thiếu |
|---|---|
| Android Gradle | AGP 8.13.2 chưa phân giải. Cơ chế phê duyệt trả `approval request failed` khi xin quyền tải. Build, lint và APK còn thiếu. |
| Ảnh Before/After | ADB không liệt kê thiết bị. Phiên trình duyệt không có cửa sổ khả dụng. Các yêu cầu khởi động emulator và render HTML bị cơ chế phê duyệt từ chối. |

## Pipeline #20 · Blocker đang mở

| Mục | Bằng chứng còn thiếu |
| --- | --- |
| B02 · `EXTERNAL_BLOCKED` | URL HTTPS dev đã cấp quyền, origin Admin Web và danh tính runtime ADC/WIF được phép ghi Firestore dev. Nếu chưa có URL, chủ dự án chọn máy chủ/hosting và cấp quyền vận hành. |
| Firebase Cloud · `EXTERNAL_BLOCKED` | Xác nhận project Spark `paymentalert-dfcad`, Google provider, đăng ký cặp SHA-1/SHA-256, Rules/Indexes/IAM đã triển khai, Firebase Web app và domain quản trị. Cần thiết bị ADB và tài khoản tổng hợp thường/quản trị. Chủ dự án chọn tài khoản trực tiếp trên thiết bị. |
| Build Release · `EXTERNAL_BLOCKED` | Khi cần nghiệm thu Firebase Release, cấp JSON cho `vn.paymentalert.app`, cấu hình ký và SHA-256 đã đăng ký. |
| Bàn giao cấu hình · `EXTERNAL_BLOCKED` | Chủ dự án chọn đường dẫn ổn định ngoài worktree hoặc nơi cấu hình CI. Gradle đã hỗ trợ `PAYMENTALERT_FIREBASE_CONFIG_DIR`. |
| Kiểm tra `origin/main` · `EXTERNAL_BLOCKED` | Ref cục bộ tại `282099c`. Mạng không truy cập GitHub và hệ thống duyệt không mở lượt `git ls-remote`. Cây nguồn cục bộ trùng bản bàn giao. |

## Pipeline #18

| Hạng mục | Trạng thái và việc cần làm |
| --- | --- |
| Xác minh Git từ xa và bundle nguồn | BLOCKED. Hai ref cục bộ #16/#17 có trong lịch sử bundle nghiệm thu và đã đối chiếu cây mã. GitHub không kết nối được và lượt xin quyền bổ sung trả `approval request failed`. Chủ dự án cấp quyền đọc `main` và hai nhánh từ xa, cung cấp `f932375`, `f00716d` cùng bundle #17 hoặc patch nguồn đã xác minh. |
| Firebase dev và APK Google | BLOCKED. JSON Pipeline #14 chứa `vn.paymentalert.app`, còn bản debug dùng `vn.paymentalert.app.debug`. Chủ dự án xác nhận quyền dùng `paymentalert-dfcad` và Spark, bật Google provider, đăng ký package debug cùng SHA-1/SHA-256, rồi cấp JSON khớp biến thể qua kênh cấu hình ngoài Git. |
| Firestore dev và backend HTTPS | BLOCKED. Chủ dự án xác nhận database, Rules/Indexes và quyền dùng hosting Node.js. Cấp ADC/WIF cho API/worker, endpoint HTTPS và tài khoản thử có phân quyền. |
| Docker Compose | NOT_VERIFIED vì máy kiểm thử thiếu Docker CLI/Engine. Chạy kiểm tra Compose trên host đã được cấp quyền. |
| Review độc lập | QA lượt 2 đã đóng lỗi replay ticket và callback chọn tài khoản Emulator. Cần review tổng thể sau khi có bằng chứng cho các cổng còn mở. |

## Pipeline #16

| Hạng mục | Điều kiện gỡ |
|---|---|
| Android Gradle, lint và APK | Cho phép truy cập repository Maven Google hoặc chuẩn bị cache AGP `8.13.2` cho Gradle 8.13/JDK 21. Máy đã có JDK 21 và Gradle; build offline dừng ở bước resolve plugin. |
| Docker Compose | Cài Docker Engine và Compose, cấp quyền tải image Node 22/JDK 25 và dependency emulator. |
| Nghiệm thu dev và E2E | Firebase dev project ID, Firestore database, Google provider và OAuth client, package/cert SHA-1/SHA-256, `google-services.json` ngoài Git, danh tính ADC/WIF riêng cho API/worker, HTTPS URL và origin Admin Web, tài khoản tổng hợp và thiết bị Android. |
| Commit bàn giao | Cần quyền ghi Git metadata tại `D:/PaymentAlert/.git`. Sandbox từ chối `git add` và yêu cầu phê duyệt lệnh không mở được. Patch vẫn ở worktree. |
| Vận hành trên dữ liệu lớn | Các list quản trị hiện dùng truy vấn collection. Cần phân trang trước khi nghiệm thu tải với tập ticket/audit lớn. |

## Pipeline #12

| Mã | Blocker | Phần bị chặn |
|---|---|---|
| P12-01 | Thiếu biến Firebase, Web OAuth, API URL và chứng thư release để đối chiếu | Google Sign-In thành công, phiên, trial thật và xác minh backend. |
| P12-02 | Chưa có cấu hình Play Console và license tester được cấp quyền | Sản phẩm đủ điều kiện, test purchase, pending, restore và gia hạn. |
| P12-03 | Chưa có điện thoại OEM thật cùng giọng Việt ngoại tuyến đã cài | Restricted Settings trên thiết bị báo lỗi, routing Bluetooth, chất lượng phát thật. |
| P12-04 | Chưa có URL và nội dung pháp lý chính thức, mẫu ngân hàng được phép cùng chứng thư nguồn | Bản pháp lý công bố và nghiệm thu parser với thông báo thực. |
| P12-05 | Ghi metadata Git dùng chung ngoài worktree bị từ chối, hệ thống phê duyệt trả `approval request failed` ở checkpoint trước | Chưa commit. Patch bàn giao chứa cả tệp mới. |

Fingerprint và các bước đối chiếu nằm trong [hồ sơ nghiệm thu Pipeline 12](docs/PIPELINE_12_ACCEPTANCE.md).

## Pipeline #11

| ID | Loại | Lỗi thực tế và cách tiếp tục |
|---|---|---|
| B07 | Môi trường npm | Cả hai web thiếu tarball Vitest 2.1.8 trong cache (`ENOTCACHED`). Lượt cài online không hoàn tất, và hệ thống từ chối yêu cầu cấp quyền với `approval request failed`. Trong từng thư mục `admin-web`, `landing-web`, chạy lần lượt `npm.cmd ci`, `npm.cmd run build`, `npm.cmd test` trên máy có quyền truy cập npm registry. |
| P11-GIT | Quyền ghi Git | `git add -N` bị `Permission denied` khi tạo `D:/PaymentAlert/.git/worktrees/PaymentAlert-job11/index.lock`. Từ checkout sạch tại `bc87987` có quyền ghi Git, chạy `git apply --check <patch>`, rồi `git apply --index <patch>` và kiểm tra `git diff --cached --check`. |

## Pipeline #10

| ID | Loại | Phần còn mở và cách tiếp tục |
|---|---|---|
| B07 | Môi trường | Hai web thiếu Vitest 2.1.8 trong cache. Npm registry trả `EACCES` và hệ thống phê duyệt trả `approval request failed`. Trên máy có registry được cấp quyền, chạy `npm.cmd ci --no-audit --no-fund`, `npm.cmd run build`, `npm.cmd test` trong từng thư mục web. |
| B08 | Môi trường | Firestore Emulator độc lập đạt 8/8, gồm Rules 2/2. Firebase CLI chưa có và cache offline trả `ENOTCACHED`. Cài Firebase CLI qua `npm.cmd install -g firebase-tools` trong môi trường được phép, rồi từ `backend` chạy `firebase.cmd emulators:start --project demo-paymentalert-p10 --only auth,firestore,functions,pubsub`. Dùng tài khoản tổng hợp để kiểm thử tích hợp đầy đủ. |
| B10 | Môi trường | Gradle dừng ở `lint-gradle:31.13.2`, `compose-group-mapping:2.3.21`, `lifecycle-viewmodel-savedstate:2.9.4`, `fragment:1.2.5`, `annotation-experimental:1.4.1` và `kotlin-stdlib-jdk7:1.8.0`. Google Maven/Maven Central trả `Permission denied: getsockopt` và hệ thống phê duyệt trả `approval request failed`. Trong `android`, với JDK 21, SDK 36 và kho Maven được cấp quyền, chạy `.\gradlew.bat --no-daemon -Pkotlin.compiler.execution.strategy=in-process build lint --continue`. |
| B14 | Môi trường | Git bị từ chối tạo `index.lock` trong metadata worktree dưới `D:/PaymentAlert/.git`. Yêu cầu tăng quyền tạo commit báo `approval request failed`. Sáu tệp báo cáo nằm trong worktree. Bản vá checkpoint đầy đủ nằm ở `build/p10-verify/checkpoint.patch`. |
| B15 | Mã nguồn · cao | Review cho thấy `GET /v1/entitlement` gắn `serverTimeMs` sau khi chờ truy vấn song song, còn Android sắp thứ tự kết quả theo timestamp đó. Phản hồi mang quyền cũ đến muộn có thể ghi đè thông tin thu hồi trong cache. Cần sửa thứ tự áp dụng trạng thái và xác minh qua test hồi quy. |
| B16 | Mã nguồn · vừa | Luồng tắt đồng ý hoặc tạm dừng kiểm cổng trước lượt đọc tiếp theo. TTS đang phát có thể tiếp tục đến khi kết thúc lượt. Phát hiện từ review mã, còn kiểm chứng trên thiết bị. |
| B01–B06, B11, B13 | Nghiệm thu ngoài | Còn mẫu ngân hàng và chữ ký đã xác minh, OAuth/Firebase dev, Play Billing Lab và RTDN, ký release, thiết bị thật và giọng đọc Việt, điều khoản/liên hệ, IAM và lịch chạy tác vụ xóa, trình duyệt desktop/mobile. |

## Pipeline #9

| ID | Phần còn mở | Hành động trong môi trường được cấp quyền |
|---|---|---|
| B01, B05 | Chưa có mẫu ngân hàng được phép dùng và danh tính app xác minh. AVD API 36 thiếu giọng Việt ngoại tuyến, còn nghiệm thu âm thanh, TalkBack và lịch sử trên thiết bị. | Dùng mẫu ẩn danh cùng cặp package/chữ ký đã xác minh, rồi thực hiện ma trận thiết bị và test loa tiếng Việt ngoại tuyến. |
| B02, B08 | Registry trả `EACCES` khi lấy Firebase CLI. Yêu cầu tăng quyền trả `approval request failed`. Firestore độc lập và Auth test double đã có. | Cài Firebase CLI đã được duyệt. Trong `backend`, chạy `firebase emulators:start --project demo-paymentalert-alpha --only auth,firestore,functions,pubsub`. Dùng người dùng tổng hợp và cấu hình dev trong `.env.example`. |
| B03 | Chưa có Play Console sandbox, license tester hoặc cấu hình RTDN dev. | Cấu hình app và sản phẩm test, rồi chạy checklist thuê bao trên Play Billing Lab với tài khoản license tester. |
| B04, B06 | Ký release, thông tin pháp nhân, liên hệ và rà soát điều khoản còn mở. | Chủ sở hữu cấp cấu hình ký và nội dung đã được duyệt trước khi phát hành. |
| B07 | Hai web gặp `EACCES` khi truy cập registry và cache còn thiếu Vitest cùng các phụ thuộc. Yêu cầu tăng quyền trả `approval request failed`. | Mở registry được duyệt, chạy lần lượt `npm.cmd ci --no-audit --no-fund`, `npm.cmd run build` và `npm.cmd test` trong từng thư mục `admin-web` và `landing-web`. |
| B10 | Gradle offline thiếu `lint-gradle:31.13.2`, `lifecycle-viewmodel-savedstate:2.9.4`, `fragment:1.2.5`, `annotation-experimental:1.4.1` và `kotlin-stdlib-jdk7:1.8.0`. Yêu cầu tăng quyền tải trả `approval request failed`. | Với JDK 21, SDK 36 và Google Maven/Maven Central được cấp quyền, chạy `cd android`, rồi `.\gradlew.bat build lint --continue`. Kiểm báo cáo lint trước khi đánh dấu đạt. |
| B11 | Xử lý xóa đã có mã và test Firestore với Auth double. Còn kiểm thử Auth thật, quyền service account, lịch chạy và chính sách giữ dấu xóa/audit. | Dùng dự án dev riêng, so sánh Auth và Firestore trước/sau với hai tài khoản tổng hợp. Xác nhận yêu cầu lưu giữ trước khi kích hoạt lịch ngoài dev. |
| B13 | Computer Use không có browser khả dụng. Edge headless lỗi tiến trình GPU, yêu cầu tăng quyền trả `approval request failed`. | Mở hai web ở desktop và mobile trong browser được cấp quyền. Chạy checklist giao diện và chụp bằng chứng. |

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

## Pipeline #17

| ID | Điều kiện còn mở |
| --- | --- |
| P17-01 | `main` cục bộ ở `7f5b7ee`. Pipeline #16 có commit `cd840d8` trên nhánh riêng và Quality Gate còn mở. GitHub bị chặn từ sandbox. |
| P17-02 | Chủ dự án xác nhận `paymentalert-dfcad` là dev Spark và cấp quyền kiểm tra Google provider, OAuth, client Android debug, fingerprint, ADC/IAM, Firestore Rules và indexes. Thiếu endpoint HTTPS dev, tài khoản thử và thiết bị Android gắn ADB. |
| P17-03 | Security Agent xếp P1 nếu listener HTTP được mở trực tiếp ra ngoài proxy. Cần xác minh ACL, TLS, giới hạn probe và `X-Forwarded-For` trên hạ tầng được cấp quyền. |
| P17-04 | Admin Web nhận token thủ công và thiếu quản lý theo từng tài khoản. Cách ly API theo UID có kiểm thử Emulator. Lịch sử Room theo bản cài, cần làm rõ phạm vi nghiệm thu trên thiết bị dùng chung. |

[Hồ sơ cấu hình và triển khai](docs/PIPELINE_17_READINESS.md)

## B02 · Pipeline #19

**EXTERNAL_BLOCKED trên điện thoại thật.** Thông báo B02 trước đây phát sinh trong `EntitlementApiClient` khi `BuildConfig.API_BASE_URL` rỗng. Build Android nhận Gradle property `paymentalertApiBaseUrl` hoặc biến môi trường `PAYMENTALERT_API_BASE_URL`, với Gradle property ưu tiên. Profile điện thoại chỉ nhận HTTPS. Profile giả lập tách riêng và chỉ hỗ trợ Auth Emulator với dự án `demo-*`.

Để nghiệm thu cần URL HTTPS của Node.js standalone dev, cấu hình Firebase Android dev cho `vn.paymentalert.app.debug` và OAuth Google khớp chữ ký debug. Backend cần quyền xác minh Firebase ID token và truy cập Firestore cùng dự án dev. Chuyển cấu hình qua kênh đã duyệt và giữ thông tin xác thực máy chủ tại máy chủ. Google Play sandbox cần kênh thử nghiệm, tài khoản tester và cấu hình gói tháng/năm hiện có.
