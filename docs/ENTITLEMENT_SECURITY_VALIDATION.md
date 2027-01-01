# Rà soát mã và bảo mật Pipeline #28

Code Review và Security Review độc lập đã đọc patch backend và luồng cache, Billing, Rules và RBAC hiện có. Phát hiện được ghi theo phạm vi đã rà soát.

| Phần kiểm tra | Phát hiện và xử lý |
| --- | --- |
| Thu hồi và cạnh tranh ghi | High. RTDN thu hồi đến muộn có thể bị bỏ và Verify có thể ghi lại token thu hồi. Thêm trạng thái cuối trong transaction và hai watermark. Fixture kiểm đến muộn, đọc chồng nhau, giao lặp và token khác vẫn hợp lệ. |
| Xác nhận giao dịch Play | High. Verifier gọi xác nhận trước khi kiểm tra token liên kết trong Firestore. Tách đọc và xác nhận. Verify và RTDN chỉ xác nhận khi bản ghi đã lưu còn thuộc cùng UID và hợp lệ. RTDN thử lại bước xác nhận nếu lần trước thất bại. |
| Lỗi RTDN | Lỗi upstream có thể chứa ngữ cảnh nhạy cảm. Adapter phát lỗi cố định để kích hoạt retry. Play 401, 403, 429 và 5xx được xem là lỗi dịch vụ có thể thử lại. |
| Phiên Billing | Gắn thao tác mua/khôi phục với UID và thế hệ phiên. Lọc giao dịch bằng định danh tài khoản Play và kiểm lại phiên ở coordinator. Callback chờ thanh toán cần được nghiệm thu trên Billing test double hoặc sandbox. |
| Cache và Firestore Rules | Giữ fence theo UID, phiên, revision và 401/403. Rules chặn ghi đặc quyền từ client. Token thô không nằm trong tài liệu purchase hay phản hồi Admin. |
| Quyền Admin và môi trường | Giữ allowlist UID tổng hợp và `super_admin`. Verifier double được truyền từ test Emulator. Google Play ngoài phạm vi B03 chưa được nghiệm thu. |
| Lịch sử quyền | Revision được ghi cùng transaction với entitlement và purchase. API chiếu năm trường an toàn và trả tối đa 10 mốc. Rules mặc định chặn client và worker xóa tài khoản dọn tài liệu con. Ca rollback đối chiếu dữ liệu sau lỗi ghi lịch sử. |

Review mã kiểm lại phân luồng callback theo token, UID, sản phẩm và thế hệ phiên. Response Verify đọc lại lease sau xác nhận Play để lấy trạng thái mới nhất. Security Review xác nhận các phát hiện High về thu hồi và xác nhận Play đã được xử lý trên mã. Chưa ghi nhận Critical trong các luồng đã đọc. Phần còn thiếu được theo dõi trong [kết quả test](TEST_RESULTS.md).
