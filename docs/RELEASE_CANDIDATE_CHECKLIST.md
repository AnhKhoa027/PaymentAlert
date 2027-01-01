# Checklist Release Candidate

## Pipeline #31

- [x] Đối chiếu baseline Git cục bộ và đủ 27 tệp #30.
- [x] Build và unit Backend, Admin Web và Landing Web theo runtime tương ứng.
- [x] Auth/Firestore Emulator, Rules, browser tích hợp và Android Preview build/test/lint.
- [x] Preflight fail-closed khi thiếu cấu hình Firebase Debug.
- [ ] GitHub và SHA-256 bản vá #30, audit registry, E2E A–E và ma trận nghiệm thu UI đầy đủ.
- [ ] Hoàn tất review và đóng các phát hiện chặn phát hành.
- [ ] Nghiệm thu môi trường thật qua B01–B03 theo hồ sơ #32.

## Pipeline #30

- [x] Đối chiếu baseline cục bộ, merge 52 tệp và tree bàn giao #29.
- [x] Kiểm thử Backend Node 22, Auth Emulator, Firestore Emulator và Security Rules.
- [ ] Xác minh GitHub `main`, PR #23 và snapshot bàn giao được nêu trong yêu cầu.
- [x] Build Preview và Emulator, lint Debug/Release, unit Engine/App và instrumentation AVD.
- [ ] Đóng gate UI thiết bị, vòng đời, TTS và E2E A–D.
- [ ] Đóng gate Web trên Node 24, advisory dependency, browser, viewport và trợ năng.
- [ ] Nhận kết quả review độc lập của Reviewer, Security, QA và Integrator.
- [ ] Xác minh APK từng profile, chữ ký, hash và bản bàn giao ở thư mục ngoài worktree trên D.
- [ ] Ghi trạng thái nghiệm thu ngoài cho B01–B03 theo bằng chứng.

Xem [kết quả nghiệm thu](PIPELINE_30_ACCEPTANCE.md) và [ma trận blocker](RELEASE_BLOCKER_MATRIX.md).
