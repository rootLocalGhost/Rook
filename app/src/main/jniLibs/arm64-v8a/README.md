# Native Stockfish Engine Binary (arm64-v8a)

Place the self-contained `arm64-v8a` Stockfish Android ELF executable binary (with embedded NNUE weights) here using Android's `lib*.so` naming convention:

- `libstockfish.so`

The app also accepts a native `x86_64` build at `app/src/main/jniLibs/x86_64/libstockfish.so`. Android selects the matching packaged ABI, and with `packaging { jniLibs { useLegacyPackaging = true } }` extracts the binary to `context.applicationInfo.nativeLibraryDir` with execute permissions so `UciEngineRunner` can launch it directly via `ProcessBuilder`.
