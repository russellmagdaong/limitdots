import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createPoller } from "../src/poller.js";
import { classifyOrcaFailure } from "../src/orca.js";

const PROVIDERS = { claude: { session: { usedPercent: 8 } }, codex: null, antigravity: null };
const tempCache = () => join(mkdtempSync(join(tmpdir(), "poller-")), "last.json");
const kindError = (kind, message = kind) => Object.assign(new Error(message), { kind });

test("success fills snapshot", async () => {
  const poller = createPoller({ fetchOnce: async () => PROVIDERS, cachePath: tempCache(), now: () => 1000 });
  await poller.start();
  poller.stop();
  const s = poller.snapshot();
  assert.equal(s.orca, "ok");
  assert.equal(s.fetchedAt, 1000);
  assert.equal(s.checkedAt, 1000);
  assert.equal(s.error, null);
  assert.deepEqual(s.providers, PROVIDERS);
});

test("not-running keeps last good", async () => {
  let t = 1000;
  let fail = false;
  const poller = createPoller({
    fetchOnce: async () => { if (fail) throw kindError("not-running", "Orca is not running"); return PROVIDERS; },
    cachePath: tempCache(), now: () => t, intervalMs: 10,
  });
  await poller.start();
  poller.stop();
  fail = true;
  t = 2000;
  await poller.tick();
  const s = poller.snapshot();
  assert.deepEqual(s.providers, PROVIDERS);
  assert.equal(s.fetchedAt, 1000);
  assert.equal(s.checkedAt, 2000);
  assert.equal(s.orca, "not-running");
  assert.equal(s.error, "Orca is not running");
});

test("hang does not crash", async () => {
  let calls = 0;
  const poller = createPoller({
    fetchOnce: async () => { calls++; throw kindError("timeout", "orca timed out"); },
    cachePath: tempCache(), intervalMs: 20,
  });
  await poller.start();
  assert.equal(poller.snapshot().orca, "error");
  await new Promise((r) => setTimeout(r, 70));
  poller.stop();
  assert.ok(calls >= 2, `expected another tick, got ${calls} calls`);
});

test("restart serves cached", async () => {
  const cachePath = tempCache();
  const first = createPoller({ fetchOnce: async () => PROVIDERS, cachePath });
  await first.start();
  first.stop();

  let release;
  const second = createPoller({ fetchOnce: () => new Promise((r) => { release = r; }), cachePath });
  const started = second.start();
  await new Promise((r) => setImmediate(r));
  assert.deepEqual(second.snapshot().providers, PROVIDERS);
  release(PROVIDERS);
  await started;
  second.stop();
});

test("corrupt cache ignored", async () => {
  const cachePath = tempCache();
  writeFileSync(cachePath, "{");
  const poller = createPoller({ fetchOnce: async () => { throw kindError("error"); }, cachePath });
  await poller.start();
  poller.stop();
  assert.equal(poller.snapshot().providers, null);
});

test("overlapping ticks are skipped", async () => {
  let calls = 0;
  let release;
  const poller = createPoller({
    fetchOnce: () => { calls++; return new Promise((r) => { release = r; }); },
    cachePath: tempCache(),
  });
  const a = poller.tick();
  const b = poller.tick();
  release(PROVIDERS);
  await Promise.all([a, b]);
  assert.equal(calls, 1);
});

test("orca failure wording maps to not-running", () => {
  assert.equal(classifyOrcaFailure(1, "Error: Orca is not running. Open Orca first."), "not-running");
  assert.equal(classifyOrcaFailure(1, "something else broke"), "error");
});

import { runOrcaAccountList } from "../src/orca.js";

test("runner reports timeout kind", async () => {
  const run = async () => ({ code: 1, stdout: "", stderr: "", timedOut: true });
  await assert.rejects(runOrcaAccountList({ run }), (e) => e.kind === "timeout");
});

test("runner reports not-running kind", async () => {
  const run = async () => ({ code: 1, stdout: "", stderr: "Orca is not running", timedOut: false });
  await assert.rejects(runOrcaAccountList({ run }), (e) => e.kind === "not-running");
});

test("runner parses JSON", async () => {
  const run = async () => ({ code: 0, stdout: '{"ok":true}', stderr: "", timedOut: false });
  assert.deepEqual(await runOrcaAccountList({ run }), { ok: true });
});

test("runner rejects non-JSON output", async () => {
  const run = async () => ({ code: 0, stdout: "hello", stderr: "", timedOut: false });
  await assert.rejects(runOrcaAccountList({ run }), (e) => e.kind === "error");
});

// Real shape Orca prints (pretty JSON on stdout, exit 1) when its app isn't running.
const ORCA_DOWN = JSON.stringify({
  id: "local", ok: false,
  error: { code: "runtime_unavailable", message: "Could not read Orca runtime metadata at C:\Users\someone\AppData\orca.json. Start the Orca app first." },
}, null, 2);

test("runner maps runtime_unavailable JSON to not-running with a fixed message", async () => {
  const run = async () => ({ code: 1, stdout: ORCA_DOWN, stderr: "", timedOut: false });
  await assert.rejects(runOrcaAccountList({ run }), (e) => e.kind === "not-running" && e.message === "Orca isn't running");
});

test("runner error messages never carry raw Orca output", async () => {
  const other = JSON.stringify({ id: "local", ok: false, error: { code: "boom", message: "failed at C:\Users\someone" } }, null, 2);
  const run = async () => ({ code: 1, stdout: other, stderr: "", timedOut: false });
  await assert.rejects(runOrcaAccountList({ run }), (e) => e.kind === "error" && !e.message.includes("someone") && e.message !== "{");
});

test("onUpdate runs after every check, including a failed one", async () => {
  let fail = false;
  const seen = [];
  const poller = createPoller({
    fetchOnce: async () => { if (fail) throw kindError("not-running"); return PROVIDERS; },
    cachePath: tempCache(), now: () => 1000, intervalMs: 10_000,
    onUpdate: (s) => seen.push(s.orca),
  });
  await poller.start();
  fail = true;
  await poller.tick();
  poller.stop();
  assert.deepEqual(seen, ["ok", "not-running"]);
});

test("a throwing onUpdate does not break polling", async () => {
  const poller = createPoller({
    fetchOnce: async () => PROVIDERS, cachePath: tempCache(), now: () => 1000, intervalMs: 10_000,
    onUpdate: () => { throw new Error("boom"); },
  });
  await poller.start();
  poller.stop();
  assert.equal(poller.snapshot().orca, "ok");
});
