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
    }

    private val customEnginesDir: File
        get() = File(context.filesDir, "engines").apply { mkdirs() }

    fun checkAvailability(customPath: String? = null): StockfishAvailability {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val packaged = File(nativeDir, STOCKFISH_BINARY_NAME)

        val fallbackFile = if (!customPath.isNullOrBlank()) {
            File(customPath)
        } else {
            File(customEnginesDir, STOCKFISH_BINARY_NAME)
        }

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
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return@withContext null
        target.setExecutable(true, true)
        if (target.exists() && target.length() > 0L) target else null
    }
}
