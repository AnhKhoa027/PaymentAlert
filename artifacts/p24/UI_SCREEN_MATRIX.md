# UI Screen Matrix — Pipeline #24 · Counter Motion Final

Nguồn thiết kế chính thức duy nhất: `D:\PaymentAlert-DesignKit\Payment-Alert-P24.html` (CSS cuối + overrides P24).
Lưu ý: yêu cầu khoảng cách logo–tên **9dp** được áp dụng thống nhất trên mọi kích thước màn hình (kể cả 320dp).

### Đối chiếu sau bản sửa QA lần 1

- Màn `qr-filled` và `qr-full` có ảnh emulator mới trong `retest/after/18_qr_filled_light.png` và `retest/after/19_qr_full_light.png`. Đã chọn ảnh QR kiểm thử từ bộ chọn tệp, mở toàn màn hình và dùng Back để trở về màn đã lưu. Mã QR kiểm thử chứa chuỗi `P24 QA`.
- `retest/before-fix/` lưu ảnh đối chứng từ APK P24 trước khi sửa vòng đời. Các ảnh `before/` bên dưới thuộc bộ bằng chứng ban đầu. Hai mốc ảnh được ghi riêng để nhận diện phiên bản.
- APK Preview được build từ `6df1b17` cho bộ ảnh `retest/before-p23/`. 17 cặp ảnh đủ điều kiện có cùng tên tệp trong `retest/before-p23/` và `retest/after/`, ở cỡ màn hình 390dp, font 100%, chế độ sáng. Có thêm một cặp ảnh tài khoản ở trạng thái chưa đăng nhập.
- `retest/after/12_account_signed_out_light.png` ghi lại tài khoản ở trạng thái chưa đăng nhập. Luồng đã đăng nhập vẫn cần phiên Google được cấp quyền. `home` đang lắng nghe vẫn cần nguồn ngân hàng đã xác minh. Tổng cộng có 17/24 màn hoặc trạng thái theo đúng điều kiện của ma trận.

