# Firebase Auth, Firestore và backend standalone

Node.js standalone dùng chung router, Firebase Admin SDK, Firestore repository và nghiệp vụ xóa tài khoản với Cloud Functions adapter. Android đăng nhập Google qua Credential Manager và khôi phục phiên qua Firebase Auth. Admin Web gửi Firebase ID token từ phiên quản trị hiện có. Server xác minh token với `verifyIdToken(token, true)`, lấy UID từ token và kiểm tra vai trò theo route. Sau khi thay đổi vai trò quản trị, thu hồi refresh token để token cũ mất hiệu lực. [Quản lý phiên Firebase](https://firebase.google.com/docs/auth/admin/manage-sessions)

## Phân quyền

- Chỉ backend tin cậy thực hiện thao tác đặc quyền. Firestore Rules chặn client ghi `entitlements`, `trials`, `purchases`, `adminAudit`, hồ sơ, ticket, cấu hình và yêu cầu xóa. Dữ liệu ngân hàng thô và lịch sử giao dịch xử lý trên Android.
- Admin SDK dùng IAM. Cấp danh tính API quyền đọc Firebase Auth (`firebaseauth.users.get`) và các quyền Firestore đọc, truy vấn, tạo, cập nhật tại database dev. Danh tính worker chỉ cần đọc/quét và xóa các bản ghi Firestore theo UID, cập nhật yêu cầu xóa, cùng `firebaseauth.users.update` và `firebaseauth.users.delete`. Đối chiếu danh sách quyền API thực tế khi cấu hình custom role. Firestore IAM áp dụng ở database/project và API kiểm soát ranh giới collection/UID. [Firestore IAM](https://cloud.google.com/firestore/docs/security/iam)
- Dùng ADC qua danh tính gắn với hạ tầng hoặc Workload Identity Federation. Đặt danh tính cấu hình bên ngoài Git, APK, frontend và log. Cấp quyền triển khai và backup cho danh tính vận hành riêng.

## Kiểm thử

Profile `local` và `emulator` sử dụng project `demo-*` cùng Auth và Firestore Emulator. Chạy `npm run test:auth` và `npm run test:firestore` khi hai dịch vụ đã mở. Test double thuê bao chỉ được gắn vào standalone qua profile emulator. Adapter Play/RTDN hiện có tiếp tục được build cùng Cloud Functions.

Cần chủ dự án cung cấp Firebase project dev, database, Google provider, OAuth web client, chứng thư ký dev đã đăng ký, `google-services.json` ngoài Git, danh tính ADC/WIF và quyền cho hai tài khoản thử nghiệm gồm một admin. Xác minh cấu hình Google Sign-In thật, IAM dev và bất biến UID trên môi trường này sau lượt Emulator. [Hướng dẫn chạy và triển khai](HOSTING_DEPLOYMENT_GUIDE.md)
