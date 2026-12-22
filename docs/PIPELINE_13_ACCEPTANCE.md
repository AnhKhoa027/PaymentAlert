# Nghiệm thu PaymentAlert · Pipeline 13

## Nguyên nhân Google Sign-In

Đã kiểm tra APK bàn giao Pipeline 12, SHA-256 `DA4FB96E7D00A79B89141E6B39E655D0BFC77D300D1E54201FE3AC701F368017`. `aapt2` xác nhận package `vn.paymentalert.app.debug`, thiếu `default_web_client_id`, `google_app_id`, `google_api_key` và `project_id`. DEX thiếu cả Firebase Android App ID lẫn Web OAuth Client ID. Pipeline 12 không áp dụng Google Services plugin và dùng các biến môi trường để tạo `FirebaseOptions`. Firebase Auth không khởi tạo trong bản bàn giao, nên app dừng trước bước mở Credential Manager. Đăng ký lại fingerprint của riêng APK đó sẽ không bổ sung các giá trị đã thiếu lúc build.

| APK đã kiểm tra | SHA-1 của chứng thư | SHA-256 của chứng thư |
| --- | --- | --- |
| Bàn giao Pipeline 12 | `08:CE:01:E3:04:CE:19:A5:32:3A:CE:F8:67:35:24:D3:1E:82:08:67` | `97:08:7B:68:2D:3D:56:63:2F:E7:FA:23:DC:C6:07:95:69:1F:4C:65:2F:19:04:A8:9A:0D:11:F5:21:8F:6C:DE` |
| APK cũ đang có trên emulator 5562 | `93:B8:17:35:EA:CB:B8:A0:C4:6F:6F:93:61:EC:CF:2A:43:A8:CD:96` | `D2:16:86:2F:FB:02:96:CD:52:C9:27:88:AB:A5:B2:EE:7A:77:2A:93:4D:65:28:32:CC:D4:EC:D4:7D:45:12` |
| Pipeline 13, debug | `E9:07:F0:C2:03:2A:5F:2E:59:A4:12:E1:E3:8F:DA:19:A0:3E:A3:04` | `50:A7:BF:2D:F8:EC:3E:D0:B7:72:CC:7C:FE:A3:E2:6A:C6:76:6A:36:49:90:46:A9:EF:1D:74:31:74:9F:0E:AC` |

APK cũ trên emulator có SHA-256 `079D7D1003C1C60CD77F5D65B14E331E39AD6D850179919E9CAEE63219D41DAC`. Chưa đối chiếu APK trên điện thoại chủ dự án. `signingReport` của release trả về `Config: null` vì workspace thiếu cấu hình keystore release. Merged manifest của debug và release chứa FirebaseInitProvider và `usesCleartextTraffic="false"`.

