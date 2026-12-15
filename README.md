# Rook!

Rook! is an Android chess analyzer built with Jetpack Compose and Material 3 Expressive. It imports PGN games, provides interactive board navigation, and uses an embedded Stockfish NNUE engine for live and full-game analysis.

The app's brand color is `#FF4800` when Material You dynamic color is disabled. Dynamic colors are enabled by default on supported Android versions, with the brand palette used as the fallback.

## Features

- Import PGN files and navigate games with flip-aware White and Black player labels.
- Run live position analysis or a sequential, cancellable full-game review.
- View engine evaluations, principal variations, move-quality classifications, and per-side accuracy estimates.
- Scrub the evaluation graph to jump to a ply; move-quality markers appear on the graph and board.
- See a live CPU/RAM sparkline during analysis. GPU utilization is shown as `N/A` because Android has no public, device-independent GPU utilization API.
- Choose from curated board and piece themes, app theme modes, and Material You color options.
- Save the current PGN review and its analysis locally for reopening.
- Run Stockfish from Android's extracted native-library directory. The bundled ARM64 engine has 16 KB-aligned ELF load segments.

## Platform and architecture

| Area | Implementation |
| --- | --- |
| Language and UI | Kotlin, Jetpack Compose, Material 3 Expressive |
| Chess rules and board state | `com.github.bhlangonijr:chesslib` |
| Engine | Stockfish NNUE, invoked through the UCI protocol |
| Application architecture | Compose screens, `RookViewModel`, chess domain logic, repositories |
| Local game persistence | App-private JSON using `AtomicFile` |
| Android | `minSdk 29`, `targetSdk 36`, `compileSdk 37` |
| Native ABIs | `arm64-v8a` and `x86_64` |

The repository currently includes `app/src/main/jniLibs/arm64-v8a/libstockfish.so`. An x86_64 Stockfish engine can be placed at `app/src/main/jniLibs/x86_64/libstockfish.so`; without that optional file, the app may run on an x86_64 emulator but will report the engine as unavailable there.

## Build locally

Install Android Studio or the Android command-line tools, Android SDK Platform 37, and JDK 25. The Gradle daemon JVM requirement is recorded in `gradle/gradle-daemon-jvm.properties`. Keep machine-specific SDK paths in the ignored `local.properties`; do not commit it.

```shell
# macOS/Linux
chmod +x ./gradlew
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

On Windows:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

To build a local release APK, run `:app:assembleRelease`. If release signing variables are not configured, Gradle leaves the release APK unsigned; debug builds continue to use Android's normal local debug signing. Release APKs are named `Rook-v<versionName>-universal.apk`.

### Replace or rebuild Stockfish

The ARM64 engine must be an Android AArch64 executable named `libstockfish.so`, with NNUE weights embedded and each ELF `PT_LOAD` segment aligned to `0x4000` (16 KB). Place it here:

```text
app/src/main/jniLibs/arm64-v8a/libstockfish.so
```

Use the [Stockfish 16 KB build guide](BUILDING_STOCKFISH.md) to reproduce an engine from an official release tag and verify it before replacing the bundled binary. The on-demand GitHub Actions workflow produces a ZIP whose `jniLibs/` directory can be extracted directly into `app/src/main/`.

## Orion Store and GitHub Releases

The `Release signed APK` workflow publishes a signed, universal APK to GitHub Releases when a `v*` tag is pushed, or when manually dispatched with a version/tag. It builds an APK only (no AAB), verifies its signature and 16 KB alignment, and asks GitHub to generate release notes. The release asset is named `Rook-v<version>-universal.apk`, which Orion Store can discover from the repository's GitHub Releases.

Before enabling the workflow, configure these encrypted GitHub Actions secrets:

- `ANDROID_KEYSTORE_BASE64`: base64-encoded release keystore.
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

The workflow writes the decoded keystore under the runner's temporary directory and supplies its path through `SIGNING_KEYSTORE_PATH`. Never commit keystores, passwords, or signing properties. The release workflow fails rather than publishing an unsigned APK if signing secrets are absent or incomplete.

For local signed builds, set `SIGNING_KEYSTORE_PATH`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, and `SIGNING_KEY_PASSWORD` in the build environment. See [CONTRIBUTING.md](CONTRIBUTING.md) for secret-handling guidance.

## License

Rook! and its source code are distributed under **GNU General Public License v3.0 or later**; see [LICENSE](LICENSE). Stockfish is also distributed under GPL-3.0-or-later. Its license text is included in the application at `app/src/main/assets/licenses/Stockfish-Copying.txt`; third-party attribution and the current bundled engine checksum are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

The Stockfish engine is a separately built native executable. This repository provides the corresponding-source location and a reproducible build recipe in [BUILDING_STOCKFISH.md](BUILDING_STOCKFISH.md). Review the applicable GPL terms before redistributing binaries.
