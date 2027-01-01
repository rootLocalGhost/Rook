# Features

A quick rundown of what Rook! currently supports.

## Reading and navigating games

- **PGN & FEN import** — paste single or multi-game PGNs, paste from clipboard, pick a `.pgn` file (read off the main thread, capped at 5 MB), or load any FEN position directly.
- **Interactive board** — tap or drag pieces with centered pointer tracking, translucent origin ghost, legal move dots, promotion picker, and board flip (no diagonal flip animation).
- **Two-column move list** — White and Black sit side by side with move numbers, smooth selection morphing, and badge filtering.
- **Transport bar** — first, previous, auto-play/pause, next, last, flip, and threat-arrow toggle, with a prominent Analyze Game / Stop button right below.

## Engine analysis

- **Offline Stockfish NNUE** — runs locally from the APK's native library directory with serialized UCI commands, real `id name` readout, and clear error banners if startup fails (with Retry).
- **MultiPV lines & arrows** — shows primary PV #1 arrow, secondary PV #2 arrow, dual played-vs-best arrows on errors, L-shaped Knight arrows, and a dashed red opponent threat arrow.
- **Game review modes** — `Fast` (~180 ms/ply), `Balanced` (~400 ms/ply, default), or `Fixed Depth` (10–28). Full-game review always runs at least `MultiPV 2` so `Great` and `Tricky` gap detection works.
- **FEN-aware opening book** — matches normalized FENs instead of move text so transpositions still count as `Book` moves.
- **Move classification icons** — custom vector badges for `Brilliant`, `Great`, `Best`, `Excellent`, `Good`, `Book`, `Tricky` (`!?`, Chess.com Dec 2026), `Inaccuracy`, `Mistake`, `Miss`, and `Blunder`.
- **No false top-move blunders** — clamps loss to `0` whenever you play the engine's top choice or preserve a forced winning mate.

## Review tools

- **Evaluation graph** — stretches edge to edge with round overlay dots, a smooth drag scrubber, and `[%clk]` time bars at the bottom when the PGN includes clock comments.
- **Coach banner** — short plain-English readouts with an animated `Follow-Up` button that plays through the engine's line.
- **Key moments strip** — quick jump chips for `Brilliant`, `Great`, `Tricky`, `Miss`, and `Blunder` moves.
- **Game Report** — White/Black accuracy, estimated Elo, Opening/Middlegame/Endgame splits, time-trouble blunder count, tappable badge filter chips, and **Export Annotated PGN**.
- **Retry Mistakes drill** — hides badges and the move list, flips the board to your side, and lets you replay every mistake/miss/blunder with `Show Best`, `Next`, and `Exit`.
- **Local library** — save, reload, and delete analyzed games in app-private storage.

## Look, feel, and sound

- **Themes** — Light (`#F4F7F0`), Dark (`#161816`), pure Black OLED (`#000000`), and System, with a quick switcher in the top bar and optional Material You dynamic color in Settings.
- **Board & piece sets** — `Rook Lime` (default), `Midnight Lime`, `Rook Sage`, `Classic Wood`, `Slate Blue`, and `Walnut Forest`, paired with redesigned `100×100` `Neo` pieces (warm graphite Black pieces stay legible on both dark squares and OLED Black).
- **Bundled offline fonts** — `Google Sans Rounded` (default), `Outfit + DM Sans`, `Jakarta + Inter`, and `System`, with `JetBrains Mono` (`tnum`) for SAN, scores, clocks, and accuracy.
- **Motion & sound** — Material 3 Expressive spatial/effects springs, shape-morphing controls, reduced-motion support, and lightweight synthesized sound effects with a test button.

## Device safety

- **Performance profiles** — `Battery Safe`, `Balanced`, `Max Analysis`, and `Custom`.
- **Guardrails** — automatic thread/time throttling when the phone heats up or drops low on battery.
- **Optional telemetry** — CPU/RAM sparkline strip (off by default to keep more room for the board).
