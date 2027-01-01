// Pushes the (already encrypted) snapshot to a private GitHub repo using only the REST API.
// Each push is a brand-new parentless commit that the `data` branch is force-moved to, so the repo
// never accumulates history and old snapshots become unreachable.
const API = "https://api.github.com";
const BRANCH = "data";
const FILE = "snapshot.json";
const IDENTITY = { name: "LimitDots", email: "limitdots@users.noreply.github.com" };
const TIMEOUT_MS = 20_000;

/** kind: "auth" (token refused), "network" (couldn't reach GitHub) or "server" (anything else). */
export class RelayError extends Error {
  constructor(kind, message, status = null) {
    super(message);
    this.kind = kind;
    this.status = status;
  }
}

export function createRelay({ repo, token, fetchFn = fetch, now = Date.now }) {
  const headers = {
    Authorization: `Bearer ${token}`,
    Accept: "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "Content-Type": "application/json",
    "User-Agent": "limitdots-helper",
  };

  // Error text never includes the request, a response body or the token.
  async function call(path, method, body) {
    let res;
    try {
      res = await fetchFn(`${API}/repos/${repo}${path}`, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
        signal: AbortSignal.timeout(TIMEOUT_MS),
      });
    } catch (e) {
      throw new RelayError("network", `could not reach GitHub (${e?.name ?? "error"})`);
    }
    return res;
  }

  function check(res) {
    if (res.ok) return;
    if (res.status === 401 || res.status === 403) throw new RelayError("auth", `GitHub refused the write token (HTTP ${res.status})`, res.status);
    throw new RelayError("server", `GitHub answered HTTP ${res.status}`, res.status);
  }

  return {
    async publish(content) {
      const when = new Date(now()).toISOString();
      const treeRes = await call("/git/trees", "POST", {
        tree: [{ path: FILE, mode: "100644", type: "blob", content }],
      });
      check(treeRes);
      const { sha: tree } = await treeRes.json();

      const commitRes = await call("/git/commits", "POST", {
        message: "snapshot",
        tree,
        parents: [],
        author: { ...IDENTITY, date: when },
        committer: { ...IDENTITY, date: when },
      });
      check(commitRes);
      const { sha } = await commitRes.json();

      const moved = await call(`/git/refs/heads/${BRANCH}`, "PATCH", { sha, force: true });
      if (moved.status === 404 || moved.status === 422) {
        check(await call("/git/refs", "POST", { ref: `refs/heads/${BRANCH}`, sha }));
        return;
      }
      check(moved);
    },
  };
}
