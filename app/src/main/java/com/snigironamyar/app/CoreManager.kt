package com.snigironamyar.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class ConsolePlatform(
    val id: String,
    val displayName: String,
    val coreFileName: String,
    val requiredFirmwareLabel: String?, // null — для Wii и Xbox 360, которым прошивки не нужны
    val firmwareHint: String
) {
    VITA(
        id = "vita",
        displayName = "PS Vita",
        coreFileName = "libvita3k_core.so",
        requiredFirmwareLabel = "Импортировать прошивку (PSVUPDAT.PUP)",
        firmwareHint = "Обязательно: официальный файл прошивки PS Vita (PSVUPDAT.PUP / PSP2UPDAT.PUP)"
    ),
    WII(
        id = "wii",
        displayName = "Wii",
        coreFileName = "dolphin_libretro_android.so",
        requiredFirmwareLabel = null,
        firmwareHint = "Дополнительные прошивки или BIOS не требуются"
    ),
    N3DS(
        id = "3ds",
        displayName = "3DS",
        coreFileName = "citra_libretro_android.so",
        requiredFirmwareLabel = "Импортировать ключи (aes_keys.txt)",
        firmwareHint = "Опционально: файл ключей aes_keys.txt для зашифрованных образов"
    ),
    PS3(
        id = "ps3",
        displayName = "PS3",
        coreFileName = "librpcs3_core.so",
        requiredFirmwareLabel = "Импортировать прошивку (PS3UPDAT.PUP)",
        firmwareHint = "Обязательно: файл системного ПО PlayStation 3 (PS3UPDAT.PUP)"
    ),
    PC(
        id = "pc",
        displayName = "PC",
        coreFileName = "libbox64_wine.so",
        requiredFirmwareLabel = "Импортировать образ Wine / RootFS",
        firmwareHint = "Обязательно: контейнер Wine/Box64 (.tar.xz / .zip) для запуска Windows .exe"
    ),
    XBOX360(
        id = "x360",
        displayName = "Xbox 360",
        coreFileName = "libxenia_core.so",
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

    private fun getSysDataDir(context: Context, platform: ConsolePlatform): File =
        File(context.filesDir, "sysdata/${platform.id}").apply { if (!exists()) mkdirs() }

    // Все 6 ядер ищутся напрямую во встроенных библиотеках APK (nativeLibraryDir)
    fun getCorePath(context: Context, platform: ConsolePlatform): String? {
        val bundled = File(context.applicationInfo.nativeLibraryDir, platform.coreFileName)
        return if (bundled.exists() && bundled.length() > 1024L) bundled.absolutePath else null
    }

    fun isCoreInstalled(context: Context, platform: ConsolePlatform): Boolean =
        getCorePath(context, platform) != null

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
