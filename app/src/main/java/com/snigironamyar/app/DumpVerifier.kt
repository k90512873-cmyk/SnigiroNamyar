package com.snigironamyar.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import java.util.zip.ZipInputStream

fun keepPermission(context: Context, uri: Uri) {
    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: Exception) {}
}

fun getDisplayName(context: Context, uri: Uri): String {
    var name = "unknown"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst() && idx >= 0) name = cursor.getString(idx) ?: "unknown"
    }
    return name
}

// Жёсткая проверка, что файл является именно Rayman Origins (по Title ID, заголовкам и структуре)
fun verifyRaymanOriginsFile(context: Context, uri: Uri, fileName: String): Pair<ConsolePlatform, String>? {
    val lower = fileName.lowercase()
    val upper = fileName.uppercase()

    // 1. Проверка ZIP / VPK (PS Vita NoNpDrm / MaiDump или PC-архив)
    if (lower.endsWith(".zip") || lower.endsWith(".vpk")) {
        val vitaIds = listOf("PCSB00079", "PCSE00052", "PCSG00060")
        val matchedVitaId = vitaIds.firstOrNull { upper.contains(it) }

        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zip ->
                    var entry = zip.nextEntry
                    var hasEboot = false
                    var hasParamSfo = false
                    var hasPcExe = false
                    var detectedId = matchedVitaId

                    while (entry != null) {
                        val entryUpper = entry.name.uppercase()
                        if (entryUpper.endsWith("EBOOT.BIN")) hasEboot = true
                        if (entryUpper.endsWith("PARAM.SFO")) hasParamSfo = true
                        if (entryUpper.endsWith("RAYMAN ORIGINS.EXE") || entryUpper.endsWith("BUNDLE_PC.IPK")) hasPcExe = true
                        vitaIds.firstOrNull { entryUpper.contains(it) }?.let { detectedId = it }
                        if ((hasEboot && hasParamSfo && detectedId != null) || hasPcExe) break
                        entry = zip.nextEntry
                    }

                    if (hasEboot && hasParamSfo && detectedId != null) {
                        return ConsolePlatform.VITA to detectedId!!
                    }
                    if (hasPcExe) {
                        return ConsolePlatform.PC to "PC-UBIART"
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    // 2. Проверка Wii / PS3 (.iso, .wbfs, .rvz, .ciso) по внутреннему GameID
    if (lower.endsWith(".wbfs") || lower.endsWith(".iso") || lower.endsWith(".rvz") || lower.endsWith(".ciso")) {
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(1024)
                val read = stream.read(header)
                if (read > 0) {
                    val headerStr = String(header, 0, read, Charsets.ISO_8859_1)
                    val wiiIds = listOf("SOJP41", "SOJE41", "SOJJ41")
                    wiiIds.firstOrNull { headerStr.contains(it) }?.let {
                        return ConsolePlatform.WII to it
                    }
                    val ps3Ids = listOf("BLES01386", "BLUS30836", "NPEB00918", "NPUB30738")
                    ps3Ids.firstOrNull { headerStr.contains(it) }?.let {
                        return ConsolePlatform.PS3 to it
                    }
                }
            }
        } catch (_: Exception) {}
    }

    // 3. Проверка 3DS (.3ds, .cia, .cci) по Title ID (AROP / AROE / AROJ)
    if (lower.endsWith(".3ds") || lower.endsWith(".cia") || lower.endsWith(".cci")) {
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(8192)
                val read = stream.read(header)
                if (read > 0) {
                    val headerStr = String(header, 0, read, Charsets.ISO_8859_1)
                    val ids3ds = listOf("AROP", "AROE", "AROJ")
                    ids3ds.firstOrNull { headerStr.contains(it) }?.let {
                        return ConsolePlatform.N3DS to it
                    }
                }
            }
        } catch (_: Exception) {}
    }

    // 4. Проверка PC (.exe / .ipk)
    if (lower == "rayman origins.exe" || lower == "bundle_pc.ipk") {
        return ConsolePlatform.PC to "PC-UBIART"
    }

    return null
}

fun detectByFileName(fileName: String): ConsolePlatform? {
    val upper = fileName.uppercase()
    if (!upper.contains("RAYMAN") && !upper.contains("ORIGINS") &&
        !upper.contains("PCSB00079") && !upper.contains("PCSE00052") &&
        !upper.contains("SOJP41") && !upper.contains("BLES01386")) {
        return null
    }
    val lower = fileName.lowercase()
    return when {
        lower.endsWith(".wbfs") || lower.endsWith(".rvz") || lower.endsWith(".ciso") -> ConsolePlatform.WII
        lower.endsWith(".vpk") || lower.endsWith(".zip") -> ConsolePlatform.VITA
        lower.endsWith(".3ds") || lower.endsWith(".cia") || lower.endsWith(".cci") -> ConsolePlatform.N3DS
        lower.endsWith(".pkg") -> ConsolePlatform.PS3
        lower.endsWith(".iso") -> ConsolePlatform.WII
        lower == "rayman origins.exe" || lower.endsWith(".ipk") -> ConsolePlatform.PC
        else -> null
    }
}

fun detectFolderSignature(dir: DocumentFile): ConsolePlatform? {
    val files = dir.listFiles().mapNotNull { it.name?.lowercase() }
    val dirUpper = dir.name?.uppercase() ?: ""
    return when {
        ("ps3_game" in files || ("eboot.bin" in files && "param.sfo" in files)) &&
            (dirUpper.contains("RAYMAN") || dirUpper.contains("BLES01386") || dirUpper.contains("BLUS30836")) -> ConsolePlatform.PS3
        ("default.xex" in files || "00007000" in files) &&
            (dirUpper.contains("RAYMAN") || dirUpper.contains("55530884")) -> ConsolePlatform.XBOX360
        ("eboot.bin" in files && "sce_sys" in files) &&
            (dirUpper.contains("PCSB00079") || dirUpper.contains("PCSE00052") || dirUpper.contains("RAYMAN")) -> ConsolePlatform.VITA
        "rayman origins.exe" in files || "bundle_pc.ipk" in files -> ConsolePlatform.PC
        else -> null
    }
}

fun scanDumpsList(context: Context, treeUri: Uri): List<DetectedDump> {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
    val result = mutableListOf<DetectedDump>()
    for (entry in root.listFiles()) {
        val name = entry.name ?: continue
        if (entry.isFile) {
            val verified = verifyRaymanOriginsFile(context, entry.uri, name)
            if (verified != null) {
                result.add(
                    DetectedDump(
                        name = name,
                        platform = verified.first,
                        uri = entry.uri,
                        isFolder = false,
                        gameId = verified.second
                    )
                )
            }
        } else if (entry.isDirectory) {
            detectFolderSignature(entry)?.let { plat ->
                result.add(DetectedDump(name = name, platform = plat, uri = entry.uri, isFolder = true))
            }
        }
    }
    return result
}
