import { test } from "node:test";
import assert from "node:assert/strict";
import { createPublisher } from "../src/publisher.js";
import { RelayError } from "../src/relay.js";

const MIN = 60_000;

function setup({ heartbeatMs = 5 * MIN } = {}) {
  const clock = { t: 1_000_000 };
  const state = {
    snapshot: { fetchedAt: 1, checkedAt: 1, orca: "ok", error: null, providers: { claude: { session: { usedPercent: 10 } } } },
  };
  const sent = [];
  const logs = [];
  const behaviour = { fail: null };
  const publisher = createPublisher({
    getSnapshot: () => state.snapshot,
    encrypt: (snap) => `enc:${JSON.stringify(snap)}`,
    relay: {
      publish: async (content) => {
        if (behaviour.fail) throw behaviour.fail;
        sent.push(content);
      },
    },
    now: () => clock.t,
    heartbeatMs,
    log: (m) => logs.push(m),
  });
  // Each poll refreshes the timestamps but not the numbers, like the real poller.
  const poll = (patch = {}) => {
    clock.t += MIN;
    state.snapshot = { ...state.snapshot, fetchedAt: clock.t, checkedAt: clock.t, ...patch };
  };
  return { publisher, state, sent, logs, clock, behaviour, poll };
}

test("publishes the first real snapshot, encrypted", async () => {
  const { publisher, sent } = setup();
  const r = await publisher.tick();
  assert.equal(r.published, true);
  assert.equal(sent.length, 1);
  assert.ok(sent[0].startsWith("enc:"));
});

test("does not publish before the first Orca check", async () => {
  const { publisher, state, sent } = setup();
  state.snapshot = { fetchedAt: null, checkedAt: null, orca: "error", error: "Not checked yet", providers: null };
  assert.equal((await publisher.tick()).published, false);
  assert.equal(sent.length, 0);
});

test("unchanged numbers inside the heartbeat are not re-sent", async () => {
  const { publisher, sent, poll } = setup();
  await publisher.tick();
  poll();
  assert.equal((await publisher.tick()).published, false);
  assert.equal(sent.length, 1);
});

test("a change in the numbers is sent at once", async () => {
  const { publisher, sent, poll } = setup();
  await publisher.tick();
  poll({ providers: { claude: { session: { usedPercent: 11 } } } });
  assert.equal((await publisher.tick()).published, true);
  assert.equal(sent.length, 2);
});

test("Orca going down is a change worth sending", async () => {
  const { publisher, sent, poll } = setup();
  await publisher.tick();
  poll({ orca: "not-running", error: "Orca isn't running" });
  assert.equal((await publisher.tick()).published, true);
  assert.equal(sent.length, 2);
});

test("an unchanged snapshot is re-sent as a heartbeat after the interval", async () => {
  const { publisher, sent, poll } = setup({ heartbeatMs: 3 * MIN });
  await publisher.tick();
  poll(); assert.equal((await publisher.tick()).published, false);
  poll(); assert.equal((await publisher.tick()).published, false);
  poll(); assert.equal((await publisher.tick()).published, true);
  assert.equal(sent.length, 2);
});

test("a failed push is retried on the next tick and logged once", async () => {
  const { publisher, sent, logs, behaviour, poll } = setup();
  behaviour.fail = new RelayError("network", "could not reach GitHub (TypeError)");
  const r1 = await publisher.tick();
  assert.equal(r1.published, false);
  poll();
  await publisher.tick();
  assert.equal(logs.filter((l) => l.includes("could not reach GitHub")).length, 1);

  behaviour.fail = null;
  poll();
  assert.equal((await publisher.tick()).published, true);
  assert.equal(sent.length, 1);
  assert.ok(logs.some((l) => l.includes("recovered")));
});

test("a refused token is called out clearly", async () => {
  const { publisher, logs, behaviour } = setup();
  behaviour.fail = new RelayError("auth", "GitHub refused the write token (HTTP 401)", 401);
  await publisher.tick();
  assert.ok(logs.some((l) => l.includes("write token") && l.includes("401")));
});

test("an unexpected error never escapes tick", async () => {
  const { publisher, behaviour, logs } = setup();
  behaviour.fail = new Error("boom");
  const r = await publisher.tick();
  assert.equal(r.published, false);
  assert.ok(logs.some((l) => l.includes("boom")));
});

test("overlapping ticks share one push", async () => {
  const { publisher, sent } = setup();
  const [a, b] = await Promise.all([publisher.tick(), publisher.tick()]);
  assert.equal(a, b);
  assert.equal(sent.length, 1);
});
