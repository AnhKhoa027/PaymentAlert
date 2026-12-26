# AGENTS.md — Quy tắc phát triển PaymentAlert

## Nguyên tắc bắt buộc
1. **Local-first & Privacy-first**: Toàn bộ xử lý thông báo ngân hàng, phân tích giao dịch, chống trùng, lưu lịch sử và đọc tiếng Việt chạy trên thiết bị Android. Không gửi nội dung thông báo ngân hàng thô hay lịch sử giao dịch lên backend, analytics, Crashlytics hoặc web quản trị.
2. **Fail-closed**: Khi thiếu đồng ý rõ ràng, hết quyền thuê bao (ngoài cache offline hợp lệ), nguồn ứng dụng không khớp package + chữ ký được xác minh, hoặc nội dung mơ hồ (OTP, quảng cáo, tiền ra, số dư, số tiền không chắc chắn) → từ chối ngay.
3. **Không bịa dữ liệu ngân hàng**: Các parser mặc định phải ở trạng thái `EXPERIMENTAL` cho đến khi có mẫu thông báo thật đã ẩn danh được phép sử dụng và chữ ký ứng dụng xác minh. Không hardcode package name hoặc chứng thư giả như thật.
4. **Tiền tệ an toàn**: Dùng kiểu số nguyên `Long` cho VND. Không dùng `Float`/`Double` để tính tiền. Lưu timestamp theo UTC (`Instant`/epoch ms), thống kê theo `Asia/Ho_Chi_Minh`.
5. **Quyền thuê bao phía server**: Chỉ backend tin cậy (Node.js standalone hoặc Cloud Functions adapter) được ghi hoặc xóa dữ liệu đặc quyền trong `entitlements`, `trials`, `purchases` và `adminAudit` theo nghiệp vụ được phân quyền. Android và Web gọi API đã xác thực. Nhật ký quản trị chỉ được ghi nối tiếp.
6. **Test song hành**: Mọi module nghiệp vụ cốt lõi phải có unit test chạy thật (JVM/JUnit cho Android engine, Node test runner cho backend, Vitest cho web). Không tắt hay xóa test để cho qua.
7. **Không lộ bí mật**: Không commit keystore, `google-services.json`, service account JSON, mật khẩu hay token. Luôn kiểm tra đầu vào ở biên API, không log thông tin nhạy cảm, không dùng `innerHTML` với dữ liệu ngoài.

## Lệnh build & test chính
- Android: `cd android; .\gradlew.bat :engine:test :app:testDebugUnitTest :app:assembleDebug`
- Backend: `cd backend; npm run build; npm test`
- Admin Web: `cd admin-web; npm run build; npm test`
- Landing Web: `cd landing-web; npm run build; npm test`

## Quy ước Git
- Làm việc trên branch `aio/job-6` (hoặc branch feature con). Commit gọn, mô tả rõ phạm vi.
- Không push, không deploy production, không phát hành Google Play khi chưa có phê duyệt từ người dùng.
