# LimitDots helper (PC side)

A small Node program that reads your Claude, Codex and Antigravity usage limits from Orca
(`orca account list --json`) once a minute, encrypts them, and uploads them to a private GitHub repo
that the LimitDots phone app reads.

- It never touches your login tokens; Orca is the only data source.
- It passes on only the limit numbers: no emails, account IDs or other providers.
- It opens no port and needs no VPN. It only makes outgoing HTTPS calls to `api.github.com`.
- The snapshot is encrypted (AES-256-GCM) before it leaves the PC, with a key that only this PC and your
  phone have. GitHub only ever holds ciphertext.
- Each upload replaces the repo's single commit, so the repo never grows.
- It uploads when the numbers change and at least every 5 minutes (so the phone can tell the PC is alive).

## Needs

- Node 22 or newer
- Orca, signed in to the tools you use
- A **private** GitHub repo for the data, and two fine-grained tokens for it

## Make the tokens

GitHub → Settings → Developer settings → Personal access tokens → Fine-grained tokens. Make two,
each with **Only select repositories** → the data repo:

| Token | Permission | Where it lives |
|---|---|---|
| write | Repository permissions → Contents: **Read and write** | this PC only |
| read | Repository permissions → Contents: **Read-only** | your phone |

Give them an expiry you can live with (they stop working then; make a new one and pair again).

## Install

```powershell
pwsh -File helper\scripts\configure-relay.ps1     # saves the repo and tokens; checks what each token can do
pwsh -File helper\scripts\install-autostart.ps1   # registers the hidden Scheduled Task and starts it
```

`configure-relay.ps1` tries a harmless write with each token, and refuses to continue if the phone's
token can write. `install-autostart.ps1` registers a Scheduled Task, `LimitDotsHelper`, that starts
when you sign in to Windows and restarts itself if it crashes.

## Pair the phone

The helper writes the pairing link to:

```
%APPDATA%\LimitDotsHelper\pairing.txt
```

Send that line to your phone however you like (a note to yourself works), then paste it in
LimitDots → Settings → Connection. It carries the phone's read-only token and the encryption
key, so treat it like a password.

To issue a new key (for example, if the link leaked), delete the `key` line from
`%APPDATA%\LimitDotsHelper\config.json`, restart the task, and pair again. To revoke the phone,
delete its read token on GitHub.

## Check it's working

`%APPDATA%\LimitDotsHelper\helper.log` shows what it's doing ("publishing to owner/name", Orca
errors, "could not publish to the relay: …"). The repo's `data` branch should hold one `snapshot.json`
that is unreadable without the key.

## Uninstall

```powershell
pwsh -File helper\scripts\uninstall-autostart.ps1
```

## Run by hand / tests

```powershell
cd helper
node src/main.js   # logs what it does
npm test           # unit tests
```
