# Nghiệm thu ngoài · Pipeline #27

Trạng thái `EXTERNAL_VALIDATION_REQUIRED` cho các hạng mục dưới đây. Checklist dành cho lượt nghiệm thu được cấp quyền.

| Hạng mục | Cách kiểm tra và ghi nhận |
| --- | --- |
| B01 · từng ngân hàng | Xác minh package và chứng thư hiện tại từ nguồn được phép. Dùng thông báo mẫu đã ẩn danh và được cho phép. Kiểm tra phiên bản Android và ứng dụng ngân hàng, số tiền VND, bản cập nhật cùng giao dịch và hai giao dịch bằng tiền liên tiếp. [Ma trận](BANK_VERIFICATION_MATRIX.md) |
| Thiết bị Android thật | Ghi phiên bản Android, model, SHA-256 APK và kết quả từng bước. Kiểm tra cấp/thu hồi quyền theo UI Android, tiến trình nền, khởi động lại, đổi tài khoản, cập nhật APK cùng chứng thư và khôi phục ca bán. |
| TTS tiếng Việt ngoại tuyến | Chọn giọng tiếng Việt đã cài, thử tốc độ và cao độ. Kiểm tra hủy câu đang phát khi thu hồi quyền, consent, thuê bao, đổi phiên, tắt nguồn hoặc tạm dừng. Kiểm tra âm thanh khi mất mạng và khi chưa có dữ liệu giọng. |
| Counter Motion | Chỉ giao dịch đã ghi kích hoạt logo và highlight đúng hàng. Thử hai giao dịch liên tiếp, chuyển tab, đưa app xuống nền rồi mở lại, bật giảm chuyển động. |
| B02 · Firebase development | Tiếp tục hồ sơ #26 khi có hạ tầng được cấp phép. Kiểm Google Sign-In và quyền thuê bao trên điện thoại, HTTPS LAN/Caddy, ADC/IAM, Firestore dev và Admin Web. Ghi riêng bằng chứng B02. |
| Google Play Billing | Dùng tài khoản license tester và cấu hình sandbox được cấp phép để xác minh gói, trạng thái mua và thời hạn. |

Khi kiểm tra nâng cấp, dùng bản sao môi trường thử đã được cấp phép trước khi cài v2. Nếu cần quay về v1, ghi nhận dữ liệu thử phát sinh sau nâng cấp rồi khôi phục bản sao v1.
