# TASK_BOARD.md — PaymentAlert

## Pipeline #37

| Phạm vi | Trạng thái |
| --- | --- |
| Registry, classifier, parser | Đã cập nhật kiểm kê 12 nguồn và fixture tổng hợp. Kết quả xác minh thật chờ B01. |
| Room, TTS, chẩn đoán | Kiểm thử luồng Android, ghi nguyên tử, xử lý audio focus, hủy và cách báo trạng thái. [Bằng chứng](docs/TEST_RESULTS.md#pipeline-37) |
| Chạy nền, Firebase, âm thanh và Play | OWNER_ACTION_REQUIRED. Ghi nhận theo từng máy và từng bản cài. [Checklist](docs/OWNER_ACTION_CHECKLIST.md#pipeline-37) |
| Review và bàn giao | Tách kết quả Gradle, Emulator và thiết bị. Đối chiếu APK với cấu hình #36. |

## Pipeline #36

| Hạng mục | Kết quả |
| --- | --- |
| Baseline | PASS cục bộ · ffacd27, sáu tài liệu #35 và 13 checksum #32 khớp. PR #29 từ xa chưa xác minh. |
| Dev LAN APK | PASS · Firebase preflight, apksigner v2, CA và tài nguyên APK. Bàn giao ở build/pipeline36/handoff/. |
| HTTPS Backend | PASS trên host · /health và /ready HTTP 200 với verify CA và hostname. |
| Backend và Android | PASS · Backend 67/67, Emulator 13/13, Android 133/133 JVM, fixture thu hồi/TTS 1/1, lint 0 lỗi và 18 cảnh báo. |
| Nghiệm thu ngoài | BLOCKED · Chờ thiết bị, UID thử, origin và quyền Admin, âm thanh thật, advisory npm và review độc lập. |

## Pipeline #35 · Backend HTTPS và đồng bộ Development

| Hạng mục | Kết quả |
| --- | --- |
| Baseline | Đủ 9 Markdown #34, 13/13 checksum #32 khớp. HEAD GitHub và PR #28 bị chặn. |
| Android Firebase | Compile Debug, preflight `firebase-only`, App test 82/82 và lint 0 lỗi đạt với Gradle 8.13 trên D và signer #34. APK #34 vắng ở thư mục bàn giao. Chưa có thiết bị ADB. |
| Backend và Web | Backend build đạt, 67/67 test. Health 200 loopback, xác thực và CORS đạt phạm vi cục bộ. Admin và Landing build đạt, lần lượt 16/16 và 6/6 test. |
| HTTPS, Firestore và APK #35 | Readiness 503. Caddy, ADC/Auth và Firestore bị chặn. APK #35 chờ gate HTTPS. |
| Tài khoản, trial, Admin và TTS | Có test nội bộ. E2E 01–10 Development đều BLOCKED. |
| Audit và review | Chờ runner đọc advisory và xác minh GitHub, cùng review độc lập. |

## Pipeline #34 · Firebase và nghiệm thu bên ngoài

| Hạng mục | Kết quả |
| --- | --- |
| Baseline #33 | PASS tại chỗ. Xác minh 9 Markdown, phạm vi mã chạy #32 và 13 checksum. Xác minh PR #27 và HEAD từ xa BLOCKED. |
| Firebase-only | PASS. Preflight, tài nguyên trong APK và signer đã xác minh. Cài đè và đăng nhập Google/Firebase trên thiết bị NOT_EXECUTED. |
| Audit dependency | BLOCKED. Đã kiểm kê cả ba lockfile. Chờ runner có quyền đọc advisory. |
| HTTPS, Dev APK và B02 | BLOCKED. Chờ HTTPS dev, IAM, cấu hình Web và tài khoản/thiết bị thử. |
| Thiết bị, B01 và B03 | BLOCKED. Chờ bằng chứng dừng TTS/TalkBack, hồ sơ nguồn ngân hàng và Play sandbox. |
| Review | Diff và bằng chứng đã được người thực hiện kiểm tra. Review độc lập đang chờ. |

## Pipeline #33 · Tích hợp và nghiệm thu

| Hạng mục | Kết quả |
| --- | --- |
| Baseline và lưu trữ | Đã xác minh merge cục bộ, phạm vi nguồn và checksum #32. Tái dùng hai APK và hai ZIP theo profile. PR #26 và HEAD trực tuyến còn chờ đối chiếu. |
| Firebase Debug và audit | Đã kết thúc rà cấu hình cục bộ và kiểm kê ba lockfile. Chờ JSON Debug cùng signer được cấp quyền và nguồn advisory đầy đủ. |
| Android | Hồi quy quyền, hàng đợi và callback 23/23. AVD tới Trang chủ Preview và xác nhận TalkBack đã bind. E2E B âm thanh và ma trận Android còn mở. |
| B01–B03 | Đã đối chiếu sẵn sàng và điều kiện nghiệm thu. Thực hiện theo [checklist chủ dự án](docs/OWNER_ACTION_CHECKLIST.md). |
| Review | Review độc lập hồ sơ #32 và diff tài liệu #33 còn chờ. [Hồ sơ nghiệm thu](docs/PIPELINE_33_ACCEPTANCE.md) |

## Pipeline #31

- [x] Đối chiếu đủ 27 tệp và tree #30 ở baseline cục bộ.
- [x] Build và unit Node 24 cho cả hai Web, browser tích hợp Emulator, preflight Firebase Android, báo cáo lint và hồ sơ triển khai.
- [ ] Đối chiếu PR/bản vá #30, truy vấn audit và hoàn tất các ca liên module/trợ năng còn mở.
- [ ] Hoàn tất B01–B03 theo [ma trận blocker](docs/RELEASE_BLOCKER_MATRIX.md).

## Pipeline #30

| Hạng mục | Trạng thái |
| --- | --- |
| Baseline 52 tệp và cây nguồn #29 trong Git cục bộ | `IMPLEMENTED_AND_VERIFIED` |
| Admin tài khoản, audit và tải lại dashboard | `PARTIALLY_IMPLEMENTED` · API và unit đã chạy, browser còn mở |
| Landing 404 và nội dung theo baseline | `IMPLEMENTED_NOT_VERIFIED` · build và unit đạt trên Node 22, browser và runtime CI còn mở |
| Android, E2E thiết bị, audit dependency, review độc lập | [Ma trận nghiệm thu #30](docs/PIPELINE_30_ACCEPTANCE.md) |

## Pipeline #29

| Hạng mục | Kết quả |
| --- | --- |
| Baseline Git và nhận diện | Xác minh 37 tệp #28, logo PNG từ #24, manifest và lockfile. Ref từ xa và PR #22 chờ đối chiếu. |
| Phiên Auth và phân quyền | Phiên theo tab, SDK Google, kiểm tra vai trò hiện tại và RBAC cho tuyến quản trị. |
| Dữ liệu Admin | Nối dashboard, tài khoản/thuê bao, registry, hỗ trợ, audit, yêu cầu xóa và cấu hình hệ thống. |
| Landing | Nối public config, chính sách dùng thử, FAQ, hướng dẫn và yêu cầu xóa tự phục vụ. |
| Quality Gate | Xem bằng chứng trong [TEST_RESULTS.md](docs/TEST_RESULTS.md) và phần chặn trong [BLOCKERS.md](BLOCKERS.md). |

## Pipeline #28

- [x] Trial 7 ngày theo giờ server, giữ quyền đã mua và quyền thu hồi.
- [x] Verify và Restore dùng cùng API, xử lý terminal revocation, RTDN và retry xác nhận Play.
- [x] Gắn callback Billing với phiên, bổ sung trạng thái Plus, metadata và lịch sử revision tài khoản thử cho Admin.
- [x] Kiểm bố cục Plus ở chế độ xem trước trên AVD API 36, Light/Dark Mode, 320dp và font 130%/200%.
- [ ] Kiểm đủ vòng đời Billing SDK sau process restart và kết nối lại Play.
- [ ] Nghiệm thu Play sandbox theo B03.

## Pipeline #27

- [x] Đối chiếu baseline cục bộ #24 và #26, ghi nhận giới hạn nguồn #25 và GitHub.
- [x] Kiểm kê 12 nguồn, kiểm tra quyền trước khi đọc nội dung và sửa nhận diện khoản giao dịch VND.
- [x] Ghi chống trùng và phân ca theo UID, kiểm lại nguồn trước TTS, giữ thiết kế Counter Motion #24.
- [x] Chạy build, lint, JVM, Room/Notification Engine trên AVD và hồi quy backend/Rules. Sửa các phát hiện review độc lập.
- [x] Lưu APK Debug có SHA-256 và patch ngoài worktree.
- [ ] Nghiệm thu ngân hàng, thiết bị thật, Firebase dev và Play Billing. [Checklist](docs/EXTERNAL_VALIDATION_CHECKLIST.md)

## Pipeline #25

| Công việc | Trạng thái |
|---|---|
| Baseline sau #24 | Đã đối chiếu merge cục bộ, APK Motion Fix ngoài Git, hash logo và ma trận 24 màn. Đối chiếu PR #19 và `main` live đang bị chặn. |
| B02 Dev LAN | Đã đồng bộ địa chỉ IPv4 riêng giữa Caddy, probe, API URL và tài nguyên TLS Android. Caddy gặp `Access is denied` trên máy chạy tác vụ. |
| Tài khoản và trial | Đã kiểm chứng ngày bắt đầu và hết hạn từ server, cấp đồng thời một lần theo UID và giữ nguyên hạn sau đăng nhập lại bằng Auth/Firestore Emulator. Nghiệm thu Firebase dev thật còn mở. |
| Admin Web | Build và 14 test đạt. Phiên HTTPS, OAuth và tài khoản quản trị dev còn mở. |
| APK, ảnh và review | 7 ảnh AVD fixture đã chụp. APK Development, ảnh nghiệm thu live, review code độc lập và review bảo mật độc lập còn mở. [Quality Gate](docs/TEST_RESULTS.md) |

## Pipeline #23

| Công việc | Trạng thái |
|---|---|
| CP0 · Tài liệu và map route | Đọc HTML và prompt, xác nhận 24 ID. Ảnh Before còn thiếu. |
| CP1–CP5 · UI Android | Có thay đổi mã nguồn, resource và test trình bày. Độ khớp UI chờ kiểm tra hình ảnh. |
| CP6 · Build, APK và nghiệm thu | `BLOCKED` bởi AGP và môi trường hình ảnh. [Báo cáo](docs/PIPELINE_23_UI_ACCEPTANCE.md) |

## Pipeline #20

| Task | Trạng thái và bằng chứng |
| --- | --- |
| 01 · Git | `COMPLETED_AND_VERIFIED` cho cây nguồn và bundle. `EXTERNAL_BLOCKED` khi xác minh lại origin từ GitHub. |
| 02–03, 10–11 · Cấu hình và APK | `LOCAL_PASS` cho Debug và quy trình build nghiêm ngặt. Firebase Console, Release Firebase và APK Dev đầy đủ `EXTERNAL_BLOCKED`. |
| 04, 07–08 · OAuth, Firestore và trial | `LOCAL_PASS` cho Auth/Firestore Emulator, tài khoản, trial, entitlement, UID. `EXTERNAL_BLOCKED` cho Google, Firestore live và B02. |
| 05–06 · Standalone và HTTPS | `LOCAL_PASS` cho build/test backend. `EXTERNAL_BLOCKED` cho URL HTTPS và IAM live. [Hướng dẫn hosting](docs/HOSTING_DEPLOYMENT_GUIDE.md) |
| 09 · Web | `LOCAL_PASS` cho Admin Web và Landing Web. `EXTERNAL_BLOCKED` cho đăng nhập, CORS và hoạt động quản trị trên môi trường dev. |
| 12–13 · Kiểm thử và bàn giao | Review độc lập hoàn tất. [Kết quả kiểm thử và manifest APK](docs/TEST_RESULTS.md) |

## Pipeline #18

| Task | Trạng thái |
| --- | --- |
| 01 Git Recovery | Đã đối chiếu cây cục bộ và đóng gói nhánh nghiệm thu. Xác minh GitHub, hai commit và bundle gốc còn BLOCKED. |
| 02 Kiến trúc | Quy tắc 5, backend Node.js standalone và Cloud Functions adapter có trong cây nguồn. Firestore Rules khớp cây đã xác minh. |
| 03 Firebase dev | JSON #14 khớp project và package cơ sở. Cấu hình OAuth cho package debug, Spark, Firestore dev và IAM/HTTPS còn BLOCKED. |
| 04 Local E2E | Auth và Firestore Emulator chạy với Node.js standalone. Chi tiết APK, RBAC, xóa và cache/TTS trong báo cáo kiểm thử. |
| 05 APK | APK Emulator từ `e7e9704` có chữ ký v2, checksum và đã mở trên AVD API 36. Full build và lint đạt. APK Firebase dev BLOCKED. |
| 06 Handoff | Có Dockerfile, cấu hình, health/readiness và hướng dẫn vận hành. Docker Compose NOT_VERIFIED. |
| 07 Quality Gate | QA lượt 2 đã đóng hai lỗi mã. Xác minh Git và nghiệm thu dev còn BLOCKED, Docker Compose NOT_VERIFIED. Yêu cầu review tổng thể sau khi có đủ bằng chứng. |

[Kết quả kiểm thử và bàn giao](docs/TEST_RESULTS.md#pipeline-18--nghiệm-thu-cục-bộ)

## Pipeline #16 · `aio/job-16`

| Task | Kết quả |
|---|---|
| 01 Kiến trúc | Quy tắc 5 và tài liệu cập nhật. Rules giữ nguyên, API/worker tách danh tính vận hành. |
| 02 Nghiệp vụ | Test backend và Firestore chạy qua HTTP, giao dịch Firestore thật, test double cho Play, thử lại worker xóa. |
| 03 Firebase | Verifier kiểm tra thu hồi và UID. IAM thực tế và Google OAuth dev cần môi trường cấp phép. |
| 04 Runtime | Có Compose, readiness, deadline, rate limit, worker và runbook. Chưa chạy Compose vì thiếu Docker. |
| 05 Android | Đồng bộ bằng PUT, có fallback API cũ, giữ khóa cho lần gửi lại ticket. JVM chọn lọc đạt. Gradle/lint còn bị chặn. |
| 06 E2E | Firestore, Rules và persistence đạt. Hai client thật đã gọi standalone qua Emulator trong smoke test. E2E trên APK/trình duyệt chờ toolchain/môi trường. |
| 07 Review | Code Reviewer và Security Agent đã rà soát. Đã đóng lỗi High về readiness. Quality Gate chưa đạt. |

## Pipeline #12 · `aio/job-12`

| Checkpoint | Tiến độ |
|---|---|
| Nhận diện, Welcome, Google, Notification Access, TTS | Source đã cập nhật. Google dev và OEM cần nghiệm thu. |
| Diagnostics, Settings, Home và Pro | Source đã cập nhật. Xem bằng chứng kiểm thử và ảnh trong hồ sơ nghiệm thu. |
| Play Billing | Giá và token ghép theo cùng base plan. Purchase, pending và restore cần môi trường Play thử. |
| Phần còn mở | URL pháp lý chính thức và nghiệm thu đầy đủ TalkBack/themed icon trên thiết bị hỗ trợ. Mục Giờ hoạt động hiển thị thời gian của ca bán gần nhất trên thiết bị. |
| Kiểm tra hồi quy, build và review | Hai review độc lập đã rà soát tĩnh. Kết quả build và nghiệm thu tại [báo cáo kiểm thử](docs/TEST_RESULTS.md). |

## Pipeline #11 · `aio/job-11`

| Checkpoint | Kết quả thực tế |
|---|---|
| 1. Entitlement cache | Revision theo UID, chặn theo phiên, kiểm tra hết hạn và cache khôi phục. Có test hồi quy Android và Firestore. |
| 2. TTS cancellation | Chặn phát trước khi chờ I/O, dừng nền tảng, xóa queue, bỏ callback cũ. Có unit test và tích hợp với TTS test double. |
| 3. Android Lint | Debug và Release 0 lỗi, 0 cảnh báo. Sửa ba thẻ domain Debug, thêm xử lý thiếu credential, bỏ hai nhánh SDK dư và đặt icon mặc định rõ ràng. |
| 4. Môi trường build | Xác minh Gradle 8.13, JDK 21, SDK 36, lint-gradle 31.13.2 và core-lambda-stubs.jar. Backend cài sạch từ cache. |
| 5. Hồi quy | 123/123 lượt test JVM, Backend và Firestore Emulator. APK Debug mở trên API 36. Hai web bị chặn ở cài sạch. |
| 6. Review độc lập | Code Review và Security Review PASS qua đọc mã. Các phát hiện và test xác minh ở Security Review Alpha. |
| 7. Nghiệm thu | `PARTIALLY_COMPLETE_BLOCKED`. Git từ chối ghi index. Lưu patch có cả tệp mới. |

## Pipeline #10 · `aio/job-10`

| Việc | Checkpoint |
|---|---|
| 1. Toàn vẹn kho | `main` và `origin/aio/job-9` có cùng cây Git. Đối chiếu 41 tệp thay đổi và trích xuất đủ 130 tệp từ HEAD, gồm `backend/src/accountDeletion.ts`. Không có tệp đang chờ commit khi bắt đầu. |
| 2. Môi trường | Đã xác minh JDK 21, SDK 36 và quyền đọc `core-lambda-stubs.jar`. Cấu hình SDK dùng riêng trong bản trích xuất. Maven, npm registry và Firebase CLI còn chặn. |
| 3. Build sạch | Bản trích xuất mới chạy lại Android JVM 60/60 và tạo APK debug có SHA-256 trùng bản trước. Full build/lint còn chặn. Backend cài sạch, build đạt, Node 23/23, Firestore 8/8. Hai web dừng do thiếu Vitest 2.1.8. |
| 4. Hồi quy | Bằng chứng JVM, AVD, Node và Firestore trong [báo cáo kiểm thử](docs/TEST_RESULTS.md). Tích hợp bên ngoài trong [checklist nghiệm thu](docs/ALPHA_ACCEPTANCE.md). |
| 5. Review độc lập | Đã review code và bảo mật. Ghi nhận rủi ro cache thuê bao và TTS đang phát trong [BLOCKERS.md](BLOCKERS.md). Cổng nghiệm thu chưa đạt. |

## Pipeline #9 · `aio/job-9`

| Việc | Checkpoint |
|---|---|
| Xóa tài khoản, bảo mật hỗ trợ và RBAC | Mã backend, test hồi quy và kiểm thử dữ liệu tổng hợp. Nghiệm thu Auth và lịch chạy còn mở. |
| Vòng đời thuê bao | Test với Play test double và Firestore Emulator. Play sandbox còn mở. |
| Ổn định Android | Sửa giọng ngoại tuyến, cache quyền, hàng đợi đọc, onboarding và quyền riêng tư khi đối soát. Kết quả build và UI xem báo cáo kiểm thử. |
| Ổn định hai web | Build và Vitest đạt với cây gói khớp lockfile. Cài sạch và kiểm tra desktop/mobile còn mở. |
| Review độc lập | Hai lượt review xác nhận và đã xử lý lỗi lọc dữ liệu quản trị, thứ tự cache, xác nhận Play và gói bị thay thế. Xem [báo cáo](docs/SECURITY_REVIEW_ALPHA.md). |
| Bản Alpha | Build và bằng chứng xem [báo cáo kiểm thử](docs/TEST_RESULTS.md). Còn các cổng nghiệm thu trong [blocker](BLOCKERS.md). |

## Pipeline #8 · `aio/job-8`

| Việc | Checkpoint |
|---|---|
| API đổi trạng thái ticket, RBAC và audit | Test đỏ trên route thiếu, sau sửa Node 17/17 và Firestore Emulator 5/5. |
| Admin Web cập nhật ticket | Build đạt, Vitest 7/7. Còn nghiệm thu bằng tài khoản Firebase dev. |
| Landing liên kết pháp lý và yêu cầu xóa | Build đạt, Vitest 4/4. Trang xóa có liên kết trực tiếp `#delete-account`. |
| Chặn tự gắn nhãn ngân hàng VERIFIED qua API | Test hồi quy đỏ → xanh. Backend 18/18. |
| Android chọn, hiển thị và xóa ảnh QR cục bộ | Test JVM kiểm tra biên dung lượng và kích thước ảnh. Emulator API 36 đã chọn ảnh tổng hợp, mở lại ứng dụng và xóa ảnh. |
| Android đối soát trên màn hình nhỏ | Giữ số tiền nhập khi Activity được tạo lại, cho phép cuộn và báo lỗi định dạng. Test mới thiếu hàm phân tích ở lượt đầu, sau sửa app debug 11/11. |
| Notification Engine | Test điểm tin cậy `NaN` tái hiện lỗi trước sửa. Sau sửa engine 34/34. Thêm test kết nối lại, chống trùng qua pipeline mới và nhiều thông báo cùng số tiền. |
| Khôi phục cấu hình Android SDK cho QA | `test --dry-run` tái hiện lỗi thiếu SDK và đạt sau khi đặt `sdk.dir`. Chạy thật đạt 56/56 test, tạo APK debug và mở trên emulator API 36. Đã thêm kiểm tra cấu hình riêng của worktree vào CI Windows. |
| Tích hợp và quality gate | Đã chạy lại Android 56/56 và tạo APK debug, backend cài sạch và đạt 18/18, Firestore 5/5, Admin 7/7, Landing 4/4. Còn Firebase/OAuth dev, Play sandbox, quy trình xóa phía server, cài sạch web, full build/lint Android và review độc lập. |

## Pipeline #7

| ID | Ưu tiên | Việc và tiêu chí nghiệm thu | Trạng thái |
|---|---|---|---|
| R01 | P0 | Ghi cấu hình và audit trong cùng giao dịch. Test lỗi audit giữ nguyên cấu hình. | Đạt test hồi quy đỏ → xanh |
| R02 | P0 | Ghi purchase và entitlement cùng giao dịch, chống ghi đè RTDN đến muộn hoặc lặp. | Đạt test hồi quy đỏ → xanh |
| R03 | P0 | Chặn đọc trực tiếp support và adminAudit. Chạy Firestore Rules với owner, user khác và các role admin. | Đạt 2 test Rules trên Firestore Emulator |
| R04 | P0 | Sửa số tiền có khoảng trắng và thông báo chứa nhiều số tiền bằng test Android tổng hợp. | Đạt, test engine 32/32 |
| R05 | P0 | Rà dữ liệu nhạy cảm trong support/audit, gắn quyền xử lý với UID, xác minh thu hồi quyền ngay trước TTS. | Đã bổ sung test cho bộ lọc support/audit và kiểm kiểu đồng ý. Còn kiểm tra luồng trên thiết bị. |
| R06 | P1 | Gradle 8.13/JDK 21/SDK 36: clean build, lint, engine/app tests và APK mới. | APK debug và test đạt. Build đầy đủ và lint bị chặn ở B10. |
| R07 | P1 | Backend cài sạch, build đầy đủ, test đầy đủ và nạp entry point. | Đạt, 16/16 test |
| R08 | P1 | Cài sạch và chạy build/test Admin Web, Landing Web theo lockfile. | Build và Vitest đạt với bộ phụ thuộc có sẵn. Cài sạch còn B07. |
| R09 | P2 | Nối luồng gửi hỗ trợ Android với `POST /v1/support`. Kiểm tra lỗi và xác nhận khi API tạo ticket, chặn dữ liệu giao dịch thô. | Còn làm |
| R10 | P3 | Chạy trial và Pub/Sub qua Auth/Functions Emulator Suite. Xác minh Google Sign-In và Play Billing bằng tài khoản test. | B02, B03, B08 |
| R11 | P4 | Kiểm tra giao diện Android xanh–trắng trên emulator/thiết bị, gồm điều hướng, loading, rỗng, lỗi, offline và trợ năng. | Đã xem màn render trên API 36. Còn nghiệm thu trợ năng, thiết bị thật và tích hợp có đăng nhập. |
| R12 | P5 | Chạy review độc lập và review bảo mật, xác nhận danh tính ngân hàng, ký và kiểm tra điều kiện phát hành. | Chưa nghiệm thu |
| R13 | P0 | Đọc phản hồi quyền thuê bao đúng cấu trúc, giới hạn TTL theo server và từ chối URL cấu hình sai. | Đạt, test app debug 7/7 |
| R14 | P3 | Preflight Admin Web cho origin cấu hình rồi kiểm tra Bearer và RBAC trên request dữ liệu. | Test hồi quy đỏ → xanh |
| R15 | P0 | Kiểm tra kiểu và khoảng giá trị `auth_time` trước khi nhận yêu cầu xóa tài khoản. Request lặp trả cùng trạng thái. | Test hồi quy đỏ → xanh |
| R16 | P2 | Hoàn thành xử lý yêu cầu xóa tài khoản và vòng đời ticket hỗ trợ. Kiểm tra quyền, trạng thái và thao tác lặp. | API tạo yêu cầu đã kiểm thử. Còn triển khai xử lý xóa thật và cập nhật ticket. |
| R17 | P0 | Chặn số tài khoản và nội dung ngân hàng thiếu dấu cộng/trừ ở biên support/audit. Bản ghi phải rỗng sau khi từ chối. | Test hồi quy đỏ → xanh |
| R18 | P4 | Trở lại đúng màn hình nguồn từ chẩn đoán, ngân hàng và thuê bao. Hiển thị đủ bộ lọc ngân hàng trên màn hình giao dịch. | Đã tái hiện và chạy lại trên emulator. Có đủ 5 bộ lọc. |
| R19 | P0 | Admin Web chỉ gửi Bearer đến HTTPS hoặc loopback dev được bật rõ ràng. Chặn redirect. | 6 ca Node kiểm tra API client đã đạt. Vitest đầy đủ chờ B07. |
| R20 | P2 | Thêm thao tác yêu cầu xóa tài khoản Android, xác thực lại cùng UID, hiện trạng thái do server trả. | APK và unit test API client đạt. Nghiệm thu xác thực lại và gửi yêu cầu qua Firebase chờ B02/B08. |
| R21 | P3 | Thay ô dán ID token Admin Web bằng Firebase Auth. Dùng ID token từ SDK và hiển thị đúng màn theo quyền server. | Còn làm. B02 và B07. |
| R22 | P2 | Thêm màn chọn và hiển thị QR do người dùng cung cấp. Kiểm tra QR còn truy cập sau khi khởi động lại và ảnh chỉ ở máy. | DataStore mới có nhãn và gợi ý tài khoản. |
| R23 | P5 | Landing Web hiển thị thông tin hỗ trợ, quyền riêng tư và xóa tài khoản có chủ sở hữu xác nhận. Kiểm tra link cấu hình và bản production. | B06, B07. |
| R24 | P1 | CI dùng JDK 21 cho hai nền tảng, cài npm theo lockfile và chạy Android build/lint. | Đã cập nhật workflow. CI từ xa chưa chạy. |
| R25 | P4 | Giữ số tiền đối soát khi Activity được tạo lại. Kiểm tra xoay màn hình hoặc đổi kích thước khi đã nhập số. | Đã tái hiện mất giá trị nhập khi đổi kích thước emulator. |

## Lịch sử Pipeline #6

| Task ID | Mô tả | Vai trò | Phụ thuộc | Ưu tiên | Trạng thái | Kết quả xác minh |
|---|---|---|---|---|---|---|
| T01 | Khung monorepo, governance docs, `.env.example`, `.gitignore` | Boss/Dev | — | P0 | DONE | Đã tạo đầy đủ tài liệu & cập nhật `.gitignore` |
| T02 | Android `:engine` (JVM) — parser, classifier, dedup, VND→VN, entitlement, pipeline, order matcher, CSV | Notification Engine | T01 | P0 | DONE | `:engine:test` 22/22 PASS |
| T03 | Android `:app` — Room, DataStore, NotificationListenerService, TTS, Billing 9.2.1 scaffold, Compose M3 UI | Android Worker | T02 | P0 | DONE | `:app:testDebugUnitTest` 1/1 PASS, `:app:assembleDebug` PASS |
| T04 | Backend `/v1` (TS + Firestore Rules + RBAC + audit) | Backend Worker | T01 | P0 | DONE | `npm test` 7/7 PASS |
| T05 | Admin Dashboard (React/TS/Vite/Tailwind) | Web Worker | T04 | P1 | DONE | `npm run build` & Vitest 1/1 PASS |
| T06 | Landing Web (React/TS/Vite/Tailwind) | Web Worker | T01 | P1 | DONE | `npm run build` & Vitest 2/2 PASS |
| T07 | CI workflow & báo cáo kiểm chứng thực tế | DevOps/QA | T02..T06 | P0 | DONE | `.github/workflows/ci.yml` & `docs/TEST_RESULTS.md` |
| T08 | Xác minh mẫu ngân hàng thật, OAuth/Firebase/Play Billing thật, ký release & test thiết bị thật | Human/QA | T03, T04 | P0 | BLOCKED | Xem `BLOCKERS.md` (`B01`–`B06`) |

## Pipeline #17

| Task | Tiến độ |
| --- | --- |
| 01 | Xác minh commit #16, bàn giao và cây theo dõi. Kết quả Android nằm trong báo cáo test. |
| 02 | Kiểm tra metadata cục bộ của Android và sửa index thừa. Firebase Console, OAuth, Rules/indexes đang triển khai và IAM chờ quyền dev. |
| 03 | Xác minh build, unit test và Firestore Emulator. Cấu hình proxy, danh tính, Docker runtime và cơ chế restart chờ nghiệm thu trên hosting dev. |
| 04–05 | Trial, restart backend, RBAC, UID, audit và xóa có bằng chứng Emulator. Android Google, trạng thái phiên và Admin Web thật chờ E2E. |
| 06–07 | Có hướng dẫn triển khai và hai lượt review độc lập. Quality Gate mở. Xem [hồ sơ P17](docs/PIPELINE_17_READINESS.md) và [blocker](BLOCKERS.md). |

## Pipeline #19

| Việc | Trạng thái |
| --- | --- |
| 01–02. Kết nối, xác thực và trial tự động | LOCAL_PASS trên Node.js và Firebase Emulator. B02 EXTERNAL_BLOCKED với HTTPS/Firebase thật. |
| 03–08. Onboarding, giọng đọc, tài khoản, Plus, QR và giao diện | Đã triển khai Compose. Xem phạm vi đã kiểm tra trên APK trong `docs/TEST_RESULTS.md`. |
| 09. Nghiệm thu giao diện | Ảnh và kết quả thực chạy trong `build/pipeline19/`. |
| 10. Hồi quy và rà soát | Đã chạy backend, Auth/Firestore Emulator và Security Rules. Code Reviewer và Security Agent đã rà soát độc lập. |
| 11. Bàn giao | Xem APK, SHA-256, commit xuất và danh sách tệp trong `build/pipeline19/`. Nghiệm thu đầy đủ còn phụ thuộc B02 và các môi trường bên ngoài. |
