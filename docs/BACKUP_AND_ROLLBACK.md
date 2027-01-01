# Kế hoạch sao lưu và quay lui

- Lưu SHA Git, digest image, bundle Web, APK signer, phiên bản tương ứng của Rules/indexes và cấu hình đã duyệt. Ghi dự án đích, người phê duyệt, và URI kho sao lưu do môi trường thật cấp.
- Chốt RPO, RTO, thời hạn lưu và IAM truy cập vào bản sao Firestore với người vận hành #32. Ghi rõ Firestore và Firebase Auth có quy trình sao lưu riêng. Lịch sử giao dịch Android vẫn ở thiết bị theo chính sách sản phẩm.
- Diễn tập restore vào môi trường cô lập với dữ liệu tổng hợp. Kiểm tra quan hệ UID, hạn trial, revision entitlement, audit và yêu cầu xóa. Nếu khôi phục dữ liệu trước thời điểm xóa, phải đối chiếu và thực hiện lại các yêu cầu xóa hợp lệ trước khi mở lưu lượng.
- Khi rollback, chặn tuyến phiên bản lỗi, chọn artifact theo digest, khôi phục cấu hình và Rules tương thích đã duyệt, chờ index sẵn sàng rồi chạy lại readiness và smoke test. Giữ log audit nguyên vẹn.
- Ưu tiên quay lui dịch vụ bằng artifact. Chỉ restore dữ liệu sau khi đánh giá tác động, bảo toàn các ghi mới và có phê duyệt riêng. Ghi thời gian diễn tập và thời gian phục hồi thực tế.
