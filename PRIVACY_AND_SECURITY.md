# Privacy and Security

## Privacy

- **100% Offline Analysis:** Rook! runs Stockfish locally on your device. No games, PGNs, moves, or settings leave your device.
- **No Network Permissions:** `AndroidManifest.xml` does not request `INTERNET`.
- **No Analytics or Trackers:** Zero telemetry SDKs, crash-reporting services, or ad libraries are included.
- **Offline Fonts:** All fonts are bundled locally in `app/src/main/res/font` with no runtime font downloads.

## Security Hardening

- **Backups Disabled:** `android:allowBackup="false"` prevents app-private reviews, settings, and engine binaries from being extracted via cloud or ADB backups.
- **UCI Command Injection Defense:** `UciEngineRunner.sanitizeFen()` rejects control characters (`\n`, `\r`, `\u0000`) before writing `position fen` commands to Stockfish.
- **Safe Custom Engine Imports:** `EngineBinaryLocator.importStockfishBinaryFromUri()`:
  - Caps imported binary size at 200 MB.
  - Verifies the ELF magic header (`0x7F 45 4C 46`) before accepting a file.
  - Writes to a temporary file and atomically replaces the target binary.
  - Restricts `customPath` lookups to canonical paths inside the app-private `engines/` directory.
- **Explicit Receiver Export Flags:** `ThermalBatteryMonitor` registers receivers using `ContextCompat.RECEIVER_NOT_EXPORTED`.
- **Safe PGN File Loading:** `PgnImportBottomSheet` reads user-selected files on `Dispatchers.IO` with a 5 MB limit to protect against UI freezes and memory exhaustion.

## Reporting Vulnerabilities

If you find a security issue, please open a private security advisory on GitHub or report it responsibly through the repository owner before public disclosure.
