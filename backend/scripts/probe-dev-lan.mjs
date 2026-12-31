import { readFileSync } from "node:fs";
import { get } from "node:https";
import { isIPv4 } from "node:net";
import { checkServerIdentity } from "node:tls";

const [mode, address, caPath] = process.argv.slice(2);
const baseUrl = `https://${address}:8443`;

function isPrivateAddress(value) {
  if (!isIPv4(value)) return false;
  const [first, second] = value.split(".").map(Number);
  return first === 10 || (first === 172 && second >= 16 && second <= 31) ||
    (first === 192 && second === 168);
}

function request(path, ca, identityCheck = checkServerIdentity) {
  return new Promise((resolve, reject) => {
    const req = get(`${baseUrl}${path}`, {
      ca,
      agent: false,
      rejectUnauthorized: true,
      checkServerIdentity: identityCheck,
    }, (res) => {
      let body = "";
      res.setEncoding("utf8");
      res.on("data", (chunk) => {
        body += chunk;
        if (body.length > 4096) req.destroy(new Error("Unexpected HTTPS probe response size"));
      });
      res.on("error", reject);
      res.on("end", () => resolve({ status: res.statusCode, body }));
    });
    req.on("error", reject);
    req.setTimeout(4500, () => req.destroy(new Error("HTTPS probe timed out")));
  });
}

async function checkHealth(ca) {
  const response = await request("/health", ca);
  if (response.status !== 200) throw new Error("Unexpected health status");
  const health = JSON.parse(response.body);
  if (health.status !== "ok" || health.env !== "development" || health.projectId !== "paymentalert-dfcad") {
    throw new Error("Unexpected backend environment");
  }
}

async function checkReadiness(ca) {
  const response = await request("/ready", ca);
  if (response.status !== 200 || JSON.parse(response.body).status !== "ready") {
    throw new Error("Firebase readiness failed");
  }
}

async function checkAccess(ca) {
  const response = await request("/v1/entitlement", ca);
  if (response.status !== 401) throw new Error("Entitlement must require a Firebase token");

  try {
    await request("/health", ca, (_host, certificate) => checkServerIdentity("wrong-host.invalid", certificate));
  } catch (error) {
    if (error.code === "ERR_TLS_CERT_ALTNAME_INVALID") return;
    throw error;
  }
  throw new Error("TLS verification accepted the wrong hostname");
}

try {
  if (!isPrivateAddress(address)) throw new Error("Expected a private LAN IPv4 address");
  if (mode === "url") {
    process.stdout.write(`${baseUrl}\n`);
  } else {
    if (!["health", "ready", "test"].includes(mode) || !caPath) throw new Error("Invalid probe arguments");
    const ca = readFileSync(caPath);
    if (mode !== "ready") await checkHealth(ca);
    if (mode !== "health") await checkReadiness(ca);
    if (mode === "test") await checkAccess(ca);
  }
} catch (error) {
  if (mode !== "health") process.stderr.write(`LAN HTTPS probe failed (${error.code ?? error.name}).\n`);
  process.exitCode = 1;
}
