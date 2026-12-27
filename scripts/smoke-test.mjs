#!/usr/bin/env node
// End-to-end check through the gateway, as a real client would do it. Needs the `local` demo data.
// Usage: node scripts/smoke-test.mjs [gateway-url]      (takes up to ~90 s: one-time codes work only once)
import { createECDH, createHash, createHmac, createCipheriv, randomBytes, randomUUID } from "node:crypto";
import assert from "node:assert/strict";

const base = process.argv[2] ?? "http://localhost:8080";
const b64 = (v) => Buffer.from(v).toString("base64url");
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function call(method, path, { token, body, headers } = {}) {
  const res = await fetch(base + path, {
    method,
    headers: {
      ...(body && { "Content-Type": "application/json" }),
      ...(token && { Authorization: `Bearer ${token}` }),
      ...headers,
    },
    body: body && JSON.stringify(body),
  });
  const json = res.headers.get("content-type")?.includes("json");
  return { status: res.status, body: json ? await res.json() : null, headers: res.headers };
}

// JWE compact, ECDH-ES + A256GCM (RFC 7518). The browser does the same with the jose library.
function encryptPassword(jwk, password) {
  const ecdh = createECDH("prime256v1");
  const pub = ecdh.generateKeys();
  const epk = { kty: "EC", crv: "P-256", x: b64(pub.subarray(1, 33)), y: b64(pub.subarray(33)) };
  const shared = ecdh.computeSecret(
    Buffer.concat([Buffer.from([4]), Buffer.from(jwk.x, "base64url"), Buffer.from(jwk.y, "base64url")]));
  const u32 = (n) => { const b = Buffer.alloc(4); b.writeUInt32BE(n); return b; };
  const alg = Buffer.from("A256GCM");
  const key = createHash("sha256")
    .update(Buffer.concat([u32(1), shared, u32(alg.length), alg, u32(0), u32(0), u32(256)])).digest();
  const header = b64(JSON.stringify({ alg: "ECDH-ES", enc: "A256GCM", kid: jwk.kid, epk }));
  const iv = randomBytes(12);
  const cipher = createCipheriv("aes-256-gcm", key, iv).setAAD(Buffer.from(header));
  const claims = JSON.stringify({ password, iat: Math.floor(Date.now() / 1000) });
  const ct = Buffer.concat([cipher.update(claims), cipher.final()]);
  return [header, "", b64(iv), b64(ct), b64(cipher.getAuthTag())].join(".");
}

const startedAt = Date.now();
let lastStep = 0;
const SECRET = Buffer.from("48656c6c6f21deadbeef48656c6c6f21deadbeef", "hex"); // JBSWY3DPEHPK3PXP twice
async function otp() {
  let step = Math.max(Math.floor(Date.now() / 30000) - 1, lastStep + 1);
  while (step > Math.floor(Date.now() / 30000) + 1) await sleep(1000);
  lastStep = step;
  const msg = Buffer.alloc(8); msg.writeBigUInt64BE(BigInt(step));
  const mac = createHmac("sha1", SECRET).update(msg).digest();
  const o = mac[19] & 15;
  return String((mac.readUInt32BE(o) & 0x7fffffff) % 1e6).padStart(6, "0");
}

async function withOtp(send) { // the first codes may be used up by an earlier run
  for (let i = 0; ; i++) {
    const res = await send(await otp());
    if (res.body?.code !== "INVALID_OTP" || i === 2) return res;
  }
}

async function step(name, fn) {
  const started = Date.now();
  const result = await fn();
  console.log(`ok  ${name} (${Date.now() - started} ms)`);
  return result;
}

const login = async (password) => {
  const key = (await call("GET", "/identity-service/api/v1/auth/encryption-key")).body;
  return call("POST", "/identity-service/api/v1/auth/login",
    { body: { username: "nimal", credential: encryptPassword(key, password) } });
};
const pay = (token, kind, body, key = randomUUID()) =>
  call("POST", `/payment-service/api/v1/payments/${kind}`, { token, body, headers: { "Idempotency-Key": key } });
const authorise = (token, id) =>
  withOtp((code) => call("POST", `/payment-service/api/v1/payments/${id}/authorise`, { token, body: { code } }));

await step("wrong password is refused", async () => assert.equal((await login("nope")).status, 401));
await step("a plain-text password is refused", async () => assert.equal((await call("POST",
  "/identity-service/api/v1/auth/login", { body: { username: "nimal", credential: "Nelum#2026" } })).status, 401));

