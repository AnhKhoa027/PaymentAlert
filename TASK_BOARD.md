# TASK_BOARD.md — PaymentAlert

| Task ID | Mô tả | Vai trò | Phụ thuộc | Ưu tiên | Trạng thái | Kết quả xác minh |
|---|---|---|---|---|---|---|
| T01 | Khung monorepo, governance docs, `.env.example`, `.gitignore` | Boss/Dev | — | P0 | DONE | Đã tạo đầy đủ tài liệu & cập nhật `.gitignore` |
| T02 | Android `:engine` (JVM) — parser, classifier, dedup, VND→VN, entitlement, pipeline, order matcher, CSV | Notification Engine | T01 | P0 | DONE | `:engine:test` 22/22 PASS |
| T03 | Android `:app` — Room, DataStore, NotificationListenerService, TTS, Billing 9.2.1 scaffold, Compose M3 UI | Android Worker | T02 | P0 | DONE | `:app:testDebugUnitTest` 1/1 PASS, `:app:assembleDebug` PASS |
| T04 | Backend `/v1` (TS + Firestore Rules + RBAC + audit) | Backend Worker | T01 | P0 | DONE | `npm test` 7/7 PASS |
| T05 | Admin Dashboard (React/TS/Vite/Tailwind) | Web Worker | T04 | P1 | DONE | `npm run build` & Vitest 1/1 PASS |
| T06 | Landing Web (React/TS/Vite/Tailwind) | Web Worker | T01 | P1 | DONE | `npm run build` & Vitest 2/2 PASS |
| T07 | CI workflow & báo cáo kiểm chứng thực tế | DevOps/QA | T02..T06 | P0 | DONE | `.github/workflows/ci.yml` & `docs/TEST_RESULTS.md` |
| T08 | Xác minh mẫu ngân hàng thật, OAuth/Firebase/Play Billing thật, ký release & test thiết bị thật | Human/QA | T03, T04 | P0 | BLOCKED | Xem `BLOCKERS.md` (`B01`–`B06`) |
