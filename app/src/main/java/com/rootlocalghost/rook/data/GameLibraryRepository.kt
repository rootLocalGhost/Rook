package com.rootlocalghost.rook.data

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

@Immutable
data class SavedLibraryEntry(
    val id: String,
    val title: String,
    val result: String,
    val date: String,
    val pgnText: String,
    val savedAtMs: Long
)

class GameLibraryRepository(context: Context) {
    private val baseFile = File(context.filesDir, "saved_games/library.json")
    private val atomicFile = AtomicFile(baseFile)
    private val mutex = Mutex()

    suspend fun loadAll(): List<SavedLibraryEntry> = withContext(Dispatchers.IO) {
        if (!baseFile.exists() && !File("${baseFile.absolutePath}.bak").exists()) {
            return@withContext emptyList()
        }
        runCatching {
            val text = atomicFile.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONArray(text)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                SavedLibraryEntry(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    result = obj.optString("result", "*"),
                    date = obj.optString("date", ""),
                    pgnText = obj.getString("pgnText"),
                    savedAtMs = obj.optLong("savedAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveEntry(
        title: String,
        result: String,
        date: String,
        pgnText: String
    ): List<SavedLibraryEntry> = mutex.withLock {
        val current = loadAll().toMutableList()
        val entry = SavedLibraryEntry(
            id = UUID.randomUUID().toString(),
            title = title,
            result = result,
            date = date,
            pgnText = pgnText,
            savedAtMs = System.currentTimeMillis()
        )
        current.add(0, entry)
        val trimmed = current.take(40)
        writeAll(trimmed)
        trimmed
    }

    suspend fun deleteEntry(id: String): List<SavedLibraryEntry> = mutex.withLock {
        val updated = loadAll().filterNot { it.id == id }
        writeAll(updated)
        updated
    }

    suspend fun clearAll(): List<SavedLibraryEntry> = mutex.withLock {
        writeAll(emptyList())
        emptyList()
    }

    private suspend fun writeAll(entries: List<SavedLibraryEntry>) = withContext(Dispatchers.IO) {
        baseFile.parentFile?.let { parent ->
            if (!parent.exists()) parent.mkdirs()
        }
        val arr = JSONArray().apply {
            entries.forEach { e ->
                put(
                    JSONObject()
                        .put("id", e.id)
                        .put("title", e.title)
                        .put("result", e.result)
                        .put("date", e.date)
                        .put("pgnText", e.pgnText)
                        .put("savedAtMs", e.savedAtMs)
                )
            }
        }
        val stream = atomicFile.startWrite()
        try {
            stream.write(arr.toString().toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(stream)
        } catch (err: Exception) {
            atomicFile.failWrite(stream)
            throw err
        }
    }
}
