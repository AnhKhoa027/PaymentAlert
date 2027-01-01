# Ma trận quyền Admin · Pipeline #29

## Bổ sung Pipeline #30

- `GET /v1/admin/accounts` và `POST /v1/admin/accounts/search` yêu cầu `super_admin`. Tìm email hoặc UID chính xác qua body. Kết quả chỉ gồm tài khoản đã khởi tạo, với tình trạng Firebase Auth và quyền thuê bao ở các trường riêng.
- `GET /v1/admin/audit` cho `super_admin` và `readonly_analyst`. `super_admin` được xem và lọc định danh actor, target. Backend trả `403` khi `readonly_analyst` gửi hai bộ lọc này.
- Audit ngày dùng khoảng UTC `[from,to)`. Khi không lọc ngày, thứ tự theo ID để giữ bản ghi thiếu timestamp. Bộ lọc kết quả chỉ dùng giá trị lưu rõ trong audit.

| Tuyến API | Phương thức và hành động | Vai trò | Phạm vi | Audit |
| --- | --- | --- | --- | --- |
| `/v1/admin/session` | GET phiên | Bốn vai trò Admin | Vai trò khớp giữa token và danh tính Firebase hiện hành | Không |
| `/v1/admin/overview` | GET tổng quan | `super_admin`, `product_admin`, `readonly_analyst` | Chỉ số tổng hợp từ Backend và registry | Không |
| `/v1/admin/system` | GET cấu hình vận hành | `super_admin`, `product_admin`, `readonly_analyst` | Cấu hình an toàn, khả năng dịch vụ, health và readiness khi adapter cung cấp | Không |
| `/v1/admin/accounts` | GET danh sách | `super_admin` | Tài khoản đã khởi tạo. Trang có giới hạn, trả UID và ngày tạo | Không |
| `/v1/admin/accounts/search` | POST tra cứu email | `super_admin` | Tra đúng email trong body. Trả kết quả khi tài khoản đã khởi tạo | Không |
| `/v1/admin/accounts/{uid}` | GET chi tiết | `super_admin` | Danh tính Firebase tối thiểu, quyền hiệu lực, tối đa 10 revision, trạng thái xóa nếu có | Không |
| `/v1/admin/test-accounts` | GET tài khoản thử | `super_admin` | UID tổng hợp trong danh sách môi trường đã bật | Không |
| `/v1/admin/deletion-requests` | GET tiến độ xóa | `super_admin` | UID, trạng thái worker, ngày gửi và lần lỗi gần nhất nếu có | Không |
| `/v1/admin/support` | GET danh sách | `super_admin`, `support_admin` | Chủ đề cố định, mã ticket, thời gian, trạng thái | Không |
| `/v1/admin/support/{ticketId}` | GET chi tiết | `super_admin`, `support_admin` | Một ticket, dùng cùng DTO giới hạn | Không |
| `/v1/admin/support/{ticketId}` | PATCH trạng thái | `super_admin`, `support_admin` | Chuyển trạng thái tiến tới theo workflow. Yêu cầu lặp cùng trạng thái là idempotent | Thay đổi và audit trong cùng transaction |
| `/v1/admin/banks/{bankId}` | PATCH metadata | `super_admin`, `product_admin` | Dừng nguồn hoặc chỉnh metadata trong giới hạn xác minh | Thay đổi và audit trong cùng transaction |
| `/v1/admin/audit` | GET nhật ký | `super_admin`, `readonly_analyst` | Phân trang, lọc loại hành động và khoảng thời gian | Chỉ đọc |
| `/v1/config` | GET cấu hình công khai | Công khai | Phiên bản công khai, cấu hình dùng thử, registry và cờ cho phép | Không |
| `/v1/account/deletion-requests` | POST yêu cầu xóa | Chủ tài khoản xác thực lại | UID từ token, yêu cầu idempotent, worker cập nhật tiến độ | Bản ghi yêu cầu phía máy chủ |

Backend xác minh token và trạng thái thu hồi trước khi định tuyến. Vai trò thay đổi cần token mới phù hợp với vai trò hiện hành. CORS đòi origin đúng danh sách cấu hình cho thao tác Web. Firestore Rules giữ dữ liệu quản trị sau API.
