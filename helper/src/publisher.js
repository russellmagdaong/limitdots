// Decides when to push the poller's snapshot to the relay: at once when the numbers (or Orca's state)
// change, and otherwise as a heartbeat so the phone can tell the PC is alive.

// What the phone cares about changing. The timestamps change every poll and are left out.
function signature(snapshot) {
  return JSON.stringify([snapshot.orca, snapshot.error, snapshot.providers]);
}

export function createPublisher({ getSnapshot, encrypt, relay, now = Date.now, heartbeatMs = 5 * 60_000, log = () => {} }) {
  let lastSignature = null;
  let lastPushedAt = null;
  let failing = null; // the last failure message we logged, so a stuck relay isn't logged every minute
  let inFlight = null;

  async function runOnce() {
    const snapshot = getSnapshot();
    if (snapshot.checkedAt == null) return { published: false };

    const sig = signature(snapshot);
    const heartbeatDue = lastPushedAt == null || now() - lastPushedAt >= heartbeatMs;
    if (sig === lastSignature && !heartbeatDue) return { published: false };

    try {
      await relay.publish(encrypt(snapshot));
    } catch (e) {
      const message = e?.message ?? String(e);
      if (failing !== message) {
        log(`could not publish to the relay: ${message}`);
        failing = message;
      }
      return { published: false, error: message };
    }
    lastSignature = sig;
    lastPushedAt = now();
    if (failing) log("relay recovered; publishing again");
    failing = null;
    return { published: true };
  }

  return {
    tick() {
      if (!inFlight) inFlight = runOnce().finally(() => { inFlight = null; });
      return inFlight;
    },
  };
}
