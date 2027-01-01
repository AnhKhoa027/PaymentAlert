# Review mã · Pipeline #29

Code Reviewer độc lập rà diff Backend, Admin Web và Landing Web. Security Reviewer độc lập rà token, RBAC, Rules, CORS, lọc dữ liệu và luồng xóa. Bản ghi SHA và xác nhận rà lại nằm cạnh patch bàn giao.

| Điểm phát hiện | Xử lý |
| --- | --- |
| Hợp đồng DTO ticket cũ trả enum và timestamp chưa kiểm tra | Chỉ trả trạng thái cho phép, thời điểm hợp lệ và nhãn chủ đề. Chi tiết dùng ID từ tuyến API. |
| API hệ thống trả cờ cấu hình chưa lọc | Chọn các cờ boolean có trong hợp đồng. API công khai trả các trường cần dùng. |
| Tra email trong URL | Đổi thành POST có quyền và email trong body. |
| Parser đã xác minh có thể đổi phiên bản trong khi giữ VERIFIED | Chặn tại transaction của store và giữ B01. |
| Chi tiết thiếu ngày bắt đầu quyền | Dùng thời điểm trạng thái thuê bao và ngày bắt đầu trial từ dữ liệu hiện hữu. |
| Lọc trạng thái khi đã tra mã ticket | Vô hiệu bộ lọc trong kết quả theo mã. |
| Dashboard đọc toàn bộ nội dung tài khoản, support và yêu cầu xóa | Dùng tổng hợp Firestore cho các bộ đếm này. Dùng phép chiếu trường cho thử hạn theo giờ server. |

[Kết quả kiểm thử](TEST_RESULTS.md) · [Review bảo mật](WEB_SECURITY_VALIDATION.md)
