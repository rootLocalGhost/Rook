# Contributing

Thanks for taking an interest in Rook!. Pull requests of any size are welcome — bug fixes, UI polish, tests, and docs all help.

## Local setup

1. Install Android Studio (or the Android command-line tools), Android SDK Platform **37.1**, and **JDK 25**.
2. Point `local.properties` at your SDK (it's ignored by Git).
3. Run the tests and build:

   ```shell
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:assembleRelease
   ```

   On Windows, use `.\gradlew.bat` instead.

## Ground rules

- Keep `chesslib` work, report math, file I/O, and engine calls off the main thread.
- Keep Stockfish UCI commands serialized behind `uciMutex` and handle timeouts or crashes explicitly — don't silently swallow errors.
- Use theme roles (`MaterialTheme.colorScheme` / `LocalRookColors.current`) rather than scattering raw hex colors through screens.
- Keep `libstockfish.so` 16 KB-aligned (`0x4000`). Don't strip or re-link it without checking `PT_LOAD` alignment.
- Don't commit signing keys, `local.properties`, generated APKs/AABs, or IDE workspace files.
- Keep `CHANGELOG.md` and `app/src/main/java/com/rootlocalghost/rook/ui/screens/ChangelogData.kt` in sync when user-facing behavior changes.

## Updating the Stockfish binary

Use the manual **Build 16 KB Stockfish** GitHub Actions workflow to build an official release tag into a drop-in ZIP. Check the SHA-256 and `PT_LOAD` alignment before replacing `app/src/main/jniLibs/arm64-v8a/libstockfish.so`, then update [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). The currently checked-in binary (`sf_19`) has its verified checksum recorded there.

## Signing releases

Signing credentials belong only in local environment variables or GitHub Actions secrets (`ANDROID_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`). Local `:app:assembleRelease` runs without them stay unsigned on purpose.

## Pull requests

Briefly describe what changed and why, note the tests/build you ran, and attach a screenshot if the UI changed. All contributions are covered by the repo's GPL-3.0-or-later license.
