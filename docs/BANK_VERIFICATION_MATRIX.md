# Ma trận nguồn ngân hàng · Pipeline #27

Mỗi dòng còn mở ở B01. Android mặc định không có cặp package–SHA-256 chứng thư được phê duyệt. Mỗi cặp tương lai cần bằng chứng riêng và một adapter cùng phiên bản với registry. Chỉ nguồn `VERIFIED` được phép đọc khi người dùng bật nguồn và các điều kiện phiên, đồng ý, quyền và thuê bao đều đạt.

| Bank ID | Ngân hàng | Trạng thái | Package / SHA-256 | Định dạng / adapter | Logo trong UI | Lắng nghe |
| --- | --- | --- | --- | --- | --- | --- |
| mbbank | MB Bank | EXPERIMENTAL | Chưa có | Fixture tổng hợp, 0.1.0-exp | MB | Tắt |
| vietcombank | Vietcombank | EXPERIMENTAL | Chưa có | Fixture tổng hợp, 0.1.0-exp | VCB | Tắt |
| techcombank | Techcombank | EXPERIMENTAL | Chưa có | Fixture tổng hợp, 0.1.0-exp | TCB | Tắt |
| bidv | BIDV | EXPERIMENTAL | Chưa có | Fixture tổng hợp, 0.1.0-exp | BIDV | Tắt |
| vietinbank | VietinBank | EXPERIMENTAL | Chưa có | Fixture tổng hợp, 0.1.0-exp | Chữ cái | Tắt |
| agribank | Agribank | DISABLED | Chưa có | Chưa triển khai | Chữ cái | Tắt |
| acb | ACB | DISABLED | Chưa có | Chưa triển khai | ACB | Tắt |
| tpbank | TPBank | DISABLED | Chưa có | Chưa triển khai | Chữ cái | Tắt |
| vpbank | VPBank | DISABLED | Chưa có | Chưa triển khai | Chữ cái | Tắt |
| sacombank | Sacombank | DISABLED | Chưa có | Chưa triển khai | Chữ cái | Tắt |
| vib | VIB | DISABLED | Chưa có | Chưa triển khai | Chữ cái | Tắt |
| hdbank | HDBank | DISABLED | Chưa có | Chưa triển khai | Chữ cái | Tắt |

Để nghiệm thu một nguồn, lưu bằng chứng package và signer hiện tại, phiên bản ứng dụng, hợp đồng định dạng và tập mẫu ẩn danh được cấp phép. Kiểm tra nhận diện khoản giao dịch, mã tham chiếu, quy tắc dấu phân cách và đơn vị tiền. Với mỗi nguồn, chạy cả mẫu nhận tiền và mẫu từ chối trước khi cập nhật trạng thái. Tập mẫu hiện tại chỉ dùng trong bộ test, production chưa đăng ký adapter đã xác minh.
