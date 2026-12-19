export const SITE_INFO = {
  productName: "PaymentAlert",
  slogan: "Nghe tiền đến – An tâm bán hàng.",
  supportEmail: (import.meta.env?.VITE_SUPPORT_EMAIL as string | undefined) || "support@example.invalid",
  playStoreUrl: (import.meta.env?.VITE_PLAY_STORE_URL as string | undefined) || "",
};

export const TARGET_BANKS = [
  { name: "MB Bank", status: "Thử nghiệm — chờ xác minh mẫu ẩn danh" },
  { name: "Vietcombank", status: "Thử nghiệm — chờ xác minh mẫu ẩn danh" },
  { name: "Techcombank", status: "Thử nghiệm — chờ xác minh mẫu ẩn danh" },
  { name: "BIDV", status: "Thử nghiệm — chờ xác minh mẫu ẩn danh" },
  { name: "VietinBank", status: "Thử nghiệm — chờ xác minh mẫu ẩn danh" },
] as const;

export const FAQ_ITEMS = [
  {
    q: "PaymentAlert có cần mật khẩu hay OTP ngân hàng không?",
    a: "Không. Ứng dụng chỉ đọc thông báo tiền đến từ ngân hàng bạn chọn trên thiết bị sau khi bạn cấp quyền và đồng ý rõ ràng.",
  },
  {
    q: "Thông báo ngân hàng của tôi có bị gửi lên máy chủ không?",
    a: "Không. Toàn bộ phân tích giao dịch, chống trùng và lưu lịch sử đều chạy cục bộ trên điện thoại Android của bạn.",
  },
  {
    q: "Dùng thử 7 ngày có tự động trừ tiền không?",
    a: "Không. Dùng thử 7 ngày chỉ bắt đầu khi bạn chủ động kích hoạt và không tự động thu phí khi chưa xác nhận gói thuê bao trên Google Play.",
  },
  {
    q: "Khi hết hạn dùng thử thì lịch sử giao dịch có bị xóa không?",
    a: "Không. Khi hết hạn, ứng dụng chỉ dừng xử lý thông báo mới; bạn vẫn xem, xuất CSV và xóa lịch sử giao dịch trên máy.",
  },
] as const;
