# Kiến trúc Admin Web · Pipeline #29

Admin Web dùng React, Vite và Firebase Google Sign-In. Firebase Auth giữ phiên theo tab. App tải lại phiên từ SDK, gọi `GET /v1/admin/session` trước khi hiển thị dữ liệu và lấy ID token từ SDK cho từng lần gọi có xác thực. Backend kiểm tra token, thu hồi, vô hiệu hóa và vai trò thực tế của tài khoản. Khi phiên mất quyền, App xóa dữ liệu màn hình và đăng xuất.

Standalone và Cloud Functions dùng chung router, tầng quyền và Firestore store. Màn tài khoản đọc quyền hiệu lực theo state machine Pipeline #28. Màn xóa đọc tiến độ worker, bao gồm lần lỗi gần nhất khi có thể ghi nhận. Worker chỉ ghi `COMPLETED` sau khi xóa các bản ghi và danh tính theo quy trình hiện hành. Xem [ma trận quyền](ADMIN_PERMISSION_MATRIX.md).

Danh sách giới hạn 25 dòng mặc định và tối đa 100 qua API. Cursor đi cùng bộ lọc và tuyến. Ticket và audit sắp theo thời gian giảm dần, dùng ID tài liệu làm khóa phụ. Danh sách tài khoản và yêu cầu xóa sắp theo UID. Danh tính chỉ đọc riêng khi xem chi tiết hoặc tra đúng email. Dashboard dùng tổng hợp Firestore cho tài khoản, ticket và yêu cầu xóa. Các phép tính thời hạn dùng phép chiếu trường của trial và entitlement.

Ticket cũ chỉ trả chủ đề cố định và metadata đã lọc kiểu. Thao tác thay đổi ngân hàng hoặc ticket dùng lý do dạng mã và ghi audit phía Backend. Chặn khôi phục trạng thái nguồn từ bảng quản trị và chặn cập nhật phiên bản parser đã xác minh nếu vẫn giữ trạng thái xác minh. B01 theo dõi việc xác minh nguồn.

## Chạy cục bộ

1. Dùng Node 22 cho Backend và Node từ 24.12.0 cho hai Web. Chạy `npm ci` trong từng thư mục.
2. Từ `backend`, chạy `npm run build` và `firebase emulators:start --project demo-paymentalert-p29 --only auth,firestore`.
3. Dùng profile Backend `PAYMENTALERT_ENV=emulator` với `FIREBASE_PROJECT_ID=demo-paymentalert-p29`, `FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099`, `FIRESTORE_EMULATOR_HOST=127.0.0.1:8080`, `PAYMENTALERT_ADMIN_WEB_ORIGINS=http://127.0.0.1:5173,http://127.0.0.1:5174` và `PAYMENTALERT_ACCOUNT_DELETION_QUEUE=true`. Chạy `npm start`.
4. Từ `admin-web`, cấu hình `VITE_API_BASE_URL=http://127.0.0.1:8787`, `VITE_FIREBASE_PROJECT_ID=demo-paymentalert-p29`, `VITE_FIREBASE_AUTH_EMULATOR_URL=http://127.0.0.1:9099`. Chạy `npm run dev -- --host 127.0.0.1`.
5. Tạo danh tính email/mật khẩu tổng hợp bằng Auth Emulator. Dùng Firebase Admin SDK trỏ đúng Emulator để cấp custom claim `role` cho fixture được kiểm thử, rồi đăng nhập lại. Tài khoản mới mặc định không có vai trò quản trị. Cách đăng nhập này chỉ có trong profile Emulator cục bộ.

Thông tin chạy kiểm thử ở [WEB_UI_ACCEPTANCE.md](WEB_UI_ACCEPTANCE.md).
