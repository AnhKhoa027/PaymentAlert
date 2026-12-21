# Nghiệm thu PaymentAlert · Pipeline 12

Worktree `aio/job-12` bắt đầu tại `3db1650`. Dùng ứng dụng và tài khoản kiểm thử riêng, dữ liệu tổng hợp, và giao dịch thử của Google Play.

## Cấu hình Google cho quản trị viên

1. Đăng ký ứng dụng Android `vn.paymentalert.app.debug` cho APK debug và `vn.paymentalert.app` cho bản release. Bật nhà cung cấp Google trong Firebase Authentication. Cấu hình màn hình đồng ý OAuth và tài khoản thử trong cùng dự án.
2. Đối chiếu chứng thư của **bản APK được cài** với OAuth client Android. APK bàn giao dùng chứng thư debug của checkpoint, SHA-1 `08:CE:01:E3:04:CE:19:A5:32:3A:CE:F8:67:35:24:D3:1E:82:08:67` và SHA-256 `97:08:7B:68:2D:3D:56:63:2F:E7:FA:23:DC:C6:07:95:69:1F:4C:65:2F:19:04:A8:9A:0D:11:F5:21:8F:6C:DE`, xác minh bằng `apksigner`. Gradle chạy trong workspace dùng chứng thư debug cục bộ khác được ghi ở `signingReport`. Variant release chưa có cấu hình ký. Bản cài từ Play cần fingerprint chứng thư Play App Signing do quản trị viên đối chiếu.
3. Điền `PAYMENTALERT_FIREBASE_APP_ID`, `PAYMENTALERT_FIREBASE_API_KEY`, `PAYMENTALERT_FIREBASE_PROJECT_ID`, `PAYMENTALERT_GOOGLE_WEB_CLIENT_ID` và `PAYMENTALERT_API_BASE_URL` trong môi trường build được phép. Worktree dùng `FirebaseOptions` và Web OAuth client ID truyền trực tiếp cho Credential Manager. Đối chiếu Web client với `default_web_client_id` trong cấu hình Firebase tải từ dự án, nếu dùng JSON để tham chiếu. Khóa riêng và tài khoản dịch vụ chỉ ở phía máy chủ. [Firebase Authentication cho Android](https://firebase.google.com/docs/auth/android/google-signin)
4. Cài sạch APK. Kiểm tra chọn tài khoản lần đầu, hủy, chuyển tài khoản, đăng xuất, mở lại còn phiên và phiên bị thu hồi. Xác nhận API `/v1/entitlement` nhận token cùng Firebase project. Kiểm tra phiên hết hạn và backend trả 401 hoặc 403. Lấy mã phân loại `PaymentAlertAuth` của bản debug khi cần.

Lượt build worktree hiện tại thiếu các biến Firebase, Web OAuth và API URL. Đây là nguyên nhân có thể kiểm chứng của lỗi cấu hình trên APK build từ worktree. Cần đối chiếu APK từng cài trên điện thoại với Firebase Console để xác định nguyên nhân của lỗi đã báo trên điện thoại.

## Quyền truy cập thông báo

Pipeline 12 lưu lựa chọn đồng ý đọc thông báo theo Firebase UID. Người dùng nâng cấp từ bản có consent toàn thiết bị cần xác nhận lại trong Cài đặt PaymentAlert. Dữ liệu giao dịch cục bộ vẫn có thể truy cập theo luồng hiện có.

1. Ghi lại Android/API, hãng thiết bị, bản ứng dụng, nguồn cài và `targetSdk 36`. Kiểm tra từ Chẩn đoán xem quyền đã cấp và dịch vụ đã kết nối.
2. Vào Cài đặt Android qua nút trong ứng dụng. Nếu Android hiển thị thông báo hạn chế theo nguồn cài, ghi nguyên văn thông báo và dùng bản phân phối đáng tin cậy hoặc kênh kiểm thử Play của quản trị viên. Trạng thái quyền trong PaymentAlert chỉ phản ánh quyền hiện tại và kết nối dịch vụ. [Cài đặt bị hạn chế trên Android](https://support.google.com/android/answer/12623953)
3. Trong môi trường kiểm thử, chỉ cấp và thu hồi bằng giao diện Android. Xác nhận trạng thái cập nhật khi quay lại. Kiểm tra dừng TTS và xóa hàng đợi khi thu hồi quyền. Dùng thông báo tổng hợp theo fixture có nguồn đã được xác minh.

## Giọng đọc tiếng Việt

Manifest merge của Debug và Release có truy vấn `TTS_SERVICE`. Package visibility dùng service intent để liệt kê công cụ đã cài. [Package visibility cho TTS](https://developer.android.com/training/package-visibility/use-cases)

1. Mở Chẩn đoán để biết công cụ đang khởi tạo, thiếu công cụ, thiếu tiếng Việt, thiếu dữ liệu hay chưa có giọng ngoại tuyến.
2. Mở cài đặt giọng đọc Android, chọn công cụ đã cài và tải giọng tiếng Việt ngoại tuyến. Quay lại để ứng dụng khởi tạo lại. Thử bật chế độ máy bay và nghe mẫu để kiểm tra giọng phát tại thiết bị. [Android TextToSpeech](https://developer.android.com/reference/android/speech/tts/TextToSpeech)
3. Kiểm tra âm lượng phương tiện và tuyến loa thực tế bằng nút đọc thử. Lịch sử và thống kê phải giữ nguyên. Kiểm tra cả lúc thay công cụ hoặc thêm dữ liệu giọng.

## Google Play và thiết bị thật

1. Quản trị viên cấu hình bản phân phối thử có package khớp backend, gói tháng `paymentalert_monthly`, gói năm `paymentalert_annual` và base plan tự gia hạn phù hợp. Thêm license tester trước khi thử thanh toán. [Kiểm thử Google Play Billing](https://developer.android.com/google/play/billing/test)
2. Kiểm tra giá theo tài khoản, đủ điều kiện mua, hủy, pending, khôi phục, thuê bao hết hạn và entitlement sau khi backend xác minh. Màn Pro nêu ví dụ MoMo, ZaloPay và ShopeePay. Lựa chọn thực tế xuất hiện trong Google Play và phụ thuộc tài khoản, khu vực, loại giao dịch. [Phương thức thanh toán Google Play tại Việt Nam](https://support.google.com/googleplay/answer/2651410?co=GENIE.CountryCode%3DVN&hl=vi)
3. Chạy lại trên thiết bị OEM được cấp phép, màn hình nhỏ, cỡ chữ lớn, TalkBack, chế độ sáng/tối và themed icon. Ghi trạng thái từng ca và ảnh trước/sau. Xem [ma trận thiết bị](REAL_DEVICE_TEST_MATRIX.md).

## Rà soát bảo mật

Code Reviewer và Security Agent đã rà soát tĩnh bản thay đổi trong lúc triển khai. Các điểm được xử lý gồm bước đồng ý sau xem trước, cô lập consent theo UID, lựa chọn offer khớp giá đang hiển thị, kết nối Billing đồng thời và hủy hàng đợi trước khi khởi tạo lại TTS. Security Agent đối chiếu các guard xác minh nguồn trước khi đọc nội dung, kiểm quyền theo tài khoản, chống trùng, TTL cache và xác thực lại trước khi xóa tài khoản. Kết quả thiết bị và JVM được ghi riêng trong [báo cáo kiểm thử](TEST_RESULTS.md).

Lượt review bổ sung xác nhận Chẩn đoán xuất phiên bản, API Android và trạng thái từng mục. Giọng đọc và phép đo âm lượng dùng chung cấu hình âm thanh. Từ API 29, cấu hình này chặn thu lại âm thanh qua API playback capture. Backend đối chiếu package và mã tài khoản Google Play với UID trước khi xác nhận giao dịch. Rà soát tĩnh nêu hai giới hạn còn mở: thiếu metadata gia hạn trong cache cục bộ và tình huống DataStore không ghi xong khi thu hồi consent. Chưa quan sát hai tình huống này trên thiết bị. [Tài liệu Android về audio playback capture](https://developer.android.com/media/platform/av-capture)
