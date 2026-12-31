# Kiến trúc thuê bao Payment Alert

Backend xác minh Firebase ID token trước khi đọc hoặc thay đổi quyền theo UID. Android sử dụng snapshot quyền có UID, revision, giờ server và thời hạn do backend trả về. Nội dung thông báo, giao dịch và hàng đợi đọc ở trên thiết bị.

## Trial và Google Play

- `PUT /v1/account` với `autoTrial` cấp trial khi UID chưa có bản ghi trial hoặc entitlement. `POST /v1/trial/activate` áp dụng cùng điều kiện và trả lại bản ghi đã cấp nếu có. Firestore ghi trial cùng entitlement trong một giao dịch. Thời hạn là 604800000 ms kể từ thời điểm server cấp.
- Mua và khôi phục dùng `POST /v1/purchases/verify`. Backend kiểm package, product allowlist, chủ tài khoản Play và quyền sở hữu token hiện tại và token liên kết. Backend chỉ lưu hash token. Play xác nhận giao dịch sau khi backend đã ghi purchase hợp lệ và quyền tương ứng. Lỗi xác nhận tạm thời được thử lại.
- Pub/Sub qua Cloud Functions kích hoạt một lần đọc `subscriptionsv2.get`. Token chưa liên kết UID được xử lý qua Verify/Restore. Bản ghi purchase giữ hai mốc riêng cho thứ tự RTDN và thứ tự đọc Play. Backend xử lý thu hồi đã xác minh như trạng thái cuối của token và giữ quyền từ token độc lập còn hợp lệ.
- Standalone Emulator nhận verifier truyền vào từ test. Cloud Functions chỉ mở Play khi có allowlist sản phẩm và chạy ngoài Functions Emulator.

## Android và Admin Web

Android giữ nguyên kiểm tra UID, phiên, đồng hồ monotonic, lần khởi động và thời điểm hết hạn trong cache. Lỗi 401/403 khóa quyền đang giữ. Notification Listener kiểm quyền trước khi đọc nội dung. Khi mất quyền, hàng đợi TTS bị hủy và callback cũ bị loại.

Billing chỉ gửi giao dịch thuộc tài khoản Play đã gắn khi mở luồng hoặc bắt đầu khôi phục. Android áp dụng snapshot Verify qua cùng bộ kiểm phiên và revision với đồng bộ tài khoản. Plus giữ bố cục Counter Motion Final và hiển thị giá từ Play.

Admin Web dùng API danh sách UID tổng hợp đã được cấp phép trên Emulator. `super_admin` có thể xem trạng thái, trial, nguồn, thời điểm cập nhật và 10 revision gần nhất. Backend ghi revision mới vào `entitlements/{uid}/changes/{revision}` cùng transaction với lease. Rules mặc định chặn đọc ghi trực tiếp. Worker xóa tài khoản cũng xóa lịch sử này. Lịch sử bắt đầu từ các lần cập nhật có thật kể từ Pipeline #28. Tab audit hiện có ghi nhận thao tác quản trị được định nghĩa.

Khi rollback API xuống bản trước #28, giữ worker xóa tài khoản từ #28 để xử lý các revision đã ghi.

[Ma trận trạng thái và vòng đời](SUBSCRIPTION_STATE_MATRIX.md) · [Nghiệm thu B03](BILLING_EXTERNAL_VALIDATION.md)
