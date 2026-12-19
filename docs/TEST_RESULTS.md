# TEST_RESULTS.md — Kết quả kiểm chứng thực tế

- **Thời điểm chạy**: 2026-12-19 (sau khi sửa toàn bộ phát hiện QA lần 1)
- **Nhánh**: `aio/job-6`
- **Tổng hợp tự động**: **46 test chạy / 46 đạt / 0 lỗi / 0 bỏ qua**

## 1. Android (`:engine` & `:app`)
- **Lệnh**: `.\gradlew.bat :engine:test :app:testDebugUnitTest :app:assembleDebug --no-daemon` (JDK 21.0.8, Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, compileSdk/targetSdk 36)
- **Kết quả build**: `BUILD SUCCESSFUL in 44s`
- **Artifact APK debug**: `android/app/build/outputs/apk/debug/app-debug.apk` (21,371,109 bytes)
- **Kết quả test**:
  - `vn.paymentalert.engine.CsvExporterTest`: 1/1 đạt
  - `vn.paymentalert.engine.DeduplicationKeyBuilderTest`: 2/2 đạt
  - `vn.paymentalert.engine.EntitlementStateMachineTest`: 5/5 đạt
  - `vn.paymentalert.engine.IncomingAmountRegressionTest`: **2/2 đạt** (test hồi quy của QA)
  - `vn.paymentalert.engine.NotificationProcessingPipelineTest`: 3/3 đạt
  - `vn.paymentalert.engine.OrderAmountMatcherAndAnalyticsTest`: 2/2 đạt
  - `vn.paymentalert.engine.SpeechQueueCoordinatorTest`: 1/1 đạt
  - `vn.paymentalert.engine.TransactionClassifierAndParserTest`: **5/5 đạt**
  - `vn.paymentalert.engine.VietnameseNumberConverterTest`: 4/4 đạt
  - `vn.paymentalert.app.CurrencyFormatTest`: 1/1 đạt
  - `vn.paymentalert.app.EntitlementApiClientTest`: **4/4 đạt**

## 2. Backend (`/v1` TypeScript + Firestore adapter + Play Verifier + HTTP handler)
- **Lệnh**: `cd backend; npm test` (`tsc -p tsconfig.json && node --test dist/tests/*.test.js`)
- **Kết quả**: **10/10 đạt** (142.42 ms)

## 3. Admin Web (`admin-web/`)
- **Lệnh**: `cd admin-web; npm run build; npm test`
- **Kết quả build**: Vite production build sạch (`dist/assets/index-CphgQ4nF.js`, 62.25 kB gzip)
- **Kết quả test**: Vitest **4/4 đạt**

## 4. Landing Web (`landing-web/`)
- **Lệnh**: `cd landing-web; npm run build; npm test`
- **Kết quả build**: Vite production build sạch (`dist/assets/index-kpgXUjVg.js`, 62.17 kB gzip)
- **Kết quả test**: Vitest **2/2 đạt**

## 5. Kiểm thử chưa chạy / bị chặn bên ngoài
- Firebase Auth / Firestore Emulator thực tế và `google-services.json`: chặn bởi `B02` (`BLOCKERS.md`).
- Google Play Billing sandbox / RTDN thật / Play Developer API service account: chặn bởi `B03` (`BLOCKERS.md`).
- Mẫu thông báo ngân hàng thật ẩn danh, thiết bị thật và loa Bluetooth: chặn bởi `B01`, `B05` (`BLOCKERS.md`).
- Build release AAB/APK đã ký: chặn bởi `B04` (`BLOCKERS.md`).
