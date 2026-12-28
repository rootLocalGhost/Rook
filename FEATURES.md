# Features

## Core Analysis

- **PGN Import:** Paste single or multi-game PGNs, paste from clipboard, or pick `.pgn` files (read off the UI thread with a 5 MB safety limit).
- **Interactive Board:** Tap or drag pieces to explore variations, flip board orientation, and see best-move arrows and move-quality badges.
- **Live Stockfish NNUE Engine:** Real-time MultiPV analysis with centipawn/mate scores and WDL probabilities.
- **Full-Game Review:** Cancellable sequential review across every ply with per-side accuracy estimates.
- **Evaluation Graph:** Smooth scrubbable chart with a single spring-animated playhead indicator.
- **Saved Session:** Automatically restores the active PGN and evaluations using atomic local storage.

## Design and Personalization

- **Signature Lime Theme:** High-contrast Lime (`#B8F229` / `#C3FF38`) default palette designed for clarity.
- **3 Theme Modes + System:** Choose `System`, `Light` (`#F7F9F4`), `Dark` (`#0D110A`), or `Black` (`#000000` OLED).
- **Optional Material You Dynamic Color:** Toggle system wallpaper colors on Android 12+.
- **Offline Typography Picker:** Switch between `Google Sans Rounded` (default), `Jakarta + Inter`, and `System`. Monospace numbers and technical strings use `JetBrains Mono`.
- **Board & Piece Themes:** Multiple curated board palettes (plus "Match Board to Material Theme") and piece sets with live preview.
- **Motion Controls:** Material 3 Expressive springs, piece glide speed, spring intensity slider, and full reduced-motion support.
- **Theme-Matched Splash Screen:** Native AndroidX SplashScreen launch experience with a subtle branded transition.
- **In-App Changelog:** View release notes directly in **Settings → What's New**.

## Performance and Safety Guardrails

- **Performance Profiles:** `Battery Safe`, `Balanced`, `Max Analysis`, and `Custom`.
- **Hardware Monitoring:** Live CPU and RAM sparkline strip on the analysis screen (`GPU: N/A` where Android lacks a public API).
- **Thermal & Battery Throttling:** Automatically lowers thread count or pauses batch reviews during thermal events or low battery.
- **Validated Custom Engine Import:** Accepts only valid Android ELF binaries under 200 MB.