let session = await step("sign in with password and one-time code", async () => {
  const challenge = await login("Nelum#2026");
  assert.equal(challenge.status, 200, JSON.stringify(challenge));
  const res = await withOtp((code) => call("POST", "/identity-service/api/v1/auth/mfa",
    { body: { challengeId: challenge.body.challengeId, code } }));
  assert.equal(res.status, 200, JSON.stringify(res));
  return res.body;
});
const token = session.accessToken;

await step("no token, no data", async () =>
  assert.equal((await call("GET", "/account-service/api/v1/accounts")).status, 401));
await step("internal endpoints are not reachable", async () => {
  for (const path of ["/internal/v1", "/account-service/internal/v1", "/account-service/api/..;/internal/v1"]) {
    assert.ok((await call("GET", `${path}/accounts/100010001001`, { token })).status >= 400, path);
  }
  for (const path of ["/oauth2/token", "/identity-service/oauth2/token"]) {
    assert.ok((await call("POST", path, { token })).status >= 400, path);
  }
});
await step("profile is masked", async () => {
  const { body, headers } = await call("GET", "/customer-service/api/v1/customers/me", { token });
  assert.equal(body.nic, "••••••••0001");
  assert.equal(headers.get("x-handled-by"), "customer-service CustomerController.profile");
});

const balance = async () => (await call("GET", "/account-service/api/v1/accounts", { token })).body
  .find((a) => a.accountNumber === "100010001001").balance;
const transfer = (over) => ({ sourceAccount: "100010001001", bankCode: "9001", accountNumber: "100020002001",
  amount: 150.25, note: "Smoke test", ...over });

await step("transfer inside the bank, once per idempotency key", async () => {
  const before = await balance();
  const key = randomUUID();
  const first = await pay(token, "transfers", transfer(), key);
  assert.equal(first.status, 201, JSON.stringify(first));
  assert.equal(first.body.destinationName, "K. D. SELVAM");
  assert.equal((await pay(token, "transfers", transfer(), key)).body.id, first.body.id);
  assert.equal((await pay(token, "transfers", transfer({ amount: 9 }), key)).status, 409);
  assert.equal(await balance(), before, "nothing moves before authorisation");
  const done = await authorise(token, first.body.id);
  assert.equal(done.body.status, "COMPLETED", JSON.stringify(done));
  assert.equal(await balance(), Number((before - 150.25).toFixed(2)));
  assert.equal((await call("POST", `/payment-service/api/v1/payments/${first.body.id}/authorise`,
    { token, body: { code: "000000" } })).status, 409);
});
await step("CEFTS refusal returns the amount and the fee", async () => {
  const before = await balance();
  const created = await pay(token, "transfers",
    transfer({ bankCode: "7278", accountNumber: "104200000000", accountName: "Smoke Test" }));
  assert.equal(created.body.fee, 25);
  assert.equal((await authorise(token, created.body.id)).body.status, "REVERSED");
  assert.equal(await balance(), before);
});
await step("other customers' accounts cannot be debited", async () =>
  assert.equal((await pay(token, "transfers", transfer({ sourceAccount: "100020002001" }))).status, 404));
await step("bill reference format is checked", async () =>
  assert.equal((await pay(token, "bills", { sourceAccount: "100010001001", billerCode: "TELCO",
    reference: "12345", amount: 500 })).body.code, "INVALID_BILL_REFERENCE"));
await step("notification arrives through Kafka", async () => {
  for (let i = 0; i < 20; i++) {
    const { body } = await call("GET", "/notification-service/api/v1/notifications", { token });
    if (body.some((n) => n.title === "Payment returned" && Date.parse(n.createdAt) > startedAt)) return;
    await sleep(500);
  }
  assert.fail("no notification after 10 s");
});
await step("refresh token rotates and logout ends the session", async () => {
  const next = await call("POST", "/identity-service/api/v1/auth/refresh",
    { body: { refreshToken: session.refreshToken } });
  assert.notEqual(next.body.refreshToken, session.refreshToken);
  await call("POST", "/identity-service/api/v1/auth/logout", { body: { refreshToken: next.body.refreshToken } });
  assert.equal((await call("POST", "/identity-service/api/v1/auth/refresh",
    { body: { refreshToken: next.body.refreshToken } })).status, 401);
});
console.log("\nAll checks passed.");
