# Architecture

Rook! follows a layered Android architecture built with Kotlin, Jetpack Compose, and Material 3 Expressive.

## Module and Package Layout

All Kotlin source and unit test files live under `com.rootlocalghost.rook`:

```text
app/src/main/java/com/rootlocalghost/rook/
├── MainActivity.kt               # Edge-to-edge host, SplashScreen, NavHost
├── RookApplication.kt            # App-scoped singletons & lifecycle engine shutdown
├── data/
│   ├── SavedGamesRepository.kt   # AtomicFile JSON persistence for active PGN review
│   └── SettingsRepository.kt     # SharedPreferences-backed EngineSettings StateFlow
├── domain/
│   ├── chess/                    # ChessRules (chesslib wrapper) & GameReviewAnalysis
│   ├── model/                    # Immutable chess & evaluation models
│   └── pgn/                      # PGN parser for single & multi-game files
├── engine/
│   ├── DeviceCapabilitiesProvider.kt # Safe CPU/RAM thread & hash ceilings
│   ├── EngineBinaryLocator.kt    # Packaged nativeLibraryDir & validated custom imports
│   ├── EngineModels.kt           # Settings, theme modes, font families, PvLine
│   ├── ResourceMonitor.kt        # Process PSS, system RAM, CPU%, thermal status
│   ├── ThermalBatteryMonitor.kt  # Thermal/battery broadcast & listener guardrails
│   └── UciEngineRunner.kt        # Serialized UCI subprocess controller
└── ui/
    ├── RookViewModel.kt          # Unidirectional state holder for UI & batch jobs
    ├── components/               # ChessBoard, EvalGraph, EvaluationBar, MoveListPanel
    ├── screens/                  # AnalysisScreen, SettingsScreen, ChangelogData
    └── theme/                    # RookTheme (Light/Dark/Black + bundled fonts)
```

## Runtime Data Flow

```mermaid
flowchart LR
    UI["Compose UI (AnalysisScreen / SettingsScreen)"] --> VM["RookViewModel"]
    VM --> Data["SettingsRepository & SavedGamesRepository"]
    VM --> Domain["ChessRules / PgnParser / GameReviewAnalysis"]
    VM --> Engine["UciEngineRunner (UCI Mutex)"]
    Engine --> Stockfish["libstockfish.so (nativeLibraryDir)"]
    Monitor["ThermalBatteryMonitor & DeviceCapabilities"] --> VM
```

## Key Design Decisions

- **Offline-first fonts:** Variable TTFs (`google_sans_rounded`, `plus_jakarta_sans`, `inter`, `jetbrains_mono`) are bundled directly in `res/font` with zero runtime network calls.
- **Native execution model:** `packaging.jniLibs.useLegacyPackaging = true` extracts `libstockfish.so` into `applicationInfo.nativeLibraryDir` so `ProcessBuilder` can execute it directly. Each ELF `PT_LOAD` segment uses `0x4000` (16 KB) alignment.
- **Thermal and memory safety:** `DeviceCapabilitiesProvider` caps threads and hash size using total and available RAM. `ThermalBatteryMonitor` throttles or pauses batch analysis when the device heats up or enters power save mode.
- **Serialized UCI protocol:** `UciEngineRunner` guards all process commands with a `Mutex` and throttles UI PV emissions (`sample(120L)`) to prevent main-thread jank.
- **Atomic persistence:** `SavedGamesRepository` writes JSON via `AtomicFile` to prevent corruption on unexpected shutdown.
