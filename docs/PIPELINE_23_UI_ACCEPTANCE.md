# Nghiệm thu UI Pipeline #23

**PARTIALLY_COMPLETE_BLOCKED**

Worktree `aio/job-23` dựa trên `c76e29d`. Mã Compose được đối chiếu với markup và CSS cuối của bộ Emerald Studio V2. Đây là kiểm tra tĩnh. Bộ ảnh Before/After và ảnh tham chiếu render trong trình duyệt còn thiếu cho cả hai chế độ.

| ID | Bố cục hoặc trạng thái cần đối chiếu | Ảnh Before/After · sáng/tối | Kết luận |
|---|---|---|---|
| welcome | Logo PA, orb, tiêu đề, CTA Google | Chưa có | BLOCKED |
| trial | Quyền đã xác minh, ngày dùng thử, lỗi đồng bộ | Chưa có | BLOCKED |
| consent | Đồng ý ứng dụng, quyền Android và thu hồi | Chưa có | BLOCKED |
| banks | Nguồn thực từ registry, nguồn chưa xác minh khóa | Chưa có | BLOCKED |
| voice-setup | Trạng thái giọng Việt, mẫu nghe thử và tốc độ | Chưa có | BLOCKED |
| done | Checklist trạng thái đã kiểm tra | Chưa có | BLOCKED |
| home | Live pill, tổng và ca thực tế, công cụ và lịch sử | Chưa có | BLOCKED |
| home-offline | Lý do chưa sẵn sàng, dữ liệu cục bộ còn xem được | Chưa có | BLOCKED |
| history | Lọc, nhóm ngày, CSV, rỗng và xác nhận xóa | Chưa có | BLOCKED |
| stats | Tổng, chỉ số, biểu đồ theo ngày/ngân hàng | Chưa có | BLOCKED |
| settings | Tài khoản, Plus, bốn công cụ và nhóm hỗ trợ | Chưa có | BLOCKED |
| account | Danh tính, quyền, đồng bộ, đăng xuất và xóa | Chưa có | BLOCKED |
| plus | Quyền sử dụng, giá Play, khôi phục | Chưa có | BLOCKED |
| audio | Tốc độ, cao độ, giọng Việt và bản xem trước | Chưa có | BLOCKED |
| templates | Lựa chọn mẫu, nghe thử và lưu | Chưa có | BLOCKED |
| custom | Chèn thẻ, trình kiểm tra, xem trước và lưu | Chưa có | BLOCKED |
| qr | Khung bốn góc, chọn ảnh và lỗi | Chưa có | BLOCKED |
| qr-filled | Ảnh giữ tỷ lệ, xem, thay và xóa | Chưa có | BLOCKED |
| qr-full | QR trên nền trắng, Back về ảnh đã lưu | Chưa có | BLOCKED |
| shift | Thời lượng, tổng theo sessionId và kết ca | Chưa có | BLOCKED |
| match | Số tiền VND và kết quả so khớp | Chưa có | BLOCKED |
| bank-manage | Logo thật, trạng thái registry, không mở nguồn chưa xác minh | Chưa có | BLOCKED |
| diagnostics | Kết quả tra cứu, trạng thái chưa kiểm tra và lỗi | Chưa có | BLOCKED |
| support | FAQ, chủ đề định sẵn, trạng thái gửi và mã ticket | Chưa có | BLOCKED |

## Quyết định và sai khác đã ghi nhận

- Consent ứng dụng đứng trước trial và tách khỏi quyền Notification Access của Android.
- Danh sách ngân hàng hiện toàn bộ nguồn từ registry. ACB có logo nhưng ở trạng thái chưa hỗ trợ. Nguồn ngoài bộ ảnh dùng biểu tượng trung tính.
- Trợ giúp gửi chủ đề định sẵn qua API hiện có. Màn Welcome minh họa thông báo bằng chữ.
- Chia sẻ CSV từ Lịch sử và Cài đặt yêu cầu xác nhận vì tệp chứa toàn bộ lịch sử, gồm số tiền và mã tham chiếu được lưu.
- Chưa có bằng chứng độ khớp kích thước, màu và typography trên emulator. Đã có preview thành phần sáng/tối. Fixture riêng cho đủ 24 ID, ảnh 320/390/430 dp, chữ 1.0/1.3/2.0, TalkBack, xoay, IME, Back và restart vẫn cần kiểm tra.
- QA xác minh 24 ID và 5 logo ở mức tĩnh. Code Reviewer và Security Agent đã rà tĩnh, nêu các vấn đề về Back, tùy chọn giọng và xác nhận CSV. Mã đã xử lý các điểm này. Khoảng trống trực quan tiếp tục chặn duyệt. Tiền tố TTS đánh dấu lượt thử của mẫu tùy chỉnh là hành vi có sẵn được Security Agent ghi nhận.

## Môi trường

Android SDK 36 và JDK 21 cục bộ đã dùng được. Gradle 8.13 dừng ở plugin AGP 8.13.2. Cơ chế phê duyệt trả `approval request failed` cho yêu cầu mở quyền tải phụ thuộc và khởi động emulator hoặc trình duyệt render ảnh. ADB trả danh sách thiết bị rỗng.

[Ma trận route và nguồn dữ liệu](UI_SCREEN_MATRIX.md) · [Kết quả kiểm thử](TEST_RESULTS.md#pipeline-23--emerald-studio-v2)
