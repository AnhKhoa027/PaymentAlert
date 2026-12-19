# COST_ESTIMATION.md — Ước tính chi phí vận hành (Tham khảo)

> Lưu ý: Đây là ước tính kỹ thuật, không phải báo giá chính thức. Cần phê duyệt của chủ dự án trước khi bật gói trả phí (Firebase Blaze).

- **Xử lý thông báo & đọc TTS**: 0 VND/giao dịch (100% cục bộ trên thiết bị, không gọi API AI/LLM).
- **Phát triển & kiểm thử**: 0 VND (Firebase Emulator Suite + unit tests + Google Play license tester).
- **Cloud Functions (Blaze)**: Chỉ gọi khi đăng nhập, kích hoạt trial, xác minh mua, nhận RTDN, lấy config, gửi hỗ trợ hoặc xóa tài khoản. Ở quy mô nhỏ (< 5.000 người dùng hoạt động), phần lớn nằm trong ngưỡng miễn phí của Firebase/GCP; vượt ngưỡng sẽ tính theo lượt gọi thực tế.
- **Firestore**: Số lượt đọc/ghi thấp vì không lưu lịch sử giao dịch ngân hàng trên cloud.
- **Hosting (Admin/Landing)**: Tương thích gói miễn phí Firebase Hosting / static hosting ở giai đoạn đầu.
- **Google Play Console**: Phí đăng ký nhà phát triển Google Play một lần (chủ sở hữu tự thực hiện).
