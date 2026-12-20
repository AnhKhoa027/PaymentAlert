# REQUIREMENTS_TRACEABILITY.md — PaymentAlert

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
