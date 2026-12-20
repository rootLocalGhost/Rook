package com.rootlocalghost.rook

import com.rootlocalghost.rook.domain.chess.ChessRules
import com.rootlocalghost.rook.domain.pgn.PgnParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PgnParserTest {

    @Test
    fun parsesMultiGamePgnWithVariationsAndComments() = runTest {
        val pgn = """
            [Event "Checkmate test"]
            [White "Alice"]
            [Black "Bob"]
            [Result "0-1"]

            1. f3 e5 2. g4 Qh4# 0-1

            [Event "Variation test"]
            [White "Carol"]
            [Black "Drew"]
            [Result "*"]

            1. e4 {Center control} e5 2. Nf3 (2. Bc4 Nc6) Nc6 3. Bb5 a6 *
        """.trimIndent()
        val games = PgnParser.parseGames(pgn)
        assertEquals(2, games.size)

        val checkmateGame = games[0]
        assertEquals("Alice", checkmateGame.headers.white)
        assertEquals("0-1", checkmateGame.headers.result)
        assertEquals(4, checkmateGame.mainline().size)
        assertTrue(ChessRules.isCheckmate(checkmateGame.mainline().last().stateAfter))

        val variationGame = games[1]
        assertEquals("Carol", variationGame.headers.white)
        val e4 = variationGame.mainline().first { it.san == "e4" }
        assertTrue(e4.comment.orEmpty().contains("Center control"))
        val e5 = e4.children.first { it.san == "e5" }
        assertTrue("Expected a second-move variation", e5.children.size >= 2)
    }
}
