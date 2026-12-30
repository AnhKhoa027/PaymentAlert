# Test Results — Pipeline #24 · Counter Motion Final

## Kiểm tra tích hợp ngày 30/12/2026

- `git diff --check` và `git apply --reverse --check artifacts/p24/PaymentAlert-P24-android.patch` đều qua trên nhánh `aio/job-24`, base `6df1b17`. Logo ứng dụng, tài nguyên launcher và năm logo ngân hàng khớp DesignKit.
- Đối chiếu log Gradle hiện có và báo cáo XML cho thấy full build Preview, lint Debug/Release và assemble Debug thành công. Engine 43/43, App Debug 74/74, App Release 74/74. Lint có 0 lỗi, với 28 cảnh báo Debug và 30 cảnh báo Release. Phiên tích hợp bị chặn khi khởi chạy JDK nên chưa chạy lại các tác vụ này.
- Bản sao từ đầu ra `assembleDebug` là `PaymentAlert-P24-integrated-preview-debug.apk`. SHA-256 `4B77D8F852107D13F26B84B914B867D3F85E00217C8722FB9F27BE905C573878`. Chứng thư nhúng có SHA-256 `97087B682D3D56632FE7FA23DCC60795691F4C652F1904A89A0D11F5218F6CDE`. APK Motion Fix đã cài trong lần QA trước có SHA-256 khác và hiện thiếu tệp `.apk` tại đường dẫn ghi bên dưới. Bản Preview bàn giao ở mục này chưa được cài lại trong phiên tích hợp.

## Kiểm tra lại sau QA lần 1

| Hạng mục | Kết quả hiện tại |
|---|---|
| Gradle 8.13, JDK 21, SDK 36, profile `preview` | `BUILD SUCCESSFUL` với `build`, `:app:lintDebug`, `:app:lintRelease`, `:engine:test`, `:app:testDebugUnitTest`, `:app:testReleaseUnitTest`, `:app:assembleDebug` |
| Engine JVM | 43 test, 0 lỗi, 0 bỏ qua |
| App Debug JVM | 74 test, 0 lỗi, 0 bỏ qua |
| App Release JVM | 74 test, 0 lỗi, 0 bỏ qua |
| Lint Debug và Release | 0 lỗi, lần lượt 28 và 30 cảnh báo |
| Tái hiện và chốt chặn | JUnit tái hiện sự kiện `background` được nhận ở `STARTED` với collector cũ. Bản sửa qua các kiểm tra Accepted/Duplicate/Ignored, sai tài khoản, pause, rời Home trong Crossfade, hủy hiệu ứng, không phát lại và highlight tĩnh khi giảm chuyển động. |
| QR trên API 36, 390dp | Với cùng ảnh PNG 348px, hai vùng ảnh đo được 715×348px trước khi sửa và 715×715px sau khi sửa. Đã thử Back từ toàn màn hình về ảnh đã lưu rồi về Home. |
| Home trên API 36 | Tại 320dp với font 200%, ảnh Before ghi nhận tên app và hai nhãn tab bị cắt. Ảnh After xác nhận các nhãn xuống dòng đầy đủ và ngày có khoảng cách với tiêu đề. Đã thử thêm 320dp/130%, 390dp/100% sáng/tối và 430dp/100%. |

Các tác vụ Gradle chạy offline từ bản sao SDK, Gradle và cache trong thư mục `.gradle` của worktree. `assembleRelease` thành công. APK bàn giao dùng cấu hình `preview` Debug. Cả ba tác vụ unit test đã được chạy lại bằng `--rerun`. Engine và App cũng được biên dịch từ nguồn và chạy trực tiếp bằng JUnit.

