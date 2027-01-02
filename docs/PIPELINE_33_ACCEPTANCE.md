# Payment Alert v1.0 · Nghiệm thu Pipeline #33

**`OWNER_ACTION_REQUIRED` · `PARTIALLY_COMPLETE_BLOCKED`.** Các gate bắt buộc còn mở nên chưa gắn nhãn RC.

## Baseline và artifact

- `main` cục bộ và `aio/job-33` ở `6662ba6cdd411b0b27f528e9bee11dd4afc3f6bd`. Merge #32 chỉ thêm `docs/OWNER_ACTION_CHECKLIST.md` so với parent `7a93c24`. Tree merge `169a761fe2669c915e84fcc21d98234ad45ef49e` khớp handoff. Diff của Android, Backend và hai Web giữa parent và merge rỗng. Truy cập web đến PR #26 và GitHub API HEAD `main` không trả được dữ liệu kiểm chứng.
- Đọc bàn giao tại `D:/.aio-worktrees/PaymentAlert-job32/build/pipeline32/handoff/`. Kiểm 13/13 mục `SHA256SUMS.txt`. Xác minh lại bằng APK Signer SDK 36, cả hai APK dùng một chứng thư Debug khớp manifest và chữ ký v2 hợp lệ.
- Dùng lại hai APK Preview/Emulator theo profile và hai ZIP Web theo cấu hình #32. Kế thừa build/lint, các unit test và E2E #32 trong phạm vi nguồn đã đối chiếu. Kết quả thử mới của #33 nằm trong [TEST_RESULTS.md](TEST_RESULTS.md). Hồ sơ #33 chỉ thay đổi tài liệu. Review độc lập của #31 áp dụng cho cây mã chạy, còn review độc lập hồ sơ #32 và diff tài liệu #33 đang chờ.

## Kiểm tra ghép nối cuối

- Patch #32 khớp index khi kiểm tra áp ngược. Index không có xung đột. Ref `origin/main` cục bộ ở `282099c`, chậm 48 commit so với `main` cục bộ. Đối chiếu PR #26 và HEAD trực tuyến còn mở.
- Log tích hợp #32 xác nhận Android build thành công, Backend qua `tsc` và 67/67 test, Admin Web và Landing Web qua kiểm kiểu, Vite build và lần lượt 16/16, 6/6 test. Diff #33 chỉ gồm 9 tệp Markdown, nên dùng lại bằng chứng build và kiểm import của #32. Ba liên kết artifact #20 có sẵn trong lịch sử `TEST_RESULTS.md` trỏ tới tệp vắng mặt ở worktree hiện tại.
- Chạy lại 23/23 test JUnit quyền và TTS bằng class đã biên dịch từ nguồn #33. Kết quả xác nhận hành vi của bộ phát mô phỏng. Mốc dừng âm thanh thực tế vẫn cần đo trên thiết bị.

## Lưu trữ

Theo `DriveInfo.AvailableFreeSpace`, lúc bắt đầu C còn **34.386.321.408 B** và D còn **71.288.975.360 B**. Sau khi dừng AVD, C còn **34.367.578.112 B** và D còn **67.906.211.840 B**. Hoạt động ngoài pipeline cũng có thể làm thay đổi dung lượng toàn ổ.

Thư mục phát sinh `build/pipeline33/` nằm trong worktree trên D. Dùng SDK, Kotlin/JVM, JUnit, Node, system image và cache hiện có. AVD mới dùng chung system image với SDK và đặt dữ liệu riêng trên D. Giữ nguyên bản bàn giao để kiểm tra lại checksum. Checkpoint tài liệu dưới 2 MiB/tệp.

Ở lượt kiểm tra ghép nối cuối, dung lượng trống trước và sau kiểm thử lần lượt là **34.370.588.672 → 34.368.012.288 B** trên C và **67.826.950.144 → 67.826.208.768 B** trên D. Lượt này dùng lại class JVM và artifact trên D.

[Việc chủ dự án cần làm](OWNER_ACTION_CHECKLIST.md) · [Blocker cuối](FINAL_RELEASE_BLOCKERS.md) · [Nghiệm thu ngoài](EXTERNAL_VALIDATION_REPORT.md)
