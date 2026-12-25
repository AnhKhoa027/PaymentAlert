# FIREBASE_INTEGRATION.md — Tích hợp Firebase Spark & Checklist

## 1. Phạm vi giữ nguyên

- Firebase Project: `paymentalert-dfcad` (hiện ở gói **Spark miễn phí**, chưa có Cloud Functions trực tuyến).
- Giữ nguyên: **Firebase Authentication** (Google Sign-In đã cấu hình ở Pipeline #14) và **Cloud Firestore** làm cơ sở dữ liệu chính.
- Giữ nguyên **Room Database** trên Android để lưu lịch sử thông báo giao dịch cục bộ.
- Không nâng cấp Blaze trong quá trình phát triển.

## 2. Nguyên tắc quyền truy cập & Bảo mật

| Lớp | Cơ chế bảo vệ |
|---|---|
| Firestore Security Rules (`backend/firestore/firestore.rules`) | Chỉ chủ sở hữu (`request.auth.uid == uid`) được đọc `entitlements/{uid}`, `trials/{uid}`, `users/{uid}`, `deletionRequests/{uid}`; từ chối mọi thao tác ghi từ client; từ chối tuyệt đối `transactions/**` và `rawNotifications/**`; `support` và `adminAudit` chỉ truy cập qua API server. |
| Firebase Auth ID Token | Server xác minh bằng `verifyIdToken(token, true)` (kiểm tra cả thu hồi token). Chỉ lấy `uid` và `role` từ token đã xác minh. |
| UID Isolation & RBAC | Admin SDK truy cập Firestore theo IAM (bỏ qua Security Rules), do đó `createApiRouter` bắt buộc kiểm tra `uid`, `role` custom claim và chặn mọi tài khoản có `deletionRequests/{uid}`. |
| `AGENTS.md` Quy tắc 5 | Quyền ghi `entitlements`, `trials`, `purchases`, `adminAudit` hiện chỉ dành cho Cloud Functions. Standalone runtime chặn bằng `503 CAPABILITY_UNAVAILABLE`, `retryable: false` cho đến khi chủ dự án duyệt cập nhật chính sách. |

## 3. IAM & ranh giới quyền thực tế (chỉ áp dụng khi được phép triển khai thật)

- **Lưu ý quan trọng về Firestore IAM**: Cloud Firestore IAM chỉ cấp quyền theo **phạm vi project hoặc database** (qua điều kiện `resource.name`), **không cấp quyền riêng theo từng collection** (như chỉ `support`). Trong khi đó, **Firestore Security Rules** chỉ áp dụng cho client SDK và **không** áp dụng cho Firebase Admin SDK.
- Hệ quả cho standalone backend:
  - Nếu cấp `roles/datastore.viewer` cho tài khoản dịch vụ standalone: chỉ đọc được dữ liệu, đảm bảo vật lý không thể ghi 4 collection hạn chế (`entitlements`, `trials`, `purchases`, `adminAudit`), nhưng đồng thời `POST /v1/support` cũng không thể ghi vào database chính.
  - Nếu cấp `roles/datastore.user` trên database chính: tài khoản dịch vụ có quyền ghi ở tầng IAM cho **mọi** collection trong database đó (việc chặn 4 collection hạn chế lúc này chỉ do lớp ứng dụng bảo đảm, không do IAM cô lập).
  - Vì vậy, hiện tại giữ **Phương án A** (Cloud Functions nắm quyền ghi hạn chế theo `AGENTS.md` quy tắc 5, standalone chặn bằng `503 CAPABILITY_UNAVAILABLE`). Nếu chủ dự án phê duyệt Phương án B (cho standalone ghi trên Spark), cần cập nhật `AGENTS.md`, dùng `roles/datastore.user` giới hạn theo database bằng IAM condition, và kiểm chứng chéo UID, RBAC bằng chính danh tính triển khai.
- Xác thực bằng Workload Identity Federation / ADC; không lưu khóa dài hạn trong repo.
- Đã sẵn sàng script `cd backend; npm run test:auth` (`backend/tests/authEmulator.integration.mjs`) để kiểm thử kết hợp Auth Emulator + Firestore Emulator qua standalone server khi có `firebase-tools`.

## 4. Checklist tích hợp & các yêu cầu bên ngoài chưa nghiệm thu

- [x] Tách runtime config 4 môi trường (`local`, `emulator`, `development`, `production`).
- [x] Standalone HTTP server dùng chung `createHttpHandler`, `createApiRouter`, `FirestoreBackendStore`.
- [x] Giữ nguyên rào chắn ghi `entitlements`/`trials`/`purchases`/`adminAudit` và `deletionRequests` trên standalone.
- [x] Tích hợp Firestore Emulator (Rules + UID isolation + restart persistence + chặn ghi hạn chế).
- [ ] **Chờ `@you`**: Quyết định giữ nguyên `AGENTS.md` quy tắc 5 (chỉ Cloud Functions ghi 4 collection hạn chế) hay duyệt cấp quyền ghi cho standalone runtime trên Spark.
- [ ] **Ngoài môi trường (B02)**: Xác minh Firebase Auth Emulator đầy đủ + Functions/Pub/Sub Emulator qua Firebase CLI (môi trường hiện có sẵn JAR Firestore Emulator, chưa cài Firebase CLI).
- [ ] **Ngoài môi trường (B02/IAM)**: Kiểm thử với service account IAM tối thiểu thật trên `paymentalert-dfcad` khi được cấp quyền.
- [ ] **Ngoài môi trường (B03)**: Google Play Console, sản phẩm thuê bao, Play Developer API verifier, RTDN Pub/Sub OIDC push và license tester.
- [ ] **Ngoài môi trường (B01/B04/B05/B06)**: Mẫu thông báo ngân hàng thật ẩn danh + chứng thư app, upload keystore release, thiết bị Android thật có giọng Việt ngoại tuyến, thông tin pháp lý chính thức.
