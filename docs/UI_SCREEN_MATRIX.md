# Đối chiếu UI Pipeline #23

Mốc Before là `c76e29d` trên `aio/job-23`. Chuẩn đo là CSS cuối của Emerald Studio V2 + PA tại khung 390 px. Ghi chiều rộng viewport trình duyệt vì breakpoint 420 px đổi cỡ chữ và lề. Trừ phần thanh hệ thống khi đo Android.

| Mẫu | Route Compose | Trạng thái và nguồn dữ liệu |
|---|---|---|
| welcome | WelcomeScreen | Đăng nhập Google theo profile, trạng thái loading/lỗi, xem trước |
| trial | GuidedSetupScreen / TRIAL | Quyền từ server hoặc cache hợp lệ, đang đồng bộ hoặc chưa xác minh |
| consent | OnboardingScreen / NOTIFICATIONS | Consent ứng dụng đứng trước trial, quyền Android là bước riêng |
| banks | GuidedSetupScreen / BANKS | BankRegistry và lựa chọn hiện tại |
| voice-setup | GuidedSetupScreen / VOICE | Trạng thái giọng Việt thực tế, TTS thử |
| done | GuidedSetupScreen / DIAGNOSTICS | Tài khoản, âm thanh và nguồn thông báo thực tế |
| home | HOME | Gate lắng nghe, tổng thông báo, ca và lịch sử cục bộ |
| home-offline | HOME | Trạng thái chưa sẵn sàng, dữ liệu cục bộ được phép |
| history | TRANSACTIONS | Room, lọc theo ngày Việt Nam và ngân hàng, CSV, xác nhận xóa |
| stats | STATISTICS | Thống kê từ lịch sử, bộ lọc thời gian, rỗng |
| settings | SETTINGS | Tài khoản, quyền, công cụ và cài đặt |
| account | ACCOUNT | Tên/email, quyền, đồng bộ, đăng xuất và xóa tài khoản |
| plus | SUBSCRIPTION | Quyền thực tế, giá trả về từ Play, khôi phục |
| audio | SETTINGS / Âm thanh | Giọng, tốc độ, cao độ và cài đặt trên thiết bị |
| templates | SETTINGS / Mẫu câu | Mẫu dựng sẵn, mẫu đã lưu và nghe thử |
| custom | SETTINGS / Mẫu tùy chỉnh | Bản nháp, chip Số tiền, trình kiểm tra hiện có |
| qr | QR | Ảnh chưa lưu, đang tải hoặc lỗi |
| qr-filled | QR | Ảnh thực lưu cục bộ, thay và xác nhận xóa |
| qr-full | QR / toàn màn hình | Ảnh cục bộ, Back về QR |
| shift | SETTINGS / Ca bán hàng | Ca hiện tại, thao tác bắt đầu/tạm dừng/kết thúc |
| match | ORDER_MATCH | VND nguyên, kết quả đơn/nhiều/rỗng từ lịch sử |
| bank-manage | BANKS | BankRegistry quyết định trạng thái. ACB đang DISABLED |
| diagnostics | DIAGNOSTICS | Trạng thái kiểm tra thực tế, quyền, listener, nguồn và giọng |
| support | SETTINGS / Trợ giúp | FAQ, SupportTopic định sẵn, trạng thái gửi và mã ticket trả về |

Route phụ gồm lịch sử theo mã ca, bộ lọc, xác nhận xóa/đăng xuất/kết ca, điều khoản/quyền riêng tư, xóa tài khoản, cài đặt quyền Android, chia sẻ CSV và phản hồi lỗi/đang xử lý.

Ảnh Before và kiểm tra hình ảnh 24 mẫu sáng/tối còn thiếu. Trình duyệt trong phiên không có cửa sổ khả dụng và ADB chưa liệt kê thiết bị.
