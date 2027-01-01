# LimitDots

See how much of your Claude, Codex and Antigravity limits you've used, right on your Android home
screen. It shows the session (5h) and weekly limits, how full they are, and when they reset.

![Usage bars widget](docs/images/widget-bars.png)

| Usage ring | Usage grid | Next reset |
|---|---|---|
| ![Ring widget](docs/images/widget-ring.png) | ![Matrix widget](docs/images/widget-matrix.png) | ![Next reset widget](docs/images/widget-next-reset.png) |

<img src="docs/images/app.png" alt="App screen listing each tool's limits" width="300">

*Images use sample data and the Dots theme.*

- Four home screen widgets
- Six themes, each in light and dark: Android (colors from your wallpaper), Dots, One UI, HyperOS, ColorOS and
  Minimal. A new install starts with the one that suits your phone's brand
- Change the accent color, meter shape, font, widget background, see-through level and corners to your taste
- A silent notification with a tiny status bar icon
- An alert when a limit you've used resets

## What you need

- A Windows PC with [Node](https://nodejs.org) 22 or newer and PowerShell 7
- **[Orca](https://github.com/stablyai/orca)** on that PC, running and signed in to the tools you use. All the numbers come from it, so
  the tracker doesn't work without it.
- An Android 13 or newer phone. It has been used on a Nothing phone; other phones and tablets are
  untested, and the phone-brand themes are close in spirit, not exact copies.
- A GitHub account, for one private repo that carries the encrypted numbers

**[Download the app (APK)](https://github.com/russellmagdaong/limitdots/releases)**. It's an early version of a personal
project. It shows numbers once the PC side below is set up.

## How it works

```
Orca on your PC  ->  helper (Node)  ->  private GitHub repo  ->  phone app
                     keeps only the     holds one encrypted      decrypts it and
                     limits, encrypts   file                     draws the widgets
```

- **`helper/`** reads the numbers Orca already shows (`orca account list --json`), keeps only the
  limits, encrypts them (AES-256-GCM) and uploads them. It never touches your login tokens, opens no
  port and has no npm dependencies.
- **`android/`** is the app, in Kotlin and Jetpack Compose. It keeps the last numbers it got, so it
  still shows them, with their age, when the PC is off.
- The encryption key stays on your PC and phone. GitHub only sees that an upload happened, and when.

## Setup, in order

1. **A private data repo and two tokens.** Create a private GitHub repo for the data (it only ever
   holds encrypted numbers), then two fine-grained tokens limited to that one repo: a **write** token
   (Contents: Read and write) that stays on the PC, and a **read-only** token (Contents: Read-only)
   that goes to the phone. Details in [helper/README.md](helper/README.md).
2. **Helper on the PC.** Keep Orca running and signed in, run
   `pwsh -File helper\scripts\configure-relay.ps1` to save the repo and tokens (it checks that the
   phone's token really is read-only), then `pwsh -File helper\scripts\install-autostart.ps1`. It starts
   now and at every sign-in.
3. **Install the app.** On the phone, open the [releases page](https://github.com/russellmagdaong/limitdots/releases),
   download the APK and open it. Android asks you to allow installs from your browser the first time. To build it
   yourself instead, see [android/README.md](android/README.md).
4. **Pair the phone.** Copy the line in `%APPDATA%\LimitDotsHelper\pairing.txt` to the phone and
   paste it in the app under Settings → Connection → Save. It holds the read-only token and the
   encryption key, so treat it like a password.
5. **Widgets.** Long-press the home screen → Widgets → LimitDots: **Usage ring**, **Usage bars**,
   **Usage grid**, **Next reset**. Ring, bars and next reset ask which tool or limit to show.

In the app's settings you can choose the status bar icon (Ring, Number, or Hidden until a limit
passes a level you pick), when numbers turn red, which tools to show, and which tools send reset
notifications.

## Troubleshooting

The line under **LIMITS** on the main screen says what's wrong:

| It says | What to do |
|---|---|
| PC connected · updated 2m ago | Nothing — all good. |
| Orca isn't running on your PC | Open Orca on the PC. The helper only reads Orca; it doesn't start it. |
| Orca reported an error | Open Orca and check that the tools are signed in. `%APPDATA%\LimitDotsHelper\helper.log` has the error text. |
| Your PC isn't reporting | The PC is off or asleep, or the helper isn't running. Numbers shown are the last ones received. |
| Can't connect | The phone has no internet, or GitHub can't be reached. Numbers shown are the last ones received. |
| Can't read your PC's data — pair again in settings | The read token expired or was revoked, or the key changed. Paste the current line from `pairing.txt` again. |
| No data from your PC yet — is the helper running? | Nothing has been uploaded yet. Check `helper.log` for the reason. |
| Not set up — add your PC in settings | Do step 4. |

Other things:

- **No status bar icon in Hidden mode.** That's intended until a limit passes your chosen level.
  The notification is still in the shade.
- **A tool shows an error instead of limits** (for example "Not signed in"). That's what Orca
  reports for that tool; sign in to it on the PC.
- **"reset (estimated)"** means the reset time passed while the phone couldn't reach the PC, so 0% is
  a guess until fresh numbers arrive.
- **Numbers lag a few minutes.** The helper uploads when the numbers change (and at least every 5 minutes);
  the app checks every few minutes while its notification is running, and every 15 minutes otherwise.

## Tests

```powershell
cd helper;  node --test
cd android; .\gradlew.bat test
```

## License

[MIT](LICENSE). The bundled fonts (Doto, Inter, Source Serif 4) are under the SIL Open Font License; see
[android/third_party/fonts](android/third_party/fonts).

Not affiliated with Anthropic, OpenAI, Google, Nothing or Orca.
