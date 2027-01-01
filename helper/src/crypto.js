// Encrypts the snapshot before it leaves this PC, so the GitHub relay only ever holds ciphertext.
// AES-256-GCM, 12-byte random IV, 16-byte tag appended to the ciphertext (what Android's Cipher expects).
import { createCipheriv, createDecipheriv, randomBytes } from "node:crypto";

const VERSION = 1;
const KEY_BYTES = 32;
const IV_BYTES = 12;
const TAG_BYTES = 16;

export function newKey() {
  return randomBytes(KEY_BYTES).toString("base64url");
}

function keyBuffer(key) {
  const buf = Buffer.from(String(key), "base64url");
  if (buf.length !== KEY_BYTES) throw new Error("key must be 32 bytes (base64url)");
  return buf;
}

// `iv` is injectable only so a test can pin the output; production always uses a fresh random one.
export function encryptSnapshot(snapshot, key, iv = randomBytes(IV_BYTES)) {
  const cipher = createCipheriv("aes-256-gcm", keyBuffer(key), iv);
  const body = Buffer.concat([cipher.update(JSON.stringify(snapshot), "utf8"), cipher.final()]);
  const ct = Buffer.concat([body, cipher.getAuthTag()]);
  return JSON.stringify({ v: VERSION, iv: iv.toString("base64url"), ct: ct.toString("base64url") });
}

export function decryptSnapshot(envelopeText, key) {
  const envelope = JSON.parse(envelopeText);
  if (envelope?.v !== VERSION) throw new Error("unsupported envelope version");
  const iv = Buffer.from(envelope.iv, "base64url");
  const ct = Buffer.from(envelope.ct, "base64url");
  if (iv.length !== IV_BYTES || ct.length < TAG_BYTES) throw new Error("malformed envelope");
  const decipher = createDecipheriv("aes-256-gcm", keyBuffer(key), iv);
  decipher.setAuthTag(ct.subarray(ct.length - TAG_BYTES));
  const plain = Buffer.concat([decipher.update(ct.subarray(0, ct.length - TAG_BYTES)), decipher.final()]);
  return JSON.parse(plain.toString("utf8"));
}
