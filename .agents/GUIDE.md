# Rook! Agent Guide & Repository Memory

Use this file to keep project conventions, architecture decisions, and verification commands current across agent sessions.

## Core Conventions

- **Language style:** Use **ASD-STE100 Simplified Technical English** in chat, comments, docs, and UI text. Keep sentences short and active.
- **Package & directory:** Package is `com.rootlocalghost.rook`. Source and test files live in `app/src/main/java/com/rootlocalghost/rook/` and `app/src/test/java/com/rootlocalghost/rook/`.
- **Build output:** Build **only** a release APK (`:app:assembleRelease`). Do **not** build an AAB.
- **Version management:** Edit `rook.versionName` and `rook.versionCode` in `gradle.properties`. CI can override them with `-PversionName` and `-PversionCode`.
- **Dependency updates:** Run `./scripts/update-deps.ps1` (Windows) or `./scripts/update-deps.sh` (macOS/Linux). Add `-UpdateWrapper` / `--wrapper` to bump Gradle too.
- **Theme rules:** Signature Lime is the default theme (`useDynamicColor = false`). Support `SYSTEM`, `LIGHT`, `DARK`, and `BLACK` (OLED). Use `MaterialTheme.colorScheme` and `LocalRookColors.current` instead of raw hex values.
- **Fonts:** All fonts are bundled offline in `app/src/main/res/font/`: `google_sans_rounded.ttf` (default), `plus_jakarta_sans.ttf`, `inter.ttf`, `jetbrains_mono.ttf`.
- **Native Stockfish:** `app/src/main/jniLibs/arm64-v8a/libstockfish.so` must keep 16 KB `PT_LOAD` alignment (`0x4000`). Do not strip or re-link without verifying alignment.
- **Changelog sync:** Keep `CHANGELOG.md` and `app/src/main/java/com/rootlocalghost/rook/ui/screens/ChangelogData.kt` in sync for every release.

## Environment (Local Windows)

- **JDK 25:** `C:\Program Files\Android\Android Studio\jbr`
- **Android SDK:** `C:\Users\GHOST\AppData\Local\Android\Sdk`

## Verification Commands

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "C:\Users\GHOST\AppData\Local\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

## Change History

- **2026-12-31 (v2.1.0):** Added Chess.com's December 2026 **Tricky Move (`!?`)** event log entry, replaced letter/symbol annotation badges with crisp Compose `Canvas` vector icons, converted `MoveListPanel` to two separate White/Black columns, restored `Google Sans Rounded` as the default font, fixed navigation lag while Stockfish runs (isolated `distinctUntilChanged` flows, `260 ms` PV sample, `280 ms` debounce, off-thread `buildReport()`), and cleared all compiler warnings.
- **2026-12-29 (v2.0.0):** Aligned source folders to `com.rootlocalghost.rook`, updated `composeBom` (`2026.12.00`) and `activityCompose` (`1.13.1`), added `core-splashscreen`, bundled offline fonts, applied signature Lime theme with Light/Dark/Black modes, redesigned logo & animated hero SVG, added in-app changelog, fixed security issues (ELF check, FEN sanitization, `allowBackup=false`, receiver flag), optimized `EvalGraph` and PGN file import, and added full repo documentation & GitHub templates.
