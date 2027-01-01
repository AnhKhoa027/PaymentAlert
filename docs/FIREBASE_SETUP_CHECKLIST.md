# Checklist Firebase

- [ ] Ghi project ID cho dev, staging và production của môi trường đã được cấp. Emulator dùng riêng project `demo-*` và điểm cuối cục bộ.
- [ ] Đối chiếu project dev `paymentalert-dfcad`, Debug `vn.paymentalert.app.debug` và Release `vn.paymentalert.app`. Lấy cấu hình đã cấp theo đúng package.
- [ ] Đối chiếu SHA-1 trong Android OAuth với certificate của keystore dùng để đóng gói, khớp SHA-256 của signer với fingerprint đã đăng ký, và đối chiếu Web OAuth với tài nguyên `default_web_client_id` sinh từ Google Services plugin.
- [ ] Từ `android`, chạy `gradlew.bat :app:preflightDebugFirebase -PpaymentalertBuildProfile=firebase-only`. Dùng `preflightReleaseFirebase` để kiểm tra package Release trong project development, với signing config và `PAYMENTALERT_RELEASE_SIGNING_SHA256` đã duyệt. Kiểm tra signer của APK đầu ra bằng `apksigner verify --print-certs`. Preflight hiện ghim `paymentalert-dfcad`. Cấu hình Android cho project staging/production riêng cần quyết định và nghiệm thu ở pipeline sau.
- [ ] Kiểm tra Google Sign-In trong Firebase Auth và authorized domains của các origin Web. Dùng tài khoản thử được cấp phép.
- [ ] Bổ sung project staging/production đã duyệt vào chính sách xác minh của cả Web lẫn Android. Hai Web hiện cũng ghim auth domain development trong `web-firebase.ts`.
- [ ] So sánh [Rules](../backend/firestore/firestore.rules) và [indexes](../backend/firestore/firestore.indexes.json) với môi trường đã cấp. Kiểm tra client bị từ chối ghi vào collection đặc quyền.
- [ ] Gán quyền Firestore cho nghiệp vụ máy chủ, quyền Auth cho xác minh/tra cứu và worker xóa theo đúng chức năng. Bổ sung quyền Publisher API hoặc Pub/Sub chỉ cho danh tính dùng các luồng đó. Đối chiếu IAM thực tế bằng tài khoản vận hành trong #32.

Xác nhận riêng ba kết quả Firebase login, backend HTTPS và thao tác Play. Theo dõi [ma trận blocker](RELEASE_BLOCKER_MATRIX.md).
