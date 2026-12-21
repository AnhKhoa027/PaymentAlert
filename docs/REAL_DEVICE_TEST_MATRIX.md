# REAL_DEVICE_TEST_MATRIX.md — Ma trận kiểm thử thiết bị thật

## Pipeline #12

AVD kiểm thử riêng chạy Android 16, API 36, Google Play system image, màn 1080 × 2400. Ảnh baseline lấy từ APK Pipeline #11 trong hồ sơ thử riêng. Các ảnh Pipeline #12 nằm trong `build/pipeline12/screenshots/`.

| Nhóm | Kịch bản | Phạm vi xác minh |
|---|---|---|
| Cài đặt | Cài sạch và mở Welcome có logo, hiện nút Google | Xác minh trên emulator |
| Google | Thiếu cấu hình báo lỗi trực tiếp ở Welcome | Xác minh trên emulator |
| Google | Chọn tài khoản, hủy, mất mạng, khôi phục, đổi tài khoản và đăng xuất thật | Chặn bởi Firebase/OAuth dev |
| Onboarding | Chọn Xem trước, ưu tiên màn đồng ý sau đăng nhập, quyết định tiếp tục theo bước đã lưu, consent theo UID | Emulator cho Xem trước, JVM cho quyết định route và consent |
| Quyền thông báo | Chưa được cấp và kết nối không áp dụng | Xác minh trên emulator |
| Quyền thông báo | Cấp, kết nối và thu hồi quyền qua giao diện Android | Xác minh quyền, kết nối và ngắt binding trên emulator bằng APK bàn giao. Dừng âm đang phát khi thu hồi được kiểm bằng test double. |
| Quyền thông báo | Restricted Settings trên OEM đã báo lỗi | Chưa tái hiện trên emulator, chưa thử điện thoại báo lỗi |
| TTS | Lỗi khởi tạo, kết nối engine và thiếu giọng tiếng Việt ngoại tuyến | Thấy các trạng thái trên emulator và kiểm thử phân loại bằng JVM |
| TTS | Phát giọng Việt ngoại tuyến, Bluetooth, dừng ngay và xóa hàng đợi | Dừng/hàng đợi xác minh bằng test double. Phát giọng và Bluetooth trên thiết bị thật chưa thử |
| Diagnostics | Tổng hợp, mục cần xử lý và hộp thoại hướng dẫn | Xác minh trên emulator với APK bàn giao, hỗ trợ bởi JVM test |
| Pro | Điều hướng màn Pro, hiển thị Google Play làm nền tảng xử lý thanh toán và ví dụ phương thức | Xác minh trên emulator với APK bàn giao |
| Play | Mua thử, pending, restore, giá và thời hạn thực | Chặn bởi Play Console/license tester |
| Giao diện | Welcome, Home, Settings, Giờ hoạt động, Diagnostics, Pro; chế độ tối và font 1,3× | Ảnh `final-*` ghi từ APK bàn giao. Chế độ tối và font 1,3× ghi từ checkpoint trước. TalkBack và themed icon chưa xác minh |
| Ngân hàng | Parser, nguồn thực và chữ ký ứng dụng | Chặn bởi mẫu đã ẩn danh và chữ ký nguồn được phép |

## Các mốc thiết bị trước Pipeline #12

> Trạng thái hiện tại: **CHƯA CHẠY** (môi trường hiện tại không có thiết bị Android thật hoặc emulator đang kết nối).

| Thiết bị / Hãng | Android API | Màn hình bật | Màn hình tắt | App nền / Recents kill | Loa Bluetooth | Mất mạng (offline TTL) | Thu hồi quyền NLS | Mẫu ngân hàng thật ẩn danh | Kết quả |
|---|---|---|---|---|---|---|---|---|---|
| Samsung | 12/13/14/15 | TODO | TODO | TODO | TODO | TODO | TODO | BLOCKED (B01) | CHƯA CHẠY |
| Xiaomi (HyperOS/MIUI) | 12/13/14 | TODO | TODO | TODO | TODO | TODO | TODO | BLOCKED (B01) | CHƯA CHẠY |
| OPPO (ColorOS) | 12/13/14 | TODO | TODO | TODO | TODO | TODO | TODO | BLOCKED (B01) | CHƯA CHẠY |
| Vivo (FuntouchOS) | 12/13/14 | TODO | TODO | TODO | TODO | TODO | TODO | BLOCKED (B01) | CHƯA CHẠY |
| Pixel / Emulator Play Store | 36 | TODO | TODO | TODO | TODO | TODO | TODO | BLOCKED (B01) | CHƯA CHẠY |
