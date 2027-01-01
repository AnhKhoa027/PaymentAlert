# Sẵn sàng triển khai Payment Alert v1.0

Pipeline #31 chuẩn bị cấu hình và tiêu chí nghiệm thu. Trạng thái hiện tại ở [nghiệm thu #31](PIPELINE_31_ACCEPTANCE.md).

| Hạng mục | Hiện trạng trong source | Bằng chứng cần ở #32 |
| --- | --- | --- |
| Backend | Node 22, build `npm run build:prod`. Standalone và Functions dùng chung nghiệp vụ và Firestore. Dockerfile có image runtime chạy bằng user `node`. Compose chỉ dành cho Emulator. | Digest image hoặc artifact Functions, môi trường đã kiểm cấu hình, giới hạn mạng và probe qua HTTPS. |
| Firebase | Rules và indexes được khai báo trong `backend/firebase.json`. Admin SDK dùng danh tính máy chủ. | Project, khu vực, Rules và index ở trạng thái sẵn sàng. Xác nhận IAM và kiểm chứng yêu cầu trái quyền bằng tài khoản thử. |
| HTTPS và Web | Standalone nhận HTTP nội bộ sau TLS ingress. CORS so khớp origin theo allowlist. Admin và Landing tạo static build với Node từ 24.12.0. | TLS, DNS, CORS allowlist và Auth authorized domains khớp môi trường. Kiểm tra deep link, trang lỗi và HTTP 404 trên host thật. |
| Vận hành | `/health` báo trạng thái tiến trình. `/ready` kiểm hạ tầng Firebase có thời hạn. Worker xóa độc lập với máy chủ HTTP. | Probe, lịch chạy worker, cảnh báo, nhật ký đã lọc và diễn tập backup/rollback. |
| Thanh toán | Functions adapter có RTDN và Play verifier. B03 đang mở. | Google Play sandbox, Publisher API và quyền RTDN được nghiệm thu trước khi phát hành. |

Các lựa chọn hạ tầng đã khảo sát nằm trong [hướng dẫn hosting](HOSTING_DEPLOYMENT_GUIDE.md) và [mô hình Dev LAN](PIPELINE_21_DEV_LAN.md). Chọn bề mặt triển khai theo môi trường thử và vai trò hạ tầng đã được duyệt.

- [Cấu hình môi trường](ENVIRONMENT_CONFIGURATION.md)
- [Firebase](FIREBASE_SETUP_CHECKLIST.md)
- [Vận hành](OPERATIONS_RUNBOOK.md)
- [Sao lưu và quay lui](BACKUP_AND_ROLLBACK.md)
- [Nghiệm thu bên ngoài](EXTERNAL_ACCEPTANCE_CHECKLIST.md)
