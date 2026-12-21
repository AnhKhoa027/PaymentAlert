# Rà soát bảo mật PaymentAlert Alpha

## Pipeline #11 · review độc lập

| Mức | Vị trí và nguyên nhân | Tái hiện và xác minh bản sửa |
|---|---|---|
| High | `AccountEntitlementCoordinator.kt`, logout hoặc thu hồi chờ mutex giữ qua I/O | Giữ ghi cache bằng test double rồi logout hoặc gửi snapshot thu hồi. Hàng đợi bị hủy trước khi ghi tiếp, kể cả khi coroutine gọi bị hủy. |
| High | `AccountEntitlementCoordinator.kt`, timestamp và revision trùng có thể giữ snapshot cấp quyền cũ | Dùng cùng revision và timestamp cho cấp quyền rồi thu hồi. So khớp mọi trường xác lập quyền và loại snapshot cũ. Kiểm tra thêm cache thuê bao trả phí chỉ lưu trường xác lập quyền. |
| High | `AccountEntitlementCoordinator.kt`, thứ tự bắt đầu request có thể che từ chối xác thực | Trả thành công cho request thứ hai rồi trả 401 cho request đầu trong cùng phiên. Fencing theo phiên và từ chối dứt khoát có test hồi quy. |
| High | `AccountEntitlementCoordinator.kt`, `PaymentAlertApplication.kt`, cache tài khoản cũ có thể khôi phục sau chuỗi A → B → A | Đổi UID, dọn lease của phiên trước rồi tạo lại coordinator. Test xác nhận cache cũ mất mốc offline. |
| High | `PaymentAlertApplication.kt`, DataStore có thể phát lease trước khi mở chặn và làm lỡ đặt lịch hết hạn | Giữ write sau khi cache phát. Coordinator phát tín hiệu xác minh lại sau khi mở chặn, áp dụng cho timer và UI. |
| High | `AccountEntitlementCoordinator.kt`, lỗi đọc DataStore sau khi nhận thu hồi có thể bỏ chặn quyền cũ | Test tiêm lỗi đọc, trả phản hồi cấp quyền cũ, rồi khôi phục ghi. Giữ chặn và revision thu hồi trong bộ nhớ, thử xóa lease bền vững và trả lỗi lưu trữ rõ ràng. |
| Medium | `PaymentAlertApplication.kt`, lỗi ghi trạng thái phát có thể làm dừng worker | Bắt lỗi I/O và SQLite ở từng cập nhật để tiếp tục nhận trạng thái. Code Reviewer xác minh bằng đọc mã. |

Code Reviewer và Security Reviewer đều xác nhận PASS qua đọc mã, không còn finding Critical hoặc High đã xác nhận trong phạm vi rà soát. Xem [kết quả kiểm thử](TEST_RESULTS.md).

Hai lượt độc lập kiểm tra mã nguồn và diff từ `5f21cf2`. Một lượt tập trung Android và web, một lượt tập trung ranh giới bảo mật. Kết quả dưới đây dựa trên mã, test tổng hợp và Firestore Emulator.

