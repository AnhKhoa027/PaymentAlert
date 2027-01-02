# TEST_RESULTS.md — Kết quả kiểm chứng thực tế

## Pipeline #37

Baseline `520c5ab69a53feb4607182700b6bbc002804ad82` khớp `main` cục bộ. Merge #36 chứa đủ sáu tài liệu và 10/10 checksum hồ sơ #36 khớp. GitHub PR #30 và HEAD từ xa còn BLOCKED. Probe host tới HTTPS Development, dùng CA #35 và kiểm hostname, trả /health 200 và /ready 200.

| Gate | Môi trường | Kết quả |
| --- | --- | --- |
| Engine baseline và hồi quy parser | JVM | Baseline PASS. Hai ca mới FAIL trước bản sửa. Bản cuối PASS 83/83, gồm 28 fixture tổng hợp. |
| App Debug / Release | JVM | PASS 84/84 mỗi variant. Không có ca bỏ qua trong các suite JVM. |
| Android lint | Dev LAN Debug / Release | PASS, 0 lỗi. Còn 18 cảnh báo Debug và 19 cảnh báo Release, ở tài nguyên và mã cũ. |
| Firebase preflight, build, signing, endpoint và CA | Dev LAN Debug | PASS. APK #37 khớp signer #36. |
| Room, ca bán, chống trùng và TTS test double | Emulator API 36 | PASS 3/3 sau lượt đầu FAIL vì ANR khởi động tiến trình. Lượt cài lại đúng APK bàn giao cũng PASS 3/3. |
| Room qua reboot | Emulator API 36 | PASS 1/1 ghi trước reboot và PASS 1/1 đọc lại sau reboot. Lượt đọc ngay sau boot FAIL vì ANR khởi động tiến trình. Lượt chạy lại từ chối khóa lặp và nhận sự kiện khác cùng số tiền. |
| Foreground, chuyển Home, tắt và mở tiến trình | Emulator API 36 | PASS cho mở app và đổi PID. |
| Listener có quyền, âm thanh thật và B02 đầy đủ | Thiết bị thật | BLOCKED. Còn yêu cầu mẫu ngân hàng, thiết bị và các tài khoản thử được duyệt. |
| Backend và Web regression | Development | NOT_EXECUTED. Không có diff backend hoặc web. |

