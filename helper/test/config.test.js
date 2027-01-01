import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { loadOrCreateConfig, pairingLink, relayProblem } from "../src/config.js";

const freshDir = () => join(mkdtempSync(join(tmpdir(), "cfg-")), "LimitDotsHelper");

test("a key is created once and reused", () => {
  const dir = freshDir();
  const first = loadOrCreateConfig(dir);
  assert.match(first.key, /^[A-Za-z0-9_-]{43}$/);
  assert.equal(JSON.parse(readFileSync(join(dir, "config.json"), "utf8")).key, first.key);
  assert.equal(loadOrCreateConfig(dir).key, first.key);
});

test("relay settings written by the setup script are kept", () => {
  const dir = freshDir();
  mkdirSync(dir, { recursive: true });
  writeFileSync(join(dir, "config.json"), JSON.stringify({ repo: "me/data", writeToken: "w", readToken: "r" }));
  const config = loadOrCreateConfig(dir);
  assert.equal(config.repo, "me/data");
  assert.equal(config.writeToken, "w");
  assert.equal(config.readToken, "r");
  assert.match(config.key, /^[A-Za-z0-9_-]{43}$/);
  assert.equal(JSON.parse(readFileSync(join(dir, "config.json"), "utf8")).writeToken, "w");
});

test("a config with unknown fields gets a key and drops them", () => {
  const dir = freshDir();
  mkdirSync(dir, { recursive: true });
  writeFileSync(join(dir, "config.json"), JSON.stringify({ token: "x".repeat(43), port: 47821 }));
  const config = loadOrCreateConfig(dir);
  assert.ok(config.key);
  const onDisk = JSON.parse(readFileSync(join(dir, "config.json"), "utf8"));
  assert.equal("token" in onDisk, false);
  assert.equal("port" in onDisk, false);
});

test("a corrupt config is replaced with a fresh key", () => {
  const dir = freshDir();
  mkdirSync(dir, { recursive: true });
  writeFileSync(join(dir, "config.json"), "{");
  assert.ok(loadOrCreateConfig(dir).key);
});

test("relayProblem says what is missing", () => {
  const ok = { repo: "me/data", writeToken: "w", readToken: "r", key: "k" };
  assert.equal(relayProblem(ok), null);
  assert.match(relayProblem({ ...ok, repo: undefined }), /repo/);
  assert.match(relayProblem({ ...ok, repo: "not a repo" }), /repo/);
  assert.match(relayProblem({ ...ok, writeToken: "" }), /write token/);
});

test("the pairing link carries the repo, the read token and the key", () => {
  const link = pairingLink({ repo: "me/data", readToken: "github_pat_abc", key: "k-_" });
  assert.equal(link, "agenttracker://pair?repo=me%2Fdata&token=github_pat_abc&key=k-_");
});

test("no pairing link without a read token", () => {
  assert.equal(pairingLink({ repo: "me/data", key: "k" }), null);
});

test("the pairing link never includes the write token", () => {
  const link = pairingLink({ repo: "me/data", writeToken: "WRITE-SECRET", readToken: "r", key: "k" });
  assert.ok(!link.includes("WRITE-SECRET"));
});
