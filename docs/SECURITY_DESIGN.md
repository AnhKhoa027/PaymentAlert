# SECURITY_DESIGN.md & THREAT_MODEL

## Mục tiêu bảo mật
- **Local-first**: Dữ liệu giao dịch chỉ lưu cục bộ.
- **Fail-closed**: Mọi kiểm tra thiếu/mơ hồ đều từ chối xử lý.
- **Least privilege**: Không xin `QUERY_ALL_PACKAGES`, không dùng Accessibility Service, không dùng root, không ghi đè âm lượng hệ thống, không backup cloud dữ liệu tài chính.

## Threat Model tóm tắt (STRIDE)
| Rủi ro | Mối đe dọa | Biện pháp giảm thiểu |
|---|---|---|
| Spoofing | Ứng dụng giả mạo gửi thông báo chuyển khoản | Kiểm tra `packageName` + chữ ký SHA-256 trong `BankRegistry`; ngân hàng chưa xác minh bị khóa `EXPERIMENTAL` |
| Tampering | Sửa quyền thuê bao ở client hoặc gửi lại sự kiện RTDN cũ | Quyền thuê bao chỉ backend ghi; cache offline có TTL giới hạn; kiểm tra `lastEventTimeMs` |
| Repudiation | Admin thay đổi cấu hình ngân hàng không có vết | Ghi `adminAudit` append-only cho mọi thao tác thay đổi |
| Information Disclosure | Rò rỉ nội dung thông báo thô vào log/backend/Crashlytics/backup | Không lưu/log raw text; `allowBackup="false"`; Firestore rules chặn hoàn toàn collection giao dịch |
| Denial of Service | Bão thông báo gây tràn hàng đợi đọc hoặc spam API | Giới hạn độ dài hàng đợi TTS (`maxQueueSize`), giới hạn kích thước body API, validate biên |
| Elevation of Privilege | User thường truy cập `/v1/admin/*` hoặc sửa `entitlements` | RBAC phía server kiểm tra custom claims; Firestore rules `allow write: if false` cho `entitlements`/`trials`/`purchases`/`adminAudit` |

## Phòng chống giả mạo CSV (Formula Injection)
- `CsvExporter` tự động tiền tố `'` cho các ô bắt đầu bằng `=`, `+`, `-`, `@`, `\t`, `\r`.

## Chế độ đọc thử an toàn
- Mọi câu đọc thử bắt buộc mở đầu bằng `"Thông báo thử nghiệm."`.
- Không ghi vào `transactions`, `dedup_keys`, thống kê hoặc đối soát đơn hàng.