APK `PaymentAlert-P37-Dev-LAN.apk` có SHA-256 `eecc914ed8e550fbf2b5090ce552fb5fbb62c32347d6544c6916200a7d634659`. Hồ sơ, APK và checksum đặt tại `build/pipeline37/handoff/` trên D, log tại `build/pipeline37/logs/`. B01–B03 và review bảo mật độc lập còn mở. [Checklist](OWNER_ACTION_CHECKLIST.md#pipeline-37)

## Pipeline #36

| Kiểm tra | Kết quả |
| --- | --- |
| Baseline | ffacd274f32cad1ce419c239517d7b358f5d9aeb trùng main cục bộ. Merge #35 chỉ đổi sáu tài liệu. Mã chạy, CI và lockfile khớp SHA build #32 và kiểm lại 13 checksum bàn giao. |
| Android | Preflight, assembleDebug, apksigner và kiểm tài nguyên APK PASS. Engine 51/51, App 82/82, fixture TTS 1/1, 0 bỏ qua. Lint 0 lỗi, 18 cảnh báo, gồm cảnh báo CA bị coi là không dùng. AAPT2 xác nhận XML APK tham chiếu đúng resource CA. Hai thư viện native được đóng gói nguyên bản sau lỗi quyền llvm-strip. |
| HTTPS và Firebase Emulator | Probe agent với TLS kiểm chứng /health 200, /ready 200, 401 token thiếu/sai, hostname sai bị từ chối và CORS origin ngoài allowlist trả 403. Backend build/test 67/67, Auth/Firestore Emulator 13/13, xóa chỉ trên UID tổng hợp. |
| Hai Web | Tái sử dụng build/test #35 cho cùng source và lockfile, Admin 16/16 và Landing 6/6. Live Admin chờ origin, trust CA và vai trò thử. |
| Nghiệm thu ngoài | Chưa có thiết bị ADB. Google Sign-In, ghi Firestore live, PR #29 từ xa, advisory và review độc lập chờ bằng chứng. |

APK SHA-256 bac7c64fe925e19a5865c75b12b6f71b2fe03a6063a6ce77ea4e4a91ff7b7f92. Bàn giao tại build/pipeline36/handoff/ và log tại build/pipeline36/logs/ trên D. [Checklist](OWNER_ACTION_CHECKLIST.md#pipeline-36)

Integrator chạy lại preflight `dev-lan`, biên dịch Android và kiểm tra 133 test JVM (App 82/82 chạy lại, Engine 51/51 từ đầu ra Gradle còn hiệu lực). Backend build và 67/67 test chạy lại. Kiểm lại APK bàn giao bằng `apksigner`, `aapt2` và 10 checksum. Probe HTTPS host đạt với CA #35 và kiểm hostname. Hai Web dùng kết quả #35 sau khi so khớp toàn bộ tệp được Git theo dõi của mỗi Web và các module dùng chung. `git diff --check` đạt, index không có xung đột và rà mẫu bí mật trên diff không có kết quả. Log chạy lại nằm trong `build/pipeline36/logs/integrator-android.log` và `integrator-backend.log`.

## Pipeline #35

Baseline `af44ac4f670cfdf629119fcb896370580818cd13` trùng `main` cục bộ và merge #34 chứa đúng 9 Markdown. Đối chiếu GitHub HEAD/PR #28 vướng kết nối cổng 443 và `approval request failed`. Diff mã chạy/CI/runtimes với nguồn #32 rỗng, 13/13 checksum bàn giao #32 khớp.

| Gate | Kết quả |
| --- | --- |
| Backend Node 22.13.0 / npm 10.9.2 | Cài 208 gói từ cache #32 bằng `npm ci --offline --engine-strict --no-audit --no-fund`. `npm run build:prod` và `npm test` đạt, 67/67 test, 0 bỏ qua. |
| Admin Web và Landing Web | Với Node 24.21.0, cài từ cache #32, build TypeScript/Vite và Vitest đạt. Admin 16/16, Landing 6/6. |
| Probe standalone Development | `/health` 200 trên loopback với `paymentalert-dfcad`. Thiếu token hoặc token sai trả 401. CORS chỉ cấp header cho origin thử trong allowlist. `/ready` 503. |
| Cloud Development | ADC/Auth trả `EACCES`. Firestore chưa trả kết quả trong ngân sách 14 giây. Caddy báo `Access is denied`. TLS host và thiết bị chưa có bằng chứng. |
| Android JDK 21.0.13.1 / Gradle 8.13 | Sau lỗi quyền đọc JAR ở bản Gradle trên C, dùng lại bản Gradle trên D. Compile Debug, preflight `firebase-only`, 82/82 App test và lint đạt. Lint 0 lỗi, 17 cảnh báo. `:engine:test` up-to-date với JUnit XML 51/51. Gradle dùng phương án dự phòng khi Kotlin daemon vướng quyền. APK #34 vắng ở nơi bàn giao, ADB chưa thấy thiết bị. APK #35 chờ HTTPS. |
| Tái sử dụng theo SHA | #32 Engine 51/51, Auth/Firestore Emulator và Rules 13/13, instrumentation 3/3. #34 Firebase-only 82/82 và lint 0 lỗi, 17 cảnh báo. #33 hồi quy quyền/TTS 23/23. |
| Nghiệm thu và audit | E2E 01–10 BLOCKED. Advisory và review độc lập còn chờ. [Checklist](OWNER_ACTION_CHECKLIST.md#pipeline-35) |

Integrator chạy lại Backend build/test, xác nhận cú pháp ba script PowerShell Dev LAN và `probe-dev-lan.mjs`. Git index rỗng ở danh sách xung đột, `git diff --check` đạt và rà soát nhanh không phát hiện dấu hiệu bí mật hay tệp log trong phạm vi bàn giao Git. Thay đổi được giới hạn ở tài liệu. Log tại `build/pipeline35/logs/` trên D.

## Pipeline #34

Baseline cục bộ `bb9442666fa58e25009679e1acfc97d1e97bd13c` trùng `main`. Merge #33 đổi đúng 9 Markdown. Diff mã chạy với SHA build #32 `7a93c248082382452cd0745765890f4e136084c9` rỗng trong Android, Backend, hai Web, CI và module Web dùng chung. 13/13 checksum #32 đạt. Kiểm chứng PR #27 và HEAD GitHub BLOCKED do nguồn từ xa chưa truy cập được.

| Gate | Kết quả |
| --- | --- |
| Firebase Debug | PASS. `:app:preflightDebugFirebase :app:signingReport` với profile `firebase-only`, JDK 21, Gradle 8.13 và SDK 36. JSON tại `D:\PaymentAlert-Config\debug\google-services.json`. |
| Build, test và lint Firebase-only | PASS. `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` chạy ngoại tuyến, 82/82 test, 0 bỏ qua. Lint 0 lỗi và 17 cảnh báo hiện có. SDK bị từ chối quyền khi Javac đóng ZIP JAR hệ thống và khi gọi `llvm-strip`. Gradle báo thành công và đóng gói hai thư viện native theo cơ chế dự phòng của AGP. |
| APK Firebase-only | PASS. `aapt2` xác minh package, project, app ID và Web OAuth. `apksigner` xác nhận chữ ký v2 khớp #32. SHA-256 APK `9ec8c658d3c3c22d25859e852762f0b1b2c6107d899267fdbfc8bb5f2c3b8fa8`. |
| Tái sử dụng #32–33 | PASS trong phạm vi nguồn đã đối chiếu. Engine 51/51, Release JVM 82/82, Backend 67/67, Admin Web 16/16, Landing Web 6/6, Auth/Firestore Emulator 13/13, instrumentation 3/3 và hồi quy quyền/TTS #33 23/23. |
| Advisory, HTTPS và E2E B | BLOCKED. Kiểm kê lockfile đạt. Chờ registry hoặc snapshot advisory đã duyệt, URL HTTPS và runtime, thiết bị được phép có giọng `vi-VN`. |
| Cài đè, Google Sign-In, Firebase Auth, xác minh ID token và Firestore ghi | NOT_EXECUTED. Các gate runtime cần bằng chứng riêng trên thiết bị và môi trường thử. |

Integrator chạy lại `:app:preflightDebugFirebase :app:signingReport` ngoại tuyến với signer đã đăng ký và xác minh lại chữ ký APK #32/#34 cùng tài nguyên Firebase trong APK #34. Đối chiếu 7/7 checksum bàn giao #34, 13/13 checksum #32 và 82 test từ báo cáo JUnit. Diff chỉ gồm 9 Markdown, `git diff --check` đạt và index không có xung đột. Các gate build/test khác dùng bằng chứng ghi trong bảng. Review Code Reviewer và Security Agent đang chờ.

Đầu ra và báo cáo tại `build/pipeline34/handoff/`, log tại `build/pipeline34/logs/` trên ổ D.

Dung lượng trống trước và sau lượt tích hợp là 33.804.754.944 → 33.804.111.872 B trên C và 66.634.166.272 → 66.633.801.728 B trên D. Checkpoint lưu tại `build/pipeline34/checkpoint.patch` vì Git bị từ chối ghi `index.lock` và hệ thống phê duyệt đã từ chối yêu cầu ghi ngoài worktree.

## Pipeline #33

Mã chạy khớp bàn giao #32. Dùng lại kết quả Android build/lint và JVM, Backend 67/67, Auth/Firestore 13/13, Admin 16/16, Landing 6/6 và instrumentation 3/3 trong `D:/.aio-worktrees/PaymentAlert-job32/build/pipeline32/handoff/TEST_RESULTS.md`. Hồ sơ #33 không có thay đổi build hoặc mã chạy.

| Kiểm tra #33 | Kết quả |
| --- | --- |
| JVM có phạm vi | Kotlin 2.3.21 và JUnit 4.13.2, chạy trực tiếp từ nguồn hiện tại bằng thư viện cache. `AccountEntitlementCoordinatorTest` 16/16, `SpeechQueueCoordinatorTest` 4/4, `SpeechCancellationIntegrationTest` 3/3. Đã kiểm các ca revision đảo thứ tự, đổi UID, tái tạo coordinator, reconnect, dừng bộ phát mô phỏng, xóa hàng đợi và bỏ callback cũ. |
| AVD API 36 và APK Preview #32 | Cài APK có checksum đã xác minh, tới Trang chủ từ Welcome. Force-stop và mở lại trở về Welcome, lặp lại quan sát #32. Luồng này là Preview. Phiên đăng nhập Emulator sau force-stop có bằng chứng #32. |
| TalkBack | Xác nhận TalkBack trong `Bound services` trên AVD và khôi phục cấu hình sau thử. Điều hướng toàn luồng và đầu ra âm thanh còn mở. |
| Phiên Auth/Firestore và Backend cục bộ cho AVD | Hệ thống phê duyệt tự động từ chối lệnh khởi động bộ dịch vụ demo với `approval request failed`. Đổi tài khoản, khôi phục phiên thật và reconnect trên AVD chưa có bằng chứng mới. |
| Firebase-only Debug | `FIREBASE_DEBUG_CONFIG_BLOCKED`. Lượt rà thấy duy nhất JSON Release. Kết quả Gradle preflight fail-closed kế thừa #32. [Chi tiết cấu hình](EXTERNAL_VALIDATION_REPORT.md) |
| Tính toàn vẹn artifact | 13/13 checksum bàn giao khớp. APK Signer SDK 36 xác minh lại chữ ký v2 của Preview và Emulator. |

### E2E B · Thu hồi

| Mốc UTC | Bằng chứng |
| --- | --- |
| Backend commit | **2027-01-01T14:50:32.309Z** trong Firestore #32, revision 2 → 3. Admin Web hiển thị trạng thái thu hồi đúng UID của fixture. |
| Android nhận và áp dụng revision | Chưa đo trong tiến trình. #32 ghi Backend hoàn thành `PUT /v1/account` lúc **14:50:41.256Z**, runner thấy nhãn thu hồi trên Android lúc **14:50:44.522Z**. Khoảng commit đến nhãn UI là 12,213 giây và có thao tác refresh thủ công. |
| Âm thanh TTS dừng | Chưa đo. AVD #32 thiếu giọng Việt ngoại tuyến, AVD headless #33 chạy với âm thanh tắt. JUnit đạt dừng bộ phát mô phỏng, bỏ mục chờ và từ chối callback cũ. Nghiệm thu âm thanh thật còn mở. |

### Audit ba lockfile

`DEPENDENCY_AUDIT_EXTERNAL_BLOCKED`. Ba lockfile khớp #32. Kiểm kê #33 gồm các bản ghi đã khóa, loại trừ bản ghi root. Giữ các phiên bản #31.

| Module | Tổng | Production-reachable | Chỉ dev | Phụ thuộc gián tiếp |
| --- | ---: | ---: | ---: | ---: |
| Backend | 208 | 207 | 1 | 202 |
| Admin Web | 151 | 10 | 141 | 138 |
| Landing Web | 151 | 10 | 141 | 138 |

#32 nhận mã 1 ở cả ba lượt `npm audit --json` từ endpoint Quick Audit. Hệ thống phê duyệt tự động từ chối lượt chạy ngoài sandbox với `approval request failed`. #33 chỉ thăm dò kết nối tới `https://registry.npmjs.org/-/npm/v1/security/advisories/bulk` bằng HEAD và nhận curl **7** tại cổng 443, trước khi có phản hồi HTTP. Bằng chứng xác định bước kết nối thất bại, thiếu dữ liệu để quy về DNS, proxy hay firewall cụ thể. Chưa có nguồn snapshot npm được duyệt trong phạm vi rà. Cần kết quả mới đủ ba lockfile trên runner được phép hoặc từ bộ dữ liệu advisory đã duyệt. [npm audit](https://docs.npmjs.com/cli/v11/commands/npm-audit/) · [OSV-Scanner offline](https://google.github.io/osv-scanner/usage/offline-mode/)

## Pipeline #31

Baseline Git `914e726ca57666d30611864e4755036ff1e2de96`. SHA của checkpoint, danh sách tệp và log theo lệnh có trong `build/pipeline31/handoff`. Kết quả dưới đây dùng source của #31.

| Gate | Runtime và lệnh | Kết quả |
| --- | --- | --- |
| Backend | Node `22.13.0`, npm `10.9.2`. `npm ci --offline --no-audit --no-fund`, `npm run build:prod`, `npm test`. | PASS · 0/0/0 · 67/67 test, 0 bỏ qua. |
| Auth, Firestore, Rules | Firebase CLI `15.39.0`, Java 25. `emulators:exec --project demo-paymentalert-p31 --only auth,firestore "node --test --test-concurrency=1 tests/authEmulator.integration.mjs tests/firestoreEmulator.integration.mjs"`. | PASS · 0 · 13/13, 0 bỏ qua. |
| Admin Web | Node `24.21.0`, npm `10.9.2`. `npm ci --offline --engine-strict --no-audit --no-fund`, `npm run build`, `npm test`. | PASS · 0/0/0 · 16/16. |
| Landing Web | Node `24.21.0`, npm `10.9.2`. Cùng các lệnh Admin Web. | PASS · 0/0/0 · 6/6. |
| npm audit | `npm audit --json` cho Backend, Admin và Landing. | BLOCKED · 1/1/1 · endpoint bị chặn. Yêu cầu mở quyền trả `approval request failed`. |
| Browser | Chrome `159.0.8154.113`; hai lượt liên tiếp của `node tests/webBrowser.integration.mjs` trong cùng phiên Auth/Firestore Emulator. | PASS · 0 · 28 ảnh của lượt sau, 6 viewport, Admin và Landing, audit và worker xóa. |
| Android Preview | Gradle `8.13`, JDK 21, SDK/API 36. `build :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest --offline`; chạy lại riêng ba task JUnit với `--rerun`. | PASS · 0/0 · Engine 51/51, Debug 82/82, Release 82/82. Lint 0 lỗi, 17 Debug và 19 Release. |
| Android Emulator | Cùng toolchain. `PAYMENTALERT_AUTH_EMULATOR=true`, project `demo-paymentalert-p31`, API `http://10.0.2.2:8787`. `:app:testDebugUnitTest :app:assembleDebug --offline`. | PASS · 0 · 82/82 và APK Debug. |
| Android instrumentation và UI | AVD API 36 trên D. `adb shell am instrument -w -r vn.paymentalert.app.debug.test/vn.paymentalert.app.LocalDatabaseTestRunner` và script smoke Preview với font `2.0`. | PASS · 3/3 sau khi thử lại · `INSTRUMENTATION_CODE: -1`. Smoke 0, 15 ảnh. |
| Firebase-only Debug | `:app:preflightDebugFirebase -PpaymentalertBuildProfile=firebase-only --offline`. | BLOCKED · 1 · Thiếu `debug/google-services.json` của `vn.paymentalert.app.debug`. Kiểm tra fail-closed tái hiện được. |
| Firebase-only/Development thực | Cấu hình Debug, chứng thực Google, readiness HTTPS và môi trường development. | NOT_EXECUTED · Chờ B02. |

### Android lint

Pipeline #30 ghi 28 Debug và 30 Release. Mã #31 chuẩn hóa thứ tự tham số `Modifier` và kiểm lại trên hai biến thể, còn tổng 36 cảnh báo. Báo cáo XML/TXT chỉ ghi các nhóm dưới đây.

| Kiểm tra | Nhóm | Debug / Release | Lý do giữ |
| --- | --- | --- | --- |
| `ConfigurationScreenWidthHeight` | Compatibility | 1 / 1 | Thay API đo chiều rộng có thể đổi breakpoint theo inset/cửa sổ. Cần nghiệm thu trên nhiều kiểu cửa sổ trước khi đổi cách đo. |
| `ObsoleteSdkInt` | Compatibility | 1 / 1 | Hai tài nguyên adaptive icon còn cùng tên ở `mipmap-anydpi` và `mipmap-anydpi-v26`. Gộp thư mục thay đổi ưu tiên tài nguyên của launcher. |
| `IconLauncherShape` | Cosmetic | 10 / 10 | Hai biểu tượng bitmap được duyệt, mỗi loại có 5 density. |
| `IconDuplicates` | Cosmetic | 5 / 5 | Biểu tượng legacy và round chứa cùng bitmap tại 5 density, phục vụ khai báo tài nguyên hiện hành. |
| `MonochromeLauncherIcon` | Compatibility/cosmetic | 0 / 2 | Hai adaptive icon chưa có lớp themed icon. Cần thiết kế lớp monochrome đã duyệt. |

Các báo cáo không có warning phân loại bảo mật, correctness, accessibility, performance hoặc deprecated API. Bằng chứng UI chi tiết và các mục chưa chạy ở [nghiệm thu #31](PIPELINE_31_ACCEPTANCE.md).

## Pipeline #30

| Gate | Lệnh và kết quả |
| --- | --- |
| Backend · Node 22.13 | `npm.cmd ci --offline --no-audit --no-fund` cài 208 gói, `npm.cmd run build` đạt, `npm.cmd test` 67/67, 0 bỏ qua. |
| Auth và Firestore | `firebase emulators:exec --only auth,firestore` chạy hai suite theo thứ tự, 13/13, 0 bỏ qua. Project demo, dữ liệu tổng hợp. |
| Android build và unit | Gradle 8.13, JDK 21.0.13.1, SDK 36, offline. Preview `build lint --continue` và `:app:assembleDebug` đạt. Engine 51/51, Debug 82/82 và Release 82/82, 0 bỏ qua. Lint Debug 0 lỗi/28 cảnh báo, Release 0 lỗi/30 cảnh báo. Profile Emulator `:app:assembleDebug` đạt, Debug 82/82. |
| Android instrumentation | AVD API 36 cô lập trên D. Runner dùng dữ liệu tổng hợp, 3 ca migration, cách ly tài khoản/ghi đồng thời và pipeline thông báo, 0 lỗi. |
| Android UI smoke | `node android/tools/ui-smoke.cjs` đạt trên AVD API 36. Kiểm tra Welcome, Home, QR, lịch sử, thống kê, ngân hàng, gói sử dụng, chẩn đoán, Dark Mode và bố cục 320dp với font 130%. Có 15 ảnh. TalkBack và ma trận font 200% chưa chạy. |
| Android → Backend → Firestore → Admin API | Tái hiện lỗi Auth Emulator thiếu định danh SDK trên AVD. Sau bản sửa, Android đăng nhập, kích hoạt trial 7 ngày, Firestore lưu entitlement, màn thiết lập hiển thị trial và Admin API tìm đúng UID. Nghiệm thu Admin Web bằng browser còn thiếu. |
| Firebase-only Debug | `:app:processDebugGoogleServices` từ chối với `Missing Firebase JSON for debug`. JSON tìm thấy thuộc `vn.paymentalert.app` và có Android OAuth/Web OAuth, nên chỉ có bằng chứng kiểm tra cấu trúc của cấu hình Release. |
| Admin Web | `npm.cmd ci --offline --no-audit --no-fund`, build đạt trên Node 22.13, `npm.cmd test -- --pool=threads` 16/16. Gate Node ≥24.12 chưa chạy. |
| Landing Web | `npm.cmd ci --offline --no-audit --no-fund`, build đạt trên Node 22.13, `npm.cmd test -- --pool=threads` 6/6. Gate Node ≥24.12 chưa chạy. |
| Browser | Chrome và Edge headless lỗi `GPU process isn't usable`. E2E, ảnh và kiểm tra responsive/keyboard trên browser chưa chạy. |

Hai ca Web cho request lọc tài khoản và route 404 đỏ trước bản sửa. Ca audit legacy đỏ trước bản sửa vì API trả `400` khi nhận bộ lọc định danh. [Nghiệm thu #30](PIPELINE_30_ACCEPTANCE.md)

## Pipeline #29 · Admin Web và Landing Web

**`PARTIALLY_COMPLETE_BLOCKED`**. Worktree `aio/job-29` bắt đầu sạch tại `4a9a3ff5a7e0c83818d0c6d11d2f708344302b16`, trùng với `main` cục bộ. Merge có đúng 37 tệp so với parent thứ nhất. `git diff --quiet 256ce20 HEAD` thoát 0 ở baseline. Ref `origin/main` cục bộ tại `282099c` chậm 40 commit. PR #22 và ref từ xa chưa xác minh.

### Kiểm kê baseline

| Phân loại | Trước Pipeline #29 |
| --- | --- |
| Đã triển khai | State machine thuê bao, lịch sử revision cho UID tổng hợp, trial theo giờ server, xử lý xóa có worker, Firestore Rules bảo vệ bộ sưu tập đặc quyền. |
| Đã có nhưng chưa nối hết | Firebase popup thiếu khôi phục phiên. Public config chưa nối thông tin ngân hàng Landing. API xóa chưa nối biểu mẫu Web. |
| Placeholder hoặc vùng thiếu UI | Giá thuê bao đề xuất, danh sách tài khoản vận hành, trạng thái xóa và giám sát hệ thống. |
| Lỗi nghiệp vụ | Quyền Admin dựa vào claim trong token cũ, ticket có thể chuyển lùi, audit chưa phân trang, FAQ mô tả dùng thử kích hoạt chủ động. |
| Thiếu test | Phiên sau reload, vai trò thay đổi khi còn token, phân trang Admin, browser tích hợp và responsive. |
| Chờ bên ngoài | PR #22 từ xa, bằng chứng ngân hàng B01, Firebase thật B02 và Billing SDK thật B03. |

### Lệnh đã chạy

| Hạng mục | Runtime và kết quả |
| --- | --- |
| Backend | Node `22.13.0`, npm `10.9.2`. `npm ci --offline`, `npm run build:prod`, `npm test` thoát 0. 66/66 test. |
| Admin Web | Node `24.14.0`, npm `10.9.2`. `npm ci --offline`, production build và Vitest thoát 0. 15/15 test. |
| Landing Web | Node `24.14.0`, npm `10.9.2`. `npm ci --offline`, production build và Vitest thoát 0. 6/6 test. |
| Emulator | Firebase CLI `15.39.0`, Auth 1/1, Firestore và Rules 12/12 trên `demo-paymentalert-p29`. Kiểm thử UID, role, hết hạn, vô hiệu hóa, thu hồi, xóa sau lỗi và rollback cục bộ. |
| Trình duyệt | Chrome `159.0.8154.113`, Playwright Core `1.61.1`. Gate thoát 0, có 26 ảnh. Luồng Emulator kiểm tra đăng nhập, tài khoản thường bị chặn, khôi phục phiên, thu hồi vai trò, các trang chính, xóa từ Landing và menu mobile. Kiểm tra tràn ngang ở 360/390/768/1024/1440/1920px. |
| Android | JDK 21, SDK 36, Gradle 8.13. Gate build/JVM/lint/APK thoát 1 ở bước phân giải plugin `com.android.application:8.13.2` ngoại tuyến. Yêu cầu chạy tải phụ thuộc ngoài sandbox trả `approval request failed`. Chưa có APK #29. |

Luồng trình duyệt dùng danh tính email/mật khẩu tổng hợp trong Firebase Auth Emulator. Hai Web production tiếp tục dùng Google. Nghiệm thu Google popup thật, screen reader và môi trường production còn mở.

### Bàn giao

Gói ngoài worktree gồm hai production build, ảnh Chrome, log, patch, danh sách tệp và SHA-256. [Ma trận quyền](ADMIN_PERMISSION_MATRIX.md) · [Review mã](WEB_CODE_REVIEW.md) · [Kiểm tra bảo mật](WEB_SECURITY_VALIDATION.md) · [Nghiệm thu UI](WEB_UI_ACCEPTANCE.md)

## Pipeline #28 · Thuê bao và entitlement

**`PARTIALLY_COMPLETE_BLOCKED`**. Checkout `aio/job-28` bắt đầu sạch tại `0164b4c852065ccb7ab807c5be95d70ef919f507`, trùng `main` cục bộ và chứa merge #27. Ref `origin/main` cục bộ ở `282099c`, chậm 38 commit. Không truy cập được PR #21 qua GitHub. Checkpoint `1889771` còn ngoài ancestry. Hồ sơ #19 ghi nhận đã nhập thay đổi #18, nên patch #28 không cherry-pick checkpoint này.

| Hạng mục | Kết quả trên mã bàn giao |
| --- | --- |
| Android | `build :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest` đạt với JDK 21, SDK 36 và Gradle 8.13 ngoại tuyến. |
| Android JVM | Engine 51/51, Debug 81/81, Release 81/81. Có test mới cho Verify lease và callback cùng UID nhưng khác thế hệ phiên. Không có test bị bỏ qua. |
| Android Lint | 0 lỗi. Cảnh báo bằng baseline, 28 Debug và 30 Release. |
| Android instrumentation | 3/3 trên AVD API 36 với APK Debug và APK test từ bản bàn giao. Room, migration, xử lý thông báo và hủy TTS theo fixture. |
| Bố cục Plus | AVD API 36 ở 320dp, giao diện sáng và tối, font 130% và 200%. Kiểm tra nhãn gói, trạng thái chưa xác minh và nhóm thao tác trong chế độ xem trước ngoại tuyến. Ảnh nằm trong thư mục `ui-handoff` của gói bàn giao. |
| Backend | `npm run build:prod` và `npm test` đạt, 63/63. Ca hồi quy trial, xác minh lại token thu hồi, RTDN đến muộn và rollback đã chạy. |
| Firebase Emulator | Auth 1/1, Firestore/Rules 12/12 trên project demo. Có xác minh UID, RBAC, client bị chặn đọc revision, tranh token, thu hồi nguyên tử và xóa lịch sử. |
| Admin Web | Vite build đạt, Vitest 14/14. Máy kiểm thử dùng Node 22.13.0. Manifest Admin Web yêu cầu Node từ 24.12.0. |
| Review độc lập | Hai lượt review mã và bảo mật cho Billing/RTDN cùng lượt đọc bổ sung cho lịch sử Admin. [Phát hiện và xử lý](ENTITLEMENT_SECURITY_VALIDATION.md) |

APK Debug `vn.paymentalert.app.debug`, 25.639.338 byte, ký APK v2. SHA-256 `AB09083C88F6B91614D059DBAFC1D0D4769C3F4389237402C7B60891209DEB72`. Fingerprint chứng thư SHA-256 `3E0B461F7254E1D9A9781FEE540C182FFE5F17D3FA282B6E998A07092E996242`. Sandbox từ chối ghi thư mục bàn giao ổ D. APK, patch và log nằm ngoài worktree tại `%TEMP%/PaymentAlert-Pipeline28`.

Các ca Billing SDK đầu cuối như khôi phục sau khi cài lại, đổi thiết bị, kết thúc giao dịch chờ khi tiến trình đã đóng và thử lại kết nối Play còn chờ kiểm tra. [Checklist B03](BILLING_EXTERNAL_VALIDATION.md)

## Pipeline #27 · Notification Engine

**`IMPLEMENTATION_COMPLETE_EXTERNAL_VALIDATION_REQUIRED`**

Cây làm việc bắt đầu tại `05335dc` trên `aio/job-27`. Môi trường kiểm thử dùng Gradle 8.13 ngoại tuyến, JDK 21, SDK 36, Node 22 và Firestore Emulator 1.22.0.

| Hạng mục | Kết quả |
| --- | --- |
| Android Full Build | `build :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest --continue` thành công. Lint 0 lỗi, giữ số cảnh báo baseline (28 Debug, 30 Release). |
| Android Engine | 51/51. Có kiểm tra nguồn trước nội dung, mất quyền giữa chừng, số nguyên VND, danh tính giao dịch, cạnh tranh, lỗi ghi và ranh giới nửa đêm, tháng và năm theo giờ Việt Nam. |
| App Debug và Release JVM | 78/78 mỗi biến thể. Gồm hủy câu và bỏ callback cũ, kiểm lại nguồn trước câu chờ, tạm dừng theo UID và Motion theo thế hệ phiên và vòng đời. |
| Android API 36, Room và luồng tích hợp | 3/3 trên AVD cô lập. Migration v1→v2, phục hồi khi mở lại Room, cạnh tranh ghi, rollback khi mất quyền, tách UID, vòng đời ca và từ fixture qua Room tới TTS test double và Accepted Event. |
| Backend | `npm run build:prod` đạt. `npm test` đạt 54/54. |
| Firestore Emulator và Rules | 11/11 trên project demo, gồm giới hạn đọc theo UID, từ chối client ghi entitlement và quyền với support/audit. |
| Review mã và bảo mật độc lập | Đã rà soát và sửa điểm chặn. [Chi tiết](NOTIFICATION_ENGINE_VALIDATION.md) |

Lượt AVD đầu không ghi khoản fixture vì regex hậu tố chạy khác trên Android. Probe cùng biểu thức trên JDK 21 và Android 36 cho thấy khác biệt của `\G` khi bắt đầu từ offset. Lượt sau dùng `matchAt`, ghi đúng một hàng, phát đúng một câu qua test double và đúng một Accepted Event sau hai lần gửi fixture.

APK Debug preview `vn.paymentalert.app.debug`, 25.182.084 byte, chữ ký APK v2 đã xác minh. SHA-256 `38216A991C2C90632E3DCEA962E3925B45E4F373E521747D3D7BC0D0CBD66473`. Sandbox từ chối thư mục bàn giao ổ D. APK lưu ngoài worktree bằng Checkpoint Artifacts trong thư mục `PaymentAlert-Pipeline27` thuộc `%TEMP%`. Bản preview dùng cho kiểm thử cục bộ khi thiếu cấu hình Firebase development.

Nghiệm thu quá trình cấp quyền, khởi động lại thiết bị thật, giọng Việt ngoại tuyến, Motion với nguồn ngân hàng được cấp phép và Firebase live tiếp tục theo [checklist](EXTERNAL_VALIDATION_CHECKLIST.md). B01 và B02 vẫn độc lập.

## Pipeline #25 · Backend development

**`PARTIALLY_COMPLETE_BLOCKED`** trên `aio/job-26`, baseline `19b0560828672f81a809ecb45388267510ac15e1`. `origin/main` cục bộ là `282099c` và là tổ tiên của baseline. GitHub từ xa bị chặn kết nối, nên PR #19 và ref live chưa được xác minh. Cây `android/` và `artifacts/p24/` của baseline khớp `6d110fe`. APK Motion Fix #24 ở kho bàn giao có SHA-256 `66BF36C2BD8A7759C4733D68F1A43069D7824544AE35A609D5183BEBBA38087D`. Logo PNG khớp SHA-256 trong hồ sơ #24. [Ma trận 24 màn](../artifacts/p24/UI_SCREEN_MATRIX.md)

| Hạng mục | Lượt chạy thực tế trên thay đổi P25 |
|---|---|
| Android Gradle 8.13 và JDK 21 | `build :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug` đạt. Engine 43/43, App Debug 75/75 và App Release 75/75. Lint 0 lỗi, Debug 28 cảnh báo, Release 30 cảnh báo. APK Debug cục bộ dùng để kiểm tra build. |
| Profile Dev LAN | Với CA fixture cô lập, Gradle kiểm signer, sinh và xử lý được XML TLS, BuildConfig và tài nguyên Google Services. JSON P20 đúng project `paymentalert-dfcad`, có Android OAuth cho `vn.paymentalert.app.debug` và Web OAuth khớp `default_web_client_id`. Signer Debug SHA-1 `C0AA86339C9A716C8A601DA36C4003821EC7436E` và SHA-256 `718CC8AA42B2834A1364E2E6BEBBC10967081C6DC2D0DC0086C2C82EB60E7C16` khớp APK Motion Fix. Console Firebase chưa kiểm tra live. Biến thể Release có ID `vn.paymentalert.app` và bản build cục bộ chạy chưa cấu hình ký Release. |
| Backend | `npm run build:prod` và `npm test` đạt 54/54. Ca mới kiểm IPv4 riêng và từ chối public, loopback, wildcard, IPv4 sai định dạng. Ca trial kiểm đồng thời, khoảng thời gian 604.800.000 ms và mốc không đổi sau hết hạn. |
| Firebase Auth, Firestore và Rules Emulator | Auth 1/1, Firestore 11/11. Kiểm tra token hết hạn/thu hồi, 401/403, UID isolation, Rules, trial đồng thời và thời gian giữ nguyên qua lần đọc lại. Standalone trên project `demo-paymentalert-p25` trả `/health` 200 và `/ready` 200. |
| Android E2E với AVD | APK Auth Emulator cài và mở trên API 36. Đăng nhập hai tài khoản tổng hợp, khôi phục phiên sau khi mở lại, đăng xuất và đổi tài khoản. AVD hiện ngày bắt đầu và hết hạn đúng. Firestore Emulator xác nhận đúng 2 `users`, 2 `trials` và 2 `entitlements` theo UID, đúng 7 ngày mỗi trial. SHA-256 APK fixture `C304FCE9285ED253D07481A7F95EDD2B8EE36B9407EED86164A72355743CD45F`. |
| Admin Web | Vite trả HTTP 200 ở loopback. Build và 14/14 test đạt. Máy có Node 22.13 và npm báo `EBADENGINE` vì SDK Web yêu cầu Node ≥24.12. Phiên với Firebase dev chưa kiểm. |
| AI Office Checkpoint Artifacts | Bản cài `V18.3-CHECKPOINT-ARTIFACTS-1` đạt 7/8 test, gồm lưu APK/video 25 MiB ngoài worktree và giữ artifact khi restore. Ca orchestrator bị `EPERM` khi ghi `D:\AIManager\AICode\data`. Cùng bộ test và mã từ bản cài đạt 8/8 trong thư mục cô lập có quyền ghi. |
| HTTPS và Firebase development | IP Wi‑Fi `192.168.1.203`. Caddy bị `Access is denied` khi validate, và yêu cầu ngoài sandbox trả `approval request failed`. Chưa đo probe HTTPS, kiểm ADC/IAM live, xác nhận ghi Firestore dev hoặc Google Sign-In trên điện thoại. |
| Nghiệm thu và bàn giao | Chưa có `PaymentAlert-P25-Dev.apk`, SHA-256 P25 hoặc review độc lập hoàn tất. B01 giữ ở Pipeline #26. Màn Home đang lắng nghe và sự kiện tiền đến thật còn thiếu nguồn ngân hàng đã xác minh. [Blockers](../BLOCKERS.md) · [Hướng dẫn chạy](PIPELINE_21_DEV_LAN.md) |

Đã chụp 7 ảnh từ AVD cho chào mừng, consent, trial, chọn ngân hàng, giọng đọc, hoàn tất và tài khoản có entitlement. Ảnh lưu tại `C:\Users\phama\AppData\Local\Temp\PaymentAlert-P25-EmulatorEvidence`. Ghi sang `D:\PaymentAlert-Deliverables\Pipeline25\emulator-evidence` bị từ chối, và yêu cầu ghi ngoài sandbox trả `approval request failed`.

Các lượt kiểm thử dùng baseline `19b0560` cùng thay đổi P25 trong worktree. Git không tạo được `index.lock` tại `D:\PaymentAlert\.git\worktrees\PaymentAlert-job26` và yêu cầu phê duyệt bị từ chối. Chưa có commit bàn giao mới.

### Kiểm tra tích hợp lại ngày 2026-12-31

- `aio/job-26` và `main` cục bộ cùng tại `19b0560`. Cây Android và hồ sơ #24 tại commit này khớp `6d110fe`. SHA-256 và hai fingerprint của APK #24 khớp hồ sơ. `git diff --check` đạt, Git không có mục xung đột và không phát hiện mẫu khóa hoặc token trong thay đổi P25. GitHub chặn kết nối và cơ chế phê duyệt từ chối truy vấn ref từ xa.
- Backend `build:prod` và `npm test` đạt 54/54. Auth Emulator đạt 1/1, Firestore Emulator và Rules đạt 11/11 trên `demo-paymentalert-p25-integrator`. Các kiểm tra gồm trial đồng thời, thời hạn đúng 7 ngày, cách ly UID, thu hồi token và RBAC. Admin Web build và 14/14 test đạt trên Node 22.13.0. Profile Admin Web khai báo Node từ 24.12.0.
- Android Gradle 8.13 và JDK 21 chạy `build`, `:engine:test`, `:app:testDebugUnitTest`, `:app:testReleaseUnitTest`, `:app:lintDebug`, `:app:lintRelease` và `:app:assembleDebug` cho profile `preview`. Engine đạt 43/43, App Debug và Release mỗi biến thể đạt 75/75. Lint có 0 lỗi, với 28 cảnh báo Debug và 30 cảnh báo Release. APK Debug cục bộ qua `apksigner verify`. Lượt chạy chuẩn vướng quyền mở JAR cache của Javac. Lượt hoàn tất dùng init script tạm đặt classpath trống chỉ cho tệp Java sinh tự động `BuildConfig.java`. Android Gradle Plugin giữ thư viện native khi sandbox chặn `llvm-strip`.
- Caddy vẫn báo `Access is denied` ngay ở lệnh `version`. Đã đối chiếu JSON Debug của Pipeline #18 với project `paymentalert-dfcad`, package `vn.paymentalert.app.debug`, Android OAuth SHA-1 và sự hiện diện của Web OAuth. ADB chưa thấy điện thoại. APK Development, HTTPS/Firebase dev thật và hai review độc lập vẫn đang chờ.

## Pipeline #23 · Emerald Studio V2

| Hạng mục | Lượt chạy thực tế |
| --- | --- |
| Tài nguyên Android | AAPT2 Android Build Tools 35.0.0 compile và link với SDK 36, exit 0. Xác minh cả 5 PNG khớp SHA-256 và kích thước byte trong manifest bộ thiết kế. |
| Compose / JVM | Kotlin Compiler 2.3.21 với Compose compiler, JDK 21, SDK 36 và thư viện từ cache. Dùng lớp R thật từ AAPT2 và BuildConfig cho kiểm thử JVM cục bộ. JUnit 4.13.2 chạy 110 test Engine và App, tất cả đạt, gồm ba test trình bày mới. Compiler báo cảnh báo API Material3 cũ và hai cảnh báo nullability có sẵn. |
| Gradle / lint / APK | Lệnh Gradle 8.13 với `:engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug :app:lintDebug :app:lintRelease build` thoát 1 khi phân giải plugin `com.android.application:8.13.2`. Yêu cầu tải đủ phụ thuộc ngoài sandbox trả `approval request failed`. Chưa có APK mới, SHA-256, xác minh chữ ký hoặc biến thể có Google Services. |
| Kiểm tra tĩnh | `git diff --check` và `node --check android/tools/ui-smoke.cjs` chạy thành công. Ma trận tài liệu khớp 24/24 ID trong HTML. |
| Smoke và hình ảnh | ADB không thấy thiết bị. Chưa chạy smoke, chụp ảnh hoặc duyệt mẫu trên Android. [Bảng nghiệm thu](PIPELINE_23_UI_ACCEPTANCE.md) |

Lượt kiểm tra tích hợp đã biên dịch lại tài nguyên bằng AAPT2, biên dịch toàn bộ mã Compose cùng test bằng JDK 21 và chạy lại 110/110 test JUnit. Không phát hiện xung đột Git hoặc dấu hiệu bí mật trong các tệp thay đổi. Gradle 8.13 thoát 1 khi `javac` đóng `gradle-core-8.13.jar` trong cache hệ thống vì `AccessDeniedException`. Lượt xin quyền chạy wrapper trả `approval request failed`. Build Gradle, lint, APK và đối chiếu hình ảnh vẫn chờ xác minh.


## Pipeline #20 · Nghiệm thu development

| Hạng mục | Lượt chạy thực tế |
| --- | --- |
| Git | `COMPLETED_AND_VERIFIED` · `main` và worktree cùng base `a4d8490cd5b3812731959addbeed1c1c395101bc`. Cây mã nguồn `2637a2bf1280f8058083dbc7dead339332c3918d` trùng `ed62cabfe2828e96f129c8be2566b18dc65bf258` trong bundle đã xác minh. Commit bàn giao có 40 tệp trên parent #18 `1889771`. Ref `origin/main` trên máy ở `282099c`. Kiểm tra trực tiếp GitHub bị chặn mạng. Yêu cầu duyệt chạy lại `git ls-remote` trả `approval request failed`. |
| Android build/lint | `LOCAL_PASS` · Gradle 8.13 đã lưu cục bộ, JDK 21, SDK 36, full `build lint`, lint Debug/Release `No issues found`. Engine 43/43, App Debug 64/64, App Release 64/64, 0 bỏ qua. Hai ca hồi quy cache cùng UID tái hiện fail trước khi sửa và pass sau khi sửa, gồm đăng nhập lại và đồng bộ thành công trong cùng phiên. Wrapper đòi tải lại distribution trong sandbox nên chạy binary Gradle đã có cùng phiên bản. Release chạy build/lint/test với cấu hình local unsigned. |
| Google Services | `LOCAL_PASS` · JSON khớp bản Debug trong worktree #18. Gradle `signingReport`, `processDebugGoogleServices` và `assembleDebug` đạt với profile Firebase-only nghiêm ngặt. Log xác nhận plugin đọc bản JSON đã qua kiểm tra trong thư mục tạm của task. Gradle từ chối Dev thiếu URL, IPv6 loopback và build HTTPS thiếu JSON. |
| Standalone | `LOCAL_PASS` · Node.js 22.13, `npm ci`, `npm run build:prod`, 52/52 unit tests. Dịch vụ emulator của chủ dự án trả `/health` 200 với `runtime=standalone-node` và `/ready` 200. Build Docker chưa kiểm trên máy vì thiếu CLI Docker. |
| Auth + Firestore + Rules | `LOCAL_PASS` · Auth Emulator 1/1 và Firestore Emulator 11/11 trên project `demo-paymentalert-p20`, gồm bootstrap đồng thời, trial đúng 7 ngày, UID isolation, trạng thái thử qua Admin API, token hết hạn/thu hồi/vô hiệu hóa và dữ liệu sau restart. Các ca Rules kiểm quyền ghi đặc quyền, audit và ticket. Không skip. |
| Admin Web và Landing Web | `LOCAL_PASS` · Admin 14/14, Landing 4/4 và hai build Vite thành công. Admin CI chuyển riêng sang Node 24 theo yêu cầu SDK. Máy hiện chạy Node 22.13 và npm cảnh báo `EBADENGINE`. Lượt duyệt tải Node 24 trả `approval request failed`. Landing kiểm các route riêng tư/xóa tài khoản và kiểm tra cấu hình email hỗ trợ. |
| Review độc lập | Code Reviewer và Security Agent đọc credential flow, IAM, RBAC, logging, dữ liệu nhạy cảm, race trial/cache và cấu hình APK. Đã xử lý race cache cũ, điều kiện HTTPS/build và quyền xem danh sách thử. Kiểm IAM Cloud cần lượt thử live bằng runtime identity. |

### APK bàn giao

| APK | Kích thước (byte) | SHA-256 | Firebase và API | Đăng nhập |
| --- | ---: | --- | --- | --- |
| [PaymentAlert-P20-firebase-only.apk](../android/build/pipeline20/PaymentAlert-P20-firebase-only.apk) | 23965995 | `2334c5e54710bd6e14cac44ff32fe21a06345b9b86536633714fdec0a7b269d5` | `paymentalert-dfcad`, API chưa cấu hình | OAuth đóng gói, Google Sign-In live `EXTERNAL_BLOCKED` |
| [PaymentAlert-P20-emulator.apk](../android/build/pipeline20/PaymentAlert-P20-emulator.apk) | 23963007 | `54d02da30833ac08cc74157711c73e411fbf9f1578380a07c562badc7f611957` | `demo-paymentalert-local`, `http://10.0.2.2:8787`, Firestore Emulator qua API | Auth Emulator cho dữ liệu tổng hợp |

Hai APK mang application ID `vn.paymentalert.app.debug`, variant `debug` và chữ ký SHA-1 `C0:AA:86:33:9C:9A:71:6C:8A:60:1D:A3:6C:40:03:82:1E:C7:43:6E`, SHA-256 `71:8C:C8:AA:42:B2:83:4A:13:64:E2:E6:BE:BB:C1:09:67:08:1C:6D:C2:D0:DC:00:86:C2:C8:2E:B6:0E:7C:16`. Nguồn là `a4d8490cd5b3812731959addbeed1c1c395101bc` cùng bản vá Android trong worktree có SHA-256 `2b4c9cc636b2d88d38e125d3555cd176cd82213ad516acfec2220ba8ba6ea14d`. [Manifest APK](../android/build/pipeline20/APK-MANIFEST.json)

`aapt2` đối chiếu giá trị `default_web_client_id`, `google_app_id`, `google_api_key`, `gcm_defaultSenderId` và `project_id` với JSON của Firebase-only. Kiểm tra từng APK xác nhận package, Firebase Init Provider, chữ ký và vắng file credential máy chủ. Bản Emulator được build khi JSON Cloud vẫn hiện diện trong worktree. Profile Emulator/Preview bỏ áp dụng plugin Google Services, và kiểm tra APK Emulator xác nhận các tài nguyên cấu hình Cloud vắng mặt.

### Nghiệm thu còn mở

- Google Sign-In trên thiết bị, tạo tài khoản Google trong Firebase Authentication, Firestore development, trial tự động live và Admin Web live đều `EXTERNAL_BLOCKED`. Kết quả emulator dùng tài khoản tổng hợp và API cục bộ.
- B02 `EXTERNAL_BLOCKED`. Chưa có backend HTTPS development được cấp quyền. Vì vậy chưa có `PaymentAlert-P20-dev.apk`.
- Cần xác nhận Google provider và cặp fingerprint trên Console, cấp backend HTTPS, origin Admin Web, danh tính runtime cùng đường dẫn cấu hình ổn định. Chủ dự án dùng tài khoản thử trên thiết bị có ADB. [Blocker](../BLOCKERS.md)

## Pipeline #18 · nghiệm thu cục bộ

### QA lượt 2 · kiểm chứng lại trên `e7e9704`

**Quality Gate BLOCKED.** Hai lỗi mã của QA lượt 1 đã được QA lượt 2 xác nhận đóng. Trước khi cập nhật tài liệu, toàn bộ worktree khớp cây `bf856763a5cb012c311bbb9d77f4fb89e1bc6507` của `e7e9704b37ea5aacac60b6f5db22454e97561235`. Ba tệp chưa được index được so riêng bằng hash blob. Bundle QA tự chứa và có cả hai ref cục bộ `cd840d8` và `6f613f2` trong lịch sử. Firestore Rules khớp hai cây nguồn cục bộ.

| Hạng mục | Kết quả chạy lại |
| --- | --- |
| Android | Gradle 8.13, JDK 21, SDK 36, `build lint :app:lintRelease :app:assembleDebug --rerun-tasks` thành công. Engine 39/39, App Debug 60/60, App Release 60/60, không bỏ qua test. `AuthEmulatorProfileTest` 5/5 và `EntitlementApiClientTest` 14/14 ở mỗi biến thể. Lint Debug và Release đều ghi `No issues found`. |
| Backend và web | Backend 48/48, build production đạt. Admin Web 9/9, Landing Web 4/4, hai bản build đạt. |
| Firebase Emulator | Auth và Firestore đạt 11/11 với Rules và indexes trùng tệp trong repo. Chạy thêm hai tiến trình standalone kế tiếp với cùng Firestore. Cả hai trả 200 ở `/health` và `/ready`. Trial giữ nguyên UID, trạng thái và mốc hết hạn 7 ngày sau restart. |
| APK Emulator | Build mới, xác minh một signer với chữ ký v2, cài được và mở `MainActivity` trên AVD API 36 với `Status: ok`. Lượt này trên AVD chỉ kiểm tra cài và mở. Các luồng UI đầy đủ có bằng chứng ở lượt dưới. |
| Cổng bên ngoài | GitHub, `f932375`, `f00716d`, bundle #17 và Firebase development còn BLOCKED. Docker Compose NOT_VERIFIED. Cần review lại tổng thể sau khi có bằng chứng cho các cổng này. |

APK `build/pipeline18/PaymentAlert-emulator-e7e9704.apk`, SHA-256 `A522D341F2792E75C87E29390F75E6E34230007346F56FFCAFA89D6B1C440F88`. Application ID `vn.paymentalert.app.debug`, API `http://10.0.2.2:8787`, Auth Emulator cổng 9099, project `demo-paymentalert-local`. SHA-1 signer `C0AA86339C9A716C8A601DA36C4003821EC7436E`, SHA-256 signer `718CC8AA42B2834A1364E2E6BEBBC10967081C6DC2D0DC0086C2C82EB60E7C16`.

Bundle `build/pipeline18/PaymentAlert-pipeline18-qa2.bundle` chứa nhánh `aio/job-18-qa2`, gồm nguồn đã kiểm thử và các cập nhật tài liệu của lượt này. Log chạy lại nằm trong `build/pipeline18/qa2-android-full.log`, `qa2-integration.log` và `qa2-process-restart.log` cùng thư mục.

### Lượt sửa sau QA

**Quality Gate BLOCKED.** Kiểm thử trên mã nguồn `e0b68a76f450f54a81c878fda70854fc7e616a1c`, cây Git `1cfe9c8d7076003a666c4eec3c003a05fbdc51b8`.

| Hạng mục | Kết quả lượt sửa |
| --- | --- |
| Hồi quy | Trước khi sửa, replay trả `OPEN` sau khi đóng ticket. Android tái hiện `Already resumed` khi callback lặp và `INVALID_RESPONSE` với trạng thái ticket hợp lệ. Các ca này đều đạt sau khi sửa. |
| Android | Gradle `build lint :app:lintRelease :app:assembleDebug` đạt. Engine 39/39, App Debug 60/60, App Release 60/60, không bỏ qua test. Lint Debug và Release ghi `No issues found`. Unit test bao gồm cách ly cache quyền theo phiên/UID và hủy TTS. |
| Backend | `npm test` 48/48, `npm run build:prod` đạt. Auth và Firestore Emulator với standalone đạt 11/11, gồm replay ticket đã đóng sau khi khởi động lại backend. `/health` và `/ready` trả 200. |
| Web | Admin Web build đạt, 9/9 test. Landing Web build đạt, 4/4 test. |
| APK trên AVD API 36 | Cài và mở APK mới. Kiểm tra đóng hộp thoại bằng Back và nút Hủy, đăng nhập tài khoản A, trial 7 ngày và khôi phục phiên sau khi buộc dừng app. Đăng xuất, chuyển sang B với quyền dùng thử riêng, gửi ticket và yêu cầu xóa trong app. Worker xóa B khỏi Auth/Firestore và giữ trial của A. |
| Cổng còn mở | Đối chiếu GitHub, hai commit nguồn, Firebase development, OAuth, Firestore dev, IAM và HTTPS ở trạng thái BLOCKED. Docker Compose và review lại bản sửa ở trạng thái NOT_VERIFIED. |

APK mới `build/pipeline18/PaymentAlert-emulator-e0b68a7.apk`, applicationId `vn.paymentalert.app.debug`, API `http://10.0.2.2:8787`, Auth Emulator cổng 9099 và project `demo-paymentalert-local`. SHA-256 `28494433E1D32F9117E26FAE70F7318554F69C43AFE4B4AFD9C193E58C1A6325`. `apksigner` xác minh một signer, chữ ký v2. Bundle tự chứa `build/pipeline18/PaymentAlert-pipeline18-qa.bundle` mang nhánh `aio/job-18-qa`.

### Bằng chứng của bản trước lượt sửa QA

**Quality Gate BLOCKED.** Mã nguồn kiểm thử `2c590666637c16fa3d614d891998973843157023`, cây Git `5e81408332b1ac768a558e85bf038311a26e32d9`. Đối chiếu blob của 184 tệp trong worktree với commit nguồn trước khi bổ sung báo cáo.

### Khôi phục Git

- `341882c` và ref cục bộ Pipeline #17 `6f613f2` cùng cây Git. Bản sửa index Firestore và test index của #17 có trong cây nghiệm thu.
- Ref Pipeline #16 `cd840d8` thay đổi 34 tệp so với `7f5b7ee`. `main` cục bộ `62ea8b7` chứa cả hai nhánh. Chênh lệch nội dung giữa `cd840d8` và cây hợp nhất cục bộ gồm bỏ composite index một trường, thêm test index và cập nhật tài liệu. Đối chiếu từng blob của thay đổi #16 trong worktree cho thấy các chênh lệch chỉ nằm ở tài liệu theo dõi đã ghép.
- Ref theo dõi từ xa cục bộ có `origin/main=282099c`, `origin/aio/job-16=cd840d8`, `origin/aio/job-17=6f613f2`. Truy vấn ref GitHub thất bại tại HTTPS và cơ chế duyệt tự động từ chối lượt chạy có quyền bổ sung. `f932375`, `f00716d` và bundle #17 ở đường dẫn được chỉ định vắng cục bộ. Cổng đối chiếu từ xa và bundle nguồn vẫn BLOCKED.
- Bundle bàn giao `build/pipeline18/PaymentAlert-pipeline18.bundle` mang nhánh `aio/job-18-handoff`, yêu cầu commit nền `341882c`. Có thể kiểm tra bằng `git bundle verify build/pipeline18/PaymentAlert-pipeline18.bundle`. Nhánh nghiệm thu nằm trong bản sao cục bộ phục vụ bàn giao.

### Kết quả chạy trên mã nguồn bàn giao

| Hạng mục | Kết quả quan sát |
| --- | --- |
| Android | Gradle 8.13, JDK 21, SDK 36. Full `build lint` và lint Debug/Release đạt. Cả hai báo cáo lint ghi `No issues found`. Engine 39/39, App Debug 55/55, App Release 55/55. Có ca fail-closed của profile emulator, cách ly cache theo UID/phiên và hủy TTS qua test double. |
| Node.js standalone | `npm test` 44/44 và `npm run build:prod` đạt. Với tiến trình API emulator thực, `GET /health` trả `ok`, `GET /ready` trả `ready`. |
| Firestore Emulator | 10/10 với v1.22.0 và Rules của repo. Có ca chặn ghi đặc quyền từ client, UID, idempotency, xóa và dữ liệu tồn tại sau khi tạo lại server. |
| Auth + Firestore + standalone | 1/1 với Auth Emulator từ Firebase CLI 15.39.0. Kiểm tra đăng nhập, bootstrap, trial đúng 7 ngày, đọc entitlement, token hết hạn/thu hồi, RBAC, ticket, audit và worker xóa tài khoản. Firebase CLI cục bộ dùng cache offline và ghim `gcp-metadata` 8.1.2 cho công cụ kiểm thử. |
| Admin Web, Landing Web | Cả hai build đạt. Vitest 9/9 và 4/4. |
| APK trên AVD API 36 | Cài và mở APK ký v2. Đăng nhập tài khoản tổng hợp A, kích hoạt trial qua UI, quan sát còn 7 ngày, dừng tiến trình ứng dụng rồi mở lại và xác nhận phiên A cùng trial. Đăng xuất rồi đăng nhập tài khoản B và xác nhận B có trạng thái đủ điều kiện trial riêng. Gửi ticket và yêu cầu xóa từ APK. Chạy worker standalone, xác nhận B đã bị xóa khỏi Auth Emulator và trial của A còn nguyên trong Firestore Emulator. |
| Firebase development | BLOCKED. JSON cục bộ khớp project dự kiến, có Android OAuth với SHA-1 của signer debug hiện có và Web OAuth client đúng định dạng. Package trong JSON là `vn.paymentalert.app`. APK debug dùng `vn.paymentalert.app.debug` và cần JSON đúng biến thể để sinh `default_web_client_id`. Chưa xác minh console, Spark, Google provider, OAuth thật, SHA-256 đã đăng ký, Firestore dev, IAM và HTTPS. |
| Docker Compose và review | NOT_VERIFIED. Thiếu Docker CLI/Engine và đang chờ review độc lập. |

### APK Emulator

- File `build/pipeline18/PaymentAlert-emulator-2c59066.apk`, applicationId `vn.paymentalert.app.debug`, target SDK 36 và API `http://10.0.2.2:8787`. Auth Emulator dùng cổng 9099, project `demo-paymentalert-local`.
- SHA-256 APK `BA389B1B9B4F1CE7EBA33ECCDE6D9064CFBE63334BF637BF66624A5FBF8F3BE9`. `apksigner verify --verbose --print-certs` xác nhận một signer và chữ ký v2.
- SHA-1 chứng thư `C0AA86339C9A716C8A601DA36C4003821EC7436E`. SHA-256 chứng thư `718CC8AA42B2834A1364E2E6BEBBC10967081C6DC2D0DC0086C2C82EB60E7C16`.
- Chủ dự án xem [checklist Firebase dev](FIREBASE_INTEGRATION.md#nghiệm-thu-development-cho-paymentalert-dfcad) và [hướng dẫn triển khai](HOSTING_DEPLOYMENT_GUIDE.md).

## Pipeline #16 · `aio/job-16` từ `7f5b7ee`

| Bộ kiểm tra | Kết quả thực tế |
|---|---|
| Backend build và build production | Đạt `npm test` (gồm `tsc`) và `npm run build:prod`. |
| Node test runner | 43/43. Kiểm tra thêm account, ticket replay theo UID, timeout và readiness. |
| Firestore Emulator và Security Rules | 10/10 với Firestore Emulator v1.22.0 và file Rules của repo. Gồm truy cập chéo UID, chặn client ghi, concurrent trial/audit, retry xóa, bền vững qua restart và thuê bao tổng hợp hết hạn/thu hồi. |
| Auth + Firestore Emulator | 1/1. Chạy server Auth Emulator chính thức từ `firebase-tools` 15.39.0 đã cache. Dùng phiên Firebase tổng hợp thật để kiểm tra token hết hạn, token bị thu hồi, bootstrap đồng thời, trial qua login và restart, RBAC và worker xóa. |
| Admin Web | Build đạt và Vitest 9/9. Smoke test riêng chạy `createAdminApiClient` qua Node → standalone → hai Firebase Emulator. Kiểm tra role, đóng ticket, trường trạng thái và audit Firestore, từ chối người dùng thường và quyền audit của support admin. |
| Landing Web | Build đạt và Vitest 4/4. |
| Android Engine và App JVM chọn lọc | Smoke test riêng chạy `EntitlementApiClient` thật qua standalone với ID token từ Auth Emulator và Firestore Emulator. Đạt bootstrap, trial, đăng nhập lại và cách ly UID. Engine 39/39. App 27/27 gồm `EntitlementApiClientTest` (12), `AccountEntitlementCoordinatorTest` (14), `SpeechCancellationIntegrationTest` (1). Reviewer chạy Kotlin 2.3.21/JDK 21/JUnit trực tiếp từ cache. |
| Android full build, Engine qua Gradle, App Debug/Release test, Lint Debug/Release | Dừng trước khi chạy task vì Gradle offline thiếu AGP `8.13.2`. Wrapper bị chặn truy cập mạng, phiên thử tải có quyền bổ sung không được mở. |
| APK, SHA-256 | Chưa có APK mới và SHA-256 vì build bị chặn. |
| Docker Compose | Đã chuẩn bị cấu hình. Máy chạy kiểm thử thiếu Docker CLI/Engine. |
| E2E trên thiết bị/trình duyệt, IAM dev, Google OAuth thật | Chưa nghiệm thu. Các test IAM lỗi dùng test double. |

Code Reviewer xác nhận bản sửa readiness và test JVM. Security Agent xác nhận probe dùng chung/cache và transaction kiểm tra tombstone trước khi ghi. Hai lượt review không ghi nhận Critical/High còn mở trong phạm vi đã kiểm tra. **Quality Gate chưa đạt** vì các bước Android Gradle, APK, Compose và E2E trên thiết bị/trình duyệt còn thiếu. Xem [cách chạy test và checklist dev](HOSTING_DEPLOYMENT_GUIDE.md).

Lượt kiểm tra tích hợp xác nhận lại backend build thường và production, 43 test Node, 11 test Firebase Emulator và Rules, 9 test Admin Web, 4 test Landing Web và 66 test JVM Android trực tiếp từ mã nguồn. Gradle dừng khi biên dịch lớp sinh từ version catalog. Hệ thống phê duyệt trả `approval request failed` khi xin quyền chạy Gradle ngoài sandbox và khi xin quyền ghi Git index. APK và SHA-256 vẫn chưa có.

### Tệp bàn giao

- Repo: `.env.example`, `AGENTS.md`, `BLOCKERS.md`, `PROJECT_STATE.md`, `REQUIREMENTS_TRACEABILITY.md`, `TASK_BOARD.md`.
- Android: `PaymentAlertApplication.kt`, `data/remote/EntitlementApiClient.kt`, `ui/MainViewModel.kt`, `EntitlementApiClientTest.kt`.
- Backend config: `Dockerfile`, `compose.yaml`, `firebase.compose.json`, `package.json`, `scripts/run-local.ps1`.
- Backend src: `entitlement.ts`, `eventAdapters.ts`, `firebaseFunctions.ts`, `firestoreStore.ts`, `handlers.ts`, `httpHandler.ts`, `logger.ts`, `memoryStore.ts`, `runtimeConfig.ts`, `standalone.ts`, `types.ts`.
- Backend tests: `authEmulator.integration.mjs`, `firestoreEmulator.integration.mjs`, `standalone.test.ts`.
- Tài liệu: `API_SPECIFICATION.md`, `FIREBASE_INTEGRATION.md`, `HOSTING_DEPLOYMENT_GUIDE.md`, `SYSTEM_ARCHITECTURE.md`, `TEST_RESULTS.md`.

Git HEAD vẫn ở `7f5b7ee`. Thay đổi nằm trong worktree vì index Git ở ngoài phạm vi ghi của sandbox. Kiểm tra diff không báo lỗi khoảng trắng và Firestore Rules không có diff.

## Pipeline #12 · `aio/job-12` từ `3db1650`

| Phạm vi | Kết quả |
|---|---|
| JVM | Engine 38/38, App Debug 42/42, App Release 42/42. Tổng 122/122 lượt test, 0 lỗi hoặc bỏ qua. |
| Android build | Lượt sạch bắt được fixture Firebase phụ thuộc stub Android. Sau khi sửa fixture, `build lint --continue :app:lintRelease :app:assembleDebug :app:signingReport` đạt trên source bàn giao. Gradle 8.13, JDK 21 và SDK 36 chạy offline. Log `build/pipeline12/android-handoff-final.log`. |
| Android Lint | Debug và Release 0 lỗi, mỗi variant có 1 cảnh báo `ObsoleteSdkInt`. Thư mục `mipmap-anydpi-v26` được giữ theo yêu cầu tích hợp launcher icon cùng ảnh fallback. |
| Manifest | Đối chiếu bản merge Debug/Release. Có icon, round icon, `TTS_SERVICE`, service listener với `BIND_NOTIFICATION_LISTENER_SERVICE` và target 36. |
| Emulator Android 16 | APK bàn giao cài sạch trong hồ sơ AVD riêng và mở `MainActivity` với `Status: ok`. Xác minh Welcome, thiếu cấu hình Google, Preview, Home, Settings, Giờ hoạt động khi chưa có ca, Hướng dẫn khắc phục và màn Pro. Cấp và thu hồi quyền qua UI Android, xác nhận service bind rồi ngắt và Chẩn đoán cập nhật. Giao diện tối và cỡ chữ 1,3× được kiểm ở checkpoint trước. |
| Review | Hai vai trò độc lập đã rà soát tĩnh. Chi tiết các điểm xử lý nằm trong [hồ sơ nghiệm thu](PIPELINE_12_ACCEPTANCE.md). |
| External | Firebase/OAuth dev, Play license tester, nghiệm thu giọng Việt ngoại tuyến và OEM thực chưa có điều kiện chạy. Xem [ma trận](REAL_DEVICE_TEST_MATRIX.md). |

Lượt chạy JVM có test mới về quyết định route, consent theo UID, mã lỗi Google, chẩn đoán phụ thuộc vào quyền và kết quả kiểm tra backend. Test của engine xác nhận toàn bộ câu mẫu tiếng Việt. AVD đã báo lỗi khởi tạo ở một lượt. Lượt tiếp theo kết nối được Google TTS và xác nhận hỗ trợ tiếng Việt, nhưng AVD chưa có giọng tiếng Việt ngoại tuyến để phát mẫu. Backend, Admin Web và Landing Web dùng lại kết quả trước theo từng phạm vi vì mã nguồn và phụ thuộc của các thành phần đó không đổi.

APK `build/pipeline12/PaymentAlert-debug.apk` lấy từ đầu ra Gradle. APK được ký lại bằng chứng thư debug của checkpoint để giữ tương thích nâng cấp. So sánh SHA-256 từng mục ZIP xác nhận mã, tài nguyên và manifest khớp, với khác biệt ở tệp chữ ký. `apksigner` xác minh v2 và v3. SHA-256 của tệp bàn giao là `DA4FB96E7D00A79B89141E6B39E655D0BFC77D300D1E54201FE3AC701F368017`. Lượt mở mạng để lấy dependency ở checkpoint trước bị hệ thống phê duyệt tự động từ chối với `approval request failed`. Build tiếp tục được bằng cache cục bộ.

Git giữ HEAD `3db1650`. Ghi index kho Git dùng chung bị chặn và yêu cầu phê duyệt trả `approval request failed`. Patch bàn giao chứa cả tệp mới và đã được đối chiếu với bản trích xuất sạch của HEAD.

## Pipeline #11 · `bc87987` và patch

| Thành phần | Kết quả |
|---|---|
| Android Full Build | `build lint --continue :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug :app:lintRelease` đạt trên mã cuối. Lượt `clean` trước đó dựng lại đầu ra và phát hiện fixture API thiếu TTL, đã sửa rồi chạy lại. |
| Android JVM | Engine 38/38, App Debug 27/27, App Release 27/27. Hồi quy entitlement và TTS đạt, 0 lỗi và 0 ca bỏ qua. |
| Android Lint | Debug và Release đều 0 lỗi, 0 cảnh báo. |
| APK Debug | Tạo từ source hiện tại, kiểm chữ ký v2 hợp lệ, cài và mở `MainActivity` trên AVD API 36. Lượt mở lạnh vượt timeout của ADB nhưng ActivityTaskManager xác nhận đã hiển thị, lần gọi tiếp theo trả `Status: ok`. SHA-256 `079D7D1003C1C60CD77F5D65B14E331E39AD6D850179919E9CAEE63219D41DAC`. |
| Backend | Node 22.13.0, npm 10.9.2. `npm ci --offline --no-audit --no-fund` cài sạch 208 gói. TypeScript build đạt. Node test 23/23. |
| Firestore | Emulator 1.22.0 và Rules cục bộ. 8/8 test, gồm 2 test Rules và test revision qua thay thế rồi thu hồi giao dịch mua. |
| Admin Web và Landing Web | Cài sạch bị chặn ở Vitest 2.1.8. Build và lệnh test đã thử, dừng trước khi TypeScript/Vitest chạy vì thiếu `tsc` và `vitest`. |

Android dùng Gradle 8.13, Microsoft JDK 21.0.13.1 và SDK 36. Worktree dùng `ANDROID_HOME` trỏ SDK cục bộ, không có `local.properties`. SDK hệ thống từng trả `AccessDeniedException` ở `build-tools/35.0.0/core-lambda-stubs.jar`. SDK trong worktree có tệp này và cache chứa `lint-gradle:31.13.2`. Không đổi toolchain.

Báo cáo Lint ban đầu của chủ dự án có ba lỗi `NetworkSecurityConfig`, từng lỗi do một domain ở dòng 5–7 thiếu `includeSubdomains`. Bốn cảnh báo gồm `CredentialManagerMisuse`, hai `ObsoleteSdkInt` và `MissingApplicationIcon`. Đã xử lý thiếu credential ở biên đăng nhập, dùng trực tiếp API audio focus do minSdk 26, và khai báo icon mặc định của nền tảng. Lượt tái hiện trên worktree trước khi sửa domain báo 3 lỗi, 3 cảnh báo do phần xử lý credential đã hiện diện.

Tổng cộng 123/123 lượt test chạy thực tế, 0 lỗi, 0 skip. Các test web không khởi chạy do thiếu binary Vitest. Log Pipeline #11 nằm dưới `build/pipeline11/`. Báo cáo JVM ở `android/{app,engine}/build/test-results/`. Báo cáo Lint ở `android/app/build/reports/`.

## Pipeline #10 · `66f47d7d7cd44e2deeb9b0ea073cef7927dbe955`

Mã nguồn được trích từ `git archive HEAD` vào `build/pipeline10/checkout` với đủ 130 tệp do Git theo dõi. Không dùng đầu ra build từ Pipeline #9. Gradle/npm cache và SDK là phụ thuộc môi trường. Backend dùng Node 22.13.0, npm 10.9.2. Android dùng Microsoft JDK 21.0.13.1, Gradle Wrapper 8.13 và SDK 36. `android/local.properties` được tạo riêng trong bản trích xuất để trỏ vào SDK và không chứa bí mật.

| Khu vực | Lệnh | Kết quả |
|---|---|---|
| Android | `gradlew.bat build lint :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug --continue` | Thoát 1. Sáu tác vụ lỗi do thiếu Compose Mapping, `lint-gradle:31.13.2` và bốn artifact của `debugAndroidTestCompileClasspath`. Các truy vấn Maven trả `Permission denied: getsockopt`. |
| Android JVM | `:engine:test`, `:app:testDebugUnitTest`, `:app:testReleaseUnitTest` | Các tác vụ chạy và đạt lần lượt 36/36, 12/12 và 12/12. XML không có ca lỗi hay bị bỏ qua. |
| Android APK | `:app:assembleDebug`, `apksigner verify --verbose` | APK debug được tạo và xác minh chữ ký v2. Đã cài và mở thành công trên AVD API 36. |
| Android kiểm tra riêng | `gradlew.bat --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug` | Thoát 0, 80 tác vụ dùng lại đầu ra từ lượt thực thi trong cùng checkout sạch. |
| Backend | `npm.cmd ci --offline --no-audit --no-fund` | Đạt, cài 208 gói theo lockfile từ cache. |
| Backend | `npm.cmd run build` | Đạt, biên dịch TypeScript. |
| Backend | `npm.cmd test` | 23/23, gồm trial, entitlement, RBAC, ticket và kiểm tra gần thời điểm xác thực. |
| Firestore Emulator 1.22.0 | `npm.cmd run test:firestore` với project demo và Rules trong Git | 8/8, gồm Security Rules 2/2, xóa tài khoản tổng hợp với Auth test double, kiểm thử trial, ticket/audit, purchase, thu hồi và HTTP entry point. |
| Firebase Emulator Suite | Auth, Functions, Firestore, Pub/Sub | Chưa chạy đủ suite do thiếu Firebase CLI. Firestore chạy độc lập trên loopback. |
| Admin Web | `npm.cmd ci --offline --no-audit --no-fund`, `npm.cmd run build`, `npm.cmd test` | Cả ba lệnh thoát 1. Cache thiếu Vitest 2.1.8. Build thiếu `tsc`, test thiếu `vitest` sau cài thất bại. |
| Landing Web | `npm.cmd ci --offline --no-audit --no-fund`, `npm.cmd run build`, `npm.cmd test` | Cả ba lệnh thoát 1, cùng nguyên nhân với Admin Web. |

APK `build/pipeline10/checkout/android/app/build/outputs/apk/debug/app-debug.apk`, 23.759.425 byte. SHA-256 `EA226268A5CC4427A6E600FAD0D1FCB87E8D144C51670515EDF2FDD49010A7BF`.

Lượt xác minh tích hợp trích lại `HEAD` vào `build/p10-verify` và đối chiếu SHA-256 của từng tệp với bản trích xuất trước. Cả 130 tệp đều khớp. Lệnh Android offline chạy lại 80 tác vụ, đạt Engine 36/36, App Debug 12/12, App Release 12/12 và `:app:assembleDebug`. APK mới tại `build/p10-verify/android/app/build/outputs/apk/debug/app-debug.apk` có cùng SHA-256, xác minh chữ ký v2 và vượt qua lượt cài, khởi chạy lạnh trên AVD API 36. Backend chạy lại `npm.cmd ci --offline --no-audit --no-fund`, `npm.cmd run build`, `npm.cmd test` và `npm.cmd run test:firestore`, đạt 23/23 Node và 8/8 Firestore, gồm 2/2 Security Rules. Admin và Landing tiếp tục thoát 1 ở cả ba lệnh, bắt đầu từ lỗi `ENOTCACHED` cho Vitest 2.1.8.

Chạy lại `gradlew.bat --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process build lint --continue` thoát 1. Cache thiếu `lint-gradle:31.13.2` và bốn artifact AndroidTest ghi trong [B10](../BLOCKERS.md).

Lượt truy cập npm registry trả `EACCES`. Hai yêu cầu tăng quyền tải npm và Gradle đều trả `approval request failed`. Kotlin tự chuyển sang biên dịch trong tiến trình sau khi bị từ chối ghi tệp tạm của daemon. JDK 21, SDK 36 và `core-lambda-stubs.jar` đã được kiểm tra trực tiếp và dùng để tạo APK.

Hồi quy AVD API 36 dùng bản APK ở trên. Đã kiểm onboarding ở chế độ xem trước khi chưa đồng ý, bắt đầu/tạm dừng/kết thúc ca bán, điều hướng đến lịch sử và thống kê trống, che tổng tiền, chọn/mở lại/xóa ảnh thử cục bộ, báo lỗi khi bỏ trống đối soát và báo chưa khớp với `150000` VND. Chẩn đoán và nút đọc thử báo thiết bị thiếu giọng tiếng Việt ngoại tuyến. Các bản chụp cây giao diện đặt tại `build/pipeline10/`.

JVM dùng fixture cho Notification Engine, khôi phục pipeline, chống trùng, từ chối khi thiếu đồng ý hoặc quyền thuê bao, chế độ bán hàng khi tạm dừng, thống kê theo giờ Việt Nam, đối soát và giới hạn ảnh QR. Kiểm tra với nguồn ngân hàng thật, khả năng quét QR và phát âm tiếng Việt vẫn mở.

## Pipeline #9 · `aio/job-9`

| Thành phần | Kết quả | Đầu ra |
|---|---|---|
| Android debug · Gradle 8.13, JDK 21, SDK 36 | `:engine:test` 36/36, `:app:testDebugUnitTest` 12/12, `:app:assembleDebug` đạt. | `android/pipeline9-resume-{android,ui-fix}.log`, `android/{engine,app}/build/test-results/`, `android/app/build/outputs/apk/debug/app-debug.apk` |
| Android build/lint đầy đủ | App release JVM 12/12. `build lint --continue` vẫn lỗi ở 5 task lint do thiếu phụ thuộc. | `android/pipeline9-resume-full-offline.log`, B10 trong [BLOCKERS.md](../BLOCKERS.md) |
| Backend · Node 22.13.0 | Cài sạch 208 gói từ cache theo lockfile, TypeScript build đạt, Node 23/23. | `backend/dist/src/firebaseFunctions.js`, `backend/build/pipeline9-clean-{install,test}.log` |
| Firestore Emulator 1.22.0 | 8/8 với project demo trên loopback. Gồm Rules, xóa với Auth double, trial, ticket/audit, nhiều purchase, thu hồi gói thay thế và HTTP entry point. | `backend/pipeline9-resume-firestore.log` |
| Admin Web · Node 22.13.0 | Vite đạt, Vitest 9/9. Build dùng các gói đã có và đối chiếu với lockfile. | `admin-web/dist/`, `admin-web/build/pipeline9-resume-web.log` |
| Landing Web · Node 22.13.0 | Vite đạt, Vitest 4/4. Preview trả 200. Build dùng các gói đã có và đối chiếu với lockfile. | `landing-web/dist/`, `landing-web/build/pipeline9-resume-web.log` |

APK debug 23.917.672 byte, SHA-256 `24172DEFCE7A48D6BE585FBE79D16CF8F3FCF73C4B2B8E7F881A0627A38B06FD`. `apksigner` xác nhận chữ ký v2. Các ca hồi quy mới đã tái hiện lỗi lọc nội dung cũ, lỗi xác nhận Play và lỗi gói bị thay thế trong `backend/pipeline9-resume-{red,play-red,replacement-red}.log`. Preview hai web trả HTTP 200 từ loopback. Computer Use báo trình duyệt không khả dụng trong phiên.

Trên worktree Windows giới hạn quyền ghi, dùng cache Gradle và SDK cục bộ đã sao chép dưới `android/.gradle/`. Đặt `GRADLE_USER_HOME` về thư mục đó, `ANDROID_HOME` về `android/.gradle/sdk`, `ANDROID_USER_HOME` về `android/.gradle/android` và `JAVA_HOME` về JDK 21. Từ `android`, chạy `.\.gradle\distribution\bin\gradle.bat --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process :engine:test :app:testDebugUnitTest :app:assembleDebug`. Máy có quyền truy cập phụ thuộc dùng Gradle Wrapper và SDK theo cấu hình thông thường.

AVD API 36 chạy APK Alpha với dữ liệu tổng hợp. Ảnh và cây giao diện nằm trong `android/build/pipeline9-ui/`. Các ca `01`–`19` gồm điều hướng, trạng thái rỗng, ca bán hàng, giao diện sáng/tối, che số tiền và chẩn đoán. Ca `20`–`25` gồm bàn phím số, lỗi nhập `0`, không khớp, chọn ảnh thử, mở lại màn và xóa ảnh. Ca `26` ghi nhận lỗi đăng nhập khi thiếu cấu hình. Ca `27`–`30` ghi nhận điều hướng ở 720×1280 và font 200%. Emulator thiếu giọng Việt ngoại tuyến. Kiểm tra âm thanh thực tế và TalkBack còn mở.

Các ca `01`–`30` dùng APK tại checkpoint trước tinh chỉnh công tắc. Ca `31`–`32` dùng APK cuối, xác nhận nhãn nằm trong hàng công tắc có tiêu điểm và thao tác chạm nhãn đổi trạng thái riêng tư.

Xem [nghiệm thu thủ công](ALPHA_ACCEPTANCE.md), [rà soát bảo mật](SECURITY_REVIEW_ALPHA.md) và [blocker](../BLOCKERS.md).

### Kiểm tra hồi quy tìm Android SDK trên Windows

- Khi worktree chưa có `android/local.properties` và tiến trình thiếu `ANDROID_HOME` lẫn `ANDROID_SDK_ROOT`, `gradlew.bat test --dry-run` tái hiện `SDK location not found`. Cùng lệnh đạt sau khi wrapper tự tìm SDK theo `%LOCALAPPDATA%\Android\Sdk`. Log là `android/pipeline9-qa-sdk-{red,green}.log`.
- CI Windows dùng đường dẫn SDK có khoảng trắng dưới `%LOCALAPPDATA%` để chạy `test :app:assembleDebug` trong điều kiện trên. Lượt chạy cục bộ dùng cùng cách bố trí với SDK trong worktree và `--rerun-tasks`. Engine đạt 36/36, App Debug 12/12 và App Release 12/12. Log là `android/pipeline9-qa-sdk-suite-local.log`.
- APK debug mới 23.759.425 byte, chữ ký v2 hợp lệ, SHA-256 `6C8762B699FD38A11CBC4A3DCB542F14E93B4DE242D232633F018F7D48196F46`.
- Chạy lại `build lint --offline --continue` vẫn vướng phụ thuộc tại B10. Backend cài sạch và build thành công, Node 23/23, Firestore Emulator 8/8. Hai web build thành công, Admin 9/9 và Landing 4/4. Cài sạch hai web còn vướng B07.

### Tệp thay đổi trong Pipeline #9

- Android app. `MainActivity.kt`, `PaymentAlertApplication.kt`, `PreferencesRepository.kt`, `AndroidVietnameseTtsEngine.kt`, `MainViewModel.kt`, `MainScreens.kt`, `OfflineVoiceTest.kt`.
- Android engine. `EntitlementStateMachine.kt`, `SpeechQueueCoordinator.kt`, `EntitlementStateMachineTest.kt`, `SpeechQueueCoordinatorTest.kt`.
- Backend. `accountDeletion.ts`, `entitlement.ts`, `firebaseFunctions.ts`, `firestoreStore.ts`, `handlers.ts`, `httpHandler.ts`, `memoryStore.ts`, `playVerifier.ts`, `types.ts`, `validation.ts`, `firestore.rules`, `backend.test.ts`, `firestoreEmulator.integration.mjs`, `productionAdapters.test.ts`.
- Admin Web. `src/App.tsx`, `src/api.ts`, `src/rbac.ts`, `tests/rbac.test.ts`.
- Landing Web. `src/App.tsx`.
- Build và CI. `android/gradlew.bat`, `.github/workflows/ci.yml`, `README.md`.
- Tài liệu. `BLOCKERS.md`, `PROJECT_STATE.md`, `REQUIREMENTS_TRACEABILITY.md`, `TASK_BOARD.md`, `API_SPECIFICATION.md`, `TEST_RESULTS.md`, `ALPHA_ACCEPTANCE.md`, `SECURITY_REVIEW_ALPHA.md`.

## Pipeline #8 · `aio/job-8` · `PARTIALLY_COMPLETE_BLOCKED`

Mốc Git `86dd6eb` cùng các thay đổi hiện có của Pipeline #8. Kiểm thử dùng dữ liệu tổng hợp.

### Kiểm tra tích hợp cuối trên `aio/job-8`

| Phần | Kết quả chạy lại | Bằng chứng cục bộ |
|---|---|---|
| Android unit test và APK debug | 80 tác vụ thực thi với `--rerun-tasks`. Engine 34/34, App Debug 11/11, App Release 11/11. APK SHA-256 `854211FB79CB6F15D3F899BC6633EE857CCAECB0C05AA745AEAAE16EDB172ABA`. | `android/pipeline8-integrator-debug.log` |
| Android full build và lint | Thất bại ngoại tuyến do thiếu `lint-gradle:31.13.2` và phụ thuộc `debugAndroidTestCompileClasspath`. Hệ thống phê duyệt tự động từ chối lượt chạy có mạng. | `android/pipeline8-integrator-full.log` |
| Backend và Firestore | Cài sạch 208 gói theo lockfile trong thư mục riêng. TypeScript build đạt, Node 18/18 và Firestore Emulator 5/5, gồm 2 ca Security Rules. | `backend/pipeline8-integrator-clean*.log`, `backend/pipeline8-integrator-firestore.log` |
| Admin Web | Build và Vitest 7/7 sau khi sửa luồng đăng nhập để tài khoản có quyền hỗ trợ vào thẳng tab ticket. Còn xác minh bằng tài khoản Firebase dev. | `admin-web/pipeline8-integrator-final-*.log` |
| Landing Web | Build và Vitest 4/4. | `landing-web/pipeline8-integrator-build.log`, `landing-web/pipeline8-integrator-test.log` |
| Cài sạch hai web | Cả hai thiếu Vitest 2.1.8 trong cache. Hệ thống phê duyệt tự động từ chối lượt tải từ registry. | `admin-web/pipeline8-integrator-clean.log`, `landing-web/pipeline8-integrator-clean.log` |

Emulator API 36 cài APK debug và hiển thị trang chủ sau khi lệnh chờ khởi chạy báo timeout. Đã đi từ Cài đặt vào màn QR trống và quay lại Cài đặt bằng nút Back hệ thống. Ảnh và cây giao diện nằm trong `android/build/pipeline8-integrator-ui/`.

`git diff --check` đạt. Rà 33 tệp mã nguồn và tài liệu thay đổi, gồm ba tệp Kotlin mới. Không phát hiện dấu xung đột, mẫu bí mật phổ biến hoặc tệp sinh ra trong tập thay đổi.

### Kiểm tra lại sau lỗi Android SDK của QA

- `test --dry-run --offline --no-daemon` tái hiện `SDK location not found` ở `:app:testDebugUnitTest` khi worktree thiếu `android/local.properties` và không có biến môi trường SDK. Lệnh đạt sau khi đặt `sdk.dir`. Bằng chứng nằm trong `android/pipeline8-sdk-config-red.log` và `android/pipeline8-sdk-config-green.log`.
- Gradle Wrapper thử tải bản 8.13 trong sandbox và bị từ chối kết nối. Hệ thống phê duyệt tự động trả `approval request failed` khi xin chạy lại. Lượt kiểm tra dùng bản Gradle 8.13 đã có trong worktree, JDK 21 và bản sao SDK 36 cục bộ sau khi trình biên dịch Java gặp `AccessDeniedException` ở SDK hệ thống.
- `test :app:assembleDebug --continue --rerun-tasks --offline --no-daemon` chạy đủ 80 tác vụ. Engine đạt 34/34, App Debug 11/11 và App Release 11/11, 0 ca lỗi hoặc bỏ qua. Log `android/pipeline8-sdk-workspace-test.log`. APK debug mới có SHA-256 `854211FB79CB6F15D3F899BC6633EE857CCAECB0C05AA745AEAAE16EDB172ABA`.
- APK mới cài và mở được trên emulator API 36. Lần mở đầu bị hộp thoại System UI của emulator che. Sau khi chọn Wait, cây giao diện có 67 nút thuộc PaymentAlert. Bằng chứng nằm trong `android/build/pipeline8-sdk-ui/launch.png` và `window-after-wait.xml`.
- `build lint --continue --offline --no-daemon` vẫn lỗi vì thiếu `lint-gradle:31.13.2` và phụ thuộc của `:app:debugAndroidTestCompileClasspath`. Log `android/pipeline8-sdk-retry-full.log`. Hệ thống phê duyệt tự động từ chối yêu cầu chạy lại có mạng.
- Backend build và test đạt 18/18, kể cả khi chạy từ thư mục cài sạch. Firestore Emulator đạt 5/5, gồm hai ca Security Rules. Admin Web và Landing Web build đạt và chạy Vitest 7/7 và 4/4. Cài sạch hai web thiếu Vitest 2.1.8 trong cache. Hệ thống phê duyệt tự động từ chối lượt tải. Các log có tiền tố `pipeline8-sdk-retry-` trong từng module.

### Lượt kiểm tra ghép nối trước đó

| Phần | Kết quả | Bằng chứng cục bộ |
|---|---|---|
| Android debug | JDK 21, Gradle 8.13 và SDK 36. Chạy lại cả 51 tác vụ debug ở lượt tích hợp. Sau khi sửa bộ lọc độ tin cậy, chạy lại `:engine:test :app:testDebugUnitTest :app:assembleDebug`, đạt engine 34/34 và app 11/11, 0 ca lỗi hoặc bỏ qua. | `android/pipeline8-integrated-debug.log`, `android/pipeline8-confidence-green.log`, `android/app/build/outputs/apk/debug/app-debug.apk` |
| Android full build và lint | `build lint --offline --continue` dừng do thiếu `lint-gradle:31.13.2` và phụ thuộc AndroidTest. Kiểm tra kết nối Google Maven thất bại. Hệ thống phê duyệt tự động trả `approval request failed` cho lần tải phụ thuộc. | `android/pipeline8-integrated-full.log`, `android/pipeline8-latest-full.log`, `android/pipeline8-google-maven.log` |
| Backend | `npm ci --offline --no-audit --no-fund` cài 208 gói, TypeScript build đạt, Node test 18/18. | `backend/pipeline8-final-install.log`, `backend/pipeline8-final-build.log`, `backend/pipeline8-final-test.log` |
| Firestore Emulator | 5/5, gồm hai ca Security Rules, thử tranh chấp trial, giao dịch cập nhật ticket/audit và entry point HTTP. Firebase CLI báo `ENOTCACHED`. Còn Auth, Functions và Pub/Sub qua Emulator Suite. | `backend/pipeline8-final-firestore.log`, `backend/pipeline8-final-firebase-cli.log` |
| Admin Web và Landing Web | Build đạt với các gói hiện có. Vitest đạt 7/7 và 4/4. Cài sạch trong thư mục riêng thiếu Vitest 2.1.8. Lần yêu cầu tải bị từ chối ở bước phê duyệt tự động. | `pipeline8-final-build.log`, `pipeline8-final-test.log`, `pipeline8-final-clean.log` trong mỗi thư mục web |

APK debug có SHA-256 `E07A2E0D9E774A10CDD97D5DE0AEE723C7EA62E63200ACEB0CD7EC6E8D704C03`. Emulator API 36 đã mở trang chủ, giao dịch và thống kê. Kịch bản QR chọn ảnh PNG tổng hợp, xác minh ảnh còn sau khi dừng và mở lại ứng dụng, rồi xóa ảnh. Màn đối soát báo lỗi khi bỏ trống và giữ giá trị `150000` sau khi đổi khung sang 720 × 1280 và hệ số chữ 1,3. Ảnh và cây giao diện nằm ở `android/build/pipeline8-ui/final-*.png` và `final-*.xml`.

Đã cài APK có chữ ký v2 hợp lệ và chụp giao diện Cài đặt sáng và tối, danh sách ngân hàng và màn thuê bao khi chưa đăng nhập. Nút đọc thử hiển thị xác nhận và lịch sử giao dịch vẫn rỗng ngay sau đó. Âm thanh chưa được nghe trực tiếp trên emulator headless.

Hai web preview phản hồi HTTP 200. Kiểm tra desktop/mobile bằng trình duyệt còn mở do công cụ Computer Use không có trình duyệt và Chrome headless lỗi khởi động GPU trong sandbox. Hạng mục còn mở gồm Firebase/OAuth dev, Play Billing sandbox, xử lý xóa tài khoản phía server và review độc lập. Xem [BLOCKERS.md](../BLOCKERS.md).

### Tệp sửa trong lượt kiểm tra ghép nối

- Android app. `MainActivity.kt`, `LocalQrImage.kt`, `CurrencyFormat.kt`, `MainViewModel.kt`, `MainScreens.kt`, `QrScreen.kt`, `CurrencyFormatTest.kt`, `LocalQrImageTest.kt`.
- Notification Engine. `TransactionClassifier.kt`, `NotificationProcessingPipelineTest.kt`, `TransactionClassifierAndParserTest.kt`.
- Tài liệu. `BLOCKERS.md`, `PROJECT_STATE.md`, `REQUIREMENTS_TRACEABILITY.md`, `TASK_BOARD.md`, `docs/TEST_RESULTS.md`.

## Pipeline #7 · `PARTIALLY_COMPLETE_BLOCKED`

### Lượt kiểm tra ghép nối trên `aio/job-7`

| Phần | Kết quả thực tế | Đầu ra |
|---|---|---|
| Android | JDK 21.0.13.1, Gradle 8.13. `:engine:test :app:testDebugUnitTest :app:assembleDebug --rerun-tasks --offline --no-daemon` đạt, 51 tác vụ đã chạy. Test engine 32/32 và app 7/7. Kotlin dùng chế độ biên dịch dự phòng khi daemon không chạy được. `build lint --continue` dừng vì thiếu gói lint và phụ thuộc kiểm thử Android. | `android/app/build/outputs/apk/debug/app-debug.apk`, chữ ký v2 hợp lệ, SHA-256 `F6C4BB4909D95BA04D98288BED3236760300F6EAD1295932EF69C1F03E53B627` |
| Backend | Cài sạch từ cache (`npm ci --offline`), build TypeScript và test 16/16. `npm run test:firestore` đạt 4/4 trên Firestore Emulator v1.22.0, gồm hai test Rules. | `backend/dist/src/firebaseFunctions.js` |
| Admin Web | `npm run build` đạt, `npm test` đạt 6/6. Dùng lại phụ thuộc cục bộ. Cài sạch còn B07. | `admin-web/build/job7-integration/dist/index.html` |
| Landing Web | `npm run build` đạt, `npm test` đạt 2/2. Dùng lại phụ thuộc cục bộ. Cài sạch còn B07. | `landing-web/build/job7-integration/dist/index.html` |

`git diff --check` đạt. Rà soát tệp nguồn theo mẫu bí mật phổ biến và dấu xung đột không phát hiện kết quả. Firebase Auth/Functions/Pub/Sub Emulator Suite và nghiệm thu thiết bị vẫn còn mở.

### Kết quả checkpoint trước lượt kiểm tra ghép nối

Worktree `aio/job-7`, mốc Git `6ed028e` với thay đổi local. Lượt kiểm thử dùng dữ liệu tổng hợp.

| Hạng mục | Kết quả thực tế | Nhật ký hoặc sản phẩm |
|---|---|---|
| Android debug, JDK 21.0.13.1, Gradle 8.13, SDK 36 | `:engine:test :app:testDebugUnitTest :app:assembleDebug` thành công. Engine 32/32, app debug 7/7, không có ca lỗi hoặc bỏ qua. | `android/pipeline7-debug-android.log`, `android/app/build/outputs/apk/debug/app-debug.apk` |
| Gradle đầy đủ và lint | `build lint --offline --continue` thất bại ở lint do thiếu `lint-gradle:31.13.2` và artifact classpath AndroidTest. Build offline bỏ phần mapping stack trace riêng của Compose qua [tùy chọn Kotlin Gradle Plugin](https://kotlinlang.org/api/kotlin-gradle-plugin/compose-compiler-gradle-plugin/org.jetbrains.kotlin.compose.compiler.gradle/-compose-compiler-gradle-plugin-extension/include-compose-mapping-file.html). | `android/pipeline7-full-android.log` |
| Backend, Node 22.13.0 | `npm ci --offline --no-audit --no-fund` cài 208 gói. `npm run build` đạt. `npm test` đạt 16/16. | `backend/dist/src/firebaseFunctions.js`, `backend/pipeline7-backend-test.log` |
| Firestore Emulator 1.22.0 | `npm run test:firestore` đạt 4/4, gồm hai ca Security Rules, một ca tranh chấp trial và một ca gọi entry point Functions với Firestore Emulator. | `backend/pipeline7-firestore-test.log` |
| Firebase Emulator Suite | Còn thiếu test chạy xuyên qua Auth, Functions và Pub/Sub Emulator. Firebase CLI chưa khả dụng trong môi trường. | B08 trong [BLOCKERS.md](../BLOCKERS.md) |
| Admin Web | `npm ci --offline` báo `ENOTCACHED` ở Vitest 2.1.8. Build và test đều thoát mã 1. Node chạy 6 ca riêng cho URL API và TypeScript kiểm được `api.ts` cùng `rbac.ts`. | `admin-web/pipeline7-build.log`, `admin-web/pipeline7-test.log` |
| Landing Web | `npm ci --offline` báo `ENOTCACHED` ở Vitest 2.1.8. Build và test đều thoát mã 1. | `landing-web/pipeline7-build.log`, `landing-web/pipeline7-test.log` |
| Review | Đã rà các biên URL, quyền admin, dữ liệu hỗ trợ, danh tính nguồn và quyền trước TTS. Cần reviewer độc lập và xác minh trên hệ thống tích hợp. | [TASK_BOARD.md](../TASK_BOARD.md) |

APK debug mới có dung lượng 23.735.014 byte và SHA-256 `DA198CDEF8D38BFB84E852012406D2136F048F5F741EA7B0CB4610012E65D5F8`. `apksigner verify` xác nhận chữ ký APK v2.

Đã quan sát màn onboarding, trang chủ, giao dịch rỗng, thống kê, cài đặt sáng/tối, chẩn đoán, ngân hàng, thuê bao và đối soát trên emulator API 36. Nút **Quay lại** từ Chẩn đoán và nút Back hệ thống từ Ngân hàng/Thuê bao đã trở về Cài đặt. Giao dịch hiển thị đủ MB, VCB, TCB, BIDV và CTG khi cuộn. Nút đọc thử hiển thị xác nhận và số giao dịch vẫn bằng 0. Âm thanh chưa được nghe vì emulator chạy headless với âm thanh bị tắt. Màn đối soát hiển thị trên khung 720×1280, còn mất dữ liệu nhập khi đổi kích thước. Ảnh chụp và XML nằm trong `android/build/pipeline7-ui/`.

### Nghiệm thu thủ công

1. Cài APK debug lên emulator thử nghiệm API 36. Chọn vào xem trước và xác nhận trang chủ báo chưa đồng ý, lịch sử rỗng và thống kê hiển thị `0 đ`. Mở Cài đặt, chọn Chẩn đoán, dùng **Quay lại** và nút Back hệ thống. Kiểm tra lần lượt trạng thái rỗng của giao dịch, danh sách ngân hàng, bộ lọc cuộn ngang, giao diện tối và đối soát đơn hàng.
2. Trong Chẩn đoán, chọn **Đọc thử âm thanh an toàn**. Xác nhận câu bắt đầu bằng “Thông báo thử nghiệm” và lịch sử vẫn rỗng. Dùng bộ mẫu tổng hợp cho các ca OTP, tiền ra, ngoại tệ, số tiền mơ hồ, phát lại sau kết nối và hai giao dịch cùng số tiền.
3. Khi có Firebase CLI, khởi động Auth, Firestore, Functions và Pub/Sub bằng project `demo-*`. Dùng tài khoản tổng hợp để kiểm tra trial chỉ tạo một lần, vai trò admin theo từng endpoint, preflight từ origin cấu hình và RTDN trùng hoặc đến muộn. Kiểm tra yêu cầu xóa trả `202/PENDING`.
4. Khi có cấu hình thử nghiệm được phép, chạy ma trận Google Sign-In, Play Billing và thiết bị thật trong [REAL_DEVICE_TEST_MATRIX.md](REAL_DEVICE_TEST_MATRIX.md). Ghi kết quả theo SHA APK và model thiết bị.

### Tồn đọng và rủi ro

- Admin Web còn dùng ô nhập ID token và cần kết nối Firebase Auth. Android còn thiếu luồng QR và gửi hỗ trợ. Luồng gửi yêu cầu xóa đã có trong Android, còn kiểm thử xác thực lại với cấu hình dev. Backend mới tiếp nhận yêu cầu xóa. Quy trình xử lý xóa và cập nhật ticket vẫn mở.
- Support và audit có bộ lọc phòng vệ cho nội dung có dấu hiệu chứa dữ liệu tài chính. Trường văn bản tự do vẫn cần review độc lập. Năm parser mặc định giữ `EXPERIMENTAL` và luồng nghe thật vẫn yêu cầu package cùng chữ ký đã xác minh.
- Các lần tải gói Android và web qua quyền mở rộng đều nhận `approval request failed`. Build release, kiểm tra Play Billing, mẫu ngân hàng được phép và phê duyệt phát hành vẫn chờ.

### Tệp thay đổi trong worktree

Gồm phần đã có khi tiếp quản và các thay đổi trong lượt khôi phục này.

- `.env.example`
- `.github/workflows/ci.yml`
- `.gitignore`
- `admin-web/src/api.ts`
- `admin-web/src/App.tsx`
- `admin-web/tests/rbac.test.ts`
- `android/app/build.gradle.kts`
- `android/app/src/debug/AndroidManifest.xml`
- `android/app/src/debug/res/xml/debug_network_security_config.xml`
- `android/app/src/main/java/vn/paymentalert/app/data/remote/EntitlementApiClient.kt`
- `android/app/src/main/java/vn/paymentalert/app/data/remote/FirebaseSession.kt`
- `android/app/src/main/java/vn/paymentalert/app/MainActivity.kt`
- `android/app/src/main/java/vn/paymentalert/app/ui/MainViewModel.kt`
- `android/app/src/main/java/vn/paymentalert/app/ui/screens/MainScreens.kt`
- `android/app/src/test/java/vn/paymentalert/app/EntitlementApiClientTest.kt`
- `android/engine/src/main/kotlin/vn/paymentalert/engine/validation/TransactionClassifier.kt`
- `android/engine/src/test/kotlin/vn/paymentalert/engine/IncomingAmountRegressionTest.kt`
- `android/gradle/libs.versions.toml`
- `backend/firebase.json`
- `backend/firestore/firestore.rules`
- `backend/package.json`
- `backend/package-lock.json`
- `backend/src/entitlement.ts`
- `backend/src/firebaseFunctions.ts`
- `backend/src/firestoreStore.ts`
- `backend/src/handlers.ts`
- `backend/src/httpHandler.ts`
- `backend/src/memoryStore.ts`
- `backend/src/types.ts`
- `backend/src/validation.ts`
- `backend/tests/backend.test.ts`
- `backend/tests/firestoreEmulator.integration.mjs`
- `backend/tests/productionAdapters.test.ts`
- `BLOCKERS.md`
- `docs/TEST_RESULTS.md`
- `PROJECT_STATE.md`
- `README.md`
- `REQUIREMENTS_TRACEABILITY.md`
- `TASK_BOARD.md`

## Lịch sử Pipeline #6

- **Thời điểm chạy**: 2026-12-19 (sau khi sửa toàn bộ phát hiện QA lần 1)
- **Nhánh**: `aio/job-6`
- **Tổng hợp tự động**: **46 test chạy / 46 đạt / 0 lỗi / 0 bỏ qua**

## 1. Android (`:engine` & `:app`)
- **Lệnh**: `.\gradlew.bat :engine:test :app:testDebugUnitTest :app:assembleDebug --no-daemon` (JDK 21.0.8, Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, compileSdk/targetSdk 36)
- **Kết quả build**: `BUILD SUCCESSFUL in 44s`
- **Artifact APK debug**: `android/app/build/outputs/apk/debug/app-debug.apk` (21,371,109 bytes)
- **Kết quả test**:
  - `vn.paymentalert.engine.CsvExporterTest`: 1/1 đạt
  - `vn.paymentalert.engine.DeduplicationKeyBuilderTest`: 2/2 đạt
  - `vn.paymentalert.engine.EntitlementStateMachineTest`: 5/5 đạt
  - `vn.paymentalert.engine.IncomingAmountRegressionTest`: **2/2 đạt** (test hồi quy của QA)
  - `vn.paymentalert.engine.NotificationProcessingPipelineTest`: 3/3 đạt
  - `vn.paymentalert.engine.OrderAmountMatcherAndAnalyticsTest`: 2/2 đạt
  - `vn.paymentalert.engine.SpeechQueueCoordinatorTest`: 1/1 đạt
  - `vn.paymentalert.engine.TransactionClassifierAndParserTest`: **5/5 đạt**
  - `vn.paymentalert.engine.VietnameseNumberConverterTest`: 4/4 đạt
  - `vn.paymentalert.app.CurrencyFormatTest`: 1/1 đạt
  - `vn.paymentalert.app.EntitlementApiClientTest`: **4/4 đạt**

## 2. Backend (`/v1` TypeScript + Firestore adapter + Play Verifier + HTTP handler)
- **Lệnh**: `cd backend; npm test` (`tsc -p tsconfig.json && node --test dist/tests/*.test.js`)
- **Kết quả**: **10/10 đạt** (142.42 ms)

## 3. Admin Web (`admin-web/`)
- **Lệnh**: `cd admin-web; npm run build; npm test`
- **Kết quả build**: Vite production build sạch (`dist/assets/index-CphgQ4nF.js`, 62.25 kB gzip)
- **Kết quả test**: Vitest **4/4 đạt**

## 4. Landing Web (`landing-web/`)
- **Lệnh**: `cd landing-web; npm run build; npm test`
- **Kết quả build**: Vite production build sạch (`dist/assets/index-kpgXUjVg.js`, 62.17 kB gzip)
- **Kết quả test**: Vitest **2/2 đạt**

## 5. Kiểm thử chưa chạy / bị chặn bên ngoài
- Firebase Auth / Firestore Emulator thực tế và `google-services.json`: chặn bởi `B02` (`BLOCKERS.md`).
- Google Play Billing sandbox / RTDN thật / Play Developer API service account: chặn bởi `B03` (`BLOCKERS.md`).
- Mẫu thông báo ngân hàng thật ẩn danh, thiết bị thật và loa Bluetooth: chặn bởi `B01`, `B05` (`BLOCKERS.md`).
- Build release AAB/APK đã ký: chặn bởi `B04` (`BLOCKERS.md`).

## Pipeline #17 · `aio/job-17`

Đối chiếu `main` cục bộ `7f5b7ee` với commit riêng của Pipeline #16 `cd840d8`. Commit #16 có 34 tệp thay đổi. `main`, worktree #16 và worktree #17 sạch trước khi làm việc. `git diff --check` đạt. Firebase dev cần được cấp quyền và xác minh riêng.

| Kiểm tra | Kết quả thực chạy |
| --- | --- |
| Android trên cây `cd840d8` | Gradle 8.13, JDK 21, SDK 36. `build :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug --continue` đạt. Engine 39/39, App Debug 53/53, App Release 53/53. Lint hai variant 0 lỗi và 0 cảnh báo. |
| APK debug | `build/pipeline17/PaymentAlert-debug-cd840d8.apk`, 23.930.239 byte, `vn.paymentalert.app.debug`, target SDK 36. `apksigner verify` kiểm chữ ký v2 thành công. Build cục bộ thiếu cấu hình Firebase Android dev. |
| Backend | `npm run build:prod` và `npm test` đạt 43/43 trên `cd840d8`. Test index đỏ trên khai báo cũ, xanh sau khi bỏ composite một trường. Backend đạt 42/42 trên nhánh P17 và 44/44 khi áp bản sửa index/test lên cây #16. |
| Firestore Emulator và Rules | 10/10 trên project demo bằng Firestore Emulator JAR v1.22.0. Có kiểm tra cách ly UID, audit, trial, xóa tài khoản và dữ liệu giữ nguyên khi API khởi động lại. |
| Admin Web và Landing Web | Production build đạt trên cây #16. Vitest đạt 9/9 và 4/4. |
| Auth Emulator và Docker | Auth Emulator lần chạy #17 thiếu phụ thuộc Firebase CLI trong cache, lượt xin quyền tải báo `approval request failed`. Docker CLI/Engine không có sẵn. |
| Firebase dev và thiết bị thật | Chưa xác minh Google OAuth, IAM, Firestore dev, E2E từ Android và Admin Web. |

SHA-256 APK `1200BE7D559000DD5C2913421D4FF3555730B579E22FD83D8816B0CF74EA0A91`.

Đã dùng bản Gradle, SDK và cache phụ thuộc cục bộ trong vùng ghi của worktree để khắc phục lỗi Windows khi Java đóng JAR nằm ngoài vùng ghi. Android chạy chế độ offline, dùng chứng thư debug hiện có. Ký phát hành và thử trên thiết bị còn mở. Code Reviewer và Security Agent đã kiểm tra độc lập commit #16 và phần sửa P17. Quality Gate chưa đạt. Xem [điều kiện triển khai](PIPELINE_17_READINESS.md) và [blocker](../BLOCKERS.md).

## Pipeline #19

| Kiểm tra | Kết quả |
| --- | --- |
| Android | Full build đạt. Engine 43/43, App Debug 62/62, App Release 62/62. Lint Debug/Release đạt với `No issues found`. Profile điện thoại cũng đạt assemble, test Debug và lint Debug. |
| Node.js standalone | 49/49. Test đỏ trước khi thêm quyền trial tự động, sau đó đạt gồm kiểm tra UID, đồng thời, thời hạn và không gia hạn. |
| Firebase Emulator | 12/12 qua Auth và Firestore, gồm Security Rules, hai giao dịch cấp trial đồng thời, bảo toàn Plus và thu hồi phiên. |
| Rà soát | Code Reviewer và Security Agent rà soát độc lập. Đã kiểm tra lại Back, cleanup đồng bộ bị hủy, backend chỉ đọc, kiểm tra mẫu và vòng thử lại sau timeout Play. Ca mất callback Play được rà soát mã. |
| B02 | LOCAL_PASS với Node.js standalone và Firebase Emulator. EXTERNAL_BLOCKED với HTTPS/Firebase dev trên điện thoại thật. |

Android dùng JDK 21, Gradle ngoại tuyến và SDK 36. APK debug ký bằng chứng thư #18 cho đường nâng cấp cùng chữ ký. Bộ ảnh `before/` dùng APK #18 làm mốc đối chiếu. Bộ `after/` ghi các lần chạy APK #19 trên emulator API 36. APK, hash, nguồn và danh sách tệp nằm trong `build/pipeline19/`. Bản điện thoại dùng cấu hình xem trước khi thiếu cấu hình Firebase dev. Chế độ giả lập chỉ dùng tài khoản tổng hợp.

### Kiểm thử thủ công trên điện thoại

1. Với bản tích hợp dev, đặt Gradle property `paymentalertApiBaseUrl` hoặc biến `PAYMENTALERT_API_BASE_URL` thành URL HTTPS đã cấp. Đặt `PAYMENTALERT_AUTH_EMULATOR=false`. Cung cấp `google-services.json` cho package `vn.paymentalert.app.debug` qua kênh đã duyệt, bật Google Sign-In và đăng ký SHA-1 của chứng thư debug tương ứng. Dùng `-PpaymentalertRequireGoogleServices=true` khi build tích hợp. Với APK xem trước hiện tại, chọn **Xem trước ứng dụng**.
2. Cài cập nhật qua Android hoặc `adb install -r <apk>` khi chữ ký APK khớp bản đang cài. Trên môi trường dev, dùng tài khoản thử mới. Sau đăng nhập, đối chiếu màn trial với giờ server. Đăng xuất rồi đăng nhập lại và kiểm tra ngày hết hạn giữ nguyên.
3. Kiểm tra đồng ý quyền riêng tư, quyền thông báo Android, ngân hàng đã xác minh và giọng Việt ngoại tuyến. Thử một mẫu có sẵn và một mẫu tự tạo. Bỏ chip số tiền để kiểm tra nút lưu bị khóa. Nghe thử rồi đối chiếu số giao dịch và thống kê.
4. Từ Cài đặt mở Tài khoản, Gói sử dụng rồi quay lại hai lần. Thử cập nhật quyền khi bật và tắt mạng. Chỉ dùng sandbox/test double để kiểm tra trạng thái mua gói.
5. Chọn ảnh QR tổng hợp, mở toàn màn hình, khởi động lại ứng dụng, đổi ảnh và xóa sau xác nhận. Thử ảnh lỗi hoặc vượt giới hạn. Lặp lại trên màn hình nhỏ, chữ lớn, sáng/tối và TalkBack.

### Nghiệm thu trên emulator API 36

- Đã mở Welcome, màn đồng ý, các bước thiết lập, Trang chủ, Cài đặt, Tài khoản và Plus. Đã xác nhận UI hiện trial 7 ngày theo server và nút Back từ Plus về Tài khoản rồi Cài đặt. Thử cập nhật khi tắt mạng, thông báo ngoại tuyến xuất hiện và quyền trong cache còn hiệu lực được giữ.
- Đã mở bộ chọn câu, thêm/bỏ chip số tiền, lưu mẫu, mở lại Cài đặt và khôi phục mẫu mặc định. Mẫu tiếng Việt ngoại tuyến chưa được cài trên emulator. Kết quả nghe thật, tốc độ và cao độ bằng âm thanh còn chờ thiết bị có giọng phù hợp.
- Đã chọn ảnh PNG tổng hợp, từ chối ảnh lỗi, mở QR toàn màn hình, xoay ngang, khởi động lại để kiểm tra ảnh còn lưu và xóa ảnh sau xác nhận.
- Đã kiểm tra giao diện sáng ở khoảng 411 dp, giao diện tối và cuộn màn Giọng đọc ở 320 dp với cỡ chữ 1,4. Đã bật TalkBack và kiểm tra cây nhãn của màn Giọng đọc. Nghiệm thu nghe TalkBack và đi qua toàn bộ màn hình với trình đọc còn mở.
- Gradle đã từ chối cấu hình `http://10.0.2.2:8787` trong profile điện thoại. Play hiển thị trạng thái gói chưa khả dụng trên emulator. Google OAuth, HTTPS dev, dữ liệu ngân hàng xác minh, giá và giao dịch Play sandbox còn chờ cấu hình bên ngoài.
- Bộ lọc lời đọc xử lý mẫu bằng chữ Latin, gồm tiếng Việt. Các hệ chữ khác cần phiên âm. Danh sách quy tắc có giới hạn bao phủ.

- Trên APK emulator cuối, đã mở màn quyền Android, cấp quyền cho app thử và quay lại màn đã cấp. Sau khi xóa dữ liệu Android và đăng nhập lại tài khoản thử B, Firestore vẫn có đúng một trial tự động với nguyên hai timestamp bắt đầu và hết hạn. Đã chụp trạng thái đang đồng bộ và thông báo máy chủ ngừng hoạt động sau khi dừng Node.js standalone cục bộ.
- APK điện thoại đã cài đè thành công lên APK #18 cùng chứng thư trên emulator và mở Welcome, Trang chủ xem trước. SHA-256 `CE757862D1D7D6E2CD0AFA194F463F981978D3B61FCEF47D157107C0B00F0244`. APK emulator cuối có SHA-256 `9E25E46B09B82B50855D86CBE4DAB58D56F175EFD30CEC2B6497C554DC70C117`.
- `npm run build:prod` đạt. Phê duyệt tự động trả `approval request failed` khi xin phép tích hợp ref #18 vào Git dùng chung. Cây làm việc được đối chiếu với #18 trước khi sửa. Commit bàn giao được tạo trong bản sao cục bộ và xác minh bằng Git bundle.
