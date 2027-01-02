# Payment Alert v1.0 · Nghiệm thu tích hợp bên ngoài

## Pipeline #34

- Đã xác minh JSON Debug tại `D:\PaymentAlert-Config\debug\google-services.json`, Android/Web OAuth, signer #32 và preflight điện thoại Debug. Xem [kết quả build và kiểm thử #34](TEST_RESULTS.md#pipeline-34).
- Google Sign-In, Firebase Authentication, Backend xác minh ID token và Firestore ghi tài khoản có gate riêng. Cần thiết bị và tài khoản thử được duyệt để kiểm phiên Google/Firebase. Hai gate API và Firestore cần thêm URL HTTPS, runtime IAM, CORS, health/readiness và Rules/indexes đã triển khai.
- B01–B03 còn mở. E2E B cần ba mốc UTC của cùng revision, xác nhận âm thanh TTS thực tế dừng, hàng đợi rỗng và callback cũ bị bỏ. [Checklist nghiệm thu](OWNER_ACTION_CHECKLIST.md)

## Hồ sơ lịch sử #33

## B02 · Firebase Debug và Backend HTTPS

- #20 ghi nhận Firebase-only Debug đạt preflight và tích hợp OAuth trong APK. Đã rà hữu hạn worktree #20, #24, #26–#28, #30–#32, bản chính trên D và kho bàn giao. Chỉ thấy `D:/PaymentAlert/android/app/google-services.json` của `paymentalert-dfcad` với client `vn.paymentalert.app` và một Android OAuth, một Web OAuth. Thiếu client `vn.paymentalert.app.debug` và chưa xác minh được Android OAuth hoặc resource `default_web_client_id` của biến thể Debug. Preflight fail-closed được kế thừa từ #32. Điều kiện build Firebase-only chưa đạt.
- Hai APK #32 cùng signer SHA-1 `c0aa86339c9a716c8a601da36c4003821ec7436e`, SHA-256 `718cc8aa42b2834a1364e2e6bebbc10967081c6dc2d0dc0086c2c82eb60e7c16`. Khi nhận cấu hình được cấp quyền, đối chiếu với signer dự kiến, Android OAuth, SHA-1/SHA-256 trên Firebase Console và Web OAuth. Kiểm thêm chữ ký APK Firebase-only sau build nếu preflight đạt.
- Phương án dùng Node standalone sau TLS ingress trên host thử đã được cấp quyền. Runbook Dev LAN dùng Caddy sẵn có và CA tin cậy trên thiết bị. Cloud Functions adapter là phương án nếu môi trường thử đã có sẵn. Chờ xác nhận host, URL, DNS/TLS, người vận hành và bề mặt triển khai. [Dev LAN](PIPELINE_21_DEV_LAN.md) · [Hosting](HOSTING_DEPLOYMENT_GUIDE.md)

| Hạng mục | Có sẵn trong repo | Bằng chứng cần trên host được duyệt |
| --- | --- | --- |
| Runtime và project | `PAYMENTALERT_ENV=development`, `FIREBASE_PROJECT_ID`, HTTPS API URL, giới hạn body/request và trust proxy cấu hình được. | Xác nhận project/khu vực, artifact digest, cấu hình ingress và biến Emulator vắng mặt. |
| Health và readiness | `/health` kiểm tiến trình, `/ready` kiểm hạ tầng Firebase và trả 503 khi probe thất bại. | Kiểm HTTP qua TLS, 200 khi sẵn sàng, 503 khi hạ tầng không sẵn sàng bằng lỗi được kiểm soát, kèm probe/timeout. |
| IAM và bí mật | Admin SDK dùng ADC hoặc workload identity của môi trường. Rules và indexes có phiên bản trong repo. | Xác nhận runtime và quyền tối thiểu. Dùng hai tài khoản tổng hợp để kiểm client bị từ chối ghi collection đặc quyền và admin sai vai trò bị chặn. |
| HTTPS và CORS | Standalone nhận HTTP nội bộ sau ingress. Allowlist CORS theo origin. | Host/Web origin chính xác và Auth authorized domains. Kiểm preflight cho origin hợp lệ, từ chối origin khác, Google Sign-In, đúng UID/project, trial/quyền và trang HTTP 404. |
| Logging và vận hành | Safe logger, audit nối tiếp, worker xóa riêng, runbook backup và rollback. | Ghi log theo request, không ghi dữ liệu nhạy cảm. Kiểm ticket, audit, lịch worker xóa, giám sát, quay lui artifact và thử restore trên môi trường cô lập sau phê duyệt. |

Không có lượt chạy trên Firebase/HTTPS thật trong #33. [Cấu hình môi trường](ENVIRONMENT_CONFIGURATION.md) · [Sẵn sàng triển khai](DEPLOYMENT_READINESS.md) · [Sao lưu và quay lui](BACKUP_AND_ROLLBACK.md)

## B01 · Nguồn ngân hàng

| Nguồn | Trạng thái | Package, chứng thư và tập mẫu |
| --- | --- | --- |
| MB Bank, Vietcombank, Techcombank, BIDV, VietinBank | `EXPERIMENTAL` | Thiếu package và signer SHA-256 đã xác minh cho từng nguồn. Adapter `0.1.0-exp` dùng fixture tổng hợp. Thiếu mẫu thật đã ẩn danh được phép dùng. |
| Agribank, ACB, TPBank, VPBank, Sacombank, VIB, HDBank | `DISABLED` | Chưa có package, chứng thư hay adapter được xác nhận. Mỗi nguồn cần hồ sơ xác minh riêng nếu đưa vào nghiệm thu. |

Nghiệm thu từng nguồn với phiên bản app, package và signer đã xác minh. Mẫu nhận tiền cần đúng số tiền VND, định dạng và tham chiếu, có ca chống trùng và tái kết nối. Kiểm consent, thuê bao và các ca từ chối OTP/quảng cáo/tiền ra/số dư/ngoại tệ/mơ hồ. B01 giữ mở. Thông báo chỉ là tín hiệu nhắc giao dịch, không phải bằng chứng thanh toán chắc chắn. [Ma trận nguồn](BANK_VERIFICATION_MATRIX.md)

## B03 · Billing sandbox

#32 kiểm thu hồi và đồng bộ quyền bằng Play test double cùng Firestore Emulator. B03 vẫn cần package/signer đúng Play track, license tester, product/base plan/offer đã duyệt và quyền tối thiểu Publisher API/RTDN. Sau B02, kiểm giá, trạng thái chờ/thành công/thất bại, acknowledge sau khi lưu quyền, khôi phục và đổi UID, gia hạn, hủy, grace/hold, hết hạn và thu hồi. Kiểm RTDN trùng, lệch thứ tự, retry và đồng bộ sau mất mạng. Ghi bằng chứng theo SHA, revision và thời gian server. [Checklist Billing](BILLING_EXTERNAL_VALIDATION.md)
