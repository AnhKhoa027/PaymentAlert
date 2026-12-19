# REQUIREMENTS_TRACEABILITY.md — PaymentAlert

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
