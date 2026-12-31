package com.rootlocalghost.rook.ui.screens

import androidx.compose.runtime.Immutable

@Immutable
data class ChangelogRelease(
    val version: String,
    val date: String,
    val title: String,
    val items: List<String>
)

object RookChangelog {
    val releases: List<ChangelogRelease> = listOf(
        ChangelogRelease(
            version = "2.1.0",
            date = "2026-12-31",
            title = "Tricky Move, Icon Badges & Smooth Navigation",
            items = listOf(
                "Event Log (Dec 2026): Added Chess.com's new Tricky Move (!?) purple spark badge for sharp, practical moves (cpLoss <= 45 with MultiPV gap >= 120).",
                "Replaced letter/text annotation marks with custom vector icons for all 11 move classifications.",
                "Moved the Move List into two separate White and Black columns with aligned move numbers.",
                "Restored Google Sans Rounded as the default app font.",
                "Fixed UI lag when navigating with Stockfish active by isolating engine state updates, debouncing restarts, and offloading report math.",
                "Cleared all Kotlin deprecation and unused-result compiler warnings."
            )
        ),
        ChangelogRelease(
            version = "2.0.0",
            date = "2026-12-29",
            title = "Signature Lime & Expressive Polish",
            items = listOf(
                "Applied the new signature Lime theme as default with Light, Dark, and Black (OLED) modes.",
                "Added optional Material You dynamic colors in Settings.",
                "Bundled Google Sans Rounded, Plus Jakarta Sans, Inter, and JetBrains Mono offline in the APK.",
                "Added a Font picker in Settings so you can switch between bundled fonts and the system font.",
                "Redesigned the app icon and animated hero SVG in lime and deep forest.",
                "Added a native theme-matched splash screen using AndroidX SplashScreen.",
                "Added this in-app changelog screen inside Settings.",
                "Hardened security: disabled app backups, validated imported engine ELF headers, and sanitized UCI FEN input.",
                "Improved performance: eliminated per-ply graph animations and moved PGN file loading off the main thread."
            )
        ),
        ChangelogRelease(
            version = "1.0.0",
            date = "2026-12-14",
            title = "Initial Release",
            items = listOf(
                "PGN import, flip-aware player labels, board navigation, and board/piece themes.",
                "Live Stockfish NNUE analysis and cancellable full-game review.",
                "Evaluation graph, move-quality badges, accuracy estimates, and saved local reviews.",
                "CPU and RAM telemetry monitor with thermal and battery guardrails.",
                "16 KB-aligned ARM64 Stockfish binary packaging."
            )
        )
    )
}
