package com.rootlocalghost.rook.engine

import android.content.Context
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class StockfishAvailability(
    val binaryFile: File?,
    val diagnostics: BinaryDiagnostics
) {
    val isReadyToRun: Boolean get() = binaryFile != null && binaryFile.exists()
}

class EngineBinaryLocator(private val context: Context) {

    companion object {
        const val STOCKFISH_BINARY_NAME = "libstockfish.so"
        private const val MAX_BINARY_BYTES = 200L * 1024L * 1024L
        private val ELF_MAGIC = byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte())
    }

    private val customEnginesDir: File
        get() = File(context.filesDir, "engines").apply { mkdirs() }

    fun checkAvailability(customPath: String? = null): StockfishAvailability {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val packaged = File(nativeDir, STOCKFISH_BINARY_NAME)

        val fallbackFile = resolveSafeCustomBinary(customPath)

        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val arm64Ok = abis.any { it.equals("arm64-v8a", ignoreCase = true) }
        val x86_64Ok = abis.any { it.equals("x86_64", ignoreCase = true) }

        val diagnostics = BinaryDiagnostics(
            nativeLibPathChecked = packaged.absolutePath,
            nativeLibExists = packaged.exists(),
            nativeLibExecutable = packaged.canExecute(),
            filesDirPathChecked = fallbackFile.absolutePath,
            filesDirExists = fallbackFile.exists(),
            supportedAbis = abis,
            isArm64Supported = arm64Ok,
            isX86_64Supported = x86_64Ok
        )

        val resolved = when {
            packaged.exists() -> packaged
            fallbackFile.exists() -> {
                fallbackFile.setExecutable(true, true)
                fallbackFile
            }
            else -> null
        }

        return StockfishAvailability(
            binaryFile = resolved,
            diagnostics = diagnostics
        )
    }

    suspend fun importStockfishBinaryFromUri(uri: Uri): File? = withContext(Dispatchers.IO) {
        val target = File(customEnginesDir, STOCKFISH_BINARY_NAME)
        val tempFile = File(customEnginesDir, "$STOCKFISH_BINARY_NAME.tmp")
        var copiedBytes = 0L
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    copiedBytes += read
                    if (copiedBytes > MAX_BINARY_BYTES) {
                        tempFile.delete()
                        throw IllegalArgumentException("Engine file exceeds the 200 MB safety limit.")
                    }
                    output.write(buffer, 0, read)
                }
            }
            true
        } ?: false

        if (!copied || copiedBytes < ELF_MAGIC.size || !hasElfMagic(tempFile)) {
            tempFile.delete()
            throw IllegalArgumentException("Selected file is not a valid Android ELF binary.")
        }

        if (target.exists() && !target.delete()) {
            tempFile.delete()
            return@withContext null
        }
        if (!tempFile.renameTo(target)) {
            tempFile.delete()
            return@withContext null
        }
        target.setExecutable(true, true)
        if (target.exists() && target.length() > 0L) target else null
    }

    private fun resolveSafeCustomBinary(customPath: String?): File {
        val defaultFile = File(customEnginesDir, STOCKFISH_BINARY_NAME)
        if (customPath.isNullOrBlank()) return defaultFile
        return runCatching {
            val baseCanonical = customEnginesDir.canonicalFile
            val candidate = File(customPath).canonicalFile
            if (candidate.path.startsWith(baseCanonical.path + File.separator)) candidate else defaultFile
        }.getOrDefault(defaultFile)
    }

    private fun hasElfMagic(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val header = ByteArray(ELF_MAGIC.size)
            input.read(header) == ELF_MAGIC.size && header.contentEquals(ELF_MAGIC)
        }
    }.getOrDefault(false)
}
