export const SITE_PAGES = ["home", "privacy", "terms", "delete-account", "support"] as const;

const HOME_SECTIONS = new Set(["", "#features", "#guide", "#banks", "#plans", "#faq", "#content"]);

export function pageFromHash(hash: string, pathname = "/", base = "/") {
  if (pathname !== base && pathname !== `${base}index.html`) return "not-found";
  return SITE_PAGES.find(page => `#${page}` === hash) ?? (HOME_SECTIONS.has(hash) ? "home" : "not-found");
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
  productName: "Payment Alert",
  slogan: "Tiền về, nghe là biết.",
  ...getSiteLinks(import.meta.env?.VITE_SUPPORT_EMAIL ?? "", import.meta.env?.VITE_PLAY_STORE_URL ?? ""),
};

export const TARGET_BANKS = [
  { id: "mbbank", name: "MB Bank", status: "Thử nghiệm — chờ xác minh" },
  { id: "vietcombank", name: "Vietcombank", status: "Thử nghiệm — chờ xác minh" },
  { id: "techcombank", name: "Techcombank", status: "Thử nghiệm — chờ xác minh" },
  { id: "bidv", name: "BIDV", status: "Thử nghiệm — chờ xác minh" },
  { id: "vietinbank", name: "VietinBank", status: "Thử nghiệm — chờ xác minh" },
] as const;

export const FAQ_ITEMS = [
  {
    q: "Payment Alert có cần mật khẩu hay OTP ngân hàng không?",
    a: "Không. Ứng dụng chỉ đọc thông báo tiền đến từ ngân hàng bạn chọn trên thiết bị sau khi bạn cấp quyền và đồng ý rõ ràng.",
  },
  {
    q: "Thông báo ngân hàng của tôi có bị gửi lên máy chủ không?",
    a: "Không. Toàn bộ phân tích giao dịch, chống trùng và lưu lịch sử đều chạy cục bộ trên điện thoại Android của bạn.",
  },
  {
    q: "Dùng thử 7 ngày có tự động trừ tiền không?",
    a: "Tài khoản đủ điều kiện được bắt đầu dùng thử 7 ngày khi khởi tạo tài khoản. Dùng thử không tự thu phí.",
  },
  {
    q: "Vì sao tôi không nghe thấy giọng đọc?",
    a: "Kiểm tra quyền truy cập thông báo, nguồn đã chọn, âm lượng và giọng tiếng Việt trong cài đặt. Bạn có thể thử nghe ngay trong ứng dụng.",
  },
  {
    q: "Vì sao nguồn ngân hàng chưa khả dụng?",
    a: "Nguồn cần có mẫu thông báo ẩn danh được phép sử dụng và chữ ký ứng dụng đã xác minh. Các nguồn đang thử nghiệm chưa được hỗ trợ chính thức.",
  },
  {
    q: "Tôi quản lý tài khoản và thuê bao ở đâu?",
    a: "Mở Cài đặt trong ứng dụng rồi chọn Quản lý thuê bao & dùng thử. Nếu mua qua Google Play, hãy dùng cùng tài khoản Play để quản lý gia hạn.",
  },
  {
    q: "Khi hết hạn dùng thử thì lịch sử giao dịch có bị xóa không?",
    a: "Không. Khi hết hạn, ứng dụng chỉ dừng xử lý thông báo mới; bạn vẫn xem, xuất CSV và xóa lịch sử giao dịch trên máy.",
  },
  {
    q: "Tôi gửi yêu cầu xóa tài khoản ở đâu?",
    a: "Trong Payment Alert, vào Cài đặt → Quản lý thuê bao & dùng thử rồi chọn Yêu cầu xóa tài khoản. Bạn sẽ cần xác thực lại để gửi yêu cầu.",
  },
] as const;
