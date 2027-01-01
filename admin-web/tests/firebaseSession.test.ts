import { describe, expect, it, vi } from "vitest";
import { browserSessionPersistence, initializeAuth, signInWithPopup, signOut } from "@firebase/auth";
import { createFirebaseAdminSession, isFirebaseAdminConfigured, isLocalAdminEndpoint } from "../src/firebaseSession";

vi.mock("@firebase/app", () => ({ initializeApp: vi.fn() }));
vi.mock("@firebase/auth", () => ({
  browserPopupRedirectResolver: {},
  GoogleAuthProvider: class { setCustomParameters() {} },
  browserSessionPersistence: {},
  initializeAuth: vi.fn(() => ({ authStateReady: async () => undefined, currentUser: null })),
  signInWithPopup: vi.fn(),
  signOut: vi.fn(async () => undefined),
}));

const config = {
  apiKey: `AIza${"x".repeat(35)}`,
  authDomain: "paymentalert-dfcad.firebaseapp.com",
  projectId: "paymentalert-dfcad",
};

describe("Firebase Admin Web session", () => {
  it("requires the approved project and reserves loopback HTTP for development", () => {
    expect(isFirebaseAdminConfigured(config)).toBe(true);
    expect(isFirebaseAdminConfigured({ ...config, authDomain: "other.firebaseapp.com" })).toBe(false);
    expect(isLocalAdminEndpoint("http://127.0.0.1:8787", true)).toBe(true);
    expect(isLocalAdminEndpoint("http://127.0.0.1:8787", false)).toBe(false);
    expect(isLocalAdminEndpoint("http://127.0.0.1:8787@other.example", true)).toBe(false);
  });

  it("uses the role from the API and gets a fresh token from Firebase for later calls", async () => {
    const getIdToken = vi.fn().mockResolvedValueOnce("first-token").mockResolvedValueOnce("refreshed-token");
    vi.mocked(signInWithPopup).mockResolvedValueOnce({ user: { getIdToken } } as never);
    const verify = vi.fn(async () => ({ ok: true, data: { role: "support_admin" } } as const));
    const result = await createFirebaseAdminSession(config, verify).signIn();
    expect(initializeAuth).toHaveBeenCalledWith(undefined, expect.objectContaining({ persistence: browserSessionPersistence }));
    expect(verify).toHaveBeenCalledWith("first-token");
    expect(result.ok && result.data.role).toBe("support_admin");
    if (!result.ok) throw new Error("Expected a verified session");
    await expect(result.data.getToken()).resolves.toBe("refreshed-token");
    await result.data.signOut();
    expect(signOut).toHaveBeenCalledTimes(1);
  });

  it("clears the Firebase user when the API rejects an ordinary account", async () => {
    vi.mocked(signOut).mockClear();
    vi.mocked(signInWithPopup).mockResolvedValueOnce({ user: { getIdToken: async () => "ordinary-token" } } as never);
    const denied = { ok: false, status: 403, code: "FORBIDDEN", message: "Không có quyền" } as const;
    await expect(createFirebaseAdminSession(config, async () => denied).signIn()).resolves.toEqual(denied);
    expect(signOut).toHaveBeenCalledTimes(1);
  });

  it("does not request an admin session after the popup is cancelled", async () => {
    vi.mocked(signInWithPopup).mockRejectedValueOnce({ code: "auth/popup-closed-by-user" });
    const verify = vi.fn();
    await expect(createFirebaseAdminSession(config, verify).signIn()).resolves.toMatchObject({ ok: false, code: "AUTH_CANCELLED" });
    expect(verify).not.toHaveBeenCalled();
  });

  it("revalidates a restored identity before returning an admin session", async () => {
    vi.mocked(initializeAuth).mockReturnValueOnce({
      authStateReady: async () => undefined,
      currentUser: { getIdToken: async () => "restored-token" },
    } as never);
    const verify = vi.fn(async () => ({
      ok: false, status: 403, code: "FORBIDDEN", message: "Không có quyền",
    } as const));
    await expect(createFirebaseAdminSession(config, verify).restore()).resolves.toMatchObject({ ok: false, status: 403 });
    expect(verify).toHaveBeenCalledWith("restored-token");
  });
});
