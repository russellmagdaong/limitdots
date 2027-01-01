import { test } from "node:test";
import assert from "node:assert/strict";
import { randomBytes } from "node:crypto";
import { encryptSnapshot, decryptSnapshot, newKey } from "../src/crypto.js";

const SNAPSHOT = { fetchedAt: 1, checkedAt: 2, orca: "ok", error: null, providers: { claude: null } };

test("newKey is 32 bytes of base64url", () => {
  const key = newKey();
  assert.match(key, /^[A-Za-z0-9_-]{43}$/);
  assert.equal(Buffer.from(key, "base64url").length, 32);
});

test("round trip", () => {
  const key = newKey();
  const envelope = encryptSnapshot(SNAPSHOT, key);
  assert.deepEqual(decryptSnapshot(envelope, key), SNAPSHOT);
});

test("envelope is versioned JSON and leaks no content", () => {
  const key = newKey();
  const text = encryptSnapshot({ ...SNAPSHOT, orca: "ok-visible-marker" }, key);
  const envelope = JSON.parse(text);
  assert.equal(envelope.v, 1);
  assert.deepEqual(Object.keys(envelope).sort(), ["ct", "iv", "v"]);
  assert.ok(!text.includes("ok-visible-marker"));
  assert.ok(!text.includes("orca"));
});

test("every encryption uses a fresh iv", () => {
  const key = newKey();
  const a = JSON.parse(encryptSnapshot(SNAPSHOT, key));
  const b = JSON.parse(encryptSnapshot(SNAPSHOT, key));
  assert.notEqual(a.iv, b.iv);
  assert.notEqual(a.ct, b.ct);
});

test("wrong key does not decrypt", () => {
  const envelope = encryptSnapshot(SNAPSHOT, newKey());
  assert.throws(() => decryptSnapshot(envelope, newKey()));
});

test("tampered ciphertext does not decrypt", () => {
  const key = newKey();
  const envelope = JSON.parse(encryptSnapshot(SNAPSHOT, key));
  const ct = Buffer.from(envelope.ct, "base64url");
  ct[0] ^= 1;
  envelope.ct = ct.toString("base64url");
  assert.throws(() => decryptSnapshot(JSON.stringify(envelope), key));
});

test("a key that is not 32 bytes is refused", () => {
  assert.throws(() => encryptSnapshot(SNAPSHOT, randomBytes(16).toString("base64url")), /key/);
});

test("fixed vector for the Android decrypt test", () => {
  // The Kotlin SnapshotCryptoTest decrypts this exact envelope; keep the two in step.
  const key = Buffer.alloc(32, 7).toString("base64url");
  const iv = Buffer.alloc(12, 9);
  const text = encryptSnapshot({ hello: "world" }, key, iv);
  assert.equal(
    text,
    '{"v":1,"iv":"CQkJCQkJCQkJCQkJ","ct":"XKfs8dKcrkOaQLxXlIbH_alwyH5NXWSGU3wEHu7mLA9d"}'
  );
});
