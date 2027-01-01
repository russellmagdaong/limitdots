// Measures how fresh Orca keeps its usage numbers.
// Every 60 s for 30 min, prints each tool's updatedAt (local time) and age in minutes.
// Prints nothing else: no emails, no account ids.
import { execFile } from "node:child_process";

const TOOLS = ["claude", "codex", "antigravity"];
const INTERVAL_MS = 60_000;
const DURATION_MS = Number(process.env.WATCH_MINUTES ?? 30) * 60_000;

function runOrca() {
  return new Promise((resolve, reject) => {
    execFile("orca", ["account", "list", "--json"], { shell: true, timeout: 20_000, windowsHide: true },
      (err, stdout) => (err ? reject(err) : resolve(stdout)));
  });
}

async function tick() {
  const now = Date.now();
  let line = new Date(now).toLocaleTimeString();
  try {
    const json = JSON.parse(await runOrca());
    const rl = json?.result?.rateLimits ?? {};
    for (const tool of TOOLS) {
      const at = rl[tool]?.updatedAt;
      line += at
        ? `  ${tool}: ${new Date(at).toLocaleTimeString()} (${((now - at) / 60_000).toFixed(1)}m)`
        : `  ${tool}: -`;
    }
  } catch (e) {
    line += `  orca failed: ${e.killed ? "timeout" : "error"}`;
  }
  console.log(line);
}

const end = Date.now() + DURATION_MS;
await tick();
const timer = setInterval(async () => {
  await tick();
  if (Date.now() >= end) clearInterval(timer);
}, INTERVAL_MS);
