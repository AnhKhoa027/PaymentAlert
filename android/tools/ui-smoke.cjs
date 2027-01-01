const assert = require('node:assert/strict');
const { execFileSync } = require('node:child_process');
const { mkdirSync, writeFileSync } = require('node:fs');
const path = require('node:path');

const [, , serial, output] = process.argv;
assert(serial && output, 'Usage: node android/tools/ui-smoke.cjs <emulator-serial> <output-directory>');
const adb = process.env.PAYMENTALERT_ADB || 'adb';
const target = [...(process.env.PAYMENTALERT_ADB_PORT ? ['-P', process.env.PAYMENTALERT_ADB_PORT] : []), '-s', serial];
const app = 'vn.paymentalert.app.debug';
const activity = app + '/vn.paymentalert.app.MainActivity';
const windowFile = '/data/local/tmp/paymentalert-ui.xml';

function device(...args) {
    return execFileSync(adb, [...target, ...args], { timeout: 30000, maxBuffer: 8000000, windowsHide: true });
}

function shell(...args) {
    return device('shell', ...args).toString('utf8').trim();
}

function wait(ms) {
    Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, ms);
}

function visible() {
    const dump = shell('uiautomator', 'dump', windowFile);
    if (!dump.includes('dumped to')) return [];
    const xml = device('exec-out', 'cat', windowFile).toString('utf8');
    return [...xml.matchAll(/<node\s[^>]+>/g)].flatMap(([node]) => {
        return ['text', 'content-desc'].map(attribute => ({
            label: node.match(new RegExp(attribute + '="([^"]*)"'))?.[1].trim(),
            bounds: node.match(/bounds="([^"]*)"/)?.[1].match(/\d+/g)?.map(Number),
        }));
    });
}

function findLabels(...labels) {
    let missing = labels;
    for (let attempt = 0; attempt < 4; attempt++) {
        const snapshot = visible();
        const found = labels.map(label => snapshot.find(node => typeof node.label === 'string' &&
            (label instanceof RegExp ? label.test(node.label) : node.label === label)));
        if (found.every(Boolean)) return found;
        missing = labels.filter((_, index) => !found[index]);
        wait(350);
    }
    assert.fail('Accessibility labels missing: ' + missing.join(', '));
}

function tap(label) {
    const [{ bounds: [left, top, right, bottom] }] = findLabels(label);
    shell('input', 'tap', String(Math.floor((left + right) / 2)), String(Math.floor((top + bottom) / 2)));
}

function back() {
    shell('input', 'keyevent', '4');
}

function capture(name) {
    writeFileSync(path.join(output, name + '.png'), device('exec-out', 'screencap', '-p'));
    process.stdout.write('Captured ' + name + '\n');
}

function swipeUp(start = 0.83, end = 0.30) {
    const [width, height] = shell('wm', 'size').match(/\d+x\d+/g).at(-1).split('x').map(Number);
    shell('input', 'swipe', String(width >> 1), String(Math.round(height * start)),
        String(width >> 1), String(Math.round(height * end)), '350');
}

assert.equal(shell('getprop', 'ro.kernel.qemu'), '1', 'Use a dedicated emulator');
mkdirSync(output, { recursive: true });
shell('wm', 'dismiss-keyguard');
shell('am', 'force-stop', app);
shell('am', 'start', '-W', '-n', activity);
findLabels('Payment Alert');
capture('welcome');
swipeUp();
findLabels('Tiếp tục với Google', 'Điều khoản', 'Chính sách quyền riêng tư');
tap('Tiếp tục với Google');
findLabels('Bản cài này chưa có cấu hình đăng nhập Google hợp lệ.');
capture('google-config-blocked');
tap('Xem trước ứng dụng');
findLabels('Tiền đến hôm nay', 'Chưa thể lắng nghe', 'Lịch sử', 'Thống kê');
capture('home-offline');
if (!visible().some(node => node.label === 'Mã QR nhận tiền')) swipeUp();
tap('Mã QR nhận tiền');
findLabels('Mã QR nhận tiền', 'Thêm ảnh QR');
capture('qr');
back();
tap('Lịch sử');
findLabels('Xuất lịch sử CSV', 'Lọc theo ngân hàng', 'Chưa có giao dịch phù hợp');
capture('history');
tap('Thống kê');
findLabels('Tổng thông báo tiền đến · 7 ngày', 'Theo ngày', 'Theo ngân hàng');
capture('stats');
tap('Cài đặt');
findLabels('Gói sử dụng', 'Thiết lập bán hàng', 'Ngân hàng', 'Âm thanh và giọng đọc');
capture('settings');
tap('Ngân hàng');
findLabels('Nguồn đã xác minh', /^0\/\d+$/, 'MB Bank');
capture('bank-manage');
back();
tap('Gói sử dụng');
findLabels('Gói sử dụng', 'Gói hiện tại');
capture('plus');
swipeUp();
findLabels('Khôi phục giao dịch', 'Thông tin thanh toán');
capture('plus-payment');
back();
tap('Chẩn đoán hệ thống');
findLabels('Chẩn đoán', 'Kết quả kiểm tra', 'Kiểm tra lại');
capture('diagnostics');
back();
swipeUp();
tap('Giao diện');
tap('Giao diện tối');
back();
capture('settings-dark');
tap('Trang chủ');

const fontScale = shell('settings', 'get', 'system', 'font_scale');
const previousSize = /Override size: (\d+x\d+)/.exec(shell('wm', 'size'))?.[1] ?? 'reset';
try {
    shell('settings', 'put', 'system', 'font_scale', '1.3');
    shell('wm', 'size', '840x1680');
    findLabels('Payment Alert', 'Tiền đến hôm nay', 'Trang chủ', 'Lịch sử');
    capture('home-dark-compact-large-font');
    tap('Cài đặt');
    findLabels('Gói sử dụng');
    capture('settings-dark-compact-large-font');
} finally {
    shell('wm', 'size', previousSize);
    if (fontScale === 'null') shell('settings', 'delete', 'system', 'font_scale');
    else shell('settings', 'put', 'system', 'font_scale', fontScale);
}
swipeUp();
tap('Giao diện');
tap('Giao diện tối');
shell('input', 'keyevent', '3');
wait(1000);
shell('input', 'keyevent', 'KEYCODE_ALL_APPS');
findLabels('Payment Alert');
capture('launcher');
process.stdout.write('Emulator UI smoke passed.\n');
