# Runbook vận hành

1. Đối chiếu SHA, digest artifact, project, origin và tài khoản dịch vụ với phiếu triển khai đã duyệt. Kiểm tra runtime và preflight trước khi đưa vào môi trường thử.
2. Trên standalone, kiểm `GET /health` để theo dõi tiến trình và `GET /ready` để kiểm tra Firebase. Một phản hồi `503` từ readiness cần ngừng đưa lưu lượng mới tới phiên bản đó trong khi kiểm IAM, project, kết nối và thời hạn.
3. Theo dõi 5xx, độ trễ và hàng đợi xóa qua log cấu trúc và dữ liệu tổng hợp. Đối chiếu sự cố theo request ID, route mẫu và status. Lọc token, nội dung thông báo, lịch sử giao dịch, dữ liệu tài khoản và dữ liệu thanh toán khỏi giám sát.
4. Lập lịch một lượt `npm run worker:deletions` ở standalone hoặc dùng lịch `processAccountDeletions` trong Functions. Theo dõi yêu cầu ở `PROCESSING`, thử lại theo cơ chế worker và xác minh `COMPLETED` chỉ được ghi sau khi dữ liệu và danh tính Auth đã được xử lý.
5. Với sự cố ảnh hưởng xác thực, RBAC, xóa hoặc quyền thuê bao, ghi thời điểm, SHA, phạm vi và kết quả probe. Giữ dấu vết audit và thực hiện [kế hoạch quay lui](BACKUP_AND_ROLLBACK.md).

Smoke test môi trường đã duyệt gồm readiness, CORS đúng origin, Google Sign-In bằng tài khoản thử, thao tác Admin theo vai trò và worker xóa dữ liệu tổng hợp.
