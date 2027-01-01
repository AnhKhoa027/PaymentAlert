import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { randomUUID } from "node:crypto";
import { mkdtemp, mkdir } from "node:fs/promises";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { setTimeout as delay } from "node:timers/promises";
import { fileURLToPath } from "node:url";
import { deleteApp, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { processAccountDeletion } from "../dist/src/accountDeletion.js";
import { FirestoreBackendStore } from "../dist/src/firestoreStore.js";
import { createAdminIdentityDirectory, createFirebaseAuthVerifier, loadRuntimeConfig } from "../dist/src/runtimeConfig.js";
import { createStandaloneServer } from "../dist/src/standalone.js";

const { FIREBASE_AUTH_EMULATOR_HOST: authHost, FIRESTORE_EMULATOR_HOST: storeHost,
  GCLOUD_PROJECT: project, PAYMENTALERT_BROWSER: browser, PAYMENTALERT_ADMIN_NODE: adminNode } = process.env;
assert.match(project ?? "", /^demo-[a-z0-9-]+$/);
assert.match(authHost ?? "", /^127\.0\.0\.1:\d+$/);
assert.match(storeHost ?? "", /^127\.0\.0\.1:\d+$/);
assert.ok(browser && adminNode, "Set PAYMENTALERT_BROWSER and PAYMENTALERT_ADMIN_NODE");
const output = process.env.PAYMENTALERT_WEB_EVIDENCE ?? await mkdtemp(join(tmpdir(), "PaymentAlert-Web-"));
await mkdir(output, { recursive: true });
const { chromium } = createRequire(import.meta.url)(process.env.PAYMENTALERT_PLAYWRIGHT ?? "playwright");
const root = fileURLToPath(new URL("../../", import.meta.url));
const children = [];
const runId = randomUUID();
const email = `p31-admin-${runId}@example.invalid`;
const deletionEmail = `p31-deletion-${runId}@example.invalid`;
const merchantEmail = `p31-merchant-${runId}@example.invalid`;
const merchantUid = `synthetic-merchant-${runId}`;
const pendingDeletionUid = `synthetic-deletion-${runId}`;
const password = `Synthetic-${randomUUID()}`;
const viewports = [360, 390, 768, 1024, 1440, 1920];
let chrome;

function start(executable, args, env = process.env, cwd = root) {
  const child = spawn(executable, args, { env, cwd, windowsHide: true, stdio: "ignore" });
  child.on("error", error => process.stderr.write(`${error.message}\n`));
  children.push(child);
  return child;
}

async function waitFor(fn, label, timeout = 12_000) {
  const end = Date.now() + timeout;
  let error;
  do {
    try {
      const result = await fn();
      if (result) return result;
    } catch (failure) { error = failure; }
    await delay(150);
  } while (Date.now() < end);
  throw new Error(`Timed out: ${label}`, { cause: error });
}

async function viewport(page, width) {
  await page.setViewportSize({ width, height: width < 768 ? 850 : 1000 });
  assert.equal(await page.evaluate("document.documentElement.scrollWidth <= innerWidth"), true, `Horizontal overflow at ${width}px`);
}

async function capture(page, name) {
  await page.screenshot({ path: join(output, `${name}.png`), fullPage: true });
}

function clickText(page, selector, value) {
  return page.locator(selector).and(page.getByText(value, { exact: true })).click();
}

async function signInWithPassword(accountEmail) {
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=emulator-fixture`,
    {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ email: accountEmail, password, returnSecureToken: true }),
    },
  );
  assert.equal(response.status, 200);
  const { idToken } = await response.json();
  assert.ok(typeof idToken === "string" && idToken.length > 0);
  return idToken;
}

const firebase = initializeApp({ projectId: project }, "p29-browser");
const auth = getAuth(firebase);
const db = getFirestore(firebase);
const store = new FirestoreBackendStore(db);
const adminUrl = "http://127.0.0.1:5173";
const landingUrl = "http://127.0.0.1:5174";
const server = createStandaloneServer({
  config: loadRuntimeConfig({
    PAYMENTALERT_ENV: "emulator", FIREBASE_PROJECT_ID: project, PORT: "0",
    FIREBASE_AUTH_EMULATOR_HOST: authHost, FIRESTORE_EMULATOR_HOST: storeHost,
    PAYMENTALERT_ACCOUNT_DELETION_QUEUE: "true",
    PAYMENTALERT_ADMIN_WEB_ORIGINS: `${adminUrl},${landingUrl}`, PAYMENTALERT_RATE_LIMIT_MAX: "300",
  }),
  store, authVerifier: createFirebaseAuthVerifier(auth),
  adminIdentities: createAdminIdentityDirectory(auth),
  logger: { info() {}, warn() {}, error() {} },
});
try {
  const fixtureTime = Date.now();
  const user = await auth.createUser({ email, password });
  const deletingUser = await auth.createUser({ email: deletionEmail, password });
  await auth.createUser({ uid: merchantUid, email: merchantEmail, password });
  const deletingAccount = db.doc(`users/${deletingUser.uid}`);
  await store.readAccount(deletingUser.uid, fixtureTime, true);
  await store.saveDeletionRequestIfAbsent({
    uid: pendingDeletionUid, requestedAtMs: fixtureTime, reauthenticatedAtSec: Math.floor(fixtureTime / 1000),
    status: "PENDING",
  });
  const { port } = await server.listen();
  const backendUrl = `http://127.0.0.1:${port}`;
  const mobileHeaders = {
    authorization: `Bearer ${await signInWithPassword(merchantEmail)}`,
    "content-type": "application/json",
  };
  const syncAccount = () => fetch(`${backendUrl}/v1/account`, {
    method: "PUT", headers: mobileHeaders, body: JSON.stringify({ autoTrial: true }),
  });
  const account = await syncAccount();
  assert.equal(account.status, 200);
  const trial = await account.json();
  assert.equal(trial.uid, merchantUid);
  assert.equal(trial.entitlement.state, "TRIAL_ACTIVE");
  const repeatedAccount = await syncAccount();
  assert.equal(repeatedAccount.status, 200);
  assert.deepEqual((await repeatedAccount.json()).trial, trial.trial);
  assert.equal(trial.trial.expiresAtMs - trial.trial.activatedAtMs, 7 * 24 * 60 * 60 * 1000);

  const supportHeaders = { ...mobileHeaders, "idempotency-key": randomUUID() };
  const supportBody = JSON.stringify({ category: "setup", message: "Cần hướng dẫn cài đặt", appVersion: "0.1.0" });
  const submitSupport = () => fetch(`${backendUrl}/v1/support`, {
    method: "POST", headers: supportHeaders, body: supportBody,
  });
  const submission = await submitSupport();
  assert.equal(submission.status, 201);
  const { ticketId } = await submission.json();
  assert.equal((await db.doc(`support/${ticketId}`).get()).get("uid"), merchantUid);
  const webEnv = {
    ...process.env, VITE_API_BASE_URL: backendUrl,
    VITE_FIREBASE_PROJECT_ID: project, VITE_FIREBASE_AUTH_EMULATOR_URL: `http://${authHost}`,
  };
  for (const [app, url] of [["admin-web", adminUrl], ["landing-web", landingUrl]]) {
    start(adminNode, ["node_modules/vite/bin/vite.js", "--host", "127.0.0.1", "--strictPort"], webEnv, join(root, app));
    await waitFor(async () => (await fetch(url)).ok, app);
  }
  chrome = await chromium.launch({ executablePath: browser, headless: true, timeout: 15000 });
  const page = await chrome.newPage();
  page.setDefaultTimeout(12000);
  const pageErrors = [];
  const consoleErrors = [];
  const resourceErrors = [];
  page.on("pageerror", error => pageErrors.push(error.message));
  page.on("console", message => {
    if (message.type() === "error" && [adminUrl, landingUrl].some(origin =>
      message.location().url.startsWith(`${origin}/`))) {
      consoleErrors.push(message.text());
    }
  });
  page.on("response", response => {
    const url = new URL(response.url());
    if (response.status() >= 400 && url.hostname === "127.0.0.1" &&
        ["image", "document", "stylesheet", "script"].includes(response.request().resourceType())) {
      resourceErrors.push(`${response.status()} ${url.pathname}`);
    }
  });
  await page.context().route("**/*", route => {
    const url = new URL(route.request().url());
    return url.hostname === "127.0.0.1" || url.hostname === "localhost" ? route.continue() : route.abort();
  });
  process.stdout.write("Chrome connected.\n");
  const text = phrase => waitFor(() => page.evaluate(`document.body?.innerText.includes(${JSON.stringify(phrase)})`), phrase);
  const navigate = url => page.goto(url, { waitUntil: "domcontentloaded" });
  await navigate(landingUrl);
  await text("Tiền về, nghe là biết.");
  await text("Đang thử nghiệm");
  await page.keyboard.press("Tab");
  assert.equal(await page.evaluate("document.activeElement?.textContent"), "Đến nội dung");
  await page.keyboard.press("Enter");
  assert.equal(await page.evaluate("document.activeElement?.id"), "content");
  process.stdout.write("Landing configuration loaded.\n");
  for (const width of viewports) await viewport(page, width);
  await viewport(page, 1440);
  await capture(page, "landing-home-desktop");
  await viewport(page, 390);
  await clickText(page, "button", "Menu");
  assert.equal(await page.evaluate("document.querySelector('#main-nav').classList.contains('open')"), true);
  await clickText(page, "#main-nav a", "Hướng dẫn");
  await text("Bắt đầu trên Android");
  await capture(page, "landing-guide-mobile");
  for (const [route, title] of [["features", "Gọn việc ở quầy"], ["banks", "Nguồn ngân hàng"],
    ["faq", "Câu hỏi thường gặp"], ["privacy", "Chính sách quyền riêng tư"],
    ["terms", "Điều khoản sử dụng"], ["delete-account", "Yêu cầu xóa tài khoản"], ["support", "Hỗ trợ"]]) {
    await navigate(`${landingUrl}/#${route}`);
    await waitFor(() => page.evaluate(`location.hash === '#${route}' && [...document.querySelectorAll('main h1, main h2')].some(h => h.textContent === ${JSON.stringify(title)})`), route);
    for (const width of viewports) await viewport(page, width);
    await viewport(page, 390);
    await capture(page, `landing-${route}-mobile`);
  }
  await navigate(`${landingUrl}/missing-page`);
  await page.getByRole("heading", { name: "Không tìm thấy trang" }).waitFor();
  for (const width of viewports) await viewport(page, width);
  await page.getByRole("link", { name: "Về trang chủ", exact: true }).click();
  await text("Tiền về, nghe là biết.");
  await navigate(adminUrl);
  await text("Đăng nhập Emulator");
  await capture(page, "admin-sign-in-mobile");
  async function fillIdentity(accountEmail = email) {
    await page.getByLabel("Email tổng hợp").fill(accountEmail);
    await page.getByLabel("Mật khẩu tổng hợp").fill(password);
  }
  await fillIdentity();
  await clickText(page, "button", "Đăng nhập Emulator");
  await text("không có quyền");
  await auth.setCustomUserClaims(user.uid, { role: "super_admin" });
  await fillIdentity();
  await clickText(page, "button", "Đăng nhập Emulator");
  await text("Tài khoản đã khởi tạo");
  await page.reload();
  await text("Tài khoản đã khởi tạo");
  for (const width of viewports) await viewport(page, width);
  await viewport(page, 1440);
  await capture(page, "admin-dashboard-desktop");
  for (const [label, filename, content] of [
    ["Tài khoản & thuê bao", "accounts", merchantUid], ["Ngân hàng & Parser", "banks", "MB Bank"],
    ["Yêu cầu hỗ trợ", "support", "Cần hướng dẫn cài đặt"], ["Nhật ký audit", "audit", "Cập nhật hỗ trợ"],
    ["Yêu cầu xóa tài khoản", "deletions", pendingDeletionUid], ["Hệ thống", "system", "Phiên bản Android tối thiểu"],
  ]) {
    await clickText(page, "#admin-nav button", label);
    await text(content);
    for (const width of viewports) await viewport(page, width);
    await viewport(page, 1440);
    await capture(page, `admin-${filename}-desktop`);
    await viewport(page, 390);
    await capture(page, `admin-${filename}-mobile`);
    await viewport(page, 1440);
    if (filename === "accounts") {
      const lookup = page.getByLabel("UID hoặc email");
      const submit = page.getByRole("button", { name: "Áp dụng bộ lọc", exact: true });
      await lookup.fill("synthetic-not-found");
      await submit.click();
      await page.getByText("Chưa có tài khoản phù hợp.").waitFor();
      await lookup.fill(merchantUid);
      await submit.click();
      await clickText(page, "td button", merchantUid);
      await text("Chi tiết tài khoản");
      await capture(page, "admin-account-detail-desktop");
    }
    if (filename === "banks") {
      const row = page.getByRole("row").filter({ hasText: "MB Bank" });
      await row.getByRole("combobox").selectOption("INVESTIGATION");
      const cancelled = page.waitForEvent("dialog");
      page.once("dialog", dialog => void dialog.dismiss());
      await row.getByRole("button", { name: "Tạm dừng" }).click();
      assert.equal((await cancelled).type(), "confirm");
      assert.match(await row.innerText(), /EXPERIMENTAL/);
    }
    if (filename === "support") {
      const ticket = page.locator("li").filter({ hasText: ticketId });
      await ticket.getByLabel("Trạng thái xử lý").selectOption("CLOSED");
      await ticket.getByLabel("Lý do cập nhật").selectOption("RESOLUTION");
      page.once("dialog", dialog => void dialog.accept());
      await ticket.getByRole("button", { name: "Lưu trạng thái" }).click();
      await text("Đã lưu trạng thái yêu cầu hỗ trợ.");
      const retry = await submitSupport();
      assert.equal(retry.status, 201);
      assert.deepEqual(await retry.json(), { status: "CLOSED", ticketId });
      const adminToken = await signInWithPassword(email);
      const updateRetry = await fetch(`${backendUrl}/v1/admin/support/${ticketId}`, {
        method: "PATCH",
        headers: { authorization: `Bearer ${adminToken}`, "content-type": "application/json" },
        body: JSON.stringify({ status: "CLOSED", reason: "RESOLUTION" }),
      });
      assert.equal(updateRetry.status, 200);
      const audit = await db.collection("adminAudit").where("targetId", "==", ticketId).get();
      assert.equal(audit.size, 1);
      const event = audit.docs[0].data();
      assert.equal(event.actorUid, user.uid);
      assert.equal(event.action, "UPDATE_SUPPORT_STATUS");
      assert.equal(event.reason, "RESOLUTION");
    }
  }
  await viewport(page, 390);
  await clickText(page, ".admin-menu", "Danh mục quản trị");
  assert.equal(await page.evaluate("document.querySelector('#admin-nav').classList.contains('is-open')"), true);
  await capture(page, "admin-navigation-mobile");
  await clickText(page, "#admin-nav button", "Tổng quan");
  await text("Tài khoản đã khởi tạo");
  await capture(page, "admin-dashboard-mobile");
  await clickText(page, "button", "Giao diện tối");
  assert.equal(await page.evaluate("document.querySelector('.theme-dark') !== null"), true);
  await capture(page, "admin-dashboard-mobile-dark");
  await auth.setCustomUserClaims(user.uid, {});
  await clickText(page, "button", "Làm mới");
  await text("không còn quyền");
  await page.reload();
  await text("Đăng nhập Emulator");
  await navigate(`${landingUrl}/#delete-account`);
  await text("Xác thực Emulator và gửi yêu cầu");
  await fillIdentity(deletionEmail);
  await page.locator(".deletion-form input[type=checkbox]").check();
  await clickText(page, ".deletion-form button", "Xác thực Emulator và gửi yêu cầu");
  await text("Đã tiếp nhận.");
  assert.equal((await store.getDeletionRequest(deletingUser.uid))?.status, "PENDING");
  await capture(page, "landing-deletion-submitted-mobile");

  await auth.setCustomUserClaims(user.uid, { role: "super_admin" });
  await viewport(page, 1440);
  await navigate(adminUrl);
  await fillIdentity();
  await clickText(page, "button", "Đăng nhập Emulator");
  await clickText(page, "#admin-nav button", "Yêu cầu xóa tài khoản");
  const deletion = page.getByRole("listitem").filter({ hasText: deletingUser.uid });
  await deletion.getByText("Chờ xử lý", { exact: true }).waitFor();
  await assert.rejects(processAccountDeletion(db, {
    updateUser: auth.updateUser.bind(auth),
    async deleteUser(uid) {
      assert.equal(uid, deletingUser.uid);
      throw new Error("Synthetic transient Auth deletion failure");
    },
  }, deletingUser.uid), /Synthetic transient Auth deletion failure/);
  assert.equal((await deletingAccount.get()).exists, false);
  assert.equal((await auth.getUser(deletingUser.uid)).disabled, true);
  await clickText(page, "button", "Làm mới");
  await deletion.getByText("Đang xử lý", { exact: true }).waitFor();
  await processAccountDeletion(db, auth, deletingUser.uid);
  await processAccountDeletion(db, auth, deletingUser.uid);
  assert.deepEqual(await store.getDeletionRequest(deletingUser.uid), { status: "COMPLETED" });
  assert.equal((await store.getDeletionRequest(pendingDeletionUid))?.status, "PENDING");
  await assert.rejects(auth.getUser(deletingUser.uid), { code: "auth/user-not-found" });
  await clickText(page, "button", "Làm mới");
  await deletion.getByText("Đã hoàn tất", { exact: true }).waitFor();
  await clickText(page, "button", "Đăng xuất");
  await page.getByRole("button", { name: "Đăng nhập Emulator", exact: true }).waitFor();
  assert.deepEqual(pageErrors, []);
  assert.deepEqual(consoleErrors, []);
  assert.deepEqual(resourceErrors, []);
  process.stdout.write(`Browser integration passed. Screenshots: ${output}\n`);
} finally {
  await chrome?.close();
  for (const child of children) child.kill();
  await server.shutdown("browser_test_done");
  await deleteApp(firebase);
}
