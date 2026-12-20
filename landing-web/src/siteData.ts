export const SITE_PAGES = ["home", "privacy", "terms", "delete-account"] as const;

export function pageFromHash(hash: string) {
  return SITE_PAGES.find(page => `#${page}` === hash) ?? "home";
}

export function getSiteLinks(email: string, storeUrl: string) {
  const mailbox = email.trim();
  const supportEmail = /^[a-z0-9._+-]+@[a-z0-9.-]+\.[a-z]{2,}$/i.test(mailbox) &&
    !mailbox.toLowerCase().endsWith(".invalid") ? mailbox : "";
  const playStoreUrl = /^https:\/\/play\.google\.com\/store\/apps\/details\?id=vn\.paymentalert\.app$/.test(storeUrl.trim())
    ? storeUrl.trim()
    : "";
  return { supportEmail, playStoreUrl };
}

export const SITE_INFO = {
  productName: "PaymentAlert",
  slogan: "Nghe tiền đến – An tâm bán hàng.",
  ...getSiteLinks(import.meta.env?.VITE_SUPPORT_EMAIL ?? "", import.meta.env?.VITE_PLAY_STORE_URL ?? ""),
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
  {
    q: "Tôi gửi yêu cầu xóa tài khoản ở đâu?",
    a: "Trong PaymentAlert, vào Cài đặt → Quản lý thuê bao & dùng thử rồi chọn Yêu cầu xóa tài khoản. Bạn sẽ cần xác thực lại để gửi yêu cầu.",
  },
] as const;
