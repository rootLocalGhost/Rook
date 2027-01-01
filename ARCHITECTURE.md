# Architecture

Rook! is a single-module Android app written in Kotlin with Jetpack Compose and Material 3 Expressive. Here is how the pieces fit together.

## Folder layout

Source and test files live under `com.rootlocalghost.rook`:

```text
app/src/main/java/com/rootlocalghost/rook/
├── MainActivity.kt               # Edge-to-edge host, SplashScreen, NavHost
├── RookApplication.kt            # App singletons and background engine cleanup
├── data/
│   ├── GameLibraryRepository.kt  # Saved multi-game library (library.json)
│   ├── SavedGamesRepository.kt   # Active review persistence (current_review.json)
│   └── SettingsRepository.kt     # SharedPreferences-backed EngineSettings
├── domain/
│   ├── chess/
│   │   ├── ChessRules.kt         # FIDE rules, FEN, SAN via chesslib
│   │   ├── GameReviewAnalysis.kt # Classification, accuracy, report, PGN export
│   │   └── OpeningBook.kt        # Normalized FEN opening lookup
│   ├── model/                    # Immutable chess and evaluation types
│   └── pgn/PgnParser.kt          # Single/multi-game PGN and [%clk] parser
├── engine/
│   ├── DeviceCapabilitiesProvider.kt # Safe thread/hash limits from RAM & cores
│   ├── EngineBinaryLocator.kt    # Packaged binary lookup + validated imports
│   ├── EngineModels.kt           # Settings, themes, fonts, review speed modes
│   ├── ResourceMonitor.kt        # Optional CPU/RAM/thermal sampling
│   ├── ThermalBatteryMonitor.kt  # Thermal and battery guardrail listeners
│   └── UciEngineRunner.kt        # Mutex-serialized Stockfish subprocess runner
└── ui/
    ├── ChessSoundEffects.kt      # Offline PCM AudioTrack sound synth
    ├── RookViewModel.kt          # Screen state, live/batch jobs, drill, library
    ├── components/               # ChessBoard, EvalGraph, EvaluationBar, MoveListPanel, badges
    ├── screens/                  # AnalysisScreen, AnalysisSheets, SettingsScreen, ChangelogData
    └── theme/RookTheme.kt        # Light/Dark/Black Neo-Lime palettes & fonts
```

## How data moves

```mermaid
flowchart LR
    UI["Compose Screens"] --> VM["RookViewModel"]
    VM --> Data["Settings / Saved Review / Library"]
    VM --> Domain["ChessRules / PgnParser / OpeningBook / Review"]
    VM --> Engine["UciEngineRunner (Mutex)"]
    Engine --> SF["libstockfish.so"]
    HW["ThermalBatteryMonitor & DeviceCapabilities"] --> VM
```

## Practical decisions worth knowing

- **Keeping navigation smooth while Stockfish runs:** `AnalysisScreen` reads `engineStateFlow` through small `distinctUntilChanged()` leaf flows instead of observing the whole state at the root. Combined with `260 ms` PV sampling in `UciEngineRunner` and a `280 ms` restart debounce in `RookViewModel`, stepping through moves doesn't force the board or move list to recompose on every engine line.
- **Native Stockfish execution:** `packaging.jniLibs.useLegacyPackaging = true` extracts `libstockfish.so` into `applicationInfo.nativeLibraryDir` so `ProcessBuilder` can run it directly. All `PT_LOAD` segments stay aligned to `0x4000` (16 KB).
- **Atomic writes:** Both `SavedGamesRepository` and `GameLibraryRepository` write through Android's `AtomicFile` so a sudden kill won't corrupt saved games.
- **No network calls:** Fonts are bundled as variable TTFs inside `app/src/main/res/font/`, and sound effects are synthesized in code.
- **Material 3 Expressive motion:** Geometry and corner morphs use spatial springs (`fastSpatialSpec`, `defaultSpatialSpec`); color and fade transitions use effects springs (`fastEffectsSpec`) so colors never overshoot.
