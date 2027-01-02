# Payment Alert v1.0 · Checklist chủ dự án

## Pipeline #37

1. B01. Thu thập package, signer hiện tại và mẫu ẩn danh được phép cho từng ngân hàng. Chạy ca âm/dương, nghiệm thu app ngân hàng trên thiết bị và gửi Security Reviewer xác nhận.
2. B02. Xác minh checksum APK #37. Cài trên thiết bị được duyệt cùng LAN và bật Notification Access qua Cài đặt Android theo lựa chọn của người thử. Đối chiếu Google Sign-In, Firebase Auth, Android HTTPS, UID, hạn trial 7 ngày và màn Admin Web với tài khoản thử đã được cấp quyền.
3. Cài giọng tiếng Việt ngoại tuyến. Thử tiền tổng hợp, thu hồi từng quyền và ghi ba mốc UTC gồm backend commit revision, Android áp dụng revision và âm thanh thực tế dừng. Ghi riêng foreground, background, tắt màn hình, mất mạng, reboot, Doze và Battery Saver.
4. B03. Dùng tài khoản license tester và Play sandbox đã được duyệt. Hoàn tất review bảo mật độc lập và audit advisory trên runner được phép trước khi duyệt release.

## Pipeline #36

1. Dùng APK và checksum tại build/pipeline36/handoff/ trên D. Cài đè trên thiết bị thử cùng LAN, chọn tài khoản Google trực tiếp. Kiểm Firebase Auth, giữ phiên, logout, đổi UID, tái tạo tiến trình và reconnect. Giữ mật khẩu, OTP và token ngoài chat.
2. Dùng UID thử mới và Admin đã được cấp quyền. Trỏ VITE_API_BASE_URL tới https://192.168.1.203:8443, dùng cấu hình Firebase Web của paymentalert-dfcad và origin HTTPS đã nằm trong allowlist. Xác nhận browser tin CA nội bộ theo chính sách đã duyệt. Đối chiếu UID/revision/hạn 7 ngày và retry trên Android, Firestore và Admin. Kiểm dashboard, tài khoản, health, ticket và audit trong phạm vi thử.
3. Chạy bài đo âm thanh vi-VN với entitlement tổng hợp đã duyệt. Ghi ba mốc UTC khi commit revision, Android áp dụng và âm thanh dừng. Xóa tài khoản live cần môi trường cô lập và UID được phê duyệt riêng.
4. Chạy ba lượt npm audit trên runner được phép theo SECURITY_AUDIT_REPORT.md. Gửi kết quả đã lọc và hồ sơ cho Reviewer/Security. Xác minh PR #29 và SHA của bản backend đang chạy trên host nếu có log triển khai.

## Pipeline #35

`OWNER_ACTION_REQUIRED`. Dùng host, thiết bị và UID thử đã được duyệt. Lưu bằng chứng đã lọc trên D.

1. Khôi phục `PaymentAlert-P34-Firebase-Only.apk` từ bàn giao đã duyệt. Xác minh SHA-256 `9ec8c658d3c3c22d25859e852762f0b1b2c6107d899267fdbfc8bb5f2c3b8fa8` và signer #34 trước khi cài đè trên thiết bị thử. Tại Welcome, chọn tài khoản thử qua Google, xác nhận Firebase Authentication của `paymentalert-dfcad`, rồi thử mở lại tiến trình, đăng xuất và đổi tài khoản. Gửi kết quả từng bước đã lọc. Giữ mật khẩu, OTP và token ngoài chat.
2. Trên host Dev LAN đã được phép chạy Caddy và dùng ADC hiện có, xác nhận IAM tối thiểu, đúng Firebase project, vắng biến Emulator và origin HTTPS Admin đã duyệt. Dùng Node 22. Nếu cần đầu ra Backend, chạy `npm.cmd ci` với cache trên D và `npm.cmd run build:prod` trong `backend`. Từ gốc repo, dùng địa chỉ IPv4 hiện tại của giao diện cùng LAN với thiết bị:

   ```powershell
   $LanAddress = Read-Host 'IPv4 rieng hien tai cua host'
   powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\backend\scripts\start-dev-lan.ps1 -LanAddress $LanAddress
   powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\backend\scripts\test-dev-lan.ps1
   ```

   Ghi Caddy version, `/health`, `/ready`, chain/hostname TLS và CORS với origin hợp lệ và origin ngoài allowlist. Kiểm TLS từ thiết bị thử với CA Development đã duyệt. [Runbook Dev LAN](PIPELINE_21_DEV_LAN.md)
3. Khi HTTPS đạt, chạy `:app:preflightDebugFirebase` cùng profile `dev-lan` và signer đã đăng ký. Dùng Gradle 8.13. Lượt `firebase-only` dùng lại bản Gradle trên ổ D sau khi bản trên C gặp lỗi quyền. Sau preflight `dev-lan`, đóng gói APK #35, xác minh signer/SHA-256 và thử cài đè khi được phép. Chạy E2E 01–09 với UID thử trên cùng môi trường Android/Firestore/Admin Web. E2E 10 dùng UID riêng. Chỉ bật worker khi toàn bộ hàng đợi mà worker có thể xử lý thuộc phạm vi được phép.
4. Trên runner có quyền, đối chiếu HEAD `main`, merge và changed files của PR #28. Trong từng thư mục `backend`, `admin-web`, `landing-web`, chạy `npm.cmd audit --json --include=prod --include=dev --include=optional --include=peer --cache D:\PaymentAlert-DevCache\npm`. Dùng Node 22 cho Backend và Node 24.21.0 cho Web. Lưu kết quả kèm ngày, nguồn advisory, exit code và SHA-256 lockfile. Gửi hồ sơ cho Code Reviewer và Security Agent.

