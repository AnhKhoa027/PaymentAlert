# Nghiệm thu PaymentAlert qua HTTPS LAN

Caddy phục vụ HTTPS cổng `8443` trên địa chỉ IPv4 riêng của máy và chuyển tiếp đến Node.js development ở `127.0.0.1:8788`. Node dùng ADC đã được cấp quyền trên Firebase `paymentalert-dfcad`. Giữ thư mục `backend/build/dev-lan/caddy` qua các lần khởi động để giữ CA. Chuyển APK và SHA-256 qua kênh nội bộ. Giữ khóa CA, ADC và `google-services.json` trên máy được cấp quyền.

## Khởi động và kiểm tra

Trong thư mục gốc, chuẩn bị riêng backend nếu chưa có `backend/dist/src/standalone.js`.

```powershell
Push-Location backend
npm.cmd ci
npm.cmd run build:prod
Pop-Location
```

Chạy từ PowerShell bằng tài khoản Windows đã thiết lập ADC. Dùng IPv4 hiện tại của giao diện mà điện thoại cùng kết nối. Nếu Caddy nằm ở thư mục riêng, truyền `-CaddyPath` với đường dẫn đầy đủ đến `caddy.exe`.

```powershell
ipconfig
$LanAddress = Read-Host 'IPv4 riêng hiện tại của máy chạy Caddy'
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\backend\scripts\start-dev-lan.ps1 -LanAddress $LanAddress
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\backend\scripts\test-dev-lan.ps1
```

Script kiểm tra `/health` và `/ready` qua TLS bằng CA của Caddy. `/ready` 503 nghĩa là phiên chạy chưa xác minh được Firebase Auth hoặc Firestore. Kiểm tra ADC và log tại `backend/build/dev-lan`, sau đó chạy lại script kiểm tra.

Nếu máy tính truy cập được nhưng điện thoại không kết nối được, kiểm tra điện thoại đang cùng Wi‑Fi. Nếu cần mở firewall và Wi‑Fi đang ở hồ sơ `Private`, chủ dự án chạy lệnh sau trong PowerShell có quyền quản trị. Thay đường dẫn mẫu bằng đường dẫn Caddy đang chạy.

```powershell
New-NetFirewallRule -DisplayName 'PaymentAlert Dev LAN Caddy' -Direction Inbound -Action Allow `
  -Program 'C:\duong-dan\caddy.exe' -Protocol TCP -LocalAddress $LanAddress -LocalPort 8443 `
  -RemoteAddress LocalSubnet -InterfaceAlias 'Wi-Fi' -Profile Private
```

## Build APK debug

Dùng JDK 21, Android SDK 36 và JSON Debug của `paymentalert-dfcad` cho `vn.paymentalert.app.debug`. Đặt `PAYMENTALERT_FIREBASE_CONFIG_DIR` trỏ tới thư mục ngoài Git có `debug/google-services.json`, rồi dùng keystore debug đã đăng ký với Firebase. Profile `dev-lan` đọc địa chỉ do script khởi động ghi vào `backend/build/dev-lan/lan-address.txt` và dùng cùng địa chỉ cho API URL và quy tắc TLS. Android dùng CA Caddy cho IP này trong biến thể Debug, và dùng CA hệ thống cho các kết nối khác. [Cấu hình bảo mật mạng Android](https://developer.android.com/privacy-and-security/security-config)

```powershell
Push-Location android
.\gradlew.bat '-PpaymentalertBuildProfile=dev-lan' :engine:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Android build or verification failed.' }
$out = New-Item -ItemType Directory -Force 'D:\PaymentAlert-Deliverables\Pipeline25'
$apk = Join-Path $out.FullName 'PaymentAlert-P25-Dev.apk'
Copy-Item 'app/build/dev-lan/outputs/apk/debug/app-debug.apk' $apk
$sha256 = (Get-FileHash -Algorithm SHA256 -LiteralPath $apk).Hash.ToLowerInvariant()
Set-Content -Encoding ASCII -LiteralPath "$apk.sha256" -Value "$sha256  PaymentAlert-P25-Dev.apk"
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs $apk
git rev-parse HEAD
Pop-Location
```

## Nghiệm thu B02 trên điện thoại

1. Chủ dự án kết nối điện thoại thật qua ADB và xác nhận gỡ lỗi USB. Kiểm tra `adb devices -l`, sau đó chạy `adb install -r D:\PaymentAlert-Deliverables\Pipeline25\PaymentAlert-P25-Dev.apk`.
2. Trên cùng Wi‑Fi, mở ứng dụng và chọn Google Sign-In bằng tài khoản thử đã được phép, chưa có trial. Chờ đồng bộ và kiểm tra ngày bắt đầu và hết hạn trên màn hình Dùng thử và Tài khoản.
3. Trong Firebase Console của `paymentalert-dfcad`, xác nhận người dùng thử trong Authentication. Đối chiếu `trials/{uid}` có `source = automatic_account_sync` và `expiresAtMs - activatedAtMs = 604800000`. Kiểm tra `entitlements/{uid}` có `state = TRIAL_ACTIVE` và `validUntilMs` trùng `expiresAtMs`. Đăng nhập lại và xác nhận thời điểm hết hạn không đổi.
4. Ghi kết quả B02, SHA-256 của APK và kết quả các probe. Giữ token, UID và thông tin tài khoản ngoài log nghiệm thu.

## Admin Web development

Đặt `PAYMENTALERT_ADMIN_WEB_ORIGINS` thành origin HTTPS chính xác của Admin Web trước khi khởi động backend. Đặt `PAYMENTALERT_DEV_TEST_UIDS` theo danh sách tài khoản thử đã duyệt và cấp `super_admin` cho tài khoản quản trị thử theo quy trình hiện có. Build `admin-web` với `VITE_API_BASE_URL` trỏ về Caddy và `VITE_FIREBASE_API_KEY`, `VITE_FIREBASE_AUTH_DOMAIN`, `VITE_FIREBASE_PROJECT_ID` lấy từ Firebase Web app dev được cấp quyền. Dùng `VITE_SHOW_TEST_ACCOUNTS=true` để hiện màn danh sách thử. Phục vụ `dist` trên origin HTTPS đã cấu hình và thiết lập trình duyệt tin CA Caddy theo quy trình của máy dev.

Kiểm tra `401` khi thiếu token và `403` khi tài khoản thử thường gọi API quản trị. Dùng tài khoản quản trị thử kiểm tra danh sách thử, trial, entitlement, thuê bao hiện có, ticket và audit.

## Dừng

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\backend\scripts\stop-dev-lan.ps1
```

Chủ dự án có thể gỡ quy tắc firewall `PaymentAlert Dev LAN Caddy` đã tạo sau khi nghiệm thu. Nếu địa chỉ LAN hoặc CA thay đổi, khởi động lại dịch vụ với cấu hình hiện tại, build lại và cài lại APK.
