# Privacy and Security

Rook! runs entirely on your phone. Here is what that means in practice.

## Privacy

- **No network permission.** `AndroidManifest.xml` does not ask for `INTERNET`. Your games, PGNs, FENs, and settings stay on your device.
- **No trackers or analytics.** There are no ad SDKs, crash uploaders, or usage beacons in the project.
- **Offline assets.** Fonts live inside `app/src/main/res/font/`, sounds are generated locally with `AudioTrack`, and Stockfish runs as a local binary.

## Safeguards in the code

- **App backups disabled:** `android:allowBackup="false"` keeps app-private reviews, saved games, settings, and imported engine binaries out of cloud or ADB backups.
- **UCI input checks:** `UciEngineRunner.sanitizeFen()` rejects `\n`, `\r`, and `\u0000` before sending `position fen` to Stockfish.
- **Custom engine import checks:** `EngineBinaryLocator.importStockfishBinaryFromUri()`:
  - rejects files over 200 MB,
  - checks the ELF header (`0x7F 45 4C 46`),
  - writes to a temp file before replacing the target binary,
  - keeps `customPath` lookups inside the app-private `engines/` directory.
- **Explicit broadcast receiver flag:** `ThermalBatteryMonitor` registers receivers with `ContextCompat.RECEIVER_NOT_EXPORTED`.
- **Bounded PGN reads:** `PgnImportBottomSheet` reads picked files on `Dispatchers.IO` and stops at 5 MB to avoid UI freezes or memory spikes.

## Reporting a security issue

If you spot a bug with security impact, please open a private security advisory on GitHub or reach out to the maintainer before posting details publicly.
