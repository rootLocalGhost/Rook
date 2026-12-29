<p align="center">
  <img src="assets/icon.svg" width="128" height="128" alt="Rook! logo" />
</p>

<h1 align="center">Rook!</h1>

<p align="center">
  Offline-first Android chess analyzer powered by <strong>Stockfish NNUE</strong>, built with <strong>Jetpack Compose</strong> and <strong>Material 3 Expressive</strong>.
</p>

---

## Screenshots

| Analysis | Move List | Settings |
| :---: | :---: | :---: |
| ![Analysis screen](assets/screenshots/analysis.png) | ![Move list screen](assets/screenshots/moves.png) | ![Engine performance](assets/screenshots/engine_performance.png) |

---

## Highlights

- **Signature Lime Theme:** High-contrast Lime (`#B8F229` / `#C3FF38`) default palette with **Light**, **Dark**, **Black (OLED)**, and **System** modes.
- **Offline Fonts:** Bundles `Google Sans Rounded` (default), `Plus Jakarta Sans`, `Inter`, and `JetBrains Mono` locally in `res/font` with a font picker in Settings.
- **Material 3 Expressive Motion:** Spatial and effects spring specs, theme-matched native SplashScreen, and reduced-motion support.
- **Live & Full-Game Analysis:** Real-time MultiPV engine lines, cancellable full-game review, move-quality badges, and per-side accuracy estimates.
- **Hardware Guardrails:** Live CPU/RAM sparklines with automatic thermal and battery throttling (`GPU: N/A` where Android has no public API).
- **100% Offline & Private:** Zero network permissions, zero trackers, and validated local engine imports.

See [FEATURES.md](FEATURES.md), [ARCHITECTURE.md](ARCHITECTURE.md), [PRIVACY_AND_SECURITY.md](PRIVACY_AND_SECURITY.md), and [CHANGELOG.md](CHANGELOG.md) for full details.

---

## Project History

Rook! began as a compact, offline chess reviewer designed to bring fast Stockfish NNUE analysis and clean Material 3 Expressive ergonomics to Android without accounts or cloud servers. Version `2.0.0` introduced the signature Lime palette, offline bundled fonts, OLED Black mode, hardened engine security, and performance optimizations.

---

## Build Locally (APK Only)

Install Android Studio (or Android command-line tools), Android SDK Platform 37, and JDK 25. Keep machine-specific SDK paths in `local.properties` (ignored by Git).

```powershell
# Windows: run unit tests and build release APK
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleRelease
```

```shell
# macOS / Linux
chmod +x ./gradlew
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

Release APKs are written to:

```text
app/build/outputs/apk/release/Rook-v<versionName>-universal.apk
```

### Easy Version Management

Update `rook.versionName` and `rook.versionCode` in [gradle.properties](gradle.properties). CI can override both values with `-PversionName=x.y.z -PversionCode=n`.

### Update All Dependencies in One Command

```powershell
# Windows
.\scripts\update-deps.ps1 -UpdateWrapper
```

```shell
# macOS / Linux
./scripts/update-deps.sh --wrapper
```

### Replace or Rebuild Stockfish

The ARM64 engine binary lives at `app/src/main/jniLibs/arm64-v8a/libstockfish.so` and must use 16 KB ELF `PT_LOAD` alignment (`0x4000`). Follow [BUILDING_STOCKFISH.md](BUILDING_STOCKFISH.md) to rebuild from source.

---

## Feedback & Contributing

- Found a bug? Open an issue using the **Bug report** template.
- Have an idea? Open an issue using the **Feature request** template.
- Want to send a PR? Read [CONTRIBUTING.md](CONTRIBUTING.md) first.

---

## License

Rook! is licensed under **GNU General Public License v3.0 or later** ([LICENSE](LICENSE)). Stockfish is also GPL-3.0-or-later; its license text is bundled inside the app at `app/src/main/assets/licenses/Stockfish-Copying.txt`. Attribution and checksums are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
