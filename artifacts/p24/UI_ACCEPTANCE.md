# UI Acceptance, Code & Security Review — Pipeline #24

## Kiểm tra lại sau QA lần 1

- Home đăng ký nhận sự kiện riêng khi route Home đang được chọn và Activity ở `RESUMED`. Crossfade không kéo dài đăng ký. Khi rời Home hoặc Activity pause, coroutine hủy hoạt ảnh và đưa logo, viền sáng và hàng giao dịch về trạng thái nghỉ. Khi quay lại, luồng không phát lại tín hiệu cũ.
- Đã rà soát đường dữ liệu từ `PipelineResult` đến UI. Chỉ kết quả đã được engine chấp nhận tạo tín hiệu mang ID giao dịch và UID. Collector lọc UID của phiên đang lắng nghe. Engine tiếp tục xác minh nguồn, quyền và chống trùng trước khi trả kết quả.
- Đối chiếu bố cục Home và QR với HTML P24. Cả hai trạng thái QR dùng vùng ảnh vuông 260dp trên màn 390dp với nền trắng và `ContentScale.Fit`. Ảnh Home ghi nhận trạng thái offline thực. Clip mở Home đã được quay trên Android. Còn thiếu trạng thái Home đang lắng nghe, clip Accepted, các màn yêu cầu xác thực Google, bộ đối chiếu Before/After đủ 24 màn và vòng review độc lập.
- Kiểm tra TalkBack trên API 36 với dịch vụ đã bind và khám phá bằng chạm. Đã mở Tài khoản qua avatar từ Home và xác nhận nút Quay lại nhận accessibility focus. Ảnh trong `retest/after/talkback_account_back_focus.png`. Kiểm tra bao gồm focus và thao tác điều hướng. Kiểm tra âm thanh TalkBack cần AVD có đầu ra âm thanh.
- Tại 320dp và font 200%, tên ứng dụng và các nhãn tab dài xuống dòng đầy đủ. Bộ ảnh `retest/before-fix/home_320dp_200.png` và `retest/after/home_320dp_200.png` ghi lại lỗi cắt chữ và kết quả sửa cùng cấu hình.
- Trạng thái `PARTIALLY_COMPLETE_BLOCKED`. Kết quả build và ký APK phiên QA mới nằm trong `TEST_RESULTS.md`.

## Kết quả lịch sử trước bản sửa QA

## Trạng thái tổng thể
**`PARTIALLY_COMPLETE_BLOCKED`** (UI Compose + tài nguyên + build/lint/test + ảnh emulator Light/Dark/320/430/font 130–200% đã đạt ở chế độ preview; còn các màn phụ thuộc phiên đăng nhập Google thật / B01 ngân hàng `VERIFIED` / B02 backend ngoài phạm vi P24 chưa thể chụp thực tế trên APK preview).

## 1. Review UI/UX (dựa trên ảnh emulator thực tế vs `Payment-Alert-P24.html`)
- **Tên thương hiệu:** Đồng bộ **`Payment Alert`** (có dấu cách) ở launcher (`strings.xml`), header, welcome, cài đặt, chẩn đoán, điều khoản, phiên bản. Không còn chuỗi `"PaymentAlert"` viết liền hướng tới người dùng.
- **Logo trong suốt:** Dùng đúng `payment_alert_logo.png` (SHA-256 khớp `BRAND-SHA256.txt`), `ContentScale.Fit`, không nền trắng/khung/bóng đổ/viền/clip trên cả Light Mode (`#FAF9F5`) và Dark Mode (`#152922`).
- **Header Trang chủ bất biến:** Logo `40×40dp`, khoảng cách logo–tên **`9dp`** ở mọi bề rộng (kể cả 320dp), avatar tròn `40×40dp` trong vùng chạm `48×48dp`, cùng tâm dọc. Khi chưa có ảnh Google thì hiển thị initials `PA`.
- **Launcher & Splash:** Adaptive icon và fallback PNG copy nguyên bản từ `android-res/`, nền `#FAF9F5`, kiểm tra trên màn hình chính Android (`20_launcher_home.png`). Giữ nguyên icon thông báo đơn sắc `ic_stat_paymentalert.xml`.
- **Logo ngân hàng thật:** Dùng 5 PNG thật từ VietQR cho `vietcombank`, `mbbank`, `techcombank`, `acb`, `bidv`. Không viết tắt thay logo, không đánh dấu `VERIFIED` khi chưa có bằng chứng (hiển thị thật `0/12`).
- **Đa kích thước & cỡ chữ:** Đã kiểm tra thực tế Light/Dark Mode, `320dp`, `430dp`, `font_scale 1.3`, `font_scale 2.0` và `animator_duration_scale 0.0`. Không tràn chữ, không chồng lấp, không cắt chữ ở header hoặc quick sheet.
- **Motion:** Dùng Jetpack Compose `Animatable` + `keyframes` (entry `820ms` + staggered `65/115/160ms × 380ms`; chime `770ms` + halo `720ms` + row highlight `1200ms`; button press `130ms`), tôn trọng `ANIMATOR_DURATION_SCALE == 0f`, chỉ chạy một lần mỗi lượt điều hướng Home (`visitKey`), không có nút mô phỏng trong bản production.

