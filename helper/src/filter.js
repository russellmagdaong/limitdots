// Reduces `orca account list --json` output to the three tools' usage limits.
// Allowlist only: emails, account ids, usage metadata and other providers never pass through.

const PROVIDERS = ["claude", "codex", "antigravity"];
const PROVIDER_FIELDS = ["provider", "status", "error", "planType", "updatedAt"];
const WINDOW_KEYS = ["session", "weekly", "monthly", "fableWeekly"];
const WINDOW_FIELDS = ["usedPercent", "windowMinutes", "resetsAt", "resetDescription"];
const BUCKET_FIELDS = ["name", "group", "windowName", "usedPercent", "windowMinutes", "resetsAt"];
const EXTRA_USAGE_FIELDS = ["balance", "unit", "unlimited", "enabled"];

function pick(obj, fields) {
  if (obj === null || typeof obj !== "object" || Array.isArray(obj)) return null;
  const out = {};
  for (const f of fields) if (f in obj) out[f] = obj[f];
  return out;
}

function filterProvider(p) {
  if (p === null || typeof p !== "object") return null;
  const out = pick(p, PROVIDER_FIELDS);
  for (const key of WINDOW_KEYS) if (key in p) out[key] = pick(p[key], WINDOW_FIELDS);
  if ("buckets" in p) {
    out.buckets = Array.isArray(p.buckets) ? p.buckets.map((b) => pick(b, BUCKET_FIELDS)).filter(Boolean) : null;
  }
  if ("extraUsage" in p) out.extraUsage = pick(p.extraUsage, EXTRA_USAGE_FIELDS);
  return out;
}

export function filterRateLimits(orca) {
  if (orca?.ok !== true) {
    throw new Error(`orca-error: ${orca?.error?.message ?? "Orca returned an error"}`);
  }
  const rateLimits = orca.result?.rateLimits ?? {};
  const out = {};
  for (const name of PROVIDERS) out[name] = filterProvider(rateLimits[name]);
  return out;
}
