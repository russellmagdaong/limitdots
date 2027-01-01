// Polls Orca on an interval and keeps the last good snapshot, cached on disk.
import { readFileSync, writeFileSync, renameSync, mkdirSync } from "node:fs";
import { dirname } from "node:path";

export function createPoller({ fetchOnce, intervalMs = 60000, cachePath, now = Date.now, onUpdate = () => {} }) {
  let state = { fetchedAt: null, checkedAt: null, orca: "error", error: "Not checked yet", providers: null };
  let timer = null;
  let inFlight = null;

  function loadCache() {
    try {
      const cached = JSON.parse(readFileSync(cachePath, "utf8"));
      if (cached && typeof cached === "object" && "providers" in cached) state = { ...state, ...cached };
    } catch {
      // Missing or unreadable cache: start empty.
    }
  }

  function saveCache() {
    try {
      mkdirSync(dirname(cachePath), { recursive: true });
      const tmp = `${cachePath}.tmp`;
      writeFileSync(tmp, JSON.stringify(state));
      renameSync(tmp, cachePath);
    } catch (e) {
      console.error(`could not write cache: ${e.message}`);
    }
  }

  async function runOnce() {
    try {
      const providers = await fetchOnce();
      const t = now();
      state = { fetchedAt: t, checkedAt: t, orca: "ok", error: null, providers };
      saveCache();
    } catch (e) {
      state = {
        ...state,
        checkedAt: now(),
        orca: e?.kind === "not-running" ? "not-running" : "error",
        error: e?.message ?? String(e),
      };
    }
  }

  // Told after every check, but never waited on: a slow or failing listener must not stall polling.
  function notify() {
    try {
      Promise.resolve(onUpdate(state)).catch(() => {});
    } catch {
      // A listener that throws is its own problem.
    }
  }

  function tick() {
    if (!inFlight) inFlight = runOnce().then(notify).finally(() => { inFlight = null; });
    return inFlight;
  }

  return {
    async start() {
      loadCache();
      await tick();
      if (!timer) timer = setInterval(() => { tick(); }, intervalMs);
    },
    stop() {
      if (timer) clearInterval(timer);
      timer = null;
    },
    tick,
    snapshot: () => state,
  };
}