Bắt đầu #36 khi có bằng chứng chốt các gate bắt buộc #35 hoặc chủ dự án quyết định rõ phạm vi #36 dựa trên các blocker còn mở. B01 và B03 có các bước nghiệm thu riêng bên dưới.

**Pipeline #34.** Đã tiếp nhận cấu hình Debug tại `D:\PaymentAlert-Config\debug\google-services.json` và xác minh preflight với signer khớp APK #32. Chuyển cấu hình qua kênh đã duyệt. Giữ token, mật khẩu và kho khóa ngoài Git và ngoài chat.

| Thứ tự | Mục đích và điều kiện cần cấp | Hạng mục mở khóa và cách kiểm thành công | Rủi ro khi còn thiếu |
| --- | --- | --- | --- |
| 1 · Nghiệm thu OAuth Debug | Xác nhận Google provider và SHA-1/SHA-256 trong Firebase Console. Dùng tài khoản thử đã duyệt để đăng nhập trực tiếp trên thiết bị thử. | Ghi riêng kết quả Credential Manager và Firebase Auth tại `paymentalert-dfcad`. Kiểm khôi phục phiên, đăng xuất, đổi tài khoản và tái tạo tiến trình. | Phiên đăng nhập Google/Firebase thực tế chưa có bằng chứng. |
| 2 · Thiếu quyền truy cập | Cấp runner đã duyệt đọc được PR #27, HEAD `main` và endpoint advisory của npm registry. Nếu dùng snapshot advisory npm đã duyệt, cung cấp trên D kèm ngày, phạm vi và checksum. | Mở xác minh GitHub và `DEPENDENCY_AUDIT_EXTERNAL_BLOCKED`. Đối chiếu merge SHA và lưu kết quả audit ba lockfile gồm production, dev và phụ thuộc gián tiếp. Code Reviewer và Security Agent kiểm diff cùng bằng chứng blocker liên quan. | Thiếu xác nhận nguồn từ xa hoặc chưa biết đầy đủ lỗ hổng trong cây phụ thuộc. |
| 3 · Thiếu thiết bị và phiên thử | Cấp điện thoại thử được phép, có giọng `vi-VN` ngoại tuyến, đầu ra âm thanh nghe được, TalkBack và hai tài khoản tổng hợp. Cấp phiên chạy Auth/Firestore demo và backend loopback nếu runner hiện tại vẫn từ chối khởi động. | Mở E2E B và ma trận Android. So cùng UID/revision với Admin, ghi ba mốc UTC commit → Android áp dụng → âm thanh dừng, kiểm mục chờ và callback cũ. Kiểm đổi tài khoản, khôi phục phiên, process recreation, reconnect và điều hướng TalkBack. | E2E có thể chỉ xác nhận nhãn UI hoặc hành vi test double. |
| 4 · Thiếu cấu hình, quyền truy cập và nghiệm thu ngoài | Chốt người vận hành và môi trường thử HTTPS B02. Cấp URL TLS, origin Web, authorized domains, danh tính runtime ADC/WIF với quyền tối thiểu, tài khoản tổng hợp và phiên bản Rules/indexes. Xác nhận giới hạn chi phí và cửa sổ thử trước khi kết nối. | Mở B02. Kiểm `/health`, `/ready`, IAM, CORS, HTTP 404, Google Sign-In, trial, đồng bộ quyền, ticket, audit, worker xóa và quay lui trên cùng môi trường. | Chưa xác minh runtime, ranh giới quyền hoặc cách phục hồi trên host thật. |
| 5 · Thiếu nghiệm thu ngoài | Cấp theo từng nguồn ngân hàng mẫu ẩn danh có phép, nguồn cài tin cậy, package thực, phiên bản ứng dụng và SHA-256 chứng thư. Có thể chuẩn bị hồ sơ B01 độc lập với B02. | Mở B01 theo từng nguồn. Xác minh package và signer, thử nhận tiền, consent, quyền, chống trùng và từ chối OTP, quảng cáo, tiền ra, số dư, ngoại tệ và mẫu mơ hồ. | Nguồn chờ bằng chứng giữ trạng thái hiện có và bị chặn xử lý. |
| 6 · Thiếu nghiệm thu ngoài | Sau B02, cấp Play test track, license tester, package/signer và product/base plan/offer đã duyệt, danh tính Publisher API và RTDN sandbox. | Mở B03. Kiểm giá/gói, mua thử, khôi phục, hủy, thu hồi, sự kiện trùng/đến muộn, retry và đồng bộ revision. | Chưa xác minh vòng đời thuê bao bằng Play sandbox. |

## Phần agent thực hiện

Đối chiếu SHA, signer và profile của #32, kiểm kê lockfile, chạy hồi quy TTS scoped, đối chiếu điều kiện B01–B03 và cập nhật hồ sơ. Sau khi các mục được mở khóa, dùng dữ liệu tổng hợp và chỉ chạy ca còn thiếu. Lưu bằng chứng và cấu hình ngoài Git trên D. Ghim SHA, profile, Rules/indexes và cấu hình đã duyệt. Khi cần quay lui, ngừng chuyển lưu lượng sang bản lỗi, khôi phục bản đã duyệt và chạy lại readiness cùng smoke test. Restore dữ liệu cần phê duyệt riêng và đối chiếu yêu cầu xóa trước khi mở lại lưu lượng.

[Blocker cuối](FINAL_RELEASE_BLOCKERS.md) · [Nghiệm thu bên ngoài](EXTERNAL_VALIDATION_REPORT.md)
