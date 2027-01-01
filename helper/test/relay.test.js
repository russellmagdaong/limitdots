import { test } from "node:test";
import assert from "node:assert/strict";
import { createRelay, RelayError } from "../src/relay.js";

// A fake GitHub that answers by route and records what it was asked.
function fakeGithub({ refExists = true, failWith = null } = {}) {
  const calls = [];
  const fetchFn = async (url, init = {}) => {
    const method = init.method ?? "GET";
    const body = init.body ? JSON.parse(init.body) : null;
    calls.push({ url, method, body, headers: init.headers });
    if (failWith) return failWith(url, method);
    const json = (status, data) => new Response(JSON.stringify(data), { status, headers: { "content-type": "application/json" } });
    if (url.endsWith("/git/trees")) return json(201, { sha: "tree-sha" });
    if (url.endsWith("/git/commits")) return json(201, { sha: "commit-sha" });
    if (url.endsWith("/git/refs/heads/data") && method === "PATCH") {
      return refExists ? json(200, { ref: "refs/heads/data" }) : json(422, { message: "Reference does not exist" });
    }
    if (url.endsWith("/git/refs") && method === "POST") return json(201, { ref: "refs/heads/data" });
    return json(404, { message: "Not Found" });
  };
  return { calls, fetchFn };
}

const relay = (fake) => createRelay({ repo: "me/data", token: "tok", fetchFn: fake.fetchFn, now: () => 1_800_000_000_000 });

test("publishes one orphan commit and force-moves the data branch", async () => {
  const fake = fakeGithub();
  await relay(fake).publish("CIPHERTEXT");

  const [tree, commit, ref] = fake.calls;
  assert.equal(tree.url, "https://api.github.com/repos/me/data/git/trees");
  assert.deepEqual(tree.body.tree, [{ path: "snapshot.json", mode: "100644", type: "blob", content: "CIPHERTEXT" }]);
  assert.equal(commit.url, "https://api.github.com/repos/me/data/git/commits");
  assert.equal(commit.body.tree, "tree-sha");
  assert.deepEqual(commit.body.parents, []);
  assert.equal(ref.method, "PATCH");
  assert.equal(ref.url, "https://api.github.com/repos/me/data/git/refs/heads/data");
  assert.deepEqual(ref.body, { sha: "commit-sha", force: true });
  assert.equal(fake.calls.length, 3);
});

test("the commit carries no personal identity", async () => {
  const fake = fakeGithub();
  await relay(fake).publish("x");
  const { author, committer } = fake.calls[1].body;
  for (const who of [author, committer]) {
    assert.equal(who.name, "LimitDots");
    assert.equal(who.email, "limitdots@users.noreply.github.com");
    assert.equal(who.date, "2027-01-15T08:00:00.000Z");
  }
});

test("sends the token as a bearer header and nothing else identifying", async () => {
  const fake = fakeGithub();
  await relay(fake).publish("x");
  for (const call of fake.calls) {
    assert.equal(call.headers.Authorization, "Bearer tok");
    assert.equal(call.headers["X-GitHub-Api-Version"], "2022-11-28");
  }
});

test("creates the data branch the first time", async () => {
  const fake = fakeGithub({ refExists: false });
  await relay(fake).publish("x");
  const last = fake.calls.at(-1);
  assert.equal(last.method, "POST");
  assert.equal(last.url, "https://api.github.com/repos/me/data/git/refs");
  assert.deepEqual(last.body, { ref: "refs/heads/data", sha: "commit-sha" });
});

test("a rejected token is an auth error", async () => {
  const fake = fakeGithub({ failWith: () => new Response("{}", { status: 401 }) });
  await assert.rejects(relay(fake).publish("x"), (e) => e instanceof RelayError && e.kind === "auth" && e.status === 401);
});

test("forbidden is an auth error too", async () => {
  const fake = fakeGithub({ failWith: () => new Response("{}", { status: 403 }) });
  await assert.rejects(relay(fake).publish("x"), (e) => e.kind === "auth");
});

test("a network failure is a network error without the token in it", async () => {
  const fake = fakeGithub({ failWith: () => { throw new TypeError("fetch failed: Bearer tok"); } });
  await assert.rejects(relay(fake).publish("x"), (e) => {
    assert.equal(e.kind, "network");
    assert.ok(!e.message.includes("tok"));
    return true;
  });
});

test("other server errors are reported with their status only", async () => {
  const fake = fakeGithub({ failWith: () => new Response("secret body", { status: 500 }) });
  await assert.rejects(relay(fake).publish("x"), (e) => {
    assert.equal(e.kind, "server");
    assert.equal(e.message, "GitHub answered HTTP 500");
    return true;
  });
});
