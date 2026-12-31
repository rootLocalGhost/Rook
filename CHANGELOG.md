# Changelog

All notable user-facing changes to **Rook!** are documented here. The app also shows these release notes inside **Settings → What's New**.

## [2.1.0] - 2026-12-31

### Added — Event Log: Tricky Move (Chess.com, December 2026)

- Added the **Tricky Move** (`!?`) classification introduced by Chess.com in December 2026. A move receives the purple four-point spark badge when it is not the absolute top engine line (`cpLoss <= 45`) yet creates a sharp MultiPV gap (`pvGapCp >= 120`) that poses tough practical problems for the opponent.
- Added crisp custom vector icons for all 11 move annotation badges (`Brilliant`, `Great`, `Best`, `Excellent`, `Good`, `Book`, `Tricky`, `Inaccuracy`, `Mistake`, `Miss`, `Blunder`) replacing plain letters and symbols.
- Changed the Move List to a clean two-column White / Black layout with move numbers, zebra striping, and badge filter clearing.
- Added desktop parity upgrades: Neo-Lime Light/Dark/Black OLED palette, redesigned 100×100 Neo pieces with warm graphite Black shading, FEN-aware Opening Book, Coach Banner with Follow-Up playback, Key Moments strip, Game Report sheet with Annotated PGN export, Retry Mistakes Drill, Library/FEN sheet, Auto-Play, multi-arrows, dashed red Threat arrow, round-dot Eval Graph with `[%clk]` bars, UCI `id name`, and synthesized sound effects.

### Changed

- Restored **Google Sans Rounded** as the default app font while keeping `Outfit + DM Sans`, `Jakarta + Inter`, and `System` selectable in Settings.

### Fixed

- Eliminated UI stutter while navigating the board with Stockfish running: isolated `engineStateFlow` reads into `distinctUntilChanged` leaf flows, increased live PV emit sample interval (`120 ms` → `260 ms`), debounced rapid live restarts (`120 ms` → `280 ms`), cached `materialSummary` by FEN, and moved `buildReport()` off the UI thread.
- Cleared compiler warnings in `ChessSoundEffects.kt` (`runCatching`) and `SettingsScreen.kt` (`Slider(state = ...)`).

## [2.0.0] - 2026-12-29

### Added

- Signature **Lime** default theme with **Light**, **Dark**, and **Black (OLED)** modes.
- Optional **Material You dynamic color** toggle in Settings (off by default).
- Offline-bundled variable fonts in `app/src/main/res/font`: **Google Sans Rounded** (default), **Plus Jakarta Sans**, **Inter**, and **JetBrains Mono**.
- Font family picker in Settings (`Google Sans Rounded`, `Jakarta + Inter`, `System`).
- Native cold-start splash screen using `androidx.core:core-splashscreen` matched to Light and Dark lime themes.
- Animated lime hero SVG at `assets/icon.svg` with reduced-motion support.
- In-app changelog viewer inside **Settings → What's New**.
- Easy version management via `rook.versionName` and `rook.versionCode` in `gradle.properties`.
- One-command dependency update scripts: `scripts/update-deps.ps1` and `scripts/update-deps.sh`.
- `ARCHITECTURE.md`, `FEATURES.md`, `PRIVACY_AND_SECURITY.md`, GitHub issue/PR templates, and `.agents/GUIDE.md`.

### Changed

- Aligned source and test directory layout from `java/com/rook/chess` to `java/com/rootlocalghost/rook`.
- Updated `composeBom` to `2026.12.00` and `activityCompose` to `1.13.1`.
- Redesigned app icon drawables (`ic_rook_logo.xml`, `ic_launcher_background.xml`, `ic_launcher_foreground.xml`) in lime and deep forest.
- Upgraded Settings transitions and cards with Material 3 Expressive spatial/effects spring specs and accessible `limeText` contrast.
- Replaced `GameSelectorBottomSheet` `Column` with `LazyColumn` for smooth scrolling on large PGN files.

### Fixed

- Disabled `android:allowBackup` in `AndroidManifest.xml` to protect app-private data.
- Validated imported custom engine binaries for ELF magic bytes, 200 MB size cap, atomic rename, and canonical path bounds.
- Sanitized FEN strings before sending UCI `position fen` commands to block command injection.
- Explicitly set `ContextCompat.RECEIVER_NOT_EXPORTED` on the battery/power-save broadcast receiver.
- Removed per-ply `animateFloatAsState` loops in `EvalGraph` and replaced them with a single spring playhead indicator.
- Moved PGN file loading in `PgnImportBottomSheet` off the UI thread with a 5 MB safety limit.
- Added the current value to the `Threads` slider label in Settings and allowed replacing the engine binary at any time.

## [1.0.0] - 2026-12-14

### Added

- PGN import, flip-aware player labels, board navigation, and selectable board/piece themes.
- Live Stockfish NNUE analysis and cancellable sequential full-game review.
- Evaluation graph, move-quality annotations, per-side accuracy estimates, and saved review data.
- CPU/RAM telemetry with a safe `N/A` GPU fallback.
- Material You theming and a branded launch experience.
- 16 KB-aligned ARM64 Stockfish packaging and reproducible release/build workflows.
