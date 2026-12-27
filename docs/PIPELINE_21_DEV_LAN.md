# Nghiệm thu PaymentAlert qua HTTPS LAN

Caddy phục vụ `https://192.168.1.203:8443` trên Wi‑Fi và chuyển tiếp đến Node.js development ở `127.0.0.1:8788`. Node dùng ADC hiện có cho Firebase `paymentalert-dfcad`. Giữ thư mục `backend/build/dev-lan/caddy` qua các lần khởi động để giữ nguyên CA. Chỉ chuyển APK và SHA-256 qua kênh nội bộ. Giữ khóa CA, ADC và `google-services.json` trên máy được cấp quyền.

## Khởi động và kiểm tra

Trong thư mục gốc, chuẩn bị riêng backend nếu chưa có `backend/dist/src/standalone.js`.

```powershell
Push-Location backend
npm.cmd ci
npm.cmd run build:prod
Pop-Location
```

Chạy từ PowerShell bằng tài khoản Windows đã thiết lập ADC. Nếu Caddy nằm ở thư mục riêng, truyền `-CaddyPath` với đường dẫn đầy đủ đến `caddy.exe`.

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\backend\scripts\start-dev-lan.ps1
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\backend\scripts\test-dev-lan.ps1
```

Script kiểm tra `/health` và `/ready` qua TLS bằng CA của Caddy. `/ready` 503 nghĩa là phiên chạy chưa xác minh được Firebase Auth hoặc Firestore. Kiểm tra ADC và log tại `backend/build/dev-lan`, sau đó chạy lại script kiểm tra.

Nếu máy tính truy cập được nhưng điện thoại không kết nối được, kiểm tra điện thoại đang cùng Wi‑Fi. Nếu cần mở firewall và Wi‑Fi đang ở hồ sơ `Private`, chủ dự án chạy lệnh sau trong PowerShell có quyền quản trị. Thay đường dẫn mẫu bằng đường dẫn Caddy đang chạy.

```powershell
New-NetFirewallRule -DisplayName 'PaymentAlert Dev LAN Caddy' -Direction Inbound -Action Allow `
  -Program 'C:\duong-dan\caddy.exe' -Protocol TCP -LocalAddress 192.168.1.203 -LocalPort 8443 `
  -RemoteAddress 192.168.1.0/24 -InterfaceAlias 'Wi-Fi' -Profile Private
```

## Build APK debug

Dùng JDK 21, Android SDK 36 và JSON Debug đã cấp của Pipeline #20 tại `android/app/src/debug/google-services.json` hoặc trong thư mục cấu hình được chỉ định bằng `PAYMENTALERT_FIREBASE_CONFIG_DIR`. Giữ keystore debug đã đăng ký với Firebase. Chế độ `dev-lan` chỉ tạo biến thể Debug và đóng gói CA công khai do script khởi động xuất ra. Android kiểm tra TLS cho đúng IP bằng CA này. Các kết nối khác dùng CA hệ thống. [Cấu hình bảo mật mạng Android](https://developer.android.com/privacy-and-security/security-config)

```powershell
Push-Location android
.\gradlew.bat '-PpaymentalertBuildProfile=dev-lan' :engine:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Android build or verification failed.' }
$out = New-Item -ItemType Directory -Force 'build/pipeline21'
$apk = Join-Path $out.FullName 'PaymentAlert-P21-dev-lan.apk'
Copy-Item 'app/build/dev-lan/outputs/apk/debug/app-debug.apk' $apk
$sha256 = (Get-FileHash -Algorithm SHA256 -LiteralPath $apk).Hash.ToLowerInvariant()
Set-Content -Encoding ASCII -LiteralPath "$apk.sha256" -Value "$sha256  PaymentAlert-P21-dev-lan.apk"
Pop-Location
```

## Nghiệm thu B02 trên điện thoại

1. Chủ dự án kết nối điện thoại thật qua ADB và xác nhận gỡ lỗi USB. Kiểm tra `adb devices -l`, sau đó chạy `adb install -r .\android\build\pipeline21\PaymentAlert-P21-dev-lan.apk` từ thư mục gốc.
2. Trên cùng Wi‑Fi, mở ứng dụng và chọn Google Sign-In bằng tài khoản thử đã được phép, chưa có trial. Chờ đồng bộ và kiểm tra trạng thái dùng thử cùng thời điểm hết hạn trong ứng dụng.
3. Trong Firebase Console của `paymentalert-dfcad`, xác nhận người dùng thử trong Authentication. Đối chiếu `trials/{uid}` có `source = automatic_account_sync` và `expiresAtMs - activatedAtMs = 604800000`. Kiểm tra `entitlements/{uid}` có `state = TRIAL_ACTIVE` và `validUntilMs` trùng `expiresAtMs`. Đăng nhập lại và xác nhận thời điểm hết hạn không đổi.
4. Ghi kết quả B02, SHA-256 của APK và kết quả các probe. Giữ token, UID và thông tin tài khoản ngoài log nghiệm thu.

## Dừng

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\backend\scripts\stop-dev-lan.ps1
```

Chủ dự án có thể gỡ quy tắc firewall `PaymentAlert Dev LAN Caddy` đã tạo sau khi nghiệm thu. Nếu CA thay đổi, chạy lại build và cài lại APK.