## 2. Review Code & Bảo mật
- **Bảo toàn nghiệp vụ #1–#23:** Không sửa `engine/`, Room schema, DataStore keys, `EntitlementStateMachine`, `EntitlementApiClient`, `SpeechQueueCoordinator`, `AndroidVietnameseTtsEngine`, `BankRegistry`, `NotificationAccessHelper`, backend hay Firestore Rules.
- **Fail-closed & privacy:** `PaymentNotificationListenerService` chỉ phát `AcceptedEventSignal` (với `replay = 0`) **bên trong nhánh `PipelineResult.Accepted`** sau khi đã xác minh consent, quyền thuê bao, package + chữ ký SHA-256 và chống trùng. Không lưu/log nội dung thông báo thô.
- **Google Avatar an toàn (`GoogleAvatar.kt`):** Chỉ chấp nhận URL `https://` thuộc domain `*.googleusercontent.com`, tắt redirect, timeout 5s, giới hạn kích thước 512KB, downsample trước khi decode, cache RAM tối đa 4 ảnh, lỗi thì fallback về initials.
- **Không lộ bí mật:** Không commit `google-services.json`, keystore, token hay service account JSON. Build dùng profile `-PpaymentalertBuildProfile=preview`.
- **Hỗ trợ:** Giữ đúng `SupportTopic` của API hiện có, không thêm ô nhập văn bản tự do giả.

## 3. Blocker còn tồn tại (ngoài phạm vi UI P24)
1. **B01 — Ngân hàng `VERIFIED`:** Chưa có mẫu thông báo thật đã ẩn danh và chữ ký SHA-256 được xác minh cho các ngân hàng Việt Nam → chưa thể chụp màn `home` trạng thái `Đang lắng nghe` thật và clip `PipelineResult.Accepted` từ app ngân hàng thật trên thiết bị.
2. **B02 — Hosting / Backend / Firebase dev config:** Tạm dừng theo yêu cầu. File `D:\PaymentAlert\android\app\google-services.json` hiện chỉ có package `vn.paymentalert.app` (release), chưa có `vn.paymentalert.app.debug` và bị giữ ngoài Git → chưa thể chụp trực tiếp màn hình sau đăng nhập Google (`trial`, `consent`, `banks`, `voice-setup`, `done`, `account` đã đăng nhập) bằng APK preview.
3. **TalkBack thủ công & `qr-filled` / `qr-full`:** Đã đảm bảo `contentDescription`, `Role`, `heading()`, `min 48dp` target trong code; khuyến nghị chủ dự án kiểm tra TalkBack trực tiếp và chọn 1 ảnh QR thật trên thiết bị khi nghiệm thu APK.
4. **Chuyển đổi MP4 → GIF:** Máy build không cài sẵn `ffmpeg`/`magick`, nên đã bàn giao trực tiếp video `artifacts/p24/after/p24_home_entry.mp4` (`162KB`).

## 4. Không tự động merge
Nhánh `aio/job-24` không được tự merge vào `main`. Chờ chủ dự án cài APK `artifacts/p24/PaymentAlert-P24-preview-debug.apk`, trải nghiệm trực tiếp và xác nhận giao diện.
