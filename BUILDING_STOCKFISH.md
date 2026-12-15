# Building 16 KB-aligned Stockfish for Android

This guide builds Stockfish from an official source release for Android `arm64-v8a`. The resulting executable is packaged as `libstockfish.so`, with NNUE networks embedded, and linked so every ELF `PT_LOAD` segment is aligned to 16 KB (`0x4000`).

## Recommended: GitHub Actions

Run **Actions → Build 16 KB Stockfish → Run workflow** and enter an official Stockfish release tag such as `sf_17.1` or `sf_18`. Leave the input as `latest` to resolve the current official GitHub release.

The workflow downloads that tag's source archive, runs `make net`, builds with the Android NDK, strips the output, verifies all load segments, and uploads a ZIP containing:

```text
jniLibs/arm64-v8a/libstockfish.so
VERSION.txt
```

Extract the ZIP's `jniLibs/` directory into `app/src/main/`. Keep `VERSION.txt` with the release/build record; it contains the exact upstream tag, source archive URL, and binary SHA-256.

## Build locally on Linux

Requirements: Git, `curl`, `tar`, `make`, `zip`, and Android NDK r27 or later. `ANDROID_NDK_LATEST_HOME` is preferred when set; otherwise select an installed NDK under the Android SDK.

```bash
set -euo pipefail

TAG=sf_18
WORK="$PWD/stockfish-android-build"
mkdir -p "$WORK/source"
curl -fL "https://github.com/official-stockfish/Stockfish/archive/refs/tags/${TAG}.tar.gz" \
  -o "$WORK/stockfish.tar.gz"
tar -xzf "$WORK/stockfish.tar.gz" -C "$WORK/source"
SRC="$(find "$WORK/source" -mindepth 1 -maxdepth 1 -type d -print -quit)/src"

SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
NDK_ROOT="${ANDROID_NDK_LATEST_HOME:-}"
if [[ -z "$NDK_ROOT" || ! -x "$NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android24-clang++" ]]; then
  NDK_ROOT="$(find "$SDK_ROOT/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"
fi
test -x "$NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android24-clang++"
BIN="$NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin"

cd "$SRC"
make net
make -j"$(nproc)" build \
  ARCH=armv8 \
  COMP=ndk \
  CXX="$BIN/aarch64-linux-android24-clang++" \
  EXTRACXXFLAGS="-O3 -DNDEBUG -fPIE" \
  EXTRALDFLAGS="-pie -static-libstdc++ -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384"
"$BIN/llvm-strip" --strip-unneeded stockfish
```

`make net` downloads the network files referenced by this source release. The Stockfish build embeds the required NNUE networks in the generated executable; do not omit `make net`.

## Verify ELF alignment and package

Verify every `LOAD` segment (not only the first one):

```bash
set -euo pipefail
PROGRAM_HEADERS="$("$BIN/llvm-readelf" --program-headers --wide "$SRC/stockfish")"
mapfile -t LOAD_ALIGNMENTS < <(printf '%s\n' "$PROGRAM_HEADERS" | awk '$1 == "LOAD" { print $NF }')
test "${#LOAD_ALIGNMENTS[@]}" -gt 0
for alignment in "${LOAD_ALIGNMENTS[@]}"; do
  printf 'PT_LOAD alignment: %s\n' "$alignment"
  [[ "$alignment" == "0x4000" ]] || {
    echo "Expected every LOAD segment to use 0x4000 alignment." >&2
    exit 1
  }
done

"$BIN/llvm-readelf" -lW "$SRC/stockfish" | grep -E 'LOAD|0x4000'
```

If any load segment reports `2**12` (`0x1000`), do not package or distribute the binary. Rebuild with both linker flags above.

Create the Android Studio drop-in layout and provenance record:

```bash
OUT="$WORK/package"
mkdir -p "$OUT/jniLibs/arm64-v8a"
cp "$SRC/stockfish" "$OUT/jniLibs/arm64-v8a/libstockfish.so"
SHA256="$(sha256sum "$OUT/jniLibs/arm64-v8a/libstockfish.so" | awk '{print $1}')"
{
  printf 'Stockfish tag: %s\n' "$TAG"
  printf 'Source archive: https://github.com/official-stockfish/Stockfish/archive/refs/tags/%s.tar.gz\n' "$TAG"
  printf 'Binary SHA-256: %s\n' "$SHA256"
  printf 'PT_LOAD alignment: 2**14 (16384 bytes)\n'
} > "$OUT/VERSION.txt"
(
  cd "$OUT"
  zip -r "$WORK/Stockfish-${TAG}-android-arm64-16kb.zip" jniLibs VERSION.txt
)
```

## Build flags and packaging notes

- Target ABI: `arm64-v8a`; target Android API for the compiler: 24.
- `-Wl,-z,max-page-size=16384` and `-Wl,-z,common-page-size=16384` request 16 KB ELF segment alignment.
- `-fPIE` and `-pie` produce a position-independent executable suitable for Android.
- `-static-libstdc++` avoids requiring a separately packaged C++ runtime.
- The Android app keeps `jniLibs.useLegacyPackaging = true` so Android extracts the executable to `nativeLibraryDir` for `ProcessBuilder`.
- The app's packaging configuration preserves the already-stripped `libstockfish.so` from a later strip step.
- The project currently ships the ARM64 engine. An optional x86_64 build can be placed at `app/src/main/jniLibs/x86_64/libstockfish.so`; it should be built and verified separately for that ABI.

The SHA-256 of the currently checked-in ARM64 file is listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Its source release tag is not yet recorded in this repository; replace it with a tag-identified builder artifact and update the notice before the first public release.
