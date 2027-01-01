// Runs `orca account list --json` and classifies failures.
import { execFile } from "node:child_process";

const NOT_RUNNING = /not running|isn't running|unreachable|orca open/i;

export function classifyOrcaFailure(exitCode, output) {
  return exitCode !== 0 && NOT_RUNNING.test(output ?? "") ? "not-running" : "error";
}

// Calls orca.exe directly (no shell) so a timeout kill reaches the real process.
// ORCA_BIN overrides the executable when it isn't on PATH.
export function defaultRun({ timeoutMs }) {
  const bin = process.env.ORCA_BIN || "orca";
  return new Promise((resolve) => {
    execFile(bin, ["account", "list", "--json"], { timeout: timeoutMs, windowsHide: true, maxBuffer: 8 * 1024 * 1024 },
      (err, stdout, stderr) => {
        if (!err) return resolve({ code: 0, stdout, stderr, timedOut: false });
        const timedOut = Boolean(err.killed) || err.signal === "SIGTERM";
        const code = typeof err.code === "number" ? err.code : 1;
        resolve({ code, stdout: stdout ?? "", stderr: (stderr ?? "") + (typeof err.code === "string" ? ` ${err.code}` : ""), timedOut });
      });
  });
}

function fail(kind, message) {
  return Object.assign(new Error(message), { kind });
}

export async function runOrcaAccountList({ run = defaultRun, timeoutMs = 20000 } = {}) {
  const { code, stdout, stderr, timedOut } = await run({ timeoutMs });
  if (timedOut) throw fail("timeout", `Orca didn't answer within ${Math.round(timeoutMs / 1000)}s`);
  if (code !== 0) {
    // Orca prints a JSON error on stdout even on failure, e.g. {"ok":false,"error":{"code":"runtime_unavailable",...}}.
    // Messages sent on are fixed strings: Orca's own text can contain local paths with the Windows user name.
    const errorCode = parseErrorCode(stdout);
    const kind = NOT_RUNNING_CODES.has(errorCode) ? "not-running" : classifyOrcaFailure(code, `${stdout}\n${stderr}`);
    throw fail(kind, kind === "not-running" ? "Orca isn't running" : `Orca returned an error${errorCode ? ` (${errorCode})` : ""}`);
  }
  try {
    return JSON.parse(stdout);
  } catch {
    throw fail("error", "Orca returned output that isn't JSON");
  }
}

const NOT_RUNNING_CODES = new Set(["runtime_unavailable"]);

function parseErrorCode(stdout) {
  try {
    const code = JSON.parse(stdout)?.error?.code;
    return typeof code === "string" && /^[\w.-]{1,64}$/.test(code) ? code : null;
  } catch {
    return null;
  }
}
