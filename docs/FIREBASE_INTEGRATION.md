# Firebase Auth, Firestore và backend standalone

Node.js standalone dùng chung router, Firebase Admin SDK, Firestore repository và nghiệp vụ xóa tài khoản với Cloud Functions adapter. Android xác thực qua Credential Manager và Firebase Auth. Admin Web dùng Google popup của Firebase Auth và lấy ID token cho từng lời gọi API. Server xác minh token với `verifyIdToken(token, true)`, lấy UID từ token và kiểm tra vai trò theo route. Sau khi thay đổi vai trò quản trị, thu hồi refresh token để token cũ mất hiệu lực. [Quản lý phiên Firebase](https://firebase.google.com/docs/auth/admin/manage-sessions)

## Phân quyền

- Chỉ backend tin cậy thực hiện thao tác đặc quyền. Firestore Rules chặn client ghi `entitlements`, `trials`, `purchases`, `adminAudit`, hồ sơ, ticket, cấu hình và yêu cầu xóa. Dữ liệu ngân hàng thô và lịch sử giao dịch xử lý trên Android.
- Admin SDK dùng IAM. Cấp danh tính API quyền đọc Firebase Auth (`firebaseauth.users.get`) và các quyền Firestore đọc, truy vấn, tạo, cập nhật tại database dev. Danh tính worker chỉ cần đọc/quét và xóa các bản ghi Firestore theo UID, cập nhật yêu cầu xóa, cùng `firebaseauth.users.update` và `firebaseauth.users.delete`. Đối chiếu danh sách quyền API thực tế khi cấu hình custom role. Firestore IAM áp dụng ở database/project và API kiểm soát ranh giới collection/UID. [Firestore IAM](https://cloud.google.com/firestore/docs/security/iam)
- Dùng ADC qua danh tính gắn với hạ tầng hoặc Workload Identity Federation. Đặt danh tính cấu hình bên ngoài Git, APK, frontend và log. Cấp quyền triển khai và backup cho danh tính vận hành riêng.

## Kiểm thử

Profile `local` và `emulator` sử dụng project `demo-*` cùng Auth và Firestore Emulator. Chạy `npm run test:auth` và `npm run test:firestore` khi hai dịch vụ đã mở. Test double thuê bao chỉ được gắn vào standalone qua profile emulator. Adapter Play/RTDN hiện có tiếp tục được build cùng Cloud Functions.

Cần chủ dự án xác nhận môi trường `paymentalert-dfcad`, quyền xem Google provider và đăng ký chứng thư trong Console, danh tính ADC/WIF và hai tài khoản tổng hợp gồm một tài khoản quản trị. Lượt P20 đã tìm lại JSON Debug đã cấp và khớp chứng thư local. [Hướng dẫn chạy và triển khai](HOSTING_DEPLOYMENT_GUIDE.md)

## Nghiệm thu development cho `paymentalert-dfcad`

1. Xác nhận quyền sử dụng project, gói Spark, hạn mức và quyền truy cập Firebase Console. Kiểm tra Firebase Authentication và Google provider. [Gói Firebase](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans)
2. Kiểm tra Firebase Console đã đăng ký `vn.paymentalert.app.debug` với cả SHA-1 và SHA-256 từ `:app:signingReport`. JSON khôi phục có client Android Debug với SHA-1 tương ứng và OAuth Web loại 3. SHA-256 được xác minh bằng chứng thư cục bộ và kiểm tra lại trong APK. [Firebase Google Sign-In](https://firebase.google.com/docs/auth/android/google-signin)
3. Xác nhận Firestore database `(default)`, vị trí, Rules và Indexes đang áp dụng. Đối chiếu hai tệp trong `backend/firestore/`, kiểm tra truy vấn quản trị và xác nhận các thao tác ghi đặc quyền từ client bị từ chối.
4. Cấp ADC/WIF riêng cho API và worker. Dùng cùng URL HTTPS cho Android và Admin Web. Kiểm tra `/ready`, rồi thử bootstrap tài khoản tổng hợp để xác minh quyền ghi và kiểm tra dữ liệu sau khi restart API. Đọc `GET /v1/account`, `/v1/entitlement` và `/v1/config`. [Firebase Admin SDK](https://firebase.google.com/docs/admin/setup)
5. Chủ dự án chọn Google account thử trực tiếp trên thiết bị. Ghi kết quả xác thực Firebase, UID thử đã rút gọn, thời điểm cấp và hết hạn trial, revision và trạng thái UI. Thử hủy, mất mạng, mở lại app, đăng xuất, đổi tài khoản, token hết hạn/thu hồi và tài khoản bị vô hiệu hóa. Thử request đồng thời và cài lại với cùng UID. Android dừng TTS khi nhận trạng thái mất quyền hoặc lease hết hạn. Thu hồi từ xa được phát hiện ở lần đồng bộ tiếp theo.
6. Với Admin Web, dùng Firebase Web app cùng project và thêm hostname quản trị vào Firebase Auth Authorized domains. Đặt `VITE_FIREBASE_API_KEY`, `VITE_FIREBASE_AUTH_DOMAIN=paymentalert-dfcad.firebaseapp.com`, `VITE_FIREBASE_PROJECT_ID=paymentalert-dfcad` và `VITE_API_BASE_URL`. Backend cho phép đúng origin HTTPS qua `PAYMENTALERT_ADMIN_WEB_ORIGINS`. Đặt `VITE_SHOW_TEST_ACCOUNTS=true` và cung cấp tối đa 20 UID tổng hợp bằng `PAYMENTALERT_DEV_TEST_UIDS` để thử màn danh sách. API xác minh `super_admin` trước khi đọc và chỉ trả về các UID tổng hợp đã cấu hình cùng trạng thái trial và entitlement. Thử tài khoản thường, vé hỗ trợ, audit, đăng xuất và thu hồi phiên. [Firebase Google Sign-In cho web](https://firebase.google.com/docs/auth/web/google-signin)

## Xác minh bản APK

1. Chạy `:app:signingReport`, `:app:processDebugGoogleServices` và `:app:assembleDebug` theo profile trong [README](../README.md).
2. Chạy `apksigner verify --print-certs <apk>` và đối chiếu SHA-1/SHA-256 với report và Firebase Console. Chạy `aapt2 dump badging <apk>` để kiểm tra package. Dùng `aapt2 dump resources <apk>` để đối chiếu `default_web_client_id`, `google_app_id`, `google_api_key`, `gcm_defaultSenderId` và `project_id` với JSON đúng biến thể. Chỉ công bố kết quả đối chiếu và fingerprint, giữ giá trị cấu hình khỏi log bàn giao.
3. Ghi tên, kích thước, SHA-256, variant, commit/bản vá, fingerprint, Firebase project, URL API hoặc trạng thái chưa cấu hình, kết quả Google Sign-In và B02. Với Android Emulator, xác nhận tài nguyên Firebase Cloud vắng mặt và dùng project demo qua `10.0.2.2`.
