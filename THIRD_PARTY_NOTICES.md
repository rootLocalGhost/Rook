# Third-party notices

## Stockfish

Rook! bundles the Stockfish chess engine as a separate Android native executable. Stockfish is copyright its contributors and distributed under the GNU General Public License version 3 or (at your option) any later version. The complete license text is included in the APK at `assets/licenses/Stockfish-Copying.txt`; the upstream license and source are available from the [official Stockfish repository](https://github.com/official-stockfish/Stockfish).

The currently checked-in ARM64 engine has SHA-256:

```text
E2B5ED84B648D00D6FCB79D382166EA9194B06AB2ED8BDAFD6F0E933D5E6B7EE
```

Upstream release tag: NOT RECORDED

Its ELF load segments were verified to use 16 KB (`0x4000`) alignment. The exact upstream release tag for this pre-existing binary is not recorded in the repository. Before a public binary release, use the `Build 16 KB Stockfish` workflow to produce a tag-identified binary and update this notice with the tag and checksum. See [BUILDING_STOCKFISH.md](BUILDING_STOCKFISH.md).

The Stockfish binary is not relicensed by the Rook! project license. Review GPL-3.0-or-later requirements and provide the corresponding source/build information when distributing the APK.

## Other dependencies

The project also uses AndroidX, Kotlin, Jetpack Compose, and chesslib. Their respective upstream license and notice terms remain applicable; consult the dependency metadata and upstream projects when redistributing.
