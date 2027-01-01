# Hướng dẫn Landing Web · Pipeline #29

Từ `landing-web`, dùng Node từ 24.12.0 và chạy `npm ci`, `npm run build`, `npm test`. Đầu ra nằm trong `dist`. `npm run dev -- --host 127.0.0.1` phục vụ Vite tại cổng 5174.

- `VITE_API_BASE_URL` nối cấu hình công khai và yêu cầu xóa tài khoản. Landing đọc các trường cần dùng từ `GET /v1/config` và cho biết khi trạng thái nguồn chưa cập nhật.
- `VITE_PLAY_STORE_URL` chỉ nhận liên kết Google Play đúng package. Bản build thiếu cấu hình hiển thị trạng thái chưa có liên kết tải chính thức. Email hỗ trợ chỉ xuất hiện khi được cung cấp hợp lệ qua `VITE_SUPPORT_EMAIL`.
- Trang xóa tài khoản tải Firebase Auth khi người dùng mở trang. Web dùng phiên trong bộ nhớ và xác thực Google trước khi gửi yêu cầu theo UID của chính tài khoản đó. Trang luôn có hướng dẫn gửi trong ứng dụng. Cấu hình Emulator dùng chung với [Admin Web](ADMIN_PORTAL_ARCHITECTURE.md).
- Privacy và Terms đang là bản nháp cần chủ dự án duyệt trước khi công bố. Mô tả kiến trúc tách dữ liệu thiết bị, danh tính và quyền thuê bao.
- Ảnh minh họa dùng dữ liệu tổng hợp. Logo Payment Alert và logo ngân hàng có sẵn được nhập trực tiếp từ tài nguyên đã duyệt. VietinBank hiện hiển thị tên vì kho mã nguồn thiếu logo tương ứng.
