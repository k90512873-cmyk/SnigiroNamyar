package com.snigironamyar.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class FirmwareSlot(
    val slotId: String,
    val title: String,
    val hint: String
)

enum class ConsolePlatform(
    val id: String,
    val displayName: String,
    val coreFileName: String,
    val firmwareSlots: List<FirmwareSlot>
) {
    VITA(
        id = "vita",
        displayName = "PS Vita",
        coreFileName = "libvita3k_core.so",
        firmwareSlots = listOf(
            FirmwareSlot("main_fw", "1. Главная прошивка", "Официальный файл системного ПО PS Vita (PSVUPDAT.PUP)"),
            FirmwareSlot("font_pkg", "2. Пакет шрифтов", "Пакет системных шрифтов PS Vita (PSP2UPDAT.PUP)")
        )
    ),
    WII(
        id = "wii",
        displayName = "Wii",
        coreFileName = "dolphin_libretro_android.so",
        firmwareSlots = emptyList()
    ),
    N3DS(
        id = "3ds",
        displayName = "3DS",
        coreFileName = "citra_libretro_android.so",
        firmwareSlots = listOf(
            FirmwareSlot("aes_keys", "Ключи шифрования (aes_keys.txt)", "Опционально: для запуска зашифрованных образов .3ds / .cia")
        )
    ),
    PS3(
        id = "ps3",
        displayName = "PS3",
        coreFileName = "librpcs3_core.so",
        firmwareSlots = listOf(
            FirmwareSlot("ps3_fw", "Главная прошивка PS3", "Официальный файл системного ПО PlayStation 3 (PS3UPDAT.PUP)")
        )
    ),
    PC(
        id = "pc",
        displayName = "PC",
        coreFileName = "libbox64_wine.so",
        firmwareSlots = listOf(
            FirmwareSlot("wine_rootfs", "Контейнер Wine / Box64", "Архив окружения Windows (.tar.xz / .zip) для запуска .exe")
        )
    ),
    XBOX360(
        id = "x360",
        displayName = "Xbox 360",
        coreFileName = "libxenia_core.so",
        firmwareSlots = emptyList()
    )
}

data class ConsoleGraphicsConfig(
    val renderer: String = "Vulkan",
    val resolutionScale: String = "1x",
    val fpsLimit: String = "60",
    val vsync: Boolean = true
)

object CoreManager {

    private fun getSysSlotDir(context: Context, platform: ConsolePlatform, slotId: String): File =
        File(context.filesDir, "sysdata/${platform.id}/$slotId").apply { if (!exists()) mkdirs() }

    fun getCorePath(context: Context, platform: ConsolePlatform): String? {
        val bundled = File(context.applicationInfo.nativeLibraryDir, platform.coreFileName)
        return if (bundled.exists() && bundled.length() > 1024L) bundled.absolutePath else null
    }

    fun isCoreInstalled(context: Context, platform: ConsolePlatform): Boolean =
        getCorePath(context, platform) != null

    fun getInstalledSlotFileName(context: Context, platform: ConsolePlatform, slotId: String): String? {
        val dir = getSysSlotDir(context, platform, slotId)
        val files = dir.listFiles()
        return if (!files.isNullOrEmpty()) files.first().name else null
    }

    fun areAllFirmwareSlotsReady(context: Context, platform: ConsolePlatform): Boolean {
        if (platform.firmwareSlots.isEmpty()) return true
        return platform.firmwareSlots.all { slot ->
            getInstalledSlotFileName(context, platform, slot.slotId) != null
        }
    }

    suspend fun importFirmwareSlot(
        context: Context,
        platform: ConsolePlatform,
        slotId: String,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            var fileName = "firmware.bin"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) fileName = cursor.getString(idx) ?: fileName
            }

            val dir = getSysSlotDir(context, platform, slotId)
            dir.listFiles()?.forEach { it.delete() }

            val targetFile = File(dir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output -> input.copyTo(output) }
            }

            if (targetFile.exists() && targetFile.length() > 0L) {
                Result.success(fileName)
            } else {
                Result.failure(Exception("Не удалось скопировать файл"))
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
