import { lazy, Suspense, useEffect, useRef, useState } from "react";
import { bankLogo, logo } from "../../web-brand";
import { loadPublicConfig, type SiteConfig } from "./publicConfig";
import { FAQ_ITEMS, pageFromHash, SITE_INFO, TARGET_BANKS } from "./siteData";

const SECTIONS = [
  ["home", "Trang chủ"], ["features", "Tính năng"], ["guide", "Hướng dẫn"],
  ["banks", "Ngân hàng"], ["plans", "Gói sử dụng"], ["support", "Hỗ trợ"],
];
const LEGAL = [["privacy", "Quyền riêng tư"], ["terms", "Điều khoản"], ["support", "Hỗ trợ"], ["delete-account", "Yêu cầu xóa tài khoản"]];
const FEATURES = [
  ["Đọc tiền đến bằng tiếng Việt", "Nghe số tiền từ thông báo đủ điều kiện qua loa điện thoại hoặc Bluetooth."],
  ["Lịch sử và thống kê", "Xem lịch sử trên máy và tổng hợp theo ngày, theo múi giờ Việt Nam."],
  ["Ca bán hàng", "Theo dõi thông báo phát sinh trong ca để tiện kiểm đếm khi bàn giao."],
  ["Đối chiếu số tiền", "So số tiền mong đợi với thông báo nhận được. Kiểm tra ứng dụng ngân hàng khi cần xác nhận."],
  ["Mã QR nhận tiền", "Mở mã QR đã lưu trên máy để khách quét khi thanh toán."],
  ["Quyền riêng tư", "Bạn chọn nguồn được nghe và có thể tắt quyền truy cập thông báo trong Android."],
];
const API_BASE = import.meta.env.VITE_API_BASE_URL ?? "";
const DeletionForm = lazy(() => import("./DeletionForm"));

