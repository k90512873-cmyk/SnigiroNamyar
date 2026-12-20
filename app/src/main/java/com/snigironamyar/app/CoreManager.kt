package com.snigironamyar.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

enum class ConsolePlatform(
    val id: String,
    val displayName: String,
    val coreFileName: String,
    val realCoreUrl: String,
    val requiredFirmwareLabel: String?,
    val firmwareHint: String
) {
    VITA(
        id = "vita",
        displayName = "PS Vita",
        coreFileName = "libvita3k_core.so",
        realCoreUrl = "https://github.com",
        requiredFirmwareLabel = "Импортировать прошивку (PSVUPDAT.PUP)",
        firmwareHint = "Обязательно: официальный файл прошивки PS Vita (PSVUPDAT.PUP / PSP2UPDAT.PUP)"
    ),
    PS3(
        id = "ps3",
        displayName = "PS3",
        coreFileName = "librpcs3_core.so",
        realCoreUrl = "https://github.com",
        requiredFirmwareLabel = "Импортировать прошивку (PS3UPDAT.PUP)",
        firmwareHint = "Обязательно: файл системного ПО PlayStation 3 (PS3UPDAT.PUP)"
    ),
    N3DS(
        id = "3ds",
        displayName = "3DS",
        coreFileName = "citra_libretro_android.so",
        realCoreUrl = "https://libretro.com",
        requiredFirmwareLabel = "Импортировать ключи (aes_keys.txt)",
        firmwareHint = "Опционально: файл ключей aes_keys.txt для зашифрованных образов"
    ),
    PC(
        id = "pc",
        displayName = "PC",
        coreFileName = "libbox64_wine.so",
        realCoreUrl = "https://github.com",
        requiredFirmwareLabel = "Импортировать образ Wine / RootFS",
        firmwareHint = "Обязательно: контейнер Wine/Box64 (.tar.xz / .zip) для запуска Windows .exe"
    ),
    WII(
        id = "wii",
        displayName = "Wii",
        coreFileName = "dolphin_libretro_android.so",
        realCoreUrl = "https://libretro.com",
        requiredFirmwareLabel = null,
        firmwareHint = "Дополнительные прошивки или BIOS не требуются"
    ),
    XBOX360(
        id = "x360",
        displayName = "Xbox 360",
        coreFileName = "libxenia_core.so",
        realCoreUrl = "https://github.com",
        requiredFirmwareLabel = null,
        firmwareHint = "Дополнительные прошивки или BIOS не требуются"
    )
}

data class ConsoleGraphicsConfig(
    val renderer: String = "Vulkan",
    val resolutionScale: String = "1x",
    val fpsLimit: String = "60",
    val vsync: Boolean = true
)

object CoreManager {

    private fun getCoresDir(context: Context): File =
        File(context.filesDir, "cores").apply { if (!exists()) mkdirs() }

    private fun getSysDataDir(context: Context, platform: ConsolePlatform): File =
        File(context.filesDir, "sysdata/${platform.id}").apply { if (!exists()) mkdirs() }

    fun isCoreInstalled(context: Context, platform: ConsolePlatform): Boolean {
        val bundled = File(context.applicationInfo.nativeLibraryDir, platform.coreFileName)
        if (bundled.exists() && bundled.length() > 1024L) return true
        val downloaded = File(getCoresDir(context), platform.coreFileName)
        return downloaded.exists() && downloaded.length() > 1024L
    }

    fun getCorePath(context: Context, platform: ConsolePlatform): String? {
        val bundled = File(context.applicationInfo.nativeLibraryDir, platform.coreFileName)
        if (bundled.exists() && bundled.length() > 1024L) return bundled.absolutePath
        val downloaded = File(getCoresDir(context), platform.coreFileName)
        if (downloaded.exists() && downloaded.length() > 1024L) return downloaded.absolutePath
        return null
    }

    fun getInstalledFirmwareName(context: Context, platform: ConsolePlatform): String? {
        if (platform.requiredFirmwareLabel == null) return "Не требуется"
        val dir = getSysDataDir(context, platform)
        val files = dir.listFiles()
        return if (!files.isNullOrEmpty()) files.first().name else null
    }

    suspend fun importFirmwareFile(
        context: Context,
        platform: ConsolePlatform,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            var fileName = "firmware.bin"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) fileName = cursor.getString(idx) ?: fileName
            }

            val dir = getSysDataDir(context, platform)
            dir.listFiles()?.forEach { it.delete() }

            val targetFile = File(dir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output -> input.copyTo(output) }
            }

            if (targetFile.exists() && targetFile.length() > 0L) {
                Result.success(fileName)
            } else {
                Result.failure(Exception("Не удалось скопировать системный файл"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadCore(
        context: Context,
        platform: ConsolePlatform,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!platform.realCoreUrl.endsWith(".zip")) {
            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(platform.realCoreUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
            return@withContext Result.success("Открыт репозиторий ${platform.displayName}")
        }

        try {
            val zipFile = File(getCoresDir(context), "${platform.coreFileName}.zip")
            val targetSo = File(getCoresDir(context), platform.coreFileName)

            val conn = (URL(platform.realCoreUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 20000
                instanceFollowRedirects = true
            }

            if (conn.responseCode != 200) {
                return@withContext Result.failure(Exception("Сервер вернул код ${conn.responseCode}"))
            }

            val totalBytes = conn.contentLength.toLong()
            var downloaded = 0L

            conn.inputStream.use { input ->
                zipFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.9f))
                        }
                    }
                }
            }

            ZipInputStream(zipFile.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name.endsWith(".so")) {
                        targetSo.outputStream().use { out -> zis.copyTo(out) }
                        break
                    }
                    entry = zis.nextEntry
                }
            }
            zipFile.delete()
            onProgress(1f)

            if (targetSo.exists() && targetSo.length() > 1024L) {
                Result.success("Скачана библиотека ${targetSo.name}")
            } else {
                Result.failure(Exception("Не удалось распаковать .so библиотеку"))
            }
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
