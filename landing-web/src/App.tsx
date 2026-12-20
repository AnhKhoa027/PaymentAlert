import { useEffect, useRef, useState } from "react";
import { FAQ_ITEMS, pageFromHash, SITE_INFO, TARGET_BANKS } from "./siteData";

const NAVIGATION = {
  home: "Trang chủ",
  privacy: "Quyền riêng tư",
  terms: "Điều khoản",
  "delete-account": "Xóa tài khoản",
} as const;

export function App() {
  const [page, setPage] = useState(() => pageFromHash(window.location.hash));
  const previousPage = useRef(page);
  const mainRef = useRef<HTMLElement>(null);

  useEffect(() => {
    function handleNavigation() {
      setPage(pageFromHash(window.location.hash));
    }
    window.addEventListener("hashchange", handleNavigation);
    return () => window.removeEventListener("hashchange", handleNavigation);
  }, []);

  useEffect(() => {
    if (previousPage.current === page) return;
    previousPage.current = page;
    window.scrollTo(0, 0);
    mainRef.current?.focus({ preventScroll: true });
  }, [page]);

  return (
    <div className="min-h-screen bg-white text-slate-900">
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/95 backdrop-blur">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-4 px-6 py-4">
          <a href="#home" className="text-left">
            <span className="text-lg font-bold text-merchant">{SITE_INFO.productName}</span>
            <span className="block text-xs text-slate-600">{SITE_INFO.slogan}</span>
          </a>
          <nav aria-label="Điều hướng chính" className="flex flex-wrap gap-4 text-sm">
            {Object.entries(NAVIGATION).map(([id, label]) => (
              <a key={id} href={`#${id}`} aria-current={page === id ? "page" : undefined} className="hover:text-merchant">
                {label}
              </a>
            ))}
          </nav>
        </div>
      </header>

      <main ref={mainRef} tabIndex={-1} className="mx-auto max-w-5xl px-6 py-10">
        {page === "home" && (
          <div className="space-y-14">
            <section className="rounded-3xl bg-emerald-50 p-8 md:p-12">
              <p className="inline-block rounded-full bg-white px-3 py-1 text-xs font-semibold text-merchant">
                Ứng dụng Android • Xử lý cục bộ (Local-first)
              </p>
              <h1 className="mt-4 text-3xl font-bold tracking-tight text-slate-900 md:text-5xl">
                {SITE_INFO.slogan}
              </h1>
              <p className="mt-4 max-w-2xl text-base text-slate-700 md:text-lg">
                Biến điện thoại Android sẵn có thành trợ lý đọc thông báo chuyển khoản đến bằng tiếng Việt cho quán ăn, cà phê, tạp hóa và hộ kinh doanh nhỏ — không cần mua loa thanh toán riêng, không cần đăng nhập ngân hàng.
              </p>
              <div className="mt-6 flex flex-wrap gap-3">
                {SITE_INFO.playStoreUrl ? (
                  <a
                    href={SITE_INFO.playStoreUrl}
                    className="rounded-xl bg-merchant px-6 py-3 text-sm font-semibold text-white hover:opacity-95"
                  >
                    Tải trên Google Play
                  </a>
                ) : (
                  <span className="rounded-xl border border-emerald-200 bg-white px-5 py-3 text-sm font-medium text-emerald-900">
                    Chưa có liên kết tải trên Google Play
                  </span>
                )}
              </div>
              <p className="mt-4 text-xs text-slate-600">
                PaymentAlert không phải ngân hàng, không phải trung gian thanh toán và không xác nhận quyết toán giao dịch chính thức.
              </p>
            </section>

            <section>
              <h2 className="text-2xl font-bold">Cách hoạt động (3 bước)</h2>
              <div className="mt-6 grid gap-4 md:grid-cols-3">
                <div className="rounded-2xl border border-slate-200 p-5">
                  <p className="text-sm font-bold text-merchant">Bước 1</p>
                  <h3 className="mt-1 font-semibold">Đọc và đồng ý quyền riêng tư</h3>
                  <p className="mt-2 text-sm text-slate-600">Ứng dụng giải thích rõ phạm vi xử lý trước khi bạn tự bật quyền truy cập thông báo trên Android.</p>
                </div>
                <div className="rounded-2xl border border-slate-200 p-5">
                  <p className="text-sm font-bold text-merchant">Bước 2</p>
                  <h3 className="mt-1 font-semibold">Phân tích tại chỗ & chống trùng</h3>
                  <p className="mt-2 text-sm text-slate-600">Chỉ nhận diện thông báo tiền đến hợp lệ, tự loại bỏ OTP, quảng cáo, tin chuyển đi và tránh đọc lặp.</p>
                </div>
                <div className="rounded-2xl border border-slate-200 p-5">
                  <p className="text-sm font-bold text-merchant">Bước 3</p>
                  <h3 className="mt-1 font-semibold">Đọc tiếng Việt & lưu lịch sử</h3>
                  <p className="mt-2 text-sm text-slate-600">Đọc số tiền rõ ràng qua loa điện thoại/Bluetooth và thống kê tại máy theo múi giờ Việt Nam.</p>
                </div>
              </div>
            </section>

            <section>
              <h2 className="text-2xl font-bold">Ngân hàng mục tiêu</h2>
              <p className="mt-2 text-sm text-slate-600">
                Trạng thái hỗ trợ thực tế sẽ chỉ được chuyển sang “Đã xác minh” sau khi kiểm tra mẫu thông báo ẩn danh được phép và chữ ký ứng dụng chính thức.
              </p>
              <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {TARGET_BANKS.map((bank) => (
                  <div key={bank.name} className="rounded-xl border border-slate-200 p-4">
                    <p className="font-semibold">{bank.name}</p>
                    <p className="mt-1 text-xs text-amber-800">{bank.status}</p>
                  </div>
                ))}
              </div>
            </section>

            <section>
              <h2 className="text-2xl font-bold">Gói sử dụng (tham khảo)</h2>
              <p className="mt-2 text-sm text-slate-600">
                Giá hiển thị thực tế khi thanh toán luôn lấy trực tiếp từ Google Play Billing.
              </p>
              <div className="mt-4 grid gap-4 md:grid-cols-3">
                <div className="rounded-2xl border border-emerald-200 bg-emerald-50 p-5">
                  <h3 className="font-semibold">Dùng thử 7 ngày</h3>
                  <p className="mt-2 text-2xl font-bold text-merchant">0 đ</p>
                  <p className="mt-2 text-sm text-slate-700">Kích hoạt chủ động, không cần thanh toán trước, không tự động trừ tiền.</p>
                </div>
                <div className="rounded-2xl border border-slate-200 p-5">
                  <h3 className="font-semibold">Gói tháng (đề xuất)</h3>
                  <p className="mt-2 text-2xl font-bold">19.000 đ/tháng</p>
                  <p className="mt-2 text-sm text-slate-600">Quản lý và hủy gia hạn bất cứ lúc nào trên Google Play.</p>
                </div>
                <div className="rounded-2xl border border-slate-200 p-5">
                  <h3 className="font-semibold">Gói năm (đề xuất)</h3>
                  <p className="mt-2 text-2xl font-bold">149.000 đ/năm</p>
                  <p className="mt-2 text-sm text-slate-600">Tiết kiệm hơn cho cửa hàng dùng lâu dài.</p>
                </div>
              </div>
            </section>

            <section>
              <h2 className="text-2xl font-bold">Câu hỏi thường gặp</h2>
              <div className="mt-4 space-y-3">
                {FAQ_ITEMS.map((item) => (
                  <details key={item.q} className="rounded-xl border border-slate-200 p-4">
                    <summary className="cursor-pointer font-semibold">{item.q}</summary>
                    <p className="mt-2 text-sm text-slate-600">{item.a}</p>
                  </details>
                ))}
              </div>
            </section>
          </div>
        )}

        {page === "privacy" && (
          <article className="prose max-w-none space-y-4">
            <h1 className="text-3xl font-bold">Chính sách quyền riêng tư (Bản nháp)</h1>
            <p className="text-sm text-amber-800">Lưu ý: Tài liệu cần rà soát pháp lý Việt Nam và Google Play Data Safety trước khi phát hành chính thức.</p>
            <p>PaymentAlert xử lý thông báo ngân hàng cục bộ trên thiết bị. Nội dung thông báo thô không được lưu trữ lâu dài, không ghi nhật ký và không gửi lên máy chủ, nền tảng phân tích hay dịch vụ AI.</p>
            <p>Dữ liệu đồng bộ với máy chủ chỉ giới hạn ở tài khoản đăng nhập (Firebase Authentication), trạng thái dùng thử 7 ngày, trạng thái xác minh thuê bao Google Play, yêu cầu hỗ trợ (không chứa OTP/nội dung chuyển khoản thô) và yêu cầu xóa tài khoản.</p>
          </article>
        )}

        {page === "terms" && (
          <article className="space-y-4">
            <h1 className="text-3xl font-bold">Điều khoản sử dụng (Bản nháp)</h1>
            <p className="text-sm text-amber-800">Lưu ý: Tài liệu cần thẩm định pháp lý trước khi công bố thương mại.</p>
            <p>PaymentAlert là tiện ích hỗ trợ đọc thông báo chuyển khoản trên Android, không phải tổ chức tín dụng, không phải đơn vị trung gian thanh toán và không đảm bảo tính đầy đủ hay quyết toán cuối cùng của giao dịch ngân hàng.</p>
            <p>Người bán cần đối chiếu ứng dụng ngân hàng chính thức khi có giao dịch giá trị cao hoặc có dấu hiệu nghi ngờ.</p>
          </article>
        )}

        {page === "delete-account" && (
          <article className="space-y-4">
            <h1 className="text-3xl font-bold">Hướng dẫn xóa tài khoản & dữ liệu</h1>
            <ol className="list-decimal space-y-2 pl-6 text-slate-700">
              <li><strong>Xóa dữ liệu cục bộ trên máy</strong>: Vào ứng dụng PaymentAlert → Giao dịch → biểu tượng thùng rác để xóa toàn bộ lịch sử giao dịch, hoặc gỡ cài đặt ứng dụng.</li>
              <li><strong>Thu hồi quyền nghe thông báo</strong>: Vào Cài đặt Android → Quyền truy cập thông báo → tắt PaymentAlert.</li>
              <li><strong>Yêu cầu xóa tài khoản đám mây</strong>: Vào PaymentAlert → Cài đặt → Quản lý thuê bao &amp; dùng thử, chọn Yêu cầu xóa tài khoản và xác thực lại để gửi yêu cầu.</li>
            </ol>
            {SITE_INFO.supportEmail && (
              <p className="text-sm text-slate-600">
                Bạn cũng có thể liên hệ <a className="underline" href={`mailto:${SITE_INFO.supportEmail}`}>{SITE_INFO.supportEmail}</a>.
              </p>
            )}
          </article>
        )}
      </main>

      <footer className="border-t border-slate-200 bg-slate-50">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-4 px-6 py-6 text-xs text-slate-600">
          <p>
            © PaymentAlert
            {SITE_INFO.supportEmail && <> · <a className="underline" href={`mailto:${SITE_INFO.supportEmail}`}>Liên hệ hỗ trợ</a></>}
          </p>
          <p>Không lưu mật khẩu/OTP ngân hàng • Không gửi lịch sử giao dịch lên cloud</p>
        </div>
      </footer>
    </div>
  );
}
