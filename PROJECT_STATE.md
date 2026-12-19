# PROJECT_STATE.md — PaymentAlert

- **Cập nhật**: 2026-12-19
- **Nhánh Git**: `aio/job-6`
- **Trạng thái tổng thể**: `PARTIALLY_COMPLETE_BLOCKED`. Các tích hợp Google/Firebase, Play Billing và kiểm thử với mẫu ngân hàng và thiết bị thật được ghi nhận tại `BLOCKERS.md`.
- **Kiểm chứng sau khi sửa lỗi Pipeline #6**: Assertion kiểm tra kho rỗng chạy ngay sau các ca từ chối. Ca hợp lệ kiểm tra đúng một bản ghi với số tiền từ nguồn đọc trì hoãn.
  - Android: Tái hiện lỗi JUnit (29/30 engine đạt), sau sửa đạt 35/35 test JVM (30 engine, 5 app). Lệnh Gradle đầy đủ bị chặn bởi quyền truy cập cache và lỗi biên dịch mã Gradle sinh ra. APK debug chưa được build lại.
  - Backend: 12/12 test Node đạt khi chạy đầu ra TypeScript trong thư mục tạm. Lệnh `npm test` vẫn lỗi build do thiếu `firebase-admin`, `firebase-functions` và `google-auth-library` trong khai báo phụ thuộc.
  - Admin Web: Vitest đạt 4/4.
  - Landing Web: Vitest đạt 2/2 với `--no-cache` do thư mục cache không ghi được.
- **Quyết định kiến trúc đã chốt**:
  - Local-first Android (`minSdk 26`, `compileSdk 36`, `targetSdk 36`), VND `Long`, UTC storage / `Asia/Ho_Chi_Minh` reporting.
  - Google Play Billing Library `9.2.1` trực tiếp + xác minh server-side qua Play Developer API & RTDN.
  - 5 ngân hàng mục tiêu (MB Bank, Vietcombank, Techcombank, BIDV, VietinBank) giữ trạng thái `EXPERIMENTAL`, không bịa package/chữ ký/mẫu thông báo.
- **Việc tiếp theo khi mở khóa blocker**:
  1. Bổ sung Google Sign-In/Firebase Auth SDK thật (`google-services.json`, `B02`).
  2. Triển khai Firestore adapter & Play Developer API verifier thật (`B02`, `B03`).
  3. Chạy Firebase Emulator tests cho `firestore.rules`.
  4. Bổ sung màn QR config/display & FAQ/Support trong app và kiểm thử thiết bị thật (`B05`).
  5. Cập nhật `BankRegistry` sau khi có mẫu ẩn danh & chữ ký ứng dụng thật (`B01`).