| Phát hiện | Xử lý và bằng chứng |
|---|---|
| Cao · TTS có thể chọn giọng cần mạng hoặc sai ngôn ngữ | Chọn giọng tiếng Việt đã cài, không yêu cầu mạng. Kiểm tra lại trước khi truyền nội dung cho TTS. JVM kiểm tra các trường hợp giọng mạng, chưa cài và sai ngôn ngữ. |
| Cao · Dữ liệu quản trị từ phiên cũ có thể xuất hiện sau đăng xuất | Giới hạn dữ liệu theo đối tượng phiên và tab, xóa trạng thái khi kết thúc phiên và bỏ phản hồi cũ. Vai trò lấy từ API đã xác thực, từng tài nguyên vẫn kiểm quyền phía server. Vitest và test router đạt. Còn kiểm tra luồng bất đồng bộ trên trình duyệt. |
| Cao · API hỗ trợ tự do có thể lưu thông báo ngân hàng | Chỉ chấp nhận cặp chủ đề/nhãn từ app và lưu nhãn do backend định nghĩa. Node kiểm tra chuỗi nhạy cảm, nội dung ngoài danh sách và luồng cập nhật ticket. |
| Cao · Sự kiện của giao dịch mua cũ có thể hạ quyền đang còn hiệu lực | Giao dịch Firestore xét các purchase của đúng UID và ưu tiên quyền còn hạn. Xác minh chủ động lấy mốc tại lúc bắt đầu đọc Play. RTDN được ưu tiên khi trùng mốc với lần đọc chủ động. Node và Firestore Emulator kiểm tra các đường đi này. |
| Cao · Quyền lưu đệm có thể tồn tại sau khi máy chủ từ chối phiên hoặc nhận yêu cầu xóa | Android chuyển sang cache rỗng theo UID và bỏ kết quả cũ đang chờ khi quyền bị xóa. Backend và Firestore chặn thao tác theo UID ngay khi có yêu cầu. Còn nghiệm thu trên Auth thật. |
| Cao · Yêu cầu xóa chỉ vào hàng đợi | Worker theo lịch vô hiệu Auth, xóa hồ sơ, trial, entitlement, purchase, ticket theo UID, rồi xóa danh tính Auth. Trạng thái `PROCESSING` được xử lý lại. Firestore Emulator và Auth double kiểm tra lỗi giữa chừng, thử lại và tài khoản khác. |
| Cao · Lý do audit và nội dung ticket cũ có thể chứa văn bản riêng tư | Hai API quản trị chỉ nhận mã lý do cố định. Phản hồi audit bỏ lý do cũ và phản hồi ticket dùng nhãn chủ đề cố định. Test Node kiểm cả GET và PATCH trên dữ liệu cũ tổng hợp. |
| Cao · Phản hồi quyền đến sai thứ tự có thể mở lại xử lý trên Android | Cache giữ snapshot có mốc server mới hơn. Nếu trùng mốc, ưu tiên từ chối. Firebase xác nhận người dùng không hợp lệ sẽ xóa cache của UID. JVM kiểm tra thứ tự và trường hợp trùng mốc. |
| Cao · Lỗi xác nhận Play vẫn trả mua thành công, gói cũ có thể khôi phục quyền | Xác nhận lỗi sẽ trả lỗi có thể thử lại. Firestore liên kết và đánh dấu gói đã bị thay thế trong cùng giao dịch, dùng hash của mã Play và kiểm tra chủ. Test double và Firestore Emulator kiểm tra thay đổi này. [Google Play Billing](https://developer.android.com/google/play/billing/security#verify) |
| Vừa · Đối soát hiển thị số tiền khi bật riêng tư | Kết quả dùng cùng định dạng che với lịch sử và thống kê. |
| Vừa · TTS có thể phát tiếp sau khi bị hủy hoặc quá thời gian chờ | Engine yêu cầu Android TTS dừng lượt chưa hoàn tất trước khi nhả audio focus. Còn nghiệm thu âm thanh trên thiết bị. |

Listener kiểm đồng ý, quyền thuê bao và danh tính nguồn trước khi đọc nội dung thông báo. Room khóa chống trùng khi ghi giao dịch. Firestore Rules chặn client ghi quyền, mua hàng và audit, đồng thời chặn truy cập thông báo thô và giao dịch ngân hàng. Firebase ID token được kiểm tra thu hồi, vai trò lấy từ claim đã xác thực. Năm ngân hàng mặc định vẫn `EXPERIMENTAL`.

Các điểm còn mở gồm kiểm kê và xử lý dữ liệu ticket/audit cũ trên hạ tầng được cấp quyền, chính sách giữ dấu `COMPLETED` theo UID, giới hạn tần suất API, thu hồi phiên khi hạ vai trò, xác thực cấu trúc phản hồi Admin Web, chính sách cặp package/chữ ký trước khi bật nhiều định danh ngân hàng, và cấu hình IAM/Play. Admin Web vẫn dùng Firebase ID token nhập thủ công. Còn xác minh OAuth, RTDN qua Pub/Sub Emulator và lịch Cloud Functions trên dev.
