# REQUIREMENTS_TRACEABILITY.md — PaymentAlert

## Pipeline #37

| Yêu cầu | Bằng chứng |
| --- | --- |
| Verify nguồn trước khi đọc nội dung | `BankRegistry`, `NotificationProcessingPipelineTest`, kiểm quyền và signer hiện tại trong listener. Thiết bị và nguồn thật chờ B01. |
| VND, từ chối thông báo mơ hồ | `IncomingAmountRegressionTest`, `TransactionClassifierAndParserTest`, 28 dòng dữ liệu trong `bank-fixtures/pipeline37.txt`. |
| Chống trùng, lịch sử, ca bán hàng | `DeduplicationKeyBuilderTest`, `NotificationProcessingPipelineTest`, `LocalDatabaseTestRunner` với Room và TTS test double. |
| TTS, hủy, mẫu câu, chẩn đoán | `SpeechQueueCoordinatorTest`, `SpeechCancellationIntegrationTest`, `SpeechTemplateValidatorTest`, `DiagnosticStatusTest`, `OfflineVoiceTest`. |
| Thiết bị thật, vận hành và quyền riêng tư | [Kết quả theo môi trường](docs/TEST_RESULTS.md#pipeline-37) · [Checklist](docs/OWNER_ACTION_CHECKLIST.md#pipeline-37) |

## Pipeline #36

| Phạm vi | Bằng chứng |
| --- | --- |
| Firebase OAuth và Dev LAN | Debug package, signer #34, Web OAuth và tài nguyên APK đã đối chiếu. Probe HTTPS host đạt với CA công khai, IP SAN và hostname verification. |
| UID, trial và tài khoản | Auth/Firestore Emulator 13/13, Backend 67/67. Bao phủ token, cách ly UID, tạo trial nguyên tử, bảo toàn quyền trả phí và xóa tổng hợp. Cloud ghi và đối chiếu Admin chờ UID thử. |
| Entitlement và TTS | 133 JVM và một fixture bổ sung, có mốc revision, hàng đợi rỗng, stop và callback cũ. Âm thanh thử trên thiết bị còn mở. |
| RBAC, support, CORS, audit | Emulator xác minh quyền và audit, host chặn origin fixture và request thiếu token. Admin live và advisory npm chờ runner được duyệt. |

## Pipeline #35 · Xác minh Development

| Phạm vi | Bằng chứng |
| --- | --- |
| OAuth, Firebase và APK | JSON Debug và signer cục bộ khớp #34. Đăng nhập thực tế và APK Development còn mở. |
| API, TLS, Auth và Firestore | Build/test 67/67 và probe loopback kiểm health, xác thực, CORS. Readiness 503. TLS, token thật và Rules/indexes đã triển khai còn chờ xác minh. |
| Tài khoản, trial, Admin | Backend test kiểm cấp theo giờ server, đồng thời, retry, hết hạn và giữ entitlement trả phí. Admin Web build đạt và 16/16 test. Bằng chứng #32 cho Auth/Firestore Emulator áp dụng cho cùng mã chạy. E2E Development còn mở. |
| Entitlement và TTS | Bằng chứng #33 trên cùng mã Android kiểm UID, revision, reconnect, dừng phát mô phỏng và bỏ callback cũ. Cần đo TTS trên thiết bị với revision thu hồi. |
| Audit, B01 và B03 | Advisory npm, nguồn ngân hàng thực và Billing sandbox cần môi trường đã duyệt. [Kết quả](docs/TEST_RESULTS.md#pipeline-35) |

## Pipeline #34 · Firebase và nghiệm thu ngoài

| Phạm vi | Bằng chứng và giới hạn |
| --- | --- |
| Cấu hình bền vững | Gradle dùng `PAYMENTALERT_FIREBASE_CONFIG_DIR`. Đường dẫn Debug chính thức và lệnh preflight được ghi tại [Cấu hình môi trường](docs/ENVIRONMENT_CONFIGURATION.md). |
| OAuth và ký APK | Preflight, signingReport, chữ ký v2, package, project và `default_web_client_id` đã xác minh. Kết quả trên thiết bị đang chờ. |
| Audit và hồi quy | Kiểm kê mới ba lockfile, advisory BLOCKED. Tái dùng gate #32–33 theo SHA/phạm vi và chạy lại Android Debug cho profile Firebase. [Kết quả kiểm thử](docs/TEST_RESULTS.md#pipeline-34) |
| B02, entitlement và TTS | HTTPS, xác minh ID token, ghi Firestore, đối chiếu UID/revision và âm thanh dừng thực tế còn mở. [Nghiệm thu ngoài](docs/EXTERNAL_VALIDATION_REPORT.md) |
| B01 và B03 | Xác minh nguồn ngân hàng và Billing sandbox theo [checklist chủ dự án](docs/OWNER_ACTION_CHECKLIST.md). |

## Pipeline #33 · Bằng chứng theo yêu cầu

| Phạm vi | Bằng chứng và giới hạn |
| --- | --- |
| Đồng bộ thuê bao và dừng TTS | #32 có commit Firestore và trạng thái thu hồi ở Android/Admin. #33 chạy lại hồi quy JVM cho revision, phạm vi phiên, dừng bộ phát mô phỏng, hàng đợi và callback cũ. Nghiệm thu âm thanh trên thiết bị còn mở. |
| Tái tạo tiến trình và nối lại mạng | #32 có khôi phục phiên Emulator sau force-stop. #33 có hồi quy JVM theo UID, lần boot và nối mạng. Ma trận E2E Android còn mở. |
| Nguồn ngân hàng, OAuth, HTTPS và Billing | B01–B03 cần bằng chứng môi trường được phê duyệt. [Điều kiện nghiệm thu](docs/EXTERNAL_VALIDATION_REPORT.md) |
| Audit, ký và bàn giao | Hai APK #32 qua chữ ký v2 và 13/13 checksum khớp. Audit đủ phạm vi, xác nhận GitHub và review độc lập hồ sơ còn mở. [Nghiệm thu #33](docs/PIPELINE_33_ACCEPTANCE.md) |

## Pipeline #31

| Yêu cầu | Bằng chứng |
| --- | --- |
| Runtime và dependency Web | Manifest, lockfile, Node 24 trong CI và [kết quả chạy](docs/TEST_RESULTS.md). |
| OAuth và APK Android | `android/app/build.gradle.kts`, [checklist Firebase](docs/FIREBASE_SETUP_CHECKLIST.md), log preflight và manifest APK. |
| Browser, trial, ticket, audit, xóa tài khoản | `backend/tests/webBrowser.integration.mjs` và [ma trận E2E](docs/PIPELINE_31_ACCEPTANCE.md). |
| Chuẩn bị môi trường #32 | [Hồ sơ triển khai](docs/DEPLOYMENT_READINESS.md) và [checklist bên ngoài](docs/EXTERNAL_ACCEPTANCE_CHECKLIST.md). |

## Pipeline #30

| Yêu cầu | Bằng chứng |
| --- | --- |
| Tìm và lọc tài khoản, phân trang, RBAC | `backend/tests/backend.test.ts`, `backend/tests/authEmulator.integration.mjs`, `admin-web/tests/rbac.test.ts` |
| Lọc audit, bảo vệ định danh, dữ liệu cũ | `backend/tests/backend.test.ts`, `backend/tests/authEmulator.integration.mjs` |
| Số liệu Dashboard và trạng thái số 0 | `backend/tests/authEmulator.integration.mjs` đối chiếu fixture Auth/Firestore |
| Trang 404 và phân giải đường dẫn hợp lệ | `landing-web/tests/content.test.ts` |
| Các gate RC | [Ma trận nghiệm thu #30](docs/PIPELINE_30_ACCEPTANCE.md) |

## Pipeline #29

| Yêu cầu | Bằng chứng |
| --- | --- |
| Login, phiên khôi phục, thu hồi vai trò | `admin-web/tests/firebaseSession.test.ts`, `backend/tests/runtimeConfig.test.ts`, `authEmulator.integration.mjs` |
| RBAC, tài khoản và phân trang | [Ma trận quyền](docs/ADMIN_PERMISSION_MATRIX.md), `backend.test.ts`, `standalone.test.ts` |
| Quyền thuê bao và xóa | State machine #28, lịch sử revision, worker và luồng tự phục vụ với fixture Emulator |
| Ticket, audit và dữ liệu được phép | [Kiểm tra bảo mật](docs/WEB_SECURITY_VALIDATION.md), `backend.test.ts`, Firestore Rules |
| Landing, nguồn và nội dung | `landing-web/tests/content.test.ts`, [Hướng dẫn Landing](docs/LANDING_WEB_GUIDE.md) |
| Giao diện và gate | [Nghiệm thu Web](docs/WEB_UI_ACCEPTANCE.md), [Kết quả chạy](docs/TEST_RESULTS.md) |

## Pipeline #28

| Yêu cầu | Bằng chứng |
| --- | --- |
| Trial và ranh giới hết hạn | `backend.test.ts`, Auth và Firestore Emulator |
| Verify, restore, ràng buộc UID và thu hồi | `backend.test.ts`, `productionAdapters.test.ts`, `firestoreEmulator.integration.mjs`, `EntitlementApiClientTest` |
| RTDN, khác thứ tự, trùng và retry | `backend.test.ts`, `playRtdn.test.ts`, `firestoreEmulator.integration.mjs` |
| Callback Billing, cache, TTS và Notification Engine | `BillingCallbackAccountTest`, `AccountEntitlementCoordinatorTest` và các hồi quy Android hiện có |
| Admin RBAC và lịch sử quyền UID thử | `rbac.test.ts`, `authEmulator.integration.mjs`, `firestoreEmulator.integration.mjs` và ca rollback trong `productionAdapters.test.ts` |
| Trạng thái và nghiệm thu ngoài | [Ma trận trạng thái](docs/SUBSCRIPTION_STATE_MATRIX.md) · [Checklist B03](docs/BILLING_EXTERNAL_VALIDATION.md) |

## Pipeline #27

| Yêu cầu | Hồi quy |
| --- | --- |
| Nguồn, quyền và parser VND | `NotificationProcessingPipelineTest`, `TransactionClassifierAndParserTest`, ma trận B01 |
| Chống trùng, ghi Room và migration | `DeduplicationKeyBuilderTest`, `NotificationProcessingPipelineTest`, `LocalDatabaseTestRunner` |
| Lịch sử, ca và đối soát | `LocalDatabaseTestRunner`, `OrderAmountMatcherAndAnalyticsTest`, `TransactionPeriodTest` |
| Hủy TTS và tín hiệu Home | `SpeechQueueCoordinatorTest`, `SpeechCancellationIntegrationTest`, `HomeTransferMotionTest`, `CounterMotionPresentationTest` |
| Thiết bị và Firebase dev | [Checklist nghiệm thu](docs/EXTERNAL_VALIDATION_CHECKLIST.md) |

## Pipeline #25

| Yêu cầu | Kiểm chứng |
|---|---|
| Baseline #24 và Counter Motion Final | Cây Android và `artifacts/p24` tại merge cục bộ khớp `6d110fe`. Hash logo và APK Motion Fix khớp hồ sơ. Chờ đối chiếu GitHub live và ảnh dev. |
| B02 · Android → HTTPS → Firebase | Probe từ chối địa chỉ public, loopback, wildcard và input sai. Caddy, HTTPS, Google Sign-In và Firestore dev live còn mở. |
| Trial 7 ngày và entitlement theo UID | Node và Auth/Firestore Emulator kiểm chứng cấp đồng thời, hạn đúng 604.800.000 ms, mốc trả về từ bản ghi trial và cách ly UID. Android có test đọc ngày bắt đầu và từ chối mốc hết hạn mâu thuẫn. |
| Firestore Rules và Admin Web | Firestore Emulator kiểm chứng Rules hiện có. Auth Emulator kiểm tra token và RBAC 401/403. Admin Web build và 14 test đạt. Kết nối HTTPS Admin Web dev còn mở. |
| APK Development và bằng chứng | AVD fixture có 7 ảnh cùng kết quả thử hai UID. Chờ CA của máy chủ dev, APK tích hợp, ảnh trên luồng live, review độc lập và E2E Cloud. [Quality Gate](docs/TEST_RESULTS.md) |

## Pipeline #23

| Yêu cầu | Kiểm chứng |
|---|---|
| 24 mẫu Emerald Studio V2 | [Ma trận route](docs/UI_SCREEN_MATRIX.md) khớp toàn bộ ID HTML. Chưa duyệt hình ảnh. |
| Compose native, PA Brand và chế độ sáng/tối | Kotlin Compose, AAPT2 và đối chiếu SHA-256 năm PNG trong bộ thiết kế. |
| Lắng nghe và quyền thật | Unit test trình bày yêu cầu consent, quyền Android, kết nối listener, entitlement, nguồn đã xác minh được cài và giọng Việt. |
| Build/lint, APK và ảnh | `BLOCKED`. [Nghiệm thu chi tiết](docs/PIPELINE_23_UI_ACCEPTANCE.md) |

## Pipeline #20

| Yêu cầu | Kiểm chứng |
| --- | --- |
| 01 · Bảo toàn #18 và #19 | Cây `a4d8490` trùng cây `ed62cab` trong bundle, 40 tệp trên parent #18. |
| 02–03, 10–11 · OAuth và biến thể | `processDebugGoogleServices` kiểm project/package/App ID, Web OAuth, SHA-1 Android OAuth và SHA-256 chứng thư. `aapt2`/`apksigner` kiểm APK. [Kết quả](docs/TEST_RESULTS.md) |
| 04, 07–08 · Account, trial, entitlement | Auth + Firestore Emulator kiểm bootstrap, trial 7 ngày, tái thử, restart, UID, token hết hạn/thu hồi/vô hiệu hóa. Unit Android kiểm fence của phiên cũ và hủy TTS khi mất quyền. |
| 05–06 · Standalone HTTPS | `npm ci`, `build:prod`, test timeout/rate limit/CORS/log và shutdown. HTTPS live, runtime identity và B02 có trạng thái `EXTERNAL_BLOCKED`. |
| 09 · Admin/Landing | Popup Auth, token từng request và RBAC Admin Web. Danh sách thử chỉ đọc theo allowlist ở backend. Landing giữ các trang hỗ trợ, riêng tư và xóa tài khoản. |
| 12–13 · Nghiệm thu | [Biên bản kiểm thử](docs/TEST_RESULTS.md), [Hướng dẫn hosting](docs/HOSTING_DEPLOYMENT_GUIDE.md), [Bàn giao Firebase](docs/FIREBASE_INTEGRATION.md). |

## Pipeline #18

| Yêu cầu | Bằng chứng |
| --- | --- |
| P18-01 Mã nguồn #16 và #17 | Đối chiếu `7f5b7ee`, `cd840d8`, `6f613f2`, `341882c` và cây hợp nhất cục bộ `62ea8b7`. Cây bàn giao đã đối chiếu với `e7e9704` trong bundle QA. Ref GitHub, `f932375`, `f00716d` và bundle gốc #17 còn BLOCKED. |
| P18-02 Ghi đặc quyền qua backend | Quy tắc 5 trong AGENTS, standalone và Cloud Functions adapter. Firestore Emulator kiểm tra client bị từ chối ghi, UID và các vai trò. |
| P18-03 và P18-05 Firebase và APK | Cấu hình dev local khớp package cơ sở. APK Emulator đã build, kiểm chữ ký v2 và applicationId. Cấu hình dev cho APK debug, OAuth, Firestore và IAM/HTTPS còn BLOCKED. |
| P18-04 Kiểm thử tích hợp | Auth và Firestore Emulator qua standalone với tài khoản tổng hợp, gồm replay ticket sau khi khởi động lại. Test JVM Android kiểm tra callback chọn/hủy tài khoản, phản hồi ticket, cache quyền và hủy TTS. Bằng chứng UI APK API 36 của từng lượt có trong báo cáo kiểm thử. |
| P18-06 và P18-07 Vận hành và quality gate | [Hướng dẫn triển khai](docs/HOSTING_DEPLOYMENT_GUIDE.md), [bằng chứng](docs/TEST_RESULTS.md#pipeline-18--nghiệm-thu-cục-bộ), [blocker](BLOCKERS.md#pipeline-18). |

## Pipeline #16

| Yêu cầu | Mã nguồn và bằng chứng |
|---|---|
| Backend tin cậy, UID và vai trò | `AGENTS.md`, `runtimeConfig.ts`, `handlers.ts`, Firestore Rules tests và RBAC tests. |
| Bootstrap, trial một lần, thuê bao, bank, ticket, audit | `firestoreStore.ts`, `entitlement.ts`, `backend.test.ts`, `standalone.test.ts`, hai integration suite trong `backend/tests`. |
| Xóa, retry, fencing | `accountDeletion.ts`, `worker:deletions`, transaction tombstone và kiểm thử retry song song trên Firestore Emulator. |
| Local/dev/prod và vận hành | `compose.yaml`, `runtimeConfig.ts`, `standalone.ts` và [hướng dẫn vận hành](docs/HOSTING_DEPLOYMENT_GUIDE.md). |
| Phiên Android và phản hồi cũ | `FirebaseSession.kt`, `EntitlementApiClient.kt`, `AccountEntitlementCoordinator.kt` và JVM tests tương ứng. |
| Quality Gate | [Kết quả từng bộ test và phạm vi chưa nghiệm thu](docs/TEST_RESULTS.md). |

## Pipeline #12

| Task | Thay đổi và bằng chứng |
|---|---|
| 01 | Manifest, adaptive/round/monochrome, splash, logo Compose. Ảnh baseline và bản sửa được theo dõi ở ma trận nghiệm thu. |
| 02–03 | `EntryScreenTest`, `GoogleSignInErrorTest`, tiến độ Setup theo tài khoản, OAuth checklist theo package và chứng thư. |
| 04–06 | Trạng thái quyền theo Android, trạng thái kết nối phụ thuộc quyền, TTS timeout và offline voice, luồng âm lượng khớp luồng phát, tổng hợp và hướng dẫn khắc phục. `DiagnosticStatusTest` kiểm mục cần xử lý và sự khớp giữa ứng dụng ngân hàng đã cài và ngân hàng đã bật. |
| 07–10 | SettingsItem theo nhóm, Giờ hoạt động từ ca bán trên thiết bị, tài khoản, trạng thái Home/Pro, gói tháng/năm từ ProductDetails và thông tin phương thức thanh toán do Google Play quyết định. |
| 11–14 | [Báo cáo kiểm thử](docs/TEST_RESULTS.md), [ma trận thiết bị](docs/REAL_DEVICE_TEST_MATRIX.md) và [hồ sơ nghiệm thu](docs/PIPELINE_12_ACCEPTANCE.md). |

## Pipeline #11 · `bc87987` và patch

| Yêu cầu | Bằng chứng |
|---|---|
| FR17 · xác minh quyền và cache offline | `AccountEntitlementCoordinatorTest`, `EntitlementStateMachineTest`, `EntitlementApiClientTest` và Firestore Emulator. Bao phủ đảo thứ tự, thu hồi cùng revision, đổi tài khoản, logout chờ I/O, khởi tạo lại, TTL và nối lại mạng. |
| FR02, FR08, FR20 · đồng ý và thông báo giọng đọc | `SpeechQueueCoordinatorTest`, `SpeechCancellationIntegrationTest` và wiring trong `PaymentAlertApplication`, `PaymentNotificationListenerService`. Nhấn đọc thử vẫn dùng nhãn riêng. |
| An toàn mạng Debug/Release | Lint, manifest và `debug_network_security_config.xml`. HTTP Debug chỉ có `localhost`, `127.0.0.1`, `10.0.2.2` với `includeSubdomains="false"`. Release tắt cleartext. |
| Kiểm chứng build và toàn vẹn | [Kết quả kiểm thử](docs/TEST_RESULTS.md), [blocker](BLOCKERS.md) và patch Pipeline #11. |

## Pipeline #10 · Bằng chứng trên `66f47d7`

| Yêu cầu | Bằng chứng mới | Nghiệm thu còn mở |
|---|---|---|
| FR02 | Node kiểm xác thực lại. Firestore Emulator và Auth test double kiểm retry và xóa đúng tài khoản tổng hợp. | Firebase Auth, Scheduler và xác thực lại trên Android. |
| FR04–FR16 | Danh mục mặc định giữ `EXPERIMENTAL`. Xem kết quả JVM và AVD trong [TEST_RESULTS.md](docs/TEST_RESULTS.md). | Listener với nguồn đã xác minh, âm thanh tiếng Việt ngoại tuyến, TalkBack và thiết bị thật. |
| FR17 | Node và Firestore kiểm trial, nhiều giao dịch mua, gói thay thế và thu hồi. | Review phát hiện nguy cơ snapshot quyền cũ ghi đè kết quả thu hồi trong cache. Còn Play sandbox, Pub/Sub và RTDN end-to-end. |
| FR21, ADMIN, NFR-SEC | Node xác nhận RBAC, từ chối nội dung ngân hàng trong ticket và kiểm tra audit. Firestore Emulator chạy 2 ca Rules và xác nhận cập nhật ticket/audit đồng thời. | Đăng nhập Firebase dev, trình duyệt và luồng gửi ticket từ Android đến Admin Web. |
| LANDING | `npm ci` từ bản sạch không lấy được Vitest 2.1.8. | Cài đúng lockfile, Vite build, Vitest và kiểm tra desktop/mobile. |

## Bằng chứng từ Pipeline #9

| Yêu cầu | Bằng chứng | Nghiệm thu còn mở |
|---|---|---|
| FR02 | Node kiểm tra gần thời điểm xác thực và idempotency. Firestore Emulator cùng Auth test double kiểm tra tiếp tục từ `PROCESSING`, xóa hồ sơ theo UID, giữ tài khoản khác, khóa ghi lại. | OAuth dev qua Android, Firebase Auth Emulator thật, IAM và lịch chạy của Cloud Functions. |
| FR04–FR09, FR14, FR20 | JVM dùng thông báo tổng hợp để kiểm tra phân loại, nguồn, quyền, chống trùng và hàng đợi. App JVM kiểm tra điều kiện giọng Việt ngoại tuyến. | Listener với ngân hàng xác minh, Room qua khởi động lại và nghe tiếng Việt ngoại tuyến trên thiết bị. |
| FR15, FR16 | App JVM kiểm tra giới hạn ảnh QR và số nguyên VND. Đối soát dùng cùng định dạng che số tiền với lịch sử và thống kê. | QR có thể quét và đối soát với giao dịch từ ngân hàng đã xác minh. |
| FR17 | Test Node kiểm lỗi xác nhận Play. Firestore Emulator kiểm tra nhiều purchase, đổi gói và thu hồi gói thay thế. Android JVM kiểm tra thứ tự cache. | Play license tester, đổi gói, khôi phục, RTDN end-to-end và mua trong sandbox. |
| FR21, ADMIN | Node xác nhận chủ đề, mã audit cố định, lọc phản hồi dữ liệu cũ và RBAC. Vitest kiểm tra quyền tab. Firestore Emulator kiểm tra cập nhật ticket và audit nguyên tử. | Firebase dev trên trình duyệt, luồng gửi và xử lý ticket từ app đến Admin Web. |
| LANDING | Vite build, Vitest và HTTP preview. Chuyển mục điều hướng đặt tiêu điểm vào vùng chính. | Desktop/mobile trên trình duyệt, nội dung pháp lý và thông tin liên hệ đã được duyệt. |

## Bằng chứng bổ sung từ Pipeline #8

| Yêu cầu | Bằng chứng mới | Nghiệm thu còn mở |
|---|---|---|
| FR05, FR14 | Backend test chặn đặt `VERIFIED` qua API metadata. Năm ngân hàng mặc định giữ `EXPERIMENTAL`. | Mẫu ẩn danh được phép và chữ ký ứng dụng. |
| FR21, ADMIN | Android test kiểm tra trường gửi, mã ticket và phản hồi lỗi cấu trúc. Backend, Firestore Emulator và Vitest kiểm tra API cập nhật ticket có RBAC và audit. Luồng đăng nhập Admin kiểm tra quyền hỗ trợ trước khi mở tab ticket nếu tổng quan trả `403`. | Gửi, đăng nhập và xử lý bằng tài khoản dev qua Firebase. |
| FR15 | Ảnh QR được sao chép vào bộ nhớ riêng, giới hạn 5 MiB và 2.048 px mỗi chiều trước khi giải mã. Test JVM kiểm tra hai giới hạn. Emulator API 36 kiểm tra chọn, mở lại và xóa ảnh tổng hợp. | Nghiệm thu bằng QR có thể quét trên thiết bị thật. |
| FR16 | Test JVM kiểm tra số nguyên dương, dấu, số thập phân, ký hiệu ngoại tệ và tràn `Long`. Trường nhập giữ dữ liệu khi Activity tạo lại. | Kiểm tra với lịch sử giao dịch thực sau khi xác minh ngân hàng. |
| FR06, FR07 | Unit test từ chối độ tin cậy `NaN`, vô hạn và ngoài khoảng. Test mô phỏng kết nối lại, pipeline mới đọc cùng kho chống trùng và hai thông báo riêng có cùng số tiền. | Kiểm tra kho Room qua khởi động lại thiết bị với nguồn ngân hàng đã xác minh. |
| LANDING | Liên kết trực tiếp `#delete-account`, `#privacy` và `#terms`. Vitest kiểm tra điều hướng và liên kết cấu hình. | Kiểm tra desktop/mobile thực tế và rà soát pháp lý. |

## Kết quả Pipeline #7

| Yêu cầu | Bằng chứng hiện hành |
|---|---|
| FR17 | Backend test xác nhận trial đồng thời chỉ tạo một lần, hết hạn đúng và RTDN lặp hoặc đến muộn không hạ trạng thái mới. Cần kiểm thử Firebase Emulator và Play Billing riêng. |
| NFR-SEC, ADMIN | Test router xác nhận RBAC và test adapter xác nhận lỗi audit giữ nguyên cấu hình. Firestore Emulator đạt hai test Rules về giới hạn truy cập theo UID và chặn đọc support/audit trực tiếp. Cần review độc lập. |
| FR21 | Test API kiểm tra OTP, thông báo có dấu hoặc thiếu dấu, số dư và số tài khoản. Test xác nhận store rỗng sau các ca bị từ chối và hồ sơ hỗ trợ hợp lệ được lưu. |
| FR02 | Test backend từ chối `auth_time` quá cũ, tương lai hoặc sai kiểu số, đồng thời kiểm tra trạng thái `PENDING` khi gửi lặp. Android có thao tác xác thực lại và gửi yêu cầu, test API client kiểm tra phản hồi `202/PENDING`. Còn kiểm thử đăng nhập và triển khai xử lý xóa ở backend. |
| ADMIN | Test HTTP xác nhận preflight cho origin cấu hình, từ chối origin khác và vẫn bắt xác thực request cập nhật. Còn cấu hình và kiểm tra trên trình duyệt với Firebase Auth. |
| ADMIN, NFR-SEC | Build production và Vitest 6/6 với phụ thuộc có sẵn. Test xác nhận Admin API client giới hạn HTTP ở dev loopback và chặn redirect. Cài sạch còn B07. |
| LANDING | Build production và Vitest 2/2 với phụ thuộc có sẵn. Cài sạch còn B07. |
| FR06 | Bộ test engine đạt 32/32, có ca thông báo ngoại tệ, số tiền không rõ, nhóm chữ số cách nhau bởi khoảng trắng, nhiều khoản cùng giá trị và OTP/tiền ra. |
| FR17, Android | Bộ test app debug đạt 7/7. Parser quyền kiểm tra JSON đúng vị trí, thời gian dạng số nguyên, TTL và URL. Môi trường debug giới hạn HTTP cục bộ ở ba host emulator. |
| FR01–FR22, ADMIN, LANDING | Bảng dưới đây giữ kết quả lịch sử. Trạng thái build/test tại worktree Pipeline #7 theo PROJECT_STATE và TASK_BOARD. |

| Mã | Yêu cầu | Module / File chính | Kiểm thử | Trạng thái |
|---|---|---|---|---|
| FR01 | Onboarding & đồng ý rõ ràng | `android/app/.../ui/screens/MainScreens.kt` (`OnboardingScreen`) | Build debug | IMPLEMENTED |
| FR02 | Xác thực Google Sign-In / xóa TK | `backend/src/handlers.ts` (`/v1/account/deletion-requests`) | Backend test (re-auth) | PARTIAL (chờ `B02` OAuth/Firebase Android) |
| FR03 | Quản lý quyền nghe thông báo | `android/app/.../service/NotificationAccessHelper.kt`, `DiagnosticsScreen` | Build debug | IMPLEMENTED (chờ test thiết bị `B05`) |
| FR04 | NotificationListenerService fail-closed | `PaymentNotificationListenerService.kt`, `NotificationProcessingPipeline.kt` | `NotificationProcessingPipelineTest` (3/3) | IMPLEMENTED (chờ `B01`, `B05`) |
| FR05 | Kiến trúc Bank Parser (5 ngân hàng `EXPERIMENTAL`) | `android/engine/.../parser/*` | `TransactionClassifierAndParserTest` (4/4) | IMPLEMENTED (chờ `B01`) |
| FR06 | Phân loại giao dịch & từ chối OTP/quảng cáo/tiền ra | `android/engine/.../validation/TransactionClassifier.kt` | `TransactionClassifierAndParserTest` (4/4) | VERIFIED (unit test) |
| FR07 | Chống trùng bền vững (không gộp khác GD cùng tiền) | `DeduplicationKeyBuilder.kt`, Room `DedupKeyEntity` | `DeduplicationKeyBuilderTest` (2/2) | VERIFIED (unit test) |
| FR08 | Chuyển số VND sang tiếng Việt & TTS | `VietnameseNumberConverter.kt`, `AndroidVietnameseTtsEngine.kt` | `VietnameseNumberConverterTest` (4/4) | IMPLEMENTED (chờ test loa thật `B05`) |
| FR09 | Quản lý âm thanh & hàng đợi | `SpeechQueueCoordinator.kt`, `AndroidVietnameseTtsEngine.kt` | `SpeechQueueCoordinatorTest` (1/1) | VERIFIED (unit test) |
| FR10 | Chế độ bán hàng (Merchant Mode) | `PaymentAlertRepository.kt`, `MainViewModel.kt`, `HomeScreen` | Pipeline pause test + build | IMPLEMENTED |
| FR11 | Dashboard ("Tổng tiền ghi nhận từ thông báo") | `HomeScreen` | Build debug | IMPLEMENTED |
| FR12 | Lịch sử giao dịch, lọc, xóa, xuất CSV | `TransactionsScreen`, `CsvExporter.kt` | `CsvExporterTest` (1/1) | VERIFIED (unit test + build) |
| FR13 | Thống kê (`Asia/Ho_Chi_Minh`) | `StatisticsCalculator.kt`, `StatisticsScreen` | `OrderAmountMatcherAndAnalyticsTest` (2/2) | VERIFIED (unit test) |
| FR14 | Quản lý ngân hàng | `BankRegistry.kt`, `BanksScreen` | Build debug | IMPLEMENTED (chờ `B01`) |
| FR15 | Hiển thị QR người dùng cung cấp | `PreferencesRepository.kt` (`qrLabel`, `qrAccountHint`) | Chưa nối màn QR riêng | PARTIAL |
| FR16 | Đối soát số tiền đơn hàng đơn giản | `OrderAmountMatcher.kt`, `OrderMatchScreen` | `OrderAmountMatcherAndAnalyticsTest` (2/2) | VERIFIED (unit test) |
| FR17 | Vòng đời Trial & Thuê bao (11 trạng thái) | `EntitlementStateMachine.kt`, `GooglePlayBillingManager.kt`, `backend/src/*` | Android (5/5) + Backend (3 tests) | IMPLEMENTED (chờ `B02`, `B03`) |
| FR18 | Cài đặt | `SettingsScreen` | Build debug | IMPLEMENTED |
| FR19 | Trung tâm chẩn đoán | `DiagnosticsScreen` | Build debug | IMPLEMENTED |
| FR20 | Chế độ đọc thử an toàn ("Thông báo thử nghiệm.") | `AnnouncementFormatter.kt`, `MainViewModel.triggerSafeTestAnnouncement` | `VietnameseNumberConverterTest` + `SpeechQueueCoordinatorTest` | VERIFIED (unit test) |
| FR21 | Hỗ trợ khách hàng | `backend/src/handlers.ts` (`/v1/support`) | Backend test (chặn OTP/raw alert) | PARTIAL |
| FR22 | Kiểm tra phiên bản & cấu hình | `backend/src/handlers.ts` (`/v1/config`) | Backend test | VERIFIED (unit test) |
| NFR-SEC | Bảo mật & quyền riêng tư | `firestore.rules`, `AndroidManifest.xml`, `SECURITY_DESIGN.md` | Backend security input tests | IMPLEMENTED (chờ emulator test `firestore.rules`) |
| ADMIN | Admin Web RBAC + audit log | `admin-web/**`, `backend/src/handlers.ts` | Vitest (1/1) + Backend test | VERIFIED (unit test + build) |
| LANDING | Landing Web tiếng Việt + Privacy/Terms/Delete | `landing-web/**` | Vitest (2/2) | VERIFIED (unit test + build) |

## Pipeline #17

| Yêu cầu | Bằng chứng |
| --- | --- |
| TASK 01, 07 | Commit #16 `cd840d8`, báo cáo test và hai lượt review độc lập. [Kết quả test](docs/TEST_RESULTS.md) |
| TASK 02 | Kiểm tra package/OAuth từ cấu hình Android cục bộ và test hồi quy cấu hình index. Console Google provider, chứng thư và cấu hình Firestore dev còn mở. |
| TASK 03, 06 | Build standalone, test auth/RBAC, readiness, giới hạn yêu cầu và restart. Mô hình HTTPS, ADC/WIF, biến môi trường, theo dõi và rollback trong [hồ sơ triển khai](docs/PIPELINE_17_READINESS.md). |
| TASK 04, 05 | Firestore Emulator kiểm trial qua restart, UID, ticket, audit và yêu cầu xóa. Google Sign-In Android, Admin Web và Firestore dev cần nghiệm thu bằng tài khoản tổng hợp. |

## Pipeline #19

| Phạm vi | Thực hiện và bằng chứng |
| --- | --- |
| 01–02 · B02 và trial 7 ngày | `EntitlementApiClientTest`, `standalone.test.ts`, `firestoreEmulator.integration.mjs`. Cấp theo UID và giờ server, giữ quyền hiện có, xử lý cache và thu hồi qua coordinator. HTTPS/Firebase thật còn B02. |
| 03, 05, 06, 08 · Giao diện | Compose cho từng bước hướng dẫn, tài khoản và Plus. Giá lấy từ Google Play, có trạng thái không khả dụng và giới hạn thời gian tải. |
| 04 · Mẫu giọng đọc | `SpeechTemplateValidatorTest`, `SpeechCancellationIntegrationTest` và thử UI. Lọc cục bộ, hỗ trợ mẫu cũ hợp lệ và preview tổng hợp. |
| 07 · QR cục bộ | `LocalQrImage`, QR picker, ảnh toàn màn hình và xác nhận xóa. Xem kiểm thử ảnh bên dưới trong kết quả Pipeline #19. |
| 09–11 · Nghiệm thu và bàn giao | `docs/TEST_RESULTS.md` và `build/pipeline19/`. |
