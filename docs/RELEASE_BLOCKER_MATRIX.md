# Ma trận blocker Release Candidate

## Pipeline #31

| Hạng mục | Loại | Điều kiện đóng |
| --- | --- | --- |
| B01 | Nghiệm thu ngoài | Mẫu ngân hàng đã ẩn danh, được phép dùng, cùng package và signer đã xác minh. |
| B02 | Cấu hình và nghiệm thu ngoài | Debug JSON đúng package, OAuth và SHA-256. Thử Google Sign-In và backend HTTPS trên môi trường được cấp. |
| B03 | Nghiệm thu ngoài | Play sandbox, Android Publisher API và RTDN với tài khoản thử được phép. |
| Audit và baseline remote | Quyền môi trường | Registry audit cho cả ba lockfile, PR #24 và file patch #30. |
| E2E và UI | Bằng chứng kiểm thử | Khép kín A–E qua các module, UI Android theo vòng đời và trợ năng, nghiệm thu Web còn thiếu. |
| Bàn giao | Quyền ghi | Hai thư mục D mặc định từ chối ghi. Đã dùng đường dẫn build được Git bỏ qua trong worktree. |

## Pipeline #30

| Hạng mục | Trạng thái | Bằng chứng hoặc điều kiện đóng |
| --- | --- | --- |
| B01 | `EXTERNAL_BLOCKED` | Cần mẫu thông báo thật đã ẩn danh được phép dùng, package và chứng thư ứng dụng ngân hàng. |
| B02 | `EXTERNAL_BLOCKED` | Cần cấu hình Firebase theo package/chứng thư, HTTPS development, Google Sign-In và E2E đã được phép. JSON tìm thấy chỉ chứa client Release, còn thiếu cấu hình Debug. |
| B03 | `EXTERNAL_BLOCKED` | Cần nghiệm thu Play Billing, Publisher API và RTDN trong môi trường Play đã được phép. |
| Web dependency và runtime | `INTERNAL_BLOCKED` | Cần Node ≥24.12, bản vá Vitest/Vite và audit lại lockfile trên registry. |
| Browser và thiết bị | `INTERNAL_BLOCKED` | Chrome và Edge headless lỗi GPU. AVD API 36 chạy được bằng ADB cổng riêng, còn thiếu nghiệm thu UI đầy đủ, vòng đời và E2E. |
| Bàn giao ngoài worktree | `INTERNAL_BLOCKED` | Hai thư mục D dự kiến bị từ chối và cơ chế phê duyệt trả `approval request failed`. |
| Review độc lập | `NOT_IMPLEMENTED` | Cần nhận kết quả riêng của Reviewer, Security, QA và Integrator trên bản bàn giao. |
