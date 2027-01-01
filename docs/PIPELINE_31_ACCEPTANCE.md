# Nghiệm thu Pipeline #31

**`PARTIALLY_COMPLETE_BLOCKED`**

Baseline `914e726ca57666d30611864e4755036ff1e2de96` trùng `main` cục bộ. Merge có đủ 27 đường dẫn thay đổi của #30 so với parent thứ nhất. Tree `6d044e85f2bd007caa46e2cd3ab9496e99d21911` trùng commit `f0ad359`. GitHub bị chặn kết nối và lượt xin mở quyền trả `approval request failed`. Bản vá #30 chưa tìm thấy trên các đường dẫn bàn giao đã rà, nên SHA-256 `64543d4cf6c28cad0cd43e01fe9bd11626ce1203b2eae62dc7ed41e7b248af02` chưa được xác minh.

| Gate | Phạm vi đã xác minh | Phần còn mở |
| --- | --- | --- |
| Node Web | Dùng Node `24.21.0` có sẵn, npm `10.9.2`, khớp engines và CI Node 24. Cài sạch, build và unit test đạt ở cả hai Web. | Bản `24.14.0` được ghi nhận ở #29 chưa tìm lại được. |
| Bảo mật phụ thuộc | Hai Web khóa Vite `8.4.2`, Vitest `5.1.2`, plugin React `6.3.1`, PostCSS `8.5.34`. | Audit đầy đủ chưa xác minh vì endpoint registry bị chặn. |
| Android | Preview full build, JUnit và lint Debug/Release chạy được. Tổng warning giảm từ 58 xuống 36. | Xem phần UI và thiết bị trong kết quả chạy. |
| Firebase-only Debug | Gradle preflight kiểm tra cả cấu hình ngoài checkout và chứng thư ký. Đã tái hiện trường hợp thiếu file cho `vn.paymentalert.app.debug`. | Cấu hình tìm thấy thuộc package Release `vn.paymentalert.app` trong project `paymentalert-dfcad`. Còn thiếu JSON Debug và xác nhận Firebase thật. |
| Trình duyệt | Chrome, Auth/Firestore Emulator, sáu viewport 360/390/768/1024/1440/1920px. Admin đăng nhập, khôi phục phiên, xem dashboard, lọc và xem chi tiết tài khoản, xem ngân hàng, ticket, audit, yêu cầu xóa, hệ thống, đổi vai trò và đăng xuất. Landing đã kiểm tra các trang, menu mobile, 404 và luồng xóa. | Screen reader, kiểm tra tương phản toàn bộ, loading/error đầy đủ và HTTP 404 trên host thật. |
| Bàn giao và vận hành | Sáu tài liệu triển khai dựa trên cấu hình hiện có. Artifact nằm ở `build/pipeline31/handoff` trên D vì hai đường dẫn mặc định bị từ chối ghi. | Đóng các gate nội bộ và B01–B03 theo bằng chứng. |

## E2E bằng dữ liệu tổng hợp

| Ca | Kết quả |
| --- | --- |
| A · Trial | **Một phần.** API với Auth/Firestore Emulator cấp một trial 7 ngày, đồng bộ lại giữ nguyên hạn, và Admin Web hiển thị cùng UID. Cần chuỗi khởi động lại Android và đối chiếu Web trên cùng lượt chạy. |
| B · Thu hồi | **Một phần.** Có API/Emulator và Android unit về thu hồi, kiểm soát phiên, dừng TTS, xóa queue và loại callback cũ. Đo đồng bộ backend tới TTS và xác nhận trạng thái trên Admin trong cùng một lượt vẫn mở. |
| C · Hỗ trợ | **Một phần.** Test double dùng hợp đồng API của Android, đăng nhập Auth Emulator, gửi ticket và kiểm tra UID đã lưu. Admin Web cập nhật, retry API giữ đúng ticket và Firestore có một audit với actor, action, reason đúng. Android UI gửi ticket vẫn mở. |
| D · Xóa tài khoản | **PASS.** Landing xác thực lại và gửi yêu cầu. Admin Web thấy `PENDING`, rồi `PROCESSING` khi worker lỗi sau khi dọn dữ liệu. Retry xử lý Auth, thao tác lặp giữ kết quả, Admin Web thấy `COMPLETED`. |
| E · Notification Engine | **Kiểm tra trên fixture.** Kết quả instrumentation và các ca JVM tương ứng ở bảng kết quả chạy. Nguồn ngân hàng thật thuộc nghiệm thu B01. |

[Kết quả chạy](TEST_RESULTS.md) · [Ma trận blocker](RELEASE_BLOCKER_MATRIX.md) · [Hồ sơ triển khai](DEPLOYMENT_READINESS.md)
