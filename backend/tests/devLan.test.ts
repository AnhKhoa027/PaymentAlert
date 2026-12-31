import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { test } from "node:test";
import { fileURLToPath } from "node:url";

const probe = fileURLToPath(new URL("../../scripts/probe-dev-lan.mjs", import.meta.url));

test("Dev LAN probe derives HTTPS URLs from canonical private IPv4 addresses", () => {
  for (const address of ["192.168.2.74", "10.0.0.5", "172.31.3.4"]) {
    const result = spawnSync(process.execPath, [probe, "url", address], { encoding: "utf8" });
    assert.equal(result.status, 0, result.stderr);
    assert.equal(result.stdout.trim(), `https://${address}:8443`);
  }
});

test("Dev LAN probe rejects public, loopback, wildcard, and malformed host input", () => {
  for (const address of ["8.8.8.8", "127.0.0.1", "0.0.0.0", "192.168.0.256", "10.00.0.1", "172.32.0.1", "10.0.0.1/path", "10.0.0.1:8443"]) {
    const result = spawnSync(process.execPath, [probe, "url", address], { encoding: "utf8" });
    assert.equal(result.status, 1, address);
    assert.equal(result.stdout, "", address);
  }
});
