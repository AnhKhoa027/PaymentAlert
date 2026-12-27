import { initializeApp } from "@firebase/app";
import { browserPopupRedirectResolver, GoogleAuthProvider, inMemoryPersistence, initializeAuth, signInWithPopup, signOut } from "@firebase/auth";
import type { AdminApiResult } from "./api";
import type { AdminRole } from "./rbac";

export interface AdminSession {
  role: AdminRole;
  getToken(): Promise<string>;
  signOut(): Promise<void>;
}

interface FirebaseAdminConfig {
  apiKey?: string;
  authDomain?: string;
  projectId?: string;
}

export function isFirebaseAdminConfigured(config: FirebaseAdminConfig): config is Required<FirebaseAdminConfig> {
  return config.projectId === "paymentalert-dfcad" &&
    config.authDomain === `${config.projectId}.firebaseapp.com` &&
    typeof config.apiKey === "string" && /^AIza[A-Za-z0-9_-]{35}$/.test(config.apiKey);
}

export function isLocalAdminEndpoint(value: string, dev: boolean) {
  return dev && /^http:\/\/(localhost|127\.0\.0\.1):[0-9]{1,5}\/?$/.test(value);
}

export async function signInFirebaseAdmin(
  config: Required<FirebaseAdminConfig>,
  getSession: (token: string) => Promise<AdminApiResult<{ role: AdminRole }>>,
): Promise<AdminApiResult<AdminSession>> {
  let auth: ReturnType<typeof initializeAuth> | undefined;
  try {
    const currentAuth = initializeAuth(initializeApp(config), {
      persistence: inMemoryPersistence,
      popupRedirectResolver: browserPopupRedirectResolver,
    });
    auth = currentAuth;
    const provider = new GoogleAuthProvider();
    provider.setCustomParameters({ prompt: "select_account" });
    const { user } = await signInWithPopup(currentAuth, provider);
    const result = await getSession(await user.getIdToken());
    if (!result.ok) {
      await signOut(currentAuth);
      return result;
    }
    return {
      ok: true,
      data: { role: result.data.role, getToken: () => user.getIdToken(), signOut: () => signOut(currentAuth) },
    };
  } catch (error) {
    if (auth) await signOut(auth).catch(() => undefined);
    const cancelled = typeof error === "object" && error !== null && "code" in error &&
      (error.code === "auth/popup-closed-by-user" || error.code === "auth/cancelled-popup-request");
    return {
      ok: false, status: 0, code: cancelled ? "AUTH_CANCELLED" : "AUTH_FAILED",
      message: "Đăng nhập Google chưa hoàn tất. Vui lòng thử lại.",
    };
  }
}