| # | HTML ID | Route / State Android | File Compose | Ảnh Before | Ảnh After (Emulator) | Trạng thái |
|---|---|---|---|---|---|---|
| 1 | `welcome` | `EntryScreen.WELCOME` | `WelcomeScreen.kt` | `before/welcome_light.png` | `after/01_welcome_light.png` | Đã kiểm chứng trên emulator |
| 2 | `trial` | `EntryScreen.SETUP` (`SetupStep.TRIAL`) | `GuidedSetupScreen.kt` | — | Chưa chụp (cần phiên Google) | Đã remake Compose & build/test xanh |
| 3 | `consent` | `EntryScreen.CONSENT` | `MainScreens.kt` (`OnboardingScreen`) | — | Chưa chụp (cần phiên Google) | Đã remake Compose & build/test xanh |
| 4 | `banks` | `EntryScreen.SETUP` (`SetupStep.BANKS`) | `GuidedSetupScreen.kt` | — | Chưa chụp (cần phiên Google) | Đã remake Compose & build/test xanh |
| 5 | `voice-setup` | `EntryScreen.SETUP` (`SetupStep.VOICE`) | `GuidedSetupScreen.kt` | — | Chưa chụp (cần phiên Google) | Đã remake Compose & build/test xanh |
| 6 | `done` | `EntryScreen.SETUP` (`SetupStep.DIAGNOSTICS`) | `GuidedSetupScreen.kt` | — | Chưa chụp (cần phiên Google) | Đã remake Compose & build/test xanh |
| 7 | `home` | `AppRoute.HOME` (`listeningReady == true`) | `HomeScreen.kt` (`PaReceiptHero`) | — | Chưa chụp (B01: chưa có ngân hàng `VERIFIED`) | Đã remake Compose, motion `PipelineResult.Accepted` |
| 8 | `home-offline` | `AppRoute.HOME` (`listeningReady == false`) | `HomeScreen.kt` (`PaOfflineTotalCard` + `PaOfflineNoticeCard`) | `before/home_offline_light.png` | `after/02_home_offline_light.png`, `22_home_offline_dark.png`, `30–35` | Đã kiểm chứng Sáng/Tối/320dp/430dp/130%/200%/ReducedMotion |
| 9 | `history` | `AppRoute.TRANSACTIONS` | `ActivityScreens.kt` | `before/history_light.png` | `after/03_history_light.png`, `23_history_dark.png` | Đã kiểm chứng Sáng/Tối |
| 10 | `stats` | `AppRoute.STATISTICS` | `ActivityScreens.kt` | `before/stats_light.png` | `after/04_stats_light.png`, `24_stats_dark.png` | Đã kiểm chứng Sáng/Tối |
| 11 | `settings` | `AppRoute.SETTINGS` (`page = null`) | `SettingsScreen.kt` | `before/settings_light.png` | `after/05_settings_light.png`, `21_settings_dark.png` | Đã kiểm chứng Sáng/Tối |
| 12 | `account` | `AppRoute.ACCOUNT` | `MainScreens.kt` (`SubscriptionScreen(accountOnly=true)`) | — | Trạng thái chưa đăng nhập trong build preview | Đã remake Compose (cần Google OAuth thật để chụp phiên đã đăng nhập) |
| 13 | `plus` | `AppRoute.SUBSCRIPTION` | `MainScreens.kt` (`SubscriptionScreen`) | — | `after/11_plus_light.png` | Đã kiểm chứng trên emulator (hiển thị thật chưa có giá Play) |
| 14 | `audio` | `SettingsPage.AUDIO` (`SpeechPage.AUDIO`) | `SpeechSettings.kt` | — | `after/08_audio_light.png` | Đã kiểm chứng trên emulator |
| 15 | `templates` | `SettingsPage.AUDIO` (`SpeechPage.TEMPLATES`) | `SpeechSettings.kt` | — | `after/09_templates_light.png` | Đã kiểm chứng trên emulator |
| 16 | `custom` | `SettingsPage.AUDIO` (`SpeechPage.CUSTOM`) | `SpeechSettings.kt` | — | `after/10_custom_light.png` | Đã kiểm chứng trên emulator |
| 17 | `qr` | `AppRoute.QR` (chưa có ảnh) | `QrScreen.kt` | — | `after/14_qr_empty_light.png`, `27_qr_empty_dark.png`, `14_qr_empty_scrolled_light.png` | Đã kiểm chứng Sáng/Tối |
| 18 | `qr-filled` | `AppRoute.QR` (đã lưu ảnh local) | `QrScreen.kt` | — | Chưa chọn ảnh mẫu trên emulator | Đã remake Compose (nền trắng, không kéo méo) |
| 19 | `qr-full` | `AppRoute.QR` (`fullScreen = true`) | `QrScreen.kt` | — | Chưa mở (phụ thuộc `qr-filled`) | Đã remake Compose (Back để đóng) |
| 20 | `shift` | `SettingsPage.HOURS` | `SettingsScreen.kt` | — | `after/12_shift_light.png` | Đã kiểm chứng trên emulator |
| 21 | `match` | `AppRoute.ORDER_MATCH` | `MainScreens.kt` (`OrderMatchScreen`) | — | `after/15_match_light.png` | Đã kiểm chứng trên emulator |
| 22 | `bank-manage` | `AppRoute.BANKS` | `MainScreens.kt` (`BanksScreen`) | — | `after/06_bank_manage_light.png`, `25_bank_manage_dark.png` | Đã kiểm chứng Sáng/Tối (logo VietQR thật, `0/12` xác minh) |
| 23 | `diagnostics` | `AppRoute.DIAGNOSTICS` | `MainScreens.kt` (`DiagnosticsScreen`) | — | `after/07_diagnostics_light.png`, `26_diagnostics_dark.png` | Đã kiểm chứng Sáng/Tối |
| 24 | `support` | `SettingsPage.HELP` | `SettingsScreen.kt` | — | `after/13_support_light.png` | Đã kiểm chứng trên emulator (chỉ `SupportTopic`, không thêm ô nhập tự do) |

## Route phụ được bảo toàn
- `SettingsPage.THEME`, `SettingsPage.LANGUAGE`, `SettingsPage.PRIVACY`, `SettingsPage.DATA`, `SettingsPage.ABOUT`, `AppRoute.SHIFT_HISTORY`, `LegalDialog` (Điều khoản / Chính sách quyền riêng tư), hộp thoại xác nhận xuất CSV / xóa lịch sử / kết thúc ca / đăng xuất / xóa tài khoản.
