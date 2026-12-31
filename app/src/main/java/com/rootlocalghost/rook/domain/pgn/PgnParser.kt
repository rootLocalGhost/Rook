package com.rootlocalghost.rook.domain.pgn

import com.rootlocalghost.rook.domain.chess.ChessRules
import com.rootlocalghost.rook.domain.chess.OpeningBook
import com.rootlocalghost.rook.domain.model.GameState
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.MoveEval
import com.rootlocalghost.rook.domain.model.MoveNode
import com.rootlocalghost.rook.domain.model.PgnGame
import com.rootlocalghost.rook.domain.model.PgnHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

object PgnParser {

    suspend fun parseGames(rawPgn: String): List<PgnGame> = withContext(Dispatchers.Default) {
        val trimmed = rawPgn.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val chunks = splitIntoGames(trimmed)
        chunks.mapIndexedNotNull { idx, chunk ->
            parseSingleGame(chunk, index = idx)
        }
    }

    private fun splitIntoGames(text: String): List<String> {
        val games = mutableListOf<String>()
        val current = StringBuilder()
        var inHeaders = false
        var seenMovetext = false

        for (line in text.lineSequence()) {
            val t = line.trim()
            val isHeaderLine = t.startsWith("[") && t.endsWith("]") && t.contains('"')
            if (isHeaderLine) {
                if (seenMovetext && current.isNotBlank()) {
                    games.add(current.toString())
                    current.clear()
                    seenMovetext = false
                }
                inHeaders = true
            } else if (t.isNotEmpty()) {
                seenMovetext = true
                inHeaders = false
            }
            current.appendLine(line)
        }
        if (current.isNotBlank()) {
            games.add(current.toString())
        }
        return games
    }

    private fun parseSingleGame(chunk: String, index: Int): PgnGame? {
        val headerRegex = Regex("""^\[\s*([A-Za-z0-9_]+)\s+"((?:[^"\\]|\\.)*)"\s*\]$""")
        val headerMap = linkedMapOf<String, String>()
        val movetextSb = StringBuilder()

        for (line in chunk.lineSequence()) {
            val trimmed = line.trim()
            val match = headerRegex.matchEntire(trimmed)
            if (match != null && movetextSb.isEmpty()) {
                val key = match.groupValues[1]
                val value = match.groupValues[2].replace("\\\"", "\"").replace("\\\\", "\\")
                headerMap[key] = value
            } else {
                movetextSb.append(line).append(' ')
            }
        }

        val initialFen = headerMap["FEN"]?.takeIf { it.isNotBlank() }
        val startState = try {
            if (initialFen != null) ChessRules.fromFen(initialFen) else ChessRules.initialState()
        } catch (_: Exception) {
            ChessRules.initialState()
        }

        val headers = PgnHeaders(
            event = headerMap["Event"] ?: "Game ${index + 1}",
            site = headerMap["Site"] ?: "?",
            date = headerMap["Date"] ?: "????.??.??",
            round = headerMap["Round"] ?: "?",
            white = headerMap["White"] ?: "White",
            black = headerMap["Black"] ?: "Black",
            result = headerMap["Result"] ?: "*",
            eco = headerMap["ECO"],
            whiteElo = headerMap["WhiteElo"],
            blackElo = headerMap["BlackElo"],
            initialFen = initialFen,
            extra = headerMap
        )

        val tokens = tokenizeMovetext(movetextSb.toString())
        if (tokens.isEmpty() && headerMap.isEmpty()) return null

        val root = MutableNode(
            id = "root-$index",
            ply = 0,
            move = null,
            san = "",
            stateAfter = startState,
            parentId = null
        )

        var current = root
        val branchStack = ArrayDeque<MutableNode>()
        var pendingComment: String? = null
        val pendingNags = mutableListOf<String>()

        for (token in tokens) {
            when (token) {
                is Token.Comment -> {
                    val parsedClock = parseClockSeconds(token.text)
                    if (current !== root && parsedClock != null) {
                        current.clockSeconds = parsedClock
                    }
                    if (current === root && current.children.isEmpty()) {
                        current.comment = listOfNotNull(current.comment, token.text).joinToString(" ").trim()
                    } else if (current.children.isNotEmpty() || current !== root) {
                        current.comment = listOfNotNull(current.comment, token.text).joinToString(" ").trim()
                    } else {
                        pendingComment = listOfNotNull(pendingComment, token.text).joinToString(" ").trim()
                    }
                }

                is Token.Nag -> {
                    val symbol = nagToSymbol(token.code)
                    if (current !== root) {
                        current.nags.add(symbol)
                    } else {
                        pendingNags.add(symbol)
                    }
                }

                is Token.OpenVariation -> {
                    // Variations branch from the parent of the last played move
                    val branchBase = branchStack.addLast(current)
                    val parent = findNodeById(root, current.parentId) ?: root
                    current = parent
                }

                is Token.CloseVariation -> {
                    if (branchStack.isNotEmpty()) {
                        current = branchStack.removeLast()
                    }
                }

                is Token.MoveSan -> {
                    val move = ChessRules.parseSan(token.san, current.stateAfter)
                    if (move != null) {
                        val nextState = ChessRules.applyMove(current.stateAfter, move)
                        val canonicalSan = ChessRules.toSan(move, current.stateAfter)
                        val isBook = OpeningBook.isBookPosition(nextState.fen)
                        val node = MutableNode(
                            id = "${current.id}_${current.children.size}_${current.ply + 1}",
                            ply = current.ply + 1,
                            move = move,
                            san = canonicalSan,
                            stateAfter = nextState,
                            comment = pendingComment,
                            nags = pendingNags.toMutableList(),
                            eval = if (isBook) MoveEval(classification = MoveClassification.BOOK) else null,
                            clockSeconds = pendingComment?.let(::parseClockSeconds),
                            parentId = current.id
                        )
                        pendingComment = null
                        pendingNags.clear()
                        current.children.add(node)
                        current = node
                    }
                }

                is Token.Termination -> {
                    // Result marker at end of game/variation
                }
            }
        }

        return PgnGame(
            id = UUID.randomUUID().toString(),
            headers = headers,
            root = root.toImmutable()
        )
    }