Pipeline 13 áp dụng Google Services plugin. Khi có JSON khớp variant, app dùng tùy chọn Firebase từ resource và dùng `default_web_client_id` cho Credential Manager. Plugin chọn Web OAuth client trong cấu hình khớp package. Nếu JSON có Firebase App ID nhưng thiếu Web OAuth client, app từ chối Sign-In và không ghép một client ID từ môi trường khác. Bản cũ dùng biến môi trường vẫn được hỗ trợ khi variant không có JSON. Tên FirebaseApp `paymentalert` được giữ để tiếp tục dùng phiên đã lưu nếu cấu hình dự án vẫn khớp. [Firebase Authentication cho Android](https://firebase.google.com/docs/auth/android/google-signin)

### Checklist cho quản trị viên Firebase dev

1. Xác nhận Firebase project cho Android và project mà Cloud Functions được phép đang chạy. Cloud Functions dùng Firebase Admin `verifyIdToken(token, true)` và trả entitlement theo UID từ token. Đặt `PAYMENTALERT_API_BASE_URL` thành URL HTTPS của API dev tương ứng. Kiểm tra `/v1/entitlement` qua cùng dự án.
2. Namespace là `vn.paymentalert.app`. Có hai build variant, không có product flavor. `debug` có application ID `vn.paymentalert.app.debug`, `release` có application ID `vn.paymentalert.app`. Chạy `:app:signingReport` và `apksigner verify --print-certs <APK>` trên bản sẽ cài. Đăng ký SHA-1 và SHA-256 của chứng thư đó cho đúng ứng dụng Firebase. Bản lấy từ Play dùng fingerprint của chứng thư Play App Signing. Bản release cục bộ chỉ có chữ ký khi có cấu hình keystore release được phép.
3. Bật Google trong Firebase Authentication, xác nhận màn hình đồng ý và tài khoản thử OAuth. Tải lại JSON từ Firebase, đặt vào `android/app/src/debug/google-services.json`. Dùng `android/app/src/release/google-services.json` cho release khi được cấp phép. Giữ tệp ngoài Git. Sau khi tạo hoặc thay chứng thư cần lấy lại JSON.
4. Từ `android`, chạy `./gradlew.bat -PpaymentalertRequireGoogleServices=true :app:processDebugGoogleServices :app:assembleDebug`. Kiểm tra `app/build/generated/res/google-services/debug/values/values.xml` và `aapt2 dump resources <APK>` cho `default_web_client_id` cùng các resource Firebase. Đối chiếu resource với OAuth client loại Web trong project. Android OAuth client xác minh package và chứng thư. Giữ tệp JSON cho build variant cần nghiệm thu.
5. Cài bản dev trên thiết bị Google Play được phép. Xác nhận lần lượt Credential Manager → Google ID credential → Firebase Auth → Firebase ID token → Cloud Functions → entitlement. Mở lại ứng dụng để kiểm tra khôi phục phiên, sau đó kiểm tra đổi tài khoản, đăng xuất và phiên bị thu hồi. Kiểm tra gói trước và sau khi mạng mất trong giới hạn cache. Không chép token hoặc thông tin tài khoản vào evidence.

**BLOCKED ngoài repo** · Môi trường hiện chưa có JSON Firebase dev, API dev tương ứng hoặc phiên thử được cấp phép. Đăng nhập Google thật, chuỗi xác thực backend và khôi phục phiên thật chờ các đầu vào này.

## Ma trận ngân hàng

**Ngân hàng đã hỗ trợ thực tế: chưa có.** Mẫu tổng hợp kiểm tra engine không chứng minh tương thích với ứng dụng ngân hàng.

| Ưu tiên | Ngân hàng | Hiển thị | Bằng chứng còn thiếu |
| --- | --- | --- | --- |
| 1 | MB Bank | Đang hoàn thiện | A, B, C |
| 1 | Vietcombank | Đang hoàn thiện | A, B, C |
| 1 | Techcombank | Đang hoàn thiện | A, B, C |
| 1 | BIDV | Đang hoàn thiện | A, B, C |
| 1 | VietinBank | Đang hoàn thiện | A, B, C |
| 2 | Agribank | Chưa hỗ trợ | A, B, C |
| 2 | ACB | Chưa hỗ trợ | A, B, C |
| 2 | TPBank | Chưa hỗ trợ | A, B, C |
| 2 | VPBank | Chưa hỗ trợ | A, B, C |
| 2 | Sacombank | Chưa hỗ trợ | A, B, C |
| 2 | VIB | Chưa hỗ trợ | A, B, C |
| 2 | HDBank | Chưa hỗ trợ | A, B, C |

Nguồn Google Play xác nhận các package công khai của nhóm ưu tiên 1. Các định danh này mới được đối chiếu ở cấp danh mục phân phối:

- MB Bank có package `com.mbmobile`. [MB Bank trên Google Play](https://play.google.com/store/apps/details?id=com.mbmobile)
- VCB Digibank có package `com.VCB`. [VCB Digibank trên Google Play](https://play.google.com/store/apps/details?id=com.VCB)
- Techcombank Mobile có package `vn.com.techcombank.bb.app`. [Techcombank Mobile trên Google Play](https://play.google.com/store/apps/details?id=vn.com.techcombank.bb.app)
- BIDV SmartBanking có package `com.vnpay.bidv`. [BIDV SmartBanking trên Google Play](https://play.google.com/store/apps/details?id=com.vnpay.bidv)
- VietinBank iPay có package `com.vietinbank.ipay`. [VietinBank iPay trên Google Play](https://play.google.com/store/apps/details?id=com.vietinbank.ipay)

- **A** Nguồn phân phối chính thức, package, version name/code, SHA-256 chứng thư ký và cách xác minh trên thiết bị được phép.
- **B** Mẫu đã ẩn danh và được phép dùng cho tiền vào, tiền ra, OTP, quảng cáo, số dư, ngoại tệ và thông báo mơ hồ. Giữ dấu phân cách, dấu tiền, đơn vị và thứ tự dòng. Thay giá trị nhận diện bằng dữ liệu tổng hợp trước khi bàn giao.
- **C** Kết quả NotificationListener → parser → Room → TTS theo từng phiên bản app ngân hàng. Ghi chứng cứ ca đến, ca loại bỏ, chống trùng, nối lại listener và thu hồi consent/quyền thuê bao. Chỉ dùng môi trường thử đã được phép, không cần giao dịch tiền thật.

Parser dùng trong APK phải được đăng ký riêng cho từng ngân hàng. Pipeline kiểm tra package/chữ ký, consent, entitlement, ngân hàng do người dùng chọn và ID/phiên bản parser trước khi đọc nội dung thông báo. Các parser thử nghiệm hiện chỉ có đường chạy kiểm thử. Ghi nhận chứng cứ trước khi đưa ngân hàng vào nhóm Đã hỗ trợ.

## Thiết kế và bảo mật

- [Bản thiết kế Welcome, Trang chủ, Cài đặt và Pro](pipeline13-preview.html). Thiết kế giữ một thẻ tổng tiền, ba thao tác nhanh và điều hướng bốn tab. Bản Android giữ lối vào xem trước từ Welcome để tiếp tục truy cập các tiện ích cục bộ.
- Ảnh trước nằm trong `build/pipeline13/before/`. Các tệp `final-*.png` được lấy từ lần nghiệm thu Pipeline 12 và có tên gốc.
- UI nhận giá từ ProductDetails đã truy vấn và giữ nguyên công đoạn xác minh giao dịch mua ở backend. Kiểm thử bằng Play license tester chờ cấu hình Play được phép. [Google Play Billing](https://developer.android.com/google/play/billing/integrate)
- Dữ liệu ngân hàng và lịch sử vẫn nằm trên thiết bị. TTS hủy qua luồng cũ. Các đường ghi entitlement, Firestore Rules, quyền quản trị, giới hạn kết nối release và kiểm tra UID của backend giữ nguyên.

## Kết quả bàn giao

- APK debug tích hợp ở `build/pipeline13/PaymentAlert-job13-integrated-debug.apk` có SHA-256 `21B226DFBF4AE38FE75384C5F6C89AF6D75BE04082FF1F7D299E8440C0F6D60A`. Hash khớp với đầu ra Gradle và APK trên emulator `emulator-5568`. Release đã build dạng unsigned.
- Checkpoint dựa trên commit `74e4b7960f4fb964e9271e3e8d2decae8d613c50`. Patch và danh sách tệp ở `build/pipeline13/integrator-fresh.patch` và `build/pipeline13/integrator-fresh-changed-files.txt`.
- Android `build`, lint debug và lint release đều đạt. Đã chạy lại 39 test engine, 47 test app debug và 47 test app release. Backend đạt 23 test, Admin Web đạt 9 test và Landing Web đạt 4 test. Cả ba build web/backend đều đạt. Xem `build/pipeline13/integrator-fresh.log`, `build/pipeline13/integrator-retest.log` và các log `recheck-*.log`.
- `:app:processDebugGoogleServices` với chế độ yêu cầu cấu hình từ chối build vì thiếu `google-services.json`. APK debug dùng cho nghiệm thu giao diện thiếu `default_web_client_id` và các tài nguyên Firebase. Xem `build/pipeline13/integrator-fresh-google-required.log`.
- Script `android/tools/ui-smoke.cjs` đạt trên emulator API 36, 1080×2400 px ở 420 dpi. Phạm vi gồm nhãn trợ năng, điều hướng từ Welcome đến Trang chủ, QR, Lịch sử, Thống kê, Cài đặt, Ngân hàng, Pro và Chẩn đoán, trạng thái thiếu cấu hình Google và giá Play, launcher, giao diện tối, cỡ màn hình 320 dp và cỡ chữ 1,3×. Script dùng phím Android `KEYCODE_ALL_APPS` để mở danh sách ứng dụng. Chạy với Node.js, ADB và emulator riêng dùng APK debug chưa cấu hình Firebase, mở đầu ở Welcome với giao diện sáng. Đối số lần lượt là serial emulator và thư mục ảnh. Log ở `build/pipeline13/integrator-launcher-fix-ui.log`.
- Hình so sánh Welcome, Trang chủ, Cài đặt và Pro của APK tích hợp ở `build/pipeline13/integrator-fresh-comparison.png`. Ảnh gốc ở `build/pipeline13/before/` và `build/pipeline13/integrator-fresh-ui/`. Đối chiếu với bản thiết kế cho thấy Welcome đã căn giữa, số tiền đứng đầu Trang chủ, nhóm Cài đặt gọn hơn và Pro hiển thị trạng thái thiếu giá Google Play. Ở chiều ngang 320 dp và cỡ chữ 1,3×, hàng điều khiển dịch vụ và tên tiện ích dài xuống dòng.
- Kiểm thử bằng mẫu tổng hợp xác nhận kiểm tra consent, entitlement, nguồn gửi, đúng ID và phiên bản parser, chống trùng, nối lại listener và dừng đọc. Unit test cache entitlement theo tài khoản, hủy TTS và Admin RBAC đều đạt. Bộ kiểm thử Firestore Rules trên emulator chưa được chạy trong lượt tích hợp.
- **BLOCKED trên thiết bị vật lý được phép** · Google Sign-In thành công, khôi phục phiên thật, chuỗi Firebase ID token → backend → entitlement, mua/khôi phục gói bằng Play license tester và luồng nhận diện ngân hàng thật đều còn chờ dữ liệu hay môi trường được nêu ở trên. Số ngân hàng đã nghiệm thu trên thiết bị thật là 0.
