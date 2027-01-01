// LimitDots helper: polls Orca and publishes an encrypted snapshot to a private GitHub repo,
// which the phone app reads. It opens no port and needs no VPN.
import { writeFileSync, appendFileSync, mkdirSync } from "node:fs";
import { join } from "node:path";
import { defaultConfigDir, loadOrCreateConfig, pairingLink, relayProblem } from "./config.js";
import { createPoller } from "./poller.js";
import { runOrcaAccountList } from "./orca.js";
import { filterRateLimits } from "./filter.js";
import { encryptSnapshot } from "./crypto.js";
import { createRelay } from "./relay.js";
import { createPublisher } from "./publisher.js";

const configDir = process.env.LIMITDOTS_DIR || defaultConfigDir();
mkdirSync(configDir, { recursive: true });
const logFile = join(configDir, "helper.log");
writeFileSync(logFile, "");

function log(message) {
  const line = `${new Date().toISOString()} ${message}`;
  console.log(line);
  try { appendFileSync(logFile, `${line}\n`); } catch { /* logging must never crash the helper */ }
}

process.on("uncaughtException", (e) => log(`unexpected error: ${e.stack ?? e}`));
process.on("unhandledRejection", (e) => log(`unexpected rejection: ${e?.stack ?? e}`));

const config = loadOrCreateConfig(configDir);
const problem = relayProblem(config);
const link = pairingLink(config);
if (link) {
  writeFileSync(join(configDir, "pairing.txt"), `${link}\n`);
  log(`pairing link written to ${join(configDir, "pairing.txt")}`);
} else {
  log("no pairing link yet: add the repo and the read token with scripts/configure-relay.ps1");
}
if (problem) log(`not publishing: ${problem}. Run scripts/configure-relay.ps1`);

let publisher = null;
if (!problem) {
  publisher = createPublisher({
    getSnapshot: () => poller.snapshot(),
    encrypt: (snapshot) => encryptSnapshot(snapshot, config.key),
    relay: createRelay({ repo: config.repo, token: config.writeToken }),
    log,
  });
}

const poller = createPoller({
  fetchOnce: async () => filterRateLimits(await runOrcaAccountList()),
  cachePath: join(configDir, "last.json"),
  onUpdate: () => publisher?.tick(),
});

await poller.start();
const s = poller.snapshot();
log(`first Orca check: ${s.orca}${s.error ? ` (${s.error})` : ""}`);
if (publisher) log(`publishing to ${config.repo}`);
