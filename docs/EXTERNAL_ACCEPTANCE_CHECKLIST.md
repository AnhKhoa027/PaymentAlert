# Checklist nghiệm thu môi trường thật · Pipeline #32

- [ ] SHA ứng viên qua build, test, E2E, dependency audit và review độc lập. Ghi riêng khoản thiếu từ Pipeline #31.
- [ ] **B01** Có mẫu thông báo được phép dùng, đã ẩn danh, package và chứng thư nguồn đã đối chiếu. Chỉ nâng trạng thái nguồn theo bằng chứng.
- [ ] **B02** Firebase OAuth đúng biến thể và signer, Google Sign-In trên thiết bị, backend HTTPS với readiness, CORS và Firestore đúng project. Chạy trial, đồng bộ quyền và Admin trên cùng tài khoản thử.
- [ ] **B03** Google Play sandbox, giá/gói, mua, khôi phục, hủy, Publisher API và RTDN bằng tài khoản tester được cấp phép.
- [ ] Xác nhận điều hướng bàn phím, trình đọc màn hình, Android ở 320dp/font 200%, xoay màn hình, System Back, tái tạo tiến trình và nối mạng lại.
- [ ] Kiểm tra worker xóa trên dữ liệu tổng hợp, audit, giám sát, rollback và diễn tập restore trong môi trường cô lập.
- [ ] Hồ sơ ký, checksums, điều kiện phát hành và phê duyệt được gắn cùng ứng viên.
