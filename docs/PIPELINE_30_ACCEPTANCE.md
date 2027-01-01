# Nghiệm thu Pipeline #30

**`PARTIALLY_COMPLETE_BLOCKED`**

Baseline `692c12c8cdabe55f16dbbe4349b75016959c0ec1` trên `aio/job-30` trùng `main` cục bộ. Merge thay đổi 52 tệp so với parent thứ nhất. Tree `b87eac219587335ab9b9b0c7cb42f59bc9a20d29` trùng `origin/aio/job-29` cục bộ. Kho cục bộ thiếu object `5dca28804f0357c78d5a2cecace03d4c33b2526f`. GitHub chưa xác minh được vì kết nối trực tiếp thất bại và yêu cầu mở quyền bị từ chối.

| Hạng mục | Trạng thái | Bằng chứng |
| --- | --- | --- |
| Admin API tài khoản | `IMPLEMENTED_AND_VERIFIED` | Lọc kết hợp và tra chính xác email/UID, kiểm quyền, phân trang và cursor có test Node và Emulator. |
| Admin API audit | `IMPLEMENTED_AND_VERIFIED` | Action, ngày, kết quả, actor/target, RBAC và bản ghi legacy có fixture Node và Emulator. |
| Dashboard số liệu | `IMPLEMENTED_AND_VERIFIED` | Auth/Firestore Emulator đối chiếu số đếm trên fixture cô lập, gồm giá trị 0. |
| Admin giao diện | `IMPLEMENTED_NOT_VERIFIED` | Build và unit Web chạy trên Node 22.13. Browser, responsive, a11y và runtime CI chưa đạt gate. |
| Landing nội dung và 404 | `IMPLEMENTED_NOT_VERIFIED` | Unit kiểm tra phân giải đúng đường dẫn, route pháp lý, URL được phép và yêu cầu xóa. Browser và HTTP 404 từ hosting chưa kiểm chứng. |
| Android chức năng và vòng đời | `PARTIALLY_IMPLEMENTED` | Preview và Emulator build đạt, lint 0 lỗi, unit Preview 215/215, Emulator Debug 82/82 và instrumentation 3/3. Auth Emulator và hiển thị trial được xác minh trên AVD. Còn thiếu ma trận UI, TTS, TalkBack và tái tạo phiên đầy đủ. |
| Firebase-only Debug và Development | `EXTERNAL_BLOCKED` | Tìm thấy JSON Release có Android OAuth và Web OAuth. Thiếu JSON cho `vn.paymentalert.app.debug` và nghiệm thu HTTPS/Firebase. |
| Trial, entitlement, Billing và RTDN | `PARTIALLY_IMPLEMENTED` | Ca Node/Emulator dùng fixture và test double. B03 và nghiệm thu Billing trên thiết bị còn mở. |
| E2E A–D | `PARTIALLY_IMPLEMENTED` | Ca A chạy tới Android hiển thị trial và Admin API tra cứu. Auth, RBAC, ticket, audit và worker xóa có bằng chứng API/Emulator. Còn thiếu Admin Web thực tế và các chuỗi liên module B–D đầy đủ. |
| Đo hiệu năng và trợ năng | `PARTIALLY_IMPLEMENTED` | Có kích thước bundle, giới hạn đọc, số đo cold start và bộ nhớ một lượt trên AVD. Smoke UI đạt ở bố cục mặc định và 320dp/font 130%. Còn thiếu benchmark đầy đủ, listener lifecycle và viewport Web. |
| Security Freeze | `INTERNAL_BLOCKED` | RBAC, thu hồi token, Rules và bảo vệ DTO có test. Advisory dependency Web và review bảo mật độc lập còn mở. |
| Review độc lập và RC | `INTERNAL_BLOCKED` | Chưa có xác nhận độc lập và bộ bản phát hành đủ điều kiện ở thư mục bàn giao ngoài worktree. |

Hai module Web dùng chung ảnh baseline. Ảnh lớn nhất trong hai bản build là logo ngân hàng BIDV khoảng 216,64 kB. `Admin` JS ghi nhận 314,66 → 316,01 kB trước và sau lát audit, gzip 89,92 → 90,15 kB. `Landing` ở lượt cuối có JS chính 199,33 kB, gzip 63,82 kB, và chunk xóa tài khoản 164,61 kB, gzip 34,72 kB. Các số này từ Vite, chưa có benchmark trình duyệt.

Pipeline #31 có thể lấy bản vá này làm đầu vào. Để chốt RC, cần hoàn thành các gate trong [checklist](RELEASE_CANDIDATE_CHECKLIST.md), chạy lại trên snapshot bàn giao và giữ [B01–B03](RELEASE_BLOCKER_MATRIX.md) mở theo bằng chứng.
