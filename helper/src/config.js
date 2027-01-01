import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { newKey } from "./crypto.js";

export function defaultConfigDir() {
  return join(process.env.APPDATA ?? join(process.env.HOME ?? ".", ".config"), "LimitDotsHelper");
}

const REPO = /^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/;
const FIELDS = ["repo", "writeToken", "readToken", "key"];

/**
 * config.json holds: `repo` (owner/name of the data repo), `writeToken` (this PC's token, can write that
 * repo only), `readToken` (the phone's read-only token, kept only so the pairing link can be built) and
 * `key` (the AES key, generated here on first run). Anything else is dropped.
 */
export function loadOrCreateConfig(dir) {
  const file = join(dir, "config.json");
  let existing = {};
  try {
    const parsed = JSON.parse(readFileSync(file, "utf8"));
    if (parsed && typeof parsed === "object") existing = parsed;
  } catch {
    // Missing or unreadable: start from nothing.
  }
  const config = {};
  for (const f of FIELDS) if (typeof existing[f] === "string" && existing[f]) config[f] = existing[f];
  const hadKey = Boolean(config.key);
  if (!hadKey) config.key = newKey();
  const droppedOld = Object.keys(existing).some((k) => !FIELDS.includes(k));
  if (!hadKey || droppedOld) {
    mkdirSync(dir, { recursive: true });
    writeFileSync(file, JSON.stringify(config, null, 2));
  }
  return config;
}

/** Why the helper can't publish yet, in words for the log; null when it can. */
export function relayProblem(config) {
  if (!config.repo || !REPO.test(config.repo)) return "no valid repo in config.json (expected owner/name)";
  if (!config.writeToken) return "no write token in config.json";
  return null;
}

/** The link to paste into the phone app. Carries the read-only token, never the write token. */
export function pairingLink(config) {
  if (!config.repo || !config.readToken || !config.key) return null;
  return `agenttracker://pair?repo=${encodeURIComponent(config.repo)}&token=${encodeURIComponent(config.readToken)}&key=${config.key}`;
}
