package com.rootlocalghost.rook.data

import android.content.Context
import android.util.AtomicFile
import com.rootlocalghost.rook.domain.chess.GameAccuracy
import com.rootlocalghost.rook.domain.model.MoveClassification
import com.rootlocalghost.rook.domain.model.MoveEval
import com.rootlocalghost.rook.domain.model.PgnGame
import com.rootlocalghost.rook.domain.model.TerminalOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedGameAnnotations(
    val evaluations: List<MoveEval?>,
    val accuracy: GameAccuracy?
)

data class SavedPgnReview(
    val pgnText: String,
    val selectedGameIndex: Int,
    val games: List<SavedGameAnnotations>
)

class SavedGamesRepository(context: Context) {
    private val baseFile = File(context.filesDir, "saved_games/current_review.json")
    private val savedFile = AtomicFile(baseFile)
    private val writeMutex = Mutex()

    suspend fun save(
        pgnText: String,
        games: List<PgnGame>,
        selectedGameIndex: Int,
        accuracies: List<GameAccuracy?>
    ) = writeMutex.withLock {
        withContext(Dispatchers.IO) {
            val parent = baseFile.parentFile
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw java.io.IOException("Could not create saved game directory: ${parent.absolutePath}")
            }
            val json = JSONObject()
                .put("version", 1)
                .put("pgnText", pgnText)
                .put("selectedGameIndex", selectedGameIndex)
                .put("games", JSONArray().apply {
                    games.forEachIndexed { index, game ->
                        val positions = listOf(game.root) + game.mainline()
                        put(
                            JSONObject()
                                .put("evaluations", JSONArray().apply {
                                    positions.forEach { node -> put(encodeEval(node.eval)) }
                                })
                                .put("accuracy", encodeAccuracy(accuracies.getOrNull(index)))
                        )
                    }
                })

            val output = savedFile.startWrite()
            try {
                output.write(json.toString().toByteArray(Charsets.UTF_8))
                savedFile.finishWrite(output)
            } catch (error: Exception) {
                savedFile.failWrite(output)
                throw error
            }
        }
    }

    suspend fun load(): SavedPgnReview? = withContext(Dispatchers.IO) {
        if (!baseFile.exists() && !File("${baseFile.absolutePath}.bak").exists()) {
            return@withContext null
        }
        val json = savedFile.openRead().bufferedReader(Charsets.UTF_8).use { reader ->
            JSONObject(reader.readText())
        }
        SavedPgnReview(
            pgnText = json.getString("pgnText"),
            selectedGameIndex = json.optInt("selectedGameIndex", 0),
            games = json.getJSONArray("games").let { array ->
                List(array.length()) { index ->
                    val item = array.getJSONObject(index)
                    val evals = item.getJSONArray("evaluations")
                    SavedGameAnnotations(
                        evaluations = List(evals.length()) { evalIndex ->
                            if (evals.isNull(evalIndex)) null else decodeEval(evals.getJSONObject(evalIndex))
                        },
                        accuracy = decodeAccuracy(item.optJSONObject("accuracy"))
                    )
                }
            }
        )
    }

    private fun encodeEval(eval: MoveEval?): Any = eval?.let {
        JSONObject()
            .put("centipawns", it.centipawns ?: JSONObject.NULL)
            .put("mateIn", it.mateIn ?: JSONObject.NULL)
            .put("bestMoveUci", it.bestMoveUci ?: JSONObject.NULL)
            .put("classification", it.classification?.name ?: JSONObject.NULL)
            .put("cpLoss", it.cpLoss ?: JSONObject.NULL)
            .put("depth", it.depth)
            .put("pvUciMoves", JSONArray(it.pvUciMoves))
            .put("pvSanMoves", JSONArray(it.pvSanMoves))
            .put("isBestMove", it.isBestMove ?: JSONObject.NULL)
            .put("winProbabilityLoss", it.winProbabilityLoss ?: JSONObject.NULL)
            .put("terminalOutcome", it.terminalOutcome?.name ?: JSONObject.NULL)
    } ?: JSONObject.NULL

    private fun decodeEval(json: JSONObject): MoveEval {
        val classification = json.optString("classification")
            .takeIf { it.isNotBlank() && it != "null" }
            ?.let { name -> MoveClassification.entries.firstOrNull { it.name == name } }
        val terminalOutcome = json.optString("terminalOutcome")
            .takeIf { it.isNotBlank() && it != "null" }
            ?.let { name -> TerminalOutcome.entries.firstOrNull { it.name == name } }
        val pvArray = json.optJSONArray("pvUciMoves") ?: JSONArray()
        return MoveEval(
            centipawns = json.optNullableInt("centipawns"),
            mateIn = json.optNullableInt("mateIn"),
            bestMoveUci = json.optNullableString("bestMoveUci"),
            classification = classification,
            cpLoss = json.optNullableInt("cpLoss"),
            depth = json.optInt("depth", 0),
            pvUciMoves = List(pvArray.length()) { pvArray.getString(it) },
            pvSanMoves = json.optJSONArray("pvSanMoves")?.let { sanArray ->
                List(sanArray.length()) { sanArray.getString(it) }
            }.orEmpty(),
            isBestMove = if (json.isNull("isBestMove")) null else json.optBoolean("isBestMove"),
            winProbabilityLoss = if (json.isNull("winProbabilityLoss")) null
            else json.optDouble("winProbabilityLoss").toFloat(),
            terminalOutcome = terminalOutcome
        )
    }

    private fun encodeAccuracy(accuracy: GameAccuracy?): Any = accuracy?.let {
        JSONObject()
            .put("white", it.white.toDouble())
            .put("black", it.black.toDouble())
    } ?: JSONObject.NULL

    private fun decodeAccuracy(json: JSONObject?): GameAccuracy? = json?.let {
        GameAccuracy(
            white = it.getDouble("white").toFloat(),
            black = it.getDouble("black").toFloat()
        )
    }

    private fun JSONObject.optNullableInt(name: String): Int? =
        if (isNull(name)) null else optInt(name)

    private fun JSONObject.optNullableString(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf { it.isNotBlank() }
}
