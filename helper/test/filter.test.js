import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { filterRateLimits } from "../src/filter.js";

const fixture = () =>
  JSON.parse(readFileSync(new URL("./fixtures/orca-account-list.json", import.meta.url), "utf8"));

test("keeps the three providers", () => {
  const result = filterRateLimits(fixture());
  assert.deepEqual(Object.keys(result), ["claude", "codex", "antigravity"]);
  assert.equal(result.claude.session.usedPercent, 8);
  assert.deepEqual(result.codex.extraUsage, { balance: 24, unit: "credits", unlimited: false, enabled: true });
  assert.equal(result.antigravity.buckets.length, 3);
});

test("leaks no identity", () => {
  const text = JSON.stringify(filterRateLimits(fixture()));
  for (const bad of ["@", "acct-123", "usageMetadata", "credentialSource", "kimi"]) {
    assert.ok(!text.includes(bad), `output contains ${bad}`);
  }
});

test("missing provider is null", () => {
  const orca = fixture();
  delete orca.result.rateLimits.codex;
  assert.equal(filterRateLimits(orca).codex, null);
});

test("unknown fields are dropped", () => {
  const orca = fixture();
  orca.result.rateLimits.claude.session.secret = "x";
  assert.equal("secret" in filterRateLimits(orca).claude.session, false);
});

test("not ok throws", () => {
  assert.throws(() => filterRateLimits({ ok: false, error: { message: "boom" } }), /orca-error/);
});
