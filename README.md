<p align="center">
  <img src="assets/hero-banner.svg" alt="Rook! — Offline Stockfish analysis for Android" width="100%" />
</p>

# Rook!

Rook! is a free, offline Android chess analyzer that runs Stockfish NNUE right on your phone. Paste a PGN, step through your games, run a full review, and see where you dropped points — no account, no ads, and no internet connection required.

## Screenshots

| Analysis | Move List | Settings |
| :---: | :---: | :---: |
| ![Analysis screen](assets/screenshots/analysis.png) | ![Move list screen](assets/screenshots/moves.png) | ![Engine](assets/screenshots/engine_performance.png) |

## What it does

- **Imports PGNs and FENs.** Paste text, pull from your clipboard, or pick a `.pgn` file from storage.
- **Runs Stockfish locally.** Live MultiPV lines, WDL numbers, dashed red threat arrows, and full-game reviews (`Fast`, `Balanced`, or `Fixed Depth`).
- **Marks every move clearly.** Custom vector icons for `Brilliant`, `Great`, `Best`, `Excellent`, `Good`, `Book`, `Tricky` (`!?`, added Dec 2026), `Inaccuracy`, `Mistake`, `Miss`, and `Blunder`.
- **Helps you review.** Two-column White/Black move list, round-dot evaluation graph with clock bars, Coach banner with `Follow-Up` playback, key-moment jump chips, a Game Report sheet, Annotated PGN export, and a **Retry Mistakes** drill.
- **Looks sharp on OLED and daylight screens.** Signature Lime theme across Light, Dark, pure Black (`#000000`), and System modes, with optional Material You dynamic color and offline-bundled fonts (`Google Sans Rounded` by default, plus `Outfit + DM Sans`, `Jakarta + Inter`, and `System`).
- **Protects your device.** Automatically throttles or pauses batch reviews if your phone gets warm or drops low on battery.

More detail lives in [FEATURES.md](FEATURES.md), [ARCHITECTURE.md](ARCHITECTURE.md), [PRIVACY_AND_SECURITY.md](PRIVACY_AND_SECURITY.md), and [CHANGELOG.md](CHANGELOG.md).

## Building it yourself

You'll need Android Studio (or the Android command-line tools), Android SDK Platform **37.1**, and **JDK 25**. Put your local SDK path in `local.properties` (already ignored by Git).

```powershell
# Windows
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleRelease
```

```shell
# macOS / Linux
chmod +x ./gradlew
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

Release APKs end up at `app/build/outputs/apk/release/Rook-v<versionName>-universal.apk`. If you don't set signing environment variables, Gradle produces an unsigned APK locally.

### Bumping the version

Change `rook.versionName` and `rook.versionCode` in [gradle.properties](gradle.properties). GitHub Actions can override both with `-PversionName` and `-PversionCode`.

### Updating dependencies

One command updates `gradle/libs.versions.toml` (and the Gradle wrapper if you pass the flag):

```powershell
# Windows
.\scripts\update-deps.ps1 -UpdateWrapper
```

```shell
# macOS / Linux
./scripts/update-deps.sh --wrapper
```

### Bundled Stockfish

The app runs `app/src/main/jniLibs/arm64-v8a/libstockfish.so` directly from `nativeLibraryDir`, so it has to keep 16 KB ELF `PT_LOAD` alignment (`0x4000`). If you want to rebuild or swap the binary, follow [BUILDING_STOCKFISH.md](BUILDING_STOCKFISH.md).

## Feedback and contributing

Hit a bug or want a feature? Open an issue using the templates in `.github/ISSUE_TEMPLATE/`. If you want to send a pull request, check [CONTRIBUTING.md](CONTRIBUTING.md) first.

## License

Rook! is licensed under **GPL-3.0-or-later** — see [LICENSE](LICENSE). Stockfish is also GPL-3.0-or-later; its license ships inside the APK at `app/src/main/assets/licenses/Stockfish-Copying.txt`, and exact checksums are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