- APK hiện tại `PaymentAlert-P24-motion-fix-preview-debug.apk` được ký bằng chứng thư Debug đã dùng ở bản bàn giao trước. `apksigner` xác nhận v2/v3 và fingerprint SHA-256 `718cc8aa42b2834a1364e2e6bebbc10967081c6dc2d0dc0086c2c82eb60e7c16`. Các mục payload khớp với đầu ra `assembleDebug`.
- SHA-256 APK `66BF36C2BD8A7759C4733D68F1A43069D7824544AE35A609D5183BEBBA38087D`. Đã cài APK này trên AVD API 36 riêng.
- Patch `PaymentAlert-P24-android.patch` chứa mã, tài nguyên và test Android đến thời điểm bàn giao, có thể áp dụng từ `6df1b17`. `git apply --reverse --check` đã qua trên worktree hiện tại.
- Clip Home ở `retest/after/home_entry.mp4`. Clip sự kiện ngân hàng Accepted và xác nhận Google trên môi trường được cấp quyền vẫn còn mở.

## Kết quả lịch sử trước bản sửa QA

- **Branch:** `aio/job-24` (dựa trên commit `6df1b17` đã merge Pipeline #23)
- **Gradle Profile:** `-PpaymentalertBuildProfile=preview` (không sửa/commit `google-services.json`, không đụng backend/B02)
- **JDK:** OpenJDK 21.0.8 (`C:\Program Files\Android\Android Studio\jbr`)
- **Android SDK:** `C:\Users\phama\AppData\Local\Android\Sdk` (AVD: `Medium_Phone_API_36.0`)

## Quality Gate
| Hạng mục | Kết quả | Chi tiết |
|---|---|---|
| `:engine:test` | **PASS** | 43 tests, 0 failures, 0 errors, 0 skipped (10 suites) |
| `:app:testDebugUnitTest` | **PASS** | 70 tests, 0 failures, 0 errors, 0 skipped (14 suites) — gồm `CounterMotionPresentationTest` mới |
| `:app:testReleaseUnitTest` | **PASS** | 70 tests, 0 failures, 0 errors, 0 skipped (14 suites) |
| `:app:lintDebug` | **PASS** | 0 errors, 0 fatal (27–28 warnings chủ yếu `IconLauncherShape`/`IconDuplicates` từ bộ PNG gốc DesignKit và `ModifierParameter`) |
| `:app:lintRelease` | **PASS** | 0 errors, 0 fatal (30 warnings, không có lỗi bảo mật/truy cập) |
| `:app:assembleDebug` | **PASS** | `BUILD SUCCESSFUL` |
| Kotlin compiler warnings | **0** | Đã dọn cảnh báo `when` thừa ở `SettingsScreen.kt` |

## APK Bàn giao
- **Đường dẫn:** `artifacts/p24/PaymentAlert-P24-preview-debug.apk`
- **Kích thước:** `25,683,544` bytes
- **SHA-256:** `E9DE44E158E13D8E4E0CD9E5817D4F9B9A30EB19BE0029B95938B8DE1B277C1B`
- **Video animation thực tế:** `artifacts/p24/after/p24_home_entry.mp4` (`162,054` bytes — quay từ emulator qua `adb screenrecord`)

## SHA-256 Tài nguyên Brand & Ngân hàng (đã đối chiếu)
- `payment_alert_logo.png`: `9978BA25DC82C1AB1811CA6A51A4683453228FCA44664F31401644DFE090BED2` (khớp `BRAND-SHA256.txt`)
- `pa_bank_vcb.png`: `EA87270D8F055758045309CD2F65B0BE3944F32CF079A4689745D9D526AF5BDF` (khớp `bank-logo-sources.json`)
- `pa_bank_mb.png`: `6A14A4B960C12E89E8BA07D33880268615D7D75F8D71C6D10BC91A1C1738B82C` (khớp)
- `pa_bank_tcb.png`: `208A6A8070EC90E4F8540317B20EC0FC3FC308BBB47C57ECFEE11105714C1897` (khớp)
- `pa_bank_acb.png`: `3B989738844E6033F703A8B26A4E475343F188408A6DF8D1D4494BA3FEA7A55B` (khớp)
- `pa_bank_bidv.png`: `7E7EF447BEB77C815F7D8F7D6510C35F885CB71231AEEE0A34871E9A22CCF11E` (khớp)

## Lệnh tái kiểm tra (PowerShell)
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "C:\Users\phama\AppData\Local\Android\Sdk"
cd D:\.aio-worktrees\PaymentAlert-job24\android
.\gradlew.bat :engine:test :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug --no-daemon -PpaymentalertBuildProfile=preview
```
