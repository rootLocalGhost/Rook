# Contributing

Thanks for helping improve Rook! Contributions should keep chess state, engine I/O, and Compose UI responsive and reliable.

## Development setup

1. Install Android Studio or Android command-line tools, Android SDK Platform 37, and JDK 25.
2. Keep the local SDK path in `local.properties` (ignored by Git).
3. Build and run the test suite:

   ```shell
   ./gradlew :app:assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```

   On Windows, use `.\gradlew.bat` instead.

## Change guidelines

- Keep changes focused and follow existing Kotlin, Compose, and repository patterns.
- Keep chesslib board work and engine/process I/O off the main thread.
- Serialize Stockfish UCI commands and handle process, parsing, and cancellation errors explicitly.
- Use Material theme roles, accessible labels, and stable Compose keys for UI additions.
- Preserve the 16 KB alignment of every native library. Never run a post-link strip or packaging step that changes the verified `libstockfish.so`.
- Add focused tests for new behavior and run the relevant unit tests before submitting.
- Do not add machine-specific paths, signing credentials, keystores, generated build outputs, or IDE workspace files.

## Native Stockfish updates

Use the manual `Build 16 KB Stockfish` workflow to choose an official Stockfish release tag and produce a drop-in ZIP. Verify the artifact's `VERSION.txt`, checksum, and `PT_LOAD` alignment before replacing `app/src/main/jniLibs/arm64-v8a/libstockfish.so`. Update [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) with the resulting source tag and checksum.

The current checked-in ARM64 binary's 16 KB alignment and SHA-256 are recorded in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Its upstream release tag is not currently recorded in the source tree; record the exact tag/commit before cutting a public release.

## Release signing

Release keys and passwords belong only in a local environment or encrypted GitHub Actions secrets. Never put them in `gradle.properties`, `local.properties`, source code, workflow YAML, or pull-request logs. A local `assembleRelease` without release signing environment variables is intentionally unsigned; debug builds do not require release credentials.

The GitHub release workflow uses the repository's encrypted `ANDROID_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, and `SIGNING_KEY_PASSWORD` secrets. It decodes the keystore into the ephemeral runner's temporary directory and removes it when the runner is discarded.

## Pull requests

- Explain the user-visible behavior and any compatibility impact.
- Include relevant test/build results.
- For native binary changes, include the upstream tag, SHA-256, ABI, and `0x4000` alignment verification.
- Keep generated APK/AAB files and signing material out of pull requests.

Contributions are distributed under the repository's GPL-3.0-or-later license.
