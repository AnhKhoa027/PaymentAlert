# Checklist nghiệm thu PaymentAlert Alpha

Dùng bản APK ghi trong [kết quả kiểm thử](TEST_RESULTS.md), dự án Firebase dev hoặc demo riêng và dữ liệu tổng hợp có nhãn. Các ô trống là tiêu chí nghiệm thu còn mở hoặc cần lặp lại ở môi trường đích.

## Android

- [x] Cài APK vào AVD API 36 sạch. Mở onboarding, Trang chủ, Giao dịch, Thống kê, Cài đặt, Ngân hàng, Đối soát, Thuê bao, Chẩn đoán và QR. Thử nút Back của app và hệ thống.
- [x] Kiểm giao diện sáng/tối, điều hướng chính ở màn 720×1280 và font 200%, và bàn phím số ở Đối soát.
- [ ] Đọc nhãn và kiểm thứ tự tiêu điểm với TalkBack. Thử bàn phím chữ ở Cài đặt và lặp cỡ chữ lớn trên các màn phụ.
- [ ] Tắt đồng ý và thử quyền đọc. Kiểm trạng thái từ chối. Dùng mẫu thử có nhãn tiếng Việt, kiểm lịch sử và thống kê không tăng. Lặp với thiết bị thiếu giọng ngoại tuyến và có giọng ngoại tuyến.
- [ ] Bắt đầu/kết thúc ca bán hàng, bật/tắt riêng tư và kiểm số tiền được che ở Trang chủ, Giao dịch, Thống kê và kết quả Đối soát. Thử số tiền trống, chữ, số âm, quá giới hạn `Long` và trường hợp không khớp.
- [x] Chọn ảnh thử tổng hợp, mở lại màn QR để kiểm ảnh đã lưu, rồi xóa.
- [ ] Đóng/mở app để kiểm ảnh sau khi khởi động lại. Thử ảnh quá lớn, thao tác hủy bộ chọn và ảnh không hợp lệ. Dùng thiết bị thứ hai để đọc mã tổng hợp.
- [ ] Dùng fixture JVM cho thông báo tiền vào, tiền ra, OTP, quảng cáo, số dư, nguồn sai, thông báo trùng và hai thông báo khác nhau cùng số tiền. Chỉ chạy nghiệm thu listener với nguồn ngân hàng đã xác minh. Kiểm Room sau khởi động lại, loa và chế độ ngoại tuyến trên thiết bị.

## Firebase và thuê bao

- [ ] Đăng nhập bằng hai tài khoản tổng hợp. Kích hoạt trial một lần, thử lặp và khi hết hạn. Mất mạng trong hạn cache, quá hạn cache, sau HTTP 401/403 và khi đổi tài khoản.
- [ ] Gửi ticket từ Android, mở bằng `support_admin`, đổi trạng thái và kiểm audit. Thử thao tác với vai trò không có quyền và token hết hạn. Chỉ dùng nội dung hỗ trợ tổng hợp.
- [ ] Xác thực lại và gửi yêu cầu xóa. Kiểm khóa thao tác từ lúc tiếp nhận. Dùng Scheduler dev hoặc gọi worker trong test có kiểm soát. Xác minh Auth, hồ sơ, trial, quyền, purchase và ticket đã xóa, và tài khoản tổng hợp còn lại được giữ. Tái thử sau lỗi tạm thời.
- [ ] Với Play Billing Lab và license tester, kiểm chờ xác nhận, gia hạn, grace period, on hold, hủy, hết hạn, thu hồi, đổi gói, khôi phục và RTDN đến muộn.

## Web

- [ ] Trong từng thư mục web chạy `npm.cmd ci --no-audit --no-fund`, `npm.cmd run build` và `npm.cmd test`. Preview bằng `npm.cmd run dev -- --host 127.0.0.1`; cấu hình Admin trỏ về Functions dev.
- [ ] Desktop 1440×900 và mobile 390×844. Kiểm không cuộn ngang, tương phản, tab và focus, điều hướng pháp lý, trạng thái rỗng, chờ, lỗi và thử lại khi mất mạng. Chụp ảnh mỗi nhóm màn hình.
- [ ] Admin đăng nhập lần lượt theo bốn vai trò. Kiểm tab hợp lệ, trả 401 khi hết phiên, chặn 403 trên tài nguyên ngoài quyền và kiểm dữ liệu phiên cũ không xuất hiện sau khi đổi tài khoản.
