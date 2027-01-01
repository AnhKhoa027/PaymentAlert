# CHANGELOG.md

## Pipeline #31

- Nâng Vite, Vitest, React plugin và PostCSS cùng lockfile của hai Web. Kiểm thử trên Node 24.
- Thêm Gradle preflight Firebase theo biến thể, làm rõ lỗi package, OAuth và signer. Chuẩn hóa thứ tự tham số Compose được lint kiểm tra.
- Mở rộng nghiệm thu trình duyệt với tài khoản, ticket tổng hợp, audit, lỗi và retry của worker xóa. Bổ sung hồ sơ cấu hình, vận hành, sao lưu và rollback.

## Pipeline #30

- Admin có bộ lọc trạng thái tài khoản, trial, quyền sử dụng, xóa tài khoản và ngày tạo. Kết quả tìm email hoặc UID áp dụng cùng bộ lọc phía server.
- Audit lọc kết quả và giới hạn định danh actor, target theo vai trò. Bản ghi cũ thiếu ngày hoặc kết quả tiếp tục tra cứu được khi không lọc tương ứng.
- Landing hiển thị trang 404 và liên kết quay về trang chủ khi đường dẫn hoặc fragment không hợp lệ.
- Android Emulator khởi tạo Firebase Auth bằng định danh SDK dùng riêng cho project `demo-*` và endpoint cục bộ đã xác minh. Cập nhật smoke test theo các nhãn hiện hành trong Emerald Studio.

## Pipeline #20

- Bổ sung profile Gradle Dev, Firebase-only, Preview và cách lấy cấu hình ngoài Git theo biến thể. Build có URL HTTPS bắt buộc xác minh OAuth và chứng thư.
- Áp dụng Firebase Google Sign-In cho Admin Web và quyền `super_admin` cho danh sách UID thử cấu hình ở standalone. Thêm kiểm thử RBAC và tích hợp emulator cho danh sách này.
- Sửa race cache khi phản hồi 401 chồng lên lượt đồng bộ thành công mới hơn của cùng UID. Giữ kiểm tra dừng TTS ngay khi Android nhận mất quyền.
- Bàn giao quy trình triển khai Node.js standalone qua HTTPS và hai APK kiểm chứng cục bộ. B02 chờ kiểm thử backend HTTPS development.

## Chưa phát hành

- Pipeline #18 ghép cây nguồn #16/#17, bổ sung đăng nhập Android với tài khoản tổng hợp trên Auth Emulator và xác minh standalone với Auth/Firestore Emulator.

- Pipeline #18 sửa replay ticket để trả trạng thái hiện tại và xử lý callback lặp của hộp thoại chọn tài khoản Emulator.

- Pipeline #17 bỏ khai báo composite index một trường của `adminAudit`, bổ sung test hồi quy và hướng dẫn tích hợp Firebase dev trên Spark.

## [0.1.0] - 2026-12-19 (Local Development Baseline)
### Added
- Khung monorepo PaymentAlert: `android/` (`:engine`, `:app`), `backend/`, `admin-web/`, `landing-web/`, `docs/`, `.github/workflows/ci.yml`.
- Tài liệu quản trị, kiến trúc, database, API, bảo mật, threat model và ma trận kiểm thử thiết bị thật.
- Engine xử lý thông báo ngân hàng pure JVM (fail-closed) kèm bộ unit test.
- Ứng dụng Android Compose Material 3 Việt hóa (Room, DataStore, NotificationListenerService, TTS, Chế độ thử an toàn).
- Backend Firebase Cloud Functions `/v1` (TypeScript) kèm Firestore Security Rules, RBAC, audit log và unit tests.
- Web quản trị (`admin-web`) và website công khai (`landing-web`) kèm unit tests.

## Pipeline #19

- Android đồng bộ quyền sử dụng và đề nghị cấp trial 7 ngày tự động. Node.js và Firestore cấp một lần theo UID đã xác thực trong cùng giao dịch.
- Thêm cấu hình HTTPS cho APK điện thoại và trạng thái đồng bộ dễ đọc. Luồng Auth Emulator dùng profile tách riêng.
- Làm mới hướng dẫn lần đầu, trang Tài khoản, PaymentAlert Plus và màn hình QR. QR có xem toàn màn hình và xác nhận xóa.
- Giọng đọc có mẫu có sẵn, chip số tiền, tùy chỉnh tốc độ/cao độ và kiểm tra mẫu cục bộ trước khi lưu hoặc phát.