    private sealed interface Token {
        data class MoveSan(val san: String) : Token
        data class Comment(val text: String) : Token
        data class Nag(val code: String) : Token
        data object OpenVariation : Token
        data object CloseVariation : Token
        data class Termination(val result: String) : Token
    }

    private fun tokenizeMovetext(movetext: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        val n = movetext.length

        while (i < n) {
            val c = movetext[i]
            when {
                c.isWhitespace() -> i++

                c == '{' -> {
                    val end = movetext.indexOf('}', i + 1)
                    if (end == -1) {
                        tokens.add(Token.Comment(movetext.substring(i + 1).trim()))
                        i = n
                    } else {
                        tokens.add(Token.Comment(movetext.substring(i + 1, end).trim()))
                        i = end + 1
                    }
                }

                c == ';' -> {
                    val end = movetext.indexOf('\n', i + 1)
                    if (end == -1) {
                        tokens.add(Token.Comment(movetext.substring(i + 1).trim()))
                        i = n
                    } else {
                        tokens.add(Token.Comment(movetext.substring(i + 1, end).trim()))
                        i = end + 1
                    }
                }

                c == '(' -> {
                    tokens.add(Token.OpenVariation)
                    i++
                }

                c == ')' -> {
                    tokens.add(Token.CloseVariation)
                    i++
                }

                c == '$' -> {
                    val start = i
                    i++
                    while (i < n && movetext[i].isDigit()) i++
                    tokens.add(Token.Nag(movetext.substring(start, i)))
                }

                else -> {
                    val start = i
                    while (i < n && !movetext[i].isWhitespace() && movetext[i] !in charArrayOf('(', ')', '{', '}', ';')) {
                        i++
                    }
                    val word = movetext.substring(start, i)
                    when {
                        word in listOf("1-0", "0-1", "1/2-1/2", "*") -> tokens.add(Token.Termination(word))
                        word.matches(Regex("""^\d+\.+$""")) -> {
                            // Pure move number like "1." or "12..."
                        }
                        else -> {
                            // Strip leading move number if attached like "1.e4" or "12...Nf6"
                            val stripped = word.replace(Regex("""^\d+\.+"""), "")
                            if (stripped.isNotEmpty()) {
                                // Extract trailing symbolic NAGs like !, ?, !?, ?!
                                val nagMatch = Regex("""^([A-Za-z0-9=+#\-]+?)([!?]+)$""").matchEntire(stripped)
                                if (nagMatch != null) {
                                    tokens.add(Token.MoveSan(nagMatch.groupValues[1]))
                                    tokens.add(Token.Nag(nagMatch.groupValues[2]))
                                } else {
                                    tokens.add(Token.MoveSan(stripped))
                                }
                            }
                        }
                    }
                }
            }
        }
        return tokens
    }

    private fun nagToSymbol(code: String): String = when (code) {
        "$1", "!" -> "!"
        "$2", "?" -> "?"
        "$3", "!!" -> "!!"
        "$4", "??" -> "??"
        "$5", "!?" -> "!?"
        "$6", "?!" -> "?!"
        else -> code
    }

    private fun parseClockSeconds(comment: String): Int? {
        val match = Regex("""\[%clk\s+(\d+):(\d{1,2})(?::(\d{1,2}(?:\.\d+)?))?\]""").find(comment)
            ?: return null
        val g1 = match.groupValues[1].toIntOrNull() ?: return null
        val g2 = match.groupValues[2].toIntOrNull() ?: return null
        val g3 = match.groupValues[3].takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.toInt()
        return if (g3 != null) g1 * 3600 + g2 * 60 + g3 else g1 * 60 + g2
    }

    private class MutableNode(
        val id: String,
        val ply: Int,
        val move: com.rootlocalghost.rook.domain.model.Move?,
        val san: String,
        val stateAfter: GameState,
        var comment: String? = null,
        val nags: MutableList<String> = mutableListOf(),
        var eval: MoveEval? = null,
        var clockSeconds: Int? = null,
        val parentId: String?,
        val children: MutableList<MutableNode> = mutableListOf()
    ) {
        fun toImmutable(): MoveNode = MoveNode(
            id = id,
            ply = ply,
            move = move,
            san = san,
            stateAfter = stateAfter,
            comment = comment,
            nags = nags.toList(),
            eval = eval,
            clockSeconds = clockSeconds,
            parentId = parentId,
            children = children.map { it.toImmutable() }
        )
    }

    private fun findNodeById(root: MutableNode, id: String?): MutableNode? {
        if (id == null) return null
        if (root.id == id) return root
        for (child in root.children) {
            findNodeById(child, id)?.let { return it }
        }
        return null
    }
}
