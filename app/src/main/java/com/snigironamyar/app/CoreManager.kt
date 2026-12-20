package com.snigironamyar.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class ConsolePlatform(
    val id: String,
    val displayName: String,
    val coreFileName: String,
    val defaultCoreUrl: String
) {
    PS3("ps3", "PS3", "libcore_ps3_arm64.so", "https://github.com"),
    XBOX360("x360", "Xbox 360", "libcore_x360_arm64.so", "https://github.com"),
    WII("wii", "Wii", "libcore_wii_dolphin.so", "https://github.com"),
    VITA("vita", "PS Vita", "libcore_vita3k_arm64.so", "https://github.com"),
    PC("pc", "PC", "libcore_pc_wine_box64.so", "https://github.com"),
    N3DS("3ds", "3DS", "libcore_3ds_citra.so", "https://github.com")
}

data class ConsoleGraphicsConfig(
    val renderer: String = "Vulkan",
    val resolutionScale: String = "1x",
    val fpsLimit: String = "60",
    val vsync: Boolean = true
)

object CoreManager {

    private fun getCoresDir(context: Context): File {
        val dir = File(context.filesDir, "cores")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun isCoreInstalled(context: Context, platform: ConsolePlatform): Boolean {
        val file = File(getCoresDir(context), platform.coreFileName)
        return file.exists() && file.length() > 0L
    }

    suspend fun downloadCore(
        context: Context,
        platform: ConsolePlatform,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val targetFile = File(getCoresDir(context), platform.coreFileName)
            val tempFile = File(getCoresDir(context), "${platform.coreFileName}.tmp")

            val url = URL(platform.defaultCoreUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                instanceFollowRedirects = true
            }

            if (conn.responseCode != 200) {
                return@withContext Result.failure(Exception("HTTP ${conn.responseCode}: ядро ещё не загружено на сервер"))
            }

            val totalBytes = conn.contentLength.toLong()
            var downloaded = 0L

            conn.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }

            if (targetFile.exists()) targetFile.delete()
            tempFile.renameTo(targetFile)
            onProgress(1f)
            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun loadConfig(context: Context, platform: ConsolePlatform): ConsoleGraphicsConfig {
        val prefs = context.getSharedPreferences("cfg_${platform.id}", Context.MODE_PRIVATE)
        return ConsoleGraphicsConfig(
            renderer = prefs.getString("renderer", "Vulkan") ?: "Vulkan",
            resolutionScale = prefs.getString("resolution", "1x") ?: "1x",
            fpsLimit = prefs.getString("fps", "60") ?: "60",
            vsync = prefs.getBoolean("vsync", true)
        )
    }

    fun saveConfig(context: Context, platform: ConsolePlatform, config: ConsoleGraphicsConfig) {
        context.getSharedPreferences("cfg_${platform.id}", Context.MODE_PRIVATE).edit()
            .putString("renderer", config.renderer)
            .putString("resolution", config.resolutionScale)
            .putString("fps", config.fpsLimit)
            .putBoolean("vsync", config.vsync)
            .apply()
    }
}
