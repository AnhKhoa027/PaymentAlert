# Nghiệm thu giao diện Web · Pipeline #29

## Pipeline #30

Admin bổ sung nhãn cho trường lọc tài khoản và audit, trạng thái tải/rỗng/lỗi, điều khiển phân trang và phần tử `details` mở bằng bàn phím. Landing hiển thị 404 dùng bố cục hiện có và dẫn về trang chủ. Unit test và build đã chạy trên Node 22.13. Kiểm tra trực quan, keyboard/focus, contrast và sáu kích thước màn hình vẫn chưa nghiệm thu vì Chrome headless dừng lúc khởi động GPU.

Admin bố trí sidebar desktop, menu danh mục trên màn hình nhỏ, chế độ sáng/tối và trạng thái tải, lỗi, dữ liệu rỗng. Các thao tác đổi trạng thái dùng xác nhận trình duyệt. Trang tổng quan hiển thị số liệu Backend. Danh mục tài khoản và thuê bao dùng luồng xem chi tiết trong trang.

Landing dùng bố cục mobile-first và điều hướng đoạn. Trang chính hiển thị trạng thái nguồn từ cấu hình công khai khi có kết nối. FAQ, hướng dẫn, Privacy, Terms và biểu mẫu xóa có liên kết trực tiếp bằng fragment. Tiêu đề và mô tả tìm kiếm dùng nội dung sản phẩm.

Kịch bản `backend/tests/webBrowser.integration.mjs` dùng Chrome, Playwright và dữ liệu Emulator. Truyền đường dẫn Chrome qua `PAYMENTALERT_BROWSER`, Node 24 qua `PAYMENTALERT_ADMIN_NODE`, package Playwright đã cài qua `PAYMENTALERT_PLAYWRIGHT` nếu chưa nằm trong cây package dự án. Đặt `PAYMENTALERT_WEB_EVIDENCE` ngoài worktree.

Từ `backend`, chạy `npm run build`, sau đó `firebase emulators:exec --project demo-paymentalert-p29 --only auth,firestore "node tests/webBrowser.integration.mjs"`. Kịch bản chạy riêng Vite tại 5173/5174 và kiểm tra 360, 390, 768, 1024, 1440, 1920px. Xem kết quả thực tế tại [TEST_RESULTS.md](TEST_RESULTS.md).

## Kết quả

Chrome lưu 26 ảnh desktop/mobile. Kịch bản đi qua dashboard, tài khoản, chi tiết thuê bao, ngân hàng, ticket, audit, xóa và hệ thống. Ca Web thực đã hủy xác nhận dừng ngân hàng, đóng ticket, kiểm tra kết quả lưu và gửi yêu cầu xóa tổng hợp từ Landing.

Kích thước cuộn ngang đạt ở sáu viewport cho trang chủ Landing và dashboard Admin. Các màn danh mục Admin được chụp thêm ở 390px. Kiểm tra phím Tab/Enter cho liên kết bỏ qua nội dung, menu mobile, giao diện tối và các route pháp lý. Kịch bản xác nhận không có lỗi JavaScript chưa xử lý hoặc HTTP lỗi khi tải tài nguyên chính cục bộ. Nghiệm thu với screen reader thật và Google popup thật còn mở.
