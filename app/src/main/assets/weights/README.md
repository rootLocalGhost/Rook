# Neural Network Weights

Place bundled network weights here, or import them at runtime in **Settings → Chess Engine (UCI)** via the document picker. On first launch, Rook! copies all weight files from `assets/weights/` into `context.filesDir/weights/` and passes their absolute paths to the engine:

- **Stockfish**: `.nnue` file (e.g. `nn-*.nnue` or `stockfish.nnue`) → passed via UCI `setoption name EvalFile value <path>`
- **RubiChess**: `.nnue` file (e.g. `rubichess.nnue`) → passed via UCI `setoption name NNUENetpath value <path>`
- **Leela Chess Zero (Lc0)**: `.pb.gz` or `.pb` weights file (e.g. `lc0-weights.pb.gz`) → passed via UCI `setoption name WeightsFile value <path>`

If Lc0 weights are missing, Rook! reports `MISSING_WEIGHTS` with a direct prompt to import a weights file in Settings.
