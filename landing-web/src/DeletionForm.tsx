import { initializeApp } from "@firebase/app";
import { browserPopupRedirectResolver, connectAuthEmulator, GoogleAuthProvider, inMemoryPersistence, initializeAuth, signInWithEmailAndPassword, signInWithPopup, signOut, type Auth } from "@firebase/auth";
import { useState } from "react";
import { isFirebaseWebConfigured, isLocalWebEndpoint } from "../../web-firebase";
import { DELETION_STATES, requestDeletion } from "./deletionApi";

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? "";
const emulatorUrl = import.meta.env.VITE_FIREBASE_AUTH_EMULATOR_URL ?? "";
const firebase = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY as string | undefined,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN as string | undefined,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID as string | undefined,
};
const project = firebase.projectId ?? "";
const emulator = isLocalWebEndpoint(API_BASE, import.meta.env.DEV) && isLocalWebEndpoint(emulatorUrl, import.meta.env.DEV) &&
  /^demo-[a-z0-9-]+$/.test(project);
const config = emulator ? { projectId: project, apiKey: "demo-key", authDomain: "localhost" }
  : API_BASE.startsWith("https://") && isFirebaseWebConfigured(firebase) ? firebase : null;
let auth: Auth | undefined;

export default function DeletionForm() {
  const [confirmed, setConfirmed] = useState(false);
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<{ ok: boolean; message: string } | null>(null);
  if (!config) return <p>Yêu cầu trực tuyến hiện chưa khả dụng. Bạn có thể gửi yêu cầu trong ứng dụng theo hướng dẫn bên dưới.</p>;
  const settings = config;

  async function submit(form: HTMLFormElement) {
    if (!confirmed || busy) return;
    setBusy(true);
    setResult(null);
    try {
      if (!auth) {
        const next = initializeAuth(initializeApp(settings, "payment-alert-deletion"), {
          persistence: inMemoryPersistence, popupRedirectResolver: browserPopupRedirectResolver,
        });
        if (emulator) connectAuthEmulator(next, emulatorUrl, { disableWarnings: true });
        auth = next;
      }
      const fields = new FormData(form);
      const email = fields.get("email");
      const password = fields.get("password");
      const provider = new GoogleAuthProvider();
      provider.setCustomParameters({ prompt: "select_account" });
      const { user } = emulator && typeof email === "string" && typeof password === "string"
        ? await signInWithEmailAndPassword(auth, email, password) : await signInWithPopup(auth, provider);
      const response = await requestDeletion(API_BASE, await user.getIdToken(), emulator);
      if (response.ok) {
        setConfirmed(false);
        setResult({ ok: true, message: DELETION_STATES[response.status] });
      } else {
        setResult({ ok: false, message: response.status === 401
          ? "Cần đăng nhập lại bằng tài khoản Payment Alert để gửi yêu cầu."
          : "Chưa xác nhận được yêu cầu. Hãy thử lại hoặc gửi từ trong ứng dụng." });
      }
    } catch {
      setResult({ ok: false, message: "Chưa xác nhận được yêu cầu. Kiểm tra kết nối và thử lại." });
    } finally {
      if (auth) await signOut(auth).catch(() => undefined);
      setBusy(false);
    }
  }

  return <form className="deletion-form" onSubmit={event => { event.preventDefault(); void submit(event.currentTarget); }}>
    {emulator && <p>Firebase Emulator · Chỉ dùng danh tính tổng hợp.</p>}
    <p>{emulator ? "Yêu cầu áp dụng cho danh tính thử nghiệm bạn xác thực." : "Chọn đúng tài khoản Google đang dùng với Payment Alert."}</p>
    {emulator && <>
      <label>Email tổng hợp <input name="email" type="email" autoComplete="username" maxLength={254} required /></label>
      <label>Mật khẩu tổng hợp <input name="password" type="password" autoComplete="current-password" maxLength={128} required /></label>
    </>}
    <label><input type="checkbox" checked={confirmed} disabled={busy} onChange={event => setConfirmed(event.target.checked)} />
      Tôi xác nhận muốn gửi yêu cầu xóa tài khoản.</label>
    <button className="button primary" disabled={!confirmed || busy}>
      {busy ? "Đang xử lý…" : emulator ? "Xác thực Emulator và gửi yêu cầu" : "Xác thực bằng Google và gửi yêu cầu"}
    </button>
    {result && <p role={result.ok ? "status" : "alert"}>{result.message}</p>}
  </form>;
}
