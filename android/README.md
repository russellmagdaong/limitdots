# LimitDots (Android)

Kotlin + Jetpack Compose app, sideloaded with adb. Package `app.agenttracker`, minSdk 33.

## Toolchain (known to work)

| Piece | Version | Where |
|---|---|---|
| JDK | Microsoft OpenJDK 21.0.13 (zip, user install) | `%LOCALAPPDATA%\Programs\jdk-21` |
| Android command-line tools | 16111833 | `%LOCALAPPDATA%\Android\Sdk\cmdline-tools\latest` |
| Platform | android-37.2 (compileSdk 37, minor 2; targetSdk 37) | `%LOCALAPPDATA%\Android\Sdk\platforms` |
| Build tools | 37.0.0 | |
| Platform tools (adb) | 37.0.3 | `%LOCALAPPDATA%\Android\Sdk\platform-tools` |
| Gradle (wrapper) | 9.9.3 | |
| Android Gradle Plugin | 9.5.3 | `gradle/libs.versions.toml` |
| Kotlin | 2.4.21 | |
| Compose BOM | 2026.11.01 | |
| Glance | 1.2.0 | |

Newer JDKs (24, for example) are too new for the Android Gradle Plugin, so point Gradle at JDK 21:

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\Programs\jdk-21"
```

`local.properties` (not committed) holds `sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk`.

Note: the SDK manager script breaks on paths with spaces and on `;` in package names. Use the
8.3 short path for `--sdk_root`/`JAVA_HOME` and slash names, e.g. `sdkmanager "platforms/android-37.2"`.

## Build, test, install

```powershell
cd android
.\gradlew.bat test            # unit tests (JUnit + Robolectric)
.\gradlew.bat assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat installDebug    # needs a connected phone (below)
.\gradlew.bat assembleRelease "-Plimitdots.signing=<file>"   # signed release; see app/build.gradle.kts
```

## Connect the phone (wireless debugging)

1. Settings → About phone → tap Build number 7 times to unlock Developer options.
2. Settings → System → Developer options → Wireless debugging → on → "Pair device with pairing code".
3. On the PC: `adb pair <ip:port> <code>` (the pairing port), then `adb connect <ip:port>` (the port shown on the Wireless debugging screen).
4. `adb devices` should list the phone.

## Fonts

Bundled in `app/src/main/res/font` (SIL Open Font License; texts in `third_party/fonts`):
Doto Black (dot-matrix), Source Serif 4 Medium/SemiBold (never the thin weights), Inter Regular/Medium.
