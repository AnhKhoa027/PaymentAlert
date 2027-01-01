import { initializeApp } from "@firebase/app";
import { browserPopupRedirectResolver, browserSessionPersistence, connectAuthEmulator, GoogleAuthProvider, initializeAuth, signInWithEmailAndPassword, signInWithPopup, signOut, type Auth, type User } from "@firebase/auth";
import type { AdminApiResult } from "./api";
import type { AdminRole } from "./rbac";
export { isFirebaseWebConfigured as isFirebaseAdminConfigured, isLocalWebEndpoint as isLocalAdminEndpoint } from "../../web-firebase";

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

export function createFirebaseAdminSession(
  config: Required<FirebaseAdminConfig>,
  getSession: (token: string) => Promise<AdminApiResult<{ role: AdminRole }>>,
  emulatorUrl?: string,
) {
  let auth: Auth | undefined;
  function getAuth() {
    if (auth) return auth;
    const next = initializeAuth(initializeApp(config), {
      persistence: browserSessionPersistence,
      popupRedirectResolver: browserPopupRedirectResolver,
    });
    if (emulatorUrl) connectAuthEmulator(next, emulatorUrl, { disableWarnings: true });
    auth = next;
    return next;
  }

  async function validate(currentAuth: Auth, user: User): Promise<AdminApiResult<AdminSession>> {
    const result = await getSession(await user.getIdToken());
    if (!result.ok) {
      if (result.status === 401 || result.status === 403) await signOut(currentAuth);
      return result;
    }
    return {
      ok: true,
      data: { role: result.data.role, getToken: () => user.getIdToken(), signOut: () => signOut(currentAuth) },
    };
  }

  function authError(error: unknown): AdminApiResult<never> {
    const code = typeof error === "object" && error !== null && "code" in error ? error.code : undefined;
    const cancelled = code === "auth/popup-closed-by-user" || code === "auth/cancelled-popup-request";
    return { ok: false, status: 0, code: cancelled ? "AUTH_CANCELLED" : "AUTH_FAILED",
      message: "Đăng nhập chưa hoàn tất. Vui lòng thử lại." };
  }

  return {
    async restore() {
      try {
        const currentAuth = getAuth();
        await currentAuth.authStateReady();
        const user = currentAuth.currentUser;
        return user ? await validate(currentAuth, user) : null;
      } catch (error) {
        return authError(error);
      }
    },
    async signIn(localIdentity?: { email: string; password: string }) {
      try {
        const currentAuth = getAuth();
        if (emulatorUrl && localIdentity) {
          const { user } = await signInWithEmailAndPassword(currentAuth, localIdentity.email, localIdentity.password);
          return await validate(currentAuth, user);
        }
        const provider = new GoogleAuthProvider();
        provider.setCustomParameters({ prompt: "select_account" });
        const { user } = await signInWithPopup(currentAuth, provider);
        return await validate(currentAuth, user);
      } catch (error) {
        return authError(error);
      }
    },
  };
}
