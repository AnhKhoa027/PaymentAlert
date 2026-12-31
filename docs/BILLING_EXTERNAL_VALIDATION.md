# B03 · EXTERNAL_VALIDATION_REQUIRED

Checklist này dành cho lượt nghiệm thu được chủ dự án phê duyệt. Pipeline #28 dùng dữ liệu tổng hợp và Emulator.

- [ ] Xác nhận package và fingerprint của bản sandbox khớp cấu hình Play và backend. Dùng license tester cùng phương thức thanh toán thử nghiệm của Play.
- [ ] Xác nhận product ID, base plan tháng/năm và offer đã bật. So giá định dạng, đơn vị tiền tệ và trạng thái chưa khả dụng với Play.
- [ ] Xác nhận runtime identity có quyền tối thiểu với Android Publisher API và trigger RTDN. Kiểm tra package sai, product sai, token sai hoặc token thuộc UID khác.
- [ ] Kiểm mua sandbox ở trạng thái chờ, thành công, bị hủy và lỗi kết nối. Kiểm xác nhận giao dịch chỉ sau khi quyền đã được ghi.
- [ ] Kiểm khôi phục khi tạo lại phiên hoặc đổi thiết bị, thuê bao hết hạn và khi đăng nhập UID khác.
- [ ] Kiểm RTDN gia hạn, hủy, grace period, account hold, phục hồi, hết hạn và thu hồi. Thử giao trùng, lệch thứ tự và lỗi tạm thời.
- [ ] Kiểm đồng bộ sau mất mạng, hết cache và dừng TTS. Xác nhận lịch sử cục bộ vẫn truy cập được theo UID.
- [ ] Lưu kết quả theo build SHA, tài khoản fixture, trạng thái và mốc server đã ẩn danh.

[Play Billing Lab và license tester](https://developer.android.com/google/play/billing/test) · [Vòng đời thuê bao Google Play](https://developer.android.com/google/play/billing/lifecycle/subscriptions)
