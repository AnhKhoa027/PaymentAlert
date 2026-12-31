# Notification Engine · Pipeline #27

Baseline `05335dc` trùng cây `fe0997b` của #26. So với merge Counter Motion #24 tại `19b0560`, baseline có cấu hình Dev LAN, nhận ngày bắt đầu trial từ server và các test backend tương ứng. `origin/main` lưu tại `282099c`, chậm 36 commit. Hồ sơ AI Office nhắc đến hai checkpoint #25 `29c4552` và `a68024b`, kho Git không có object tương ứng để đối chiếu diff. Lượt đọc PR #20 và main từ xa bị sandbox chặn, yêu cầu mở quyền trả `approval request failed`.

| Luồng | Phạm vi thay đổi và bằng chứng |
| --- | --- |
| Xác minh nguồn | Registry xác minh từng cặp package–signer, từ chối cấu hình trùng và nguồn chưa xác minh. Android đọc signer hiện tại duy nhất, từ chối hồ sơ Android khác và kiểm tra lại quyền trước khi mở nội dung. |
| Parser | Giới hạn độ dài, bỏ phần văn bản lặp nguyên văn, kiểm tra dấu âm Unicode, đơn vị và nhãn gắn với số tiền. Fixture phân biệt khoản nhận với số dư và hạn mức, dùng `Long`. Lượt AVD phát hiện biểu thức `\G` với offset khớp trên JDK nhưng bỏ hậu tố VND trên Android. Dùng `matchAt` để kiểm hậu tố tại đúng offset trên hai runtime. |
| Chống trùng | Dùng khóa tham chiếu chuẩn hóa theo ngân hàng, hoặc khóa thông báo ổn định nếu hợp đồng nguồn xác nhận khóa đó nhận diện duy nhất một giao dịch. Room kiểm tra mọi khóa và bổ sung alias tương thích trong cùng transaction theo UID. |
| Lịch sử và ca | Room v2 giữ bản ghi v1 với UID rỗng vì schema cũ thiếu thông tin sở hữu. Lịch sử cũ không xuất hiện trong tài khoản. Truy vấn, CSV, xóa và gán ca giới hạn theo UID. Ca đã kết thúc không thể mở lại qua thao tác tạm dừng/tiếp tục. |
| TTS | Giữ cơ chế hủy và bỏ callback cũ từ #11. Lượt đọc tiền kiểm lại tài khoản, quyền, thuê bao, cài đặt và signer của nguồn. Tắt nguồn hoặc Android báo thay đổi package sẽ hủy lượt đang đọc và hàng đợi. |
| Motion | Phát tín hiệu chỉ sau khi ghi thành công và kiểm lại quyền. Collector gắn theo thế hệ đăng nhập, tuần tự hóa sự kiện tại Home và hủy theo route/lifecycle. Giữ thông số animation #24. |
| Đối soát và thống kê | Luồng hiện có đọc dữ liệu đã lưu theo UID. Khoản cùng số tiền vẫn là các giao dịch riêng, nhóm theo múi giờ Việt Nam. Kết quả nhận diện không xác nhận quyết toán từ ngân hàng. |

## Rà soát bảo mật

- Kiểm tra toàn bộ đường đọc dữ liệu qua callback `NotificationText`, nơi ghi Room và nơi tạo câu TTS. Luồng mới chỉ chuyển số tiền và tên hiển thị vào mẫu đã kiểm, không ghi log thông báo gốc. Mẫu và signer tổng hợp nằm trong test.
- Các truy vấn lọc/xóa UID dùng tham số Room. Migration thêm cột và index, giữ bản ghi cũ. Kiểm thử instrumentation dùng DB tổng hợp riêng, gồm kiểm tra migration 1→2, rollback khi mất quyền, cạnh tranh và tách UID.
- Review mã và bảo mật độc lập ghi nhận khoảng trống khi thông báo đổi định danh, tài khoản dùng chung trạng thái tạm dừng, thông báo do ứng dụng đại diện đăng và collector giữ thế hệ đăng nhập cũ. Đã bổ sung alias trong Room, từ chối danh tính giao dịch mơ hồ, tách trạng thái tạm dừng theo UID, kiểm tra package đăng thật trên Android 29+ và gắn collector với thế hệ đăng nhập. Sự kiện Motion đã ghi cũng không phụ thuộc sự hiện diện của giọng Việt. Xem kết quả chạy ở [TEST_RESULTS.md](TEST_RESULTS.md).
- Khi thử từng nguồn thật, kiểm tra trường hợp ứng dụng ngân hàng thay đổi trong lúc Home đang mở. Home dùng trạng thái chẩn đoán lần kiểm tra gần nhất để bật Motion.
