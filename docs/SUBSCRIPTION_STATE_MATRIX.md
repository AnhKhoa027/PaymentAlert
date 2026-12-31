# Ma trận trạng thái và vòng đời entitlement

## Trạng thái

| Trạng thái API | Điều kiện sử dụng thông báo và TTS |
| --- | --- |
| `TRIAL_ELIGIBLE` | Chờ backend cấp trial |
| `TRIAL_ACTIVE` | Cho phép trước mốc hết hạn server nếu các điều kiện Android đều đạt |
| `TRIAL_EXPIRED` | Dừng |
| `SUBSCRIPTION_PENDING` | Chờ Play xác minh hoàn tất |
| `SUBSCRIPTION_ACTIVE` | Cho phép trước mốc hết hạn server |
| `SUBSCRIPTION_GRACE_PERIOD` | Cho phép trước mốc hết hạn đã xác minh |
| `SUBSCRIPTION_CANCELED` | Cho phép đến sát mốc hết hạn đã trả phí |
| `SUBSCRIPTION_ON_HOLD` | Dừng |
| `SUBSCRIPTION_EXPIRED` | Dừng |
| `SUBSCRIPTION_REVOKED` | Dừng quyền từ token đã thu hồi |
| `ENTITLEMENT_UNKNOWN` | Dừng |

Cache ngoại tuyến cũng phải đúng UID, phiên, revision, lần khởi động và tuổi tối đa do server cho phép. Quyền dừng ngay tại mốc hết hạn. Lịch sử hợp lệ của UID vẫn đọc từ Room.

## Vòng đời

| Thao tác hoặc sự kiện | Kết quả |
| --- | --- |
| Đăng nhập đủ điều kiện | Tạo trial một lần theo UID. Đăng nhập lại lấy mốc cũ |
| Verify hoặc Restore | Play xác minh và lease được trả theo tài khoản hiện tại. Token của UID khác trả 409 |
| PURCHASED, RENEWED, RECOVERED | Đọc Play và áp dụng trạng thái xác minh. Khoảng hiệu lực lấy từ Play |
| CANCELED, ON_HOLD, IN_GRACE_PERIOD, EXPIRED | Đọc Play và áp dụng trạng thái xác minh |
| REVOKED | Đọc Play. Khi xác nhận kết thúc của token, backend ghi dấu thu hồi cuối cùng |
| Trùng RTDN hoặc đến muộn | So thứ tự trong giao dịch. Thu hồi đã xác minh ghi terminal cho đúng token và giữ watermark lớn nhất |
| Verify sau REVOKED | Token cũ giữ trạng thái cuối. Token độc lập đủ điều kiện vẫn có thể cấp quyền |
| 401, 403 hoặc đổi phiên | Cache đang giữ bị chặn theo chính sách và tác vụ đọc cũ bị hủy |
