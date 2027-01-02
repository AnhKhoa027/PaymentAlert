# Payment Alert v1.0 · Blocker RC còn mở

**Pipeline #34 · `OWNER_ACTION_REQUIRED` · `PARTIALLY_COMPLETE_BLOCKED`.** `FIREBASE_DEBUG_CONFIG_BLOCKED` đã đóng sau preflight và xác minh APK. [Checklist chủ dự án](OWNER_ACTION_CHECKLIST.md)

| Gate | Phân loại | Bằng chứng thiếu để đóng |
| --- | --- | --- |
| Google Sign-In và Firebase Authentication | Thiếu thiết bị và tài khoản thử | Chạy luồng Credential Manager và xác nhận phiên Firebase, khôi phục phiên, đăng xuất, đổi tài khoản, tái tạo tiến trình. |
| `DEPENDENCY_AUDIT_EXTERNAL_BLOCKED` | Thiếu quyền truy cập hoặc snapshot | Kết quả advisory đủ cả ba lockfile. Kiểm kê cục bộ đã hoàn tất. |
| GitHub PR #27 và HEAD `main` | Thiếu quyền truy cập | Xác nhận PR đã merge và đối chiếu SHA từ runner có quyền. Git cục bộ đã xác minh. |
| E2E B và Android | Thiếu thiết bị và phiên chạy tích hợp | Mốc Android áp dụng revision, mốc TTS âm thanh dừng, đổi tài khoản trên Android, ma trận khôi phục phiên/tái tạo tiến trình/reconnect, TalkBack và TTS tiếng Việt thực tế. Bộ dịch vụ demo cần runner được duyệt. |
| Review độc lập | Chờ lượt review | Code Reviewer và Security Agent duyệt diff và hồ sơ bàn giao của #34 trong phạm vi blocker. |
| B01 · Ngân hàng | Thiếu nghiệm thu ngoài | Mẫu ẩn danh được phép, package và chứng thư thật, kết quả từng nguồn trên thiết bị. |
| B02 · Firebase/HTTPS | Thiếu cấu hình, quyền truy cập và nghiệm thu ngoài | URL HTTPS thử, project, origin, runtime IAM, tài khoản thử và bằng chứng luồng Google/Firebase/API/Firestore trên host và thiết bị. |
| B03 · Billing | Thiếu nghiệm thu ngoài | Sau B02, xác minh gói, Play track, tester, Publisher API và RTDN sandbox. |

Khi các gate nội bộ đạt và chỉ còn nghiệm thu ngoài, dùng `IMPLEMENTATION_COMPLETE_EXTERNAL_VALIDATION_REQUIRED`. Nhãn RC cần đầy đủ bằng chứng. [Báo cáo nghiệm thu](EXTERNAL_VALIDATION_REPORT.md)