export function App() {
  const [hash, setHash] = useState(() => window.location.hash);
  const base = import.meta.env.BASE_URL;
  const page = pageFromHash(hash, window.location.pathname, base);
  const pageLink = (id: string) => page === "not-found" ? `${base}#${id}` : `#${id}`;
  const [menu, setMenu] = useState(false);
  const [config, setConfig] = useState<SiteConfig | null>(null);
  const [loadingConfig, setLoadingConfig] = useState(Boolean(API_BASE));
  const [failedConfig, setFailedConfig] = useState(false);
  const mainRef = useRef<HTMLElement>(null);

  useEffect(() => {
    const sync = () => { setHash(window.location.hash); setMenu(false); };
    window.addEventListener("hashchange", sync);
    return () => window.removeEventListener("hashchange", sync);
  }, []);
  useEffect(() => {
    const section = hash.slice(1);
    const destination = SECTIONS.some(([id]) => id === section) || section === "faq"
      ? document.getElementById(section) : null;
    if (destination) destination.scrollIntoView();
    else if (hash) window.scrollTo(0, 0);
    if (hash || page === "not-found") (destination ?? mainRef.current)?.focus({ preventScroll: true });
  }, [hash, page]);
  useEffect(() => {
    if (!API_BASE) return;
    const controller = new AbortController();
    void loadPublicConfig(API_BASE, controller.signal, import.meta.env.DEV)
      .then(data => { if (!controller.signal.aborted) setConfig(data); })
      .catch(() => { if (!controller.signal.aborted) setFailedConfig(true); })
      .finally(() => { if (!controller.signal.aborted) setLoadingConfig(false); });
    return () => controller.abort();
  }, []);

  return <>
    <a className="skip" href="#content" onClick={event => {
      event.preventDefault();
      mainRef.current?.focus();
    }}>Đến nội dung</a>
    <header className="site-header">
      <div className="wrap header-inner">
        <a className="brand" href={pageLink("home")}><img src={logo} width="48" height="48" alt="" />Payment Alert</a>
        <button type="button" className="menu-button" aria-expanded={menu} aria-controls="main-nav"
          onClick={() => setMenu(open => !open)}>{menu ? "Đóng menu" : "Menu"}</button>
        <nav id="main-nav" aria-label="Điều hướng chính" className={menu ? "nav open" : "nav"}>
          {SECTIONS.map(([id, label]) => <a key={id} href={pageLink(id)}
            aria-current={page !== "not-found" && (hash === `#${id}` || (!hash && id === "home")) ? "location" : undefined}
            onClick={() => setMenu(false)}>{label}</a>)}
        </nav>
      </div>
    </header>
    <main id="content" ref={mainRef} tabIndex={-1}>
      {page === "home" ? <>
        <section id="home" tabIndex={-1} className="hero">
          <div className="wrap hero-inner">
            <div>
              <p className="eyebrow">Ứng dụng Android cho cửa hàng nhỏ</p>
              <h1>{SITE_INFO.slogan}</h1>
              <p className="lead">Nghe thông báo chuyển khoản đến bằng tiếng Việt ngay tại quầy. Dành cho quán ăn, quán cà phê và hộ kinh doanh.</p>
              <div className="hero-actions">
                <a className="button primary" href="#guide">Xem cách dùng</a>
                {SITE_INFO.playStoreUrl && <a className="button" href={SITE_INFO.playStoreUrl}>Tải trên Google Play</a>}
              </div>
              {!SITE_INFO.playStoreUrl && <p className="muted">Chưa có liên kết tải chính thức.</p>}
            </div>
            <figure className="preview">
              <div className="preview-brand"><img src={logo} width="54" height="54" alt="" /> Payment Alert</div>
              <p className="eyebrow">Thông báo tiền đến</p>
              <strong>120.000 ₫</strong>
              <p>“Bạn vừa nhận một trăm hai mươi nghìn đồng.”</p>
              <figcaption>Minh họa giao diện · Số tiền tổng hợp</figcaption>
            </figure>
          </div>
        </section>
        <section id="features" tabIndex={-1} className="wrap section">
          <h2>Gọn việc ở quầy</h2>
          <div className="features">{FEATURES.map(([title, description]) => <div key={title}>
            <h3>{title}</h3><p>{description}</p>
          </div>)}</div>
        </section>
        <section id="guide" tabIndex={-1} className="guide">
          <div className="wrap section guide-inner">
            <div><h2>Bắt đầu trên Android</h2><p>Payment Alert đọc thông báo đủ điều kiện. Hãy kiểm tra số dư hoặc sao kê trên ứng dụng ngân hàng khi cần xác nhận giao dịch.</p></div>
            <ol>
              <li><strong>Đọc và đồng ý phạm vi xử lý.</strong> Bật quyền truy cập thông báo trong cài đặt Android khi bạn sẵn sàng.</li>
              <li><strong>Chọn nguồn đã xác minh.</strong> Các nguồn đang thử nghiệm chưa đọc thông báo thực tế.</li>
              <li><strong>Chọn giọng tiếng Việt.</strong> Thử nghe trước và kiểm tra âm lượng hoặc loa Bluetooth.</li>
            </ol>
          </div>
        </section>
        <section id="banks" tabIndex={-1} className="wrap section">
          <h2>Nguồn ngân hàng</h2>
          <p>Chỉ nguồn đã xác minh mẫu thông báo và chữ ký ứng dụng mới đủ điều kiện hỗ trợ.</p>
          {loadingConfig && <p role="status">Đang tải trạng thái nguồn…</p>}
          {!loadingConfig && !config && <p className="muted">{failedConfig ? "Chưa tải được trạng thái hiện tại. Danh sách dưới đây là nguồn từng được đưa vào thử nghiệm." : "Danh sách nguồn mục tiêu đang chờ xác minh."}</p>}
          {config?.banks.length === 0 && <p>Chưa có nguồn ngân hàng trong cấu hình.</p>}
          <ul className="banks">{(config?.banks ?? (loadingConfig ? [] : TARGET_BANKS)).map(bank => {
            const src = bankLogo(bank.id);
            return <li key={bank.id}>{src && <img src={src} alt="" width="44" height="44" loading="lazy" />}
              <div><strong>{bank.name}</strong><span>{bank.status}</span></div></li>;
          })}</ul>
        </section>
        <section id="plans" tabIndex={-1} className="wrap section">
          <div className="plans"><h2>Dùng thử {config?.trialDurationDays ?? 7} ngày</h2>
            <p>Tài khoản đủ điều kiện bắt đầu dùng thử khi khởi tạo tài khoản. Dùng thử không tự thu phí. Giá thuê bao được hiển thị trong Google Play khi gói có thể mua.</p></div>
        </section>
        <section id="faq" tabIndex={-1} className="wrap section faq">
          <h2>Câu hỏi thường gặp</h2>
          {FAQ_ITEMS.map(item => <details key={item.q}><summary>{item.q}</summary><p>{item.a}</p></details>)}
          <p><a href="#support">Xem cách liên hệ hỗ trợ</a> · <a href="#delete-account">Yêu cầu xóa tài khoản</a></p>
        </section>
      </> : <article className="wrap section legal">
        {page === "privacy" && <>
          <h1>Chính sách quyền riêng tư</h1><p className="notice">Bản nháp cần chủ dự án rà soát trước khi công bố.</p>
          <p>Payment Alert xử lý thông báo ngân hàng và lưu lịch sử giao dịch cục bộ trên Android. Bạn chọn nguồn ứng dụng và có thể thu hồi quyền truy cập thông báo trong cài đặt.</p>
          <p>Firebase Authentication quản lý danh tính. Máy chủ quản lý bản dùng thử, quyền thuê bao, chủ đề hỗ trợ và yêu cầu xóa tài khoản. Nội dung thông báo thô và lịch sử giao dịch không được gửi lên máy chủ.</p>
          <p><a href="#delete-account">Xem cách xóa tài khoản và dữ liệu</a>.</p>
        </>}
        {page === "terms" && <>
          <h1>Điều khoản sử dụng</h1><p className="notice">Bản nháp cần chủ dự án rà soát trước khi công bố.</p>
          <p>Payment Alert đọc thông báo chuyển khoản trên Android để hỗ trợ người bán. Hãy dùng kênh chính thức của ngân hàng để xác nhận giao dịch.</p>
          <p>Dùng thử dành cho tài khoản đủ điều kiện. Khi có thuê bao qua Google Play, bạn quản lý thanh toán và gia hạn trong Google Play.</p>
        </>}
        {page === "delete-account" && <>
          <h1>Yêu cầu xóa tài khoản</h1>
          <Suspense fallback={<p role="status">Đang tải biểu mẫu…</p>}><DeletionForm /></Suspense>
          <h2>Gửi yêu cầu trong ứng dụng</h2>
          <ol>
            <li>Mở <strong>Cài đặt → Quản lý thuê bao &amp; dùng thử</strong> trong Payment Alert.</li>
            <li>Chọn <strong>Yêu cầu xóa tài khoản</strong> và xác thực lại bằng tài khoản đang dùng.</li>
            <li>Để xóa lịch sử trên thiết bị, mở Giao dịch và dùng chức năng xóa lịch sử. Bạn có thể tắt quyền truy cập thông báo trong cài đặt Android.</li>
          </ol>
          <p>Máy chủ tiếp nhận yêu cầu để xử lý. Nếu bạn có thuê bao, hãy quản lý gia hạn trong Google Play.</p>
        </>}
        {page === "support" && <>
          <h1>Hỗ trợ</h1>
          <p>Mở mục Hỗ trợ trong Payment Alert và chọn chủ đề phù hợp. Giữ OTP, mật khẩu và thông báo ngân hàng trên thiết bị.</p>
          {SITE_INFO.supportEmail && <p>Email hỗ trợ <a href={`mailto:${SITE_INFO.supportEmail}`}>{SITE_INFO.supportEmail}</a></p>}
          <p><a href="#faq">Câu hỏi thường gặp</a> · <a href="#delete-account">Yêu cầu xóa tài khoản</a></p>
        </>}
        {page === "not-found" && <>
          <h1>Không tìm thấy trang</h1>
          <p>Kiểm tra lại địa chỉ hoặc quay về trang chủ Payment Alert.</p>
          <p><a className="button primary" href={pageLink("home")}>Về trang chủ</a></p>
        </>}
      </article>}
    </main>
    <footer><div className="wrap footer-inner">
      <p>© Payment Alert{config ? ` · Mã phiên bản Android ${config.latestVersionCode}` : ""}</p>
      <nav aria-label="Thông tin hỗ trợ">{LEGAL.map(([id, label]) => <a href={pageLink(id)} key={id}
        aria-current={page === id ? "page" : undefined}>{label}</a>)}</nav>
    </div></footer>
  </>;
}
