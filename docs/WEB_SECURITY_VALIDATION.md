# Kiểm tra bảo mật Web · Pipeline #29

| Ranh giới | Bảo vệ trong mã và test |
| --- | --- |
| Xác thực | SDK Firebase với Google popup. Backend xác minh ID token và thu hồi. Mỗi API Admin đối chiếu vai trò trong token với vai trò hiện tại khi token mang quyền Admin. |
| Phân quyền | Role gate trước truy vấn. API quản trị không nhận UID thay thế cho thao tác tự yêu cầu xóa. Tra email dùng POST body, logger chỉ ghi đường dẫn theo mẫu. |
| Truy cập Web | CORS theo danh sách origin, POST qua trình duyệt chỉ mở tại tuyến tra email và yêu cầu tự xóa. Chặn chuyển hướng cho yêu cầu kèm Bearer. |
| Ticket và audit | Chủ đề, phiên bản hiển thị, mã lý do, mục tiêu, trạng thái và timestamp qua DTO allowlist. Transaction ghi cả thay đổi và audit. |
| Ngân hàng | Backend chặn chuyển sang `VERIFIED` và chặn mở lại nguồn đã tạm ngừng hoặc bị tắt. Quyền xác minh danh tính nguồn theo B01. |
| Quyền dữ liệu | Giữ Firestore Rules hiện có. Web sử dụng API để đọc dữ liệu quản trị. Audit chỉ thêm bản ghi phía máy chủ. |
| Xóa tài khoản | Xác thực lại, UID gắn với token, yêu cầu idempotent. Lỗi worker có timestamp an toàn. Worker giữ dấu chặn theo UID theo thiết kế hiện hành. |

Review độc lập đã rà quyền, DTO, API và phía Web trên cây triển khai. Các phát hiện về dữ liệu legacy, cờ cấu hình, email trong query, giới hạn phiên bản nguồn đã xác minh và lọc theo mã ticket đã được đưa vào bản sửa. Kết quả kiểm thử và trạng thái bàn giao nằm trong [TEST_RESULTS.md](TEST_RESULTS.md).
