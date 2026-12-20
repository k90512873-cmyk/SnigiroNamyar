package com.snigironamyar.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.launch

data class DetectedDump(
    val name: String,
    val platform: ConsolePlatform,
    val uri: Uri,
    val isFolder: Boolean
)

@Composable
fun LibraryScreen(
    dumps: List<DetectedDump>,
    onOpenSettings: () -> Unit,
    onChangeFolder: () -> Unit
) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text(
                    text = "SnigiroNamyar",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    color = Color(0xFF9E9EA8),
                    fontSize = 14.sp
                )
            }

            Row {
                IconButton(onClick = onChangeFolder) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "Сменить папку", tint = Color(0xFFB0B0BC))
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.settings_title),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (dumps.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.empty_library),
                    color = Color(0xFF888894),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(dumps) { dump ->
                    val coreReady = CoreManager.isCoreInstalled(context, dump.platform)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF24242C)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Rayman Origins (${dump.platform.displayName})",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(text = dump.name, color = Color(0xFF9E9EA8), fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (coreReady) "● ${stringResource(R.string.core_installed)}" else "● ${stringResource(R.string.core_missing)}",
                                    color = if (coreReady) Color(0xFF4CD964) else Color(0xFFFF9F43),
                                    fontSize = 12.sp
                                )
                            }

                            Button(
                                onClick = {
                                    if (!coreReady) {
                                        Toast.makeText(context, "Сначала скачай ядро для ${dump.platform.displayName} в Настройках!", Toast.LENGTH_LONG).show()
                                        onOpenSettings()
                                    } else {
                                        Toast.makeText(context, "Запуск ${dump.platform.displayName}...", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28A745)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                                Text(stringResource(R.string.btn_play), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler { onBack() }

    var selectedPlatform by remember { mutableStateOf(ConsolePlatform.WII) }
    var config by remember(selectedPlatform) { mutableStateOf(CoreManager.loadConfig(context, selectedPlatform)) }
    var isCoreInstalled by remember(selectedPlatform) { mutableStateOf(CoreManager.isCoreInstalled(context, selectedPlatform)) }
    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = Color.White)
            }
            Text(
                text = stringResource(R.string.settings_title),
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(stringResource(R.string.select_console_hint), color = Color(0xFF9E9EA8), fontSize = 14.sp)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ConsolePlatform.entries.forEach { platform ->
                FilterChip(
                    selected = platform == selectedPlatform,
                    onClick = { selectedPlatform = platform },
                    label = { Text(platform.displayName, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF3E6AE1),
                        selectedLabelColor = Color.White,
                        containerColor = Color(0xFF262630),
                        labelColor = Color(0xFFB0B0BC)
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF24242C)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "${stringResource(R.string.core_section)}: ${selectedPlatform.displayName}",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isCoreInstalled) "✓ ${stringResource(R.string.core_installed)} (${selectedPlatform.coreFileName})"
                    else "✗ ${stringResource(R.string.core_missing)}",
                    color = if (isCoreInstalled) Color(0xFF4CD964) else Color(0xFFFF9F43),
                    fontSize = 14.sp
                )

                if (isDownloading) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        isDownloading = true
                        progress = 0f
                        scope.launch {
                            val res = CoreManager.downloadCore(context, selectedPlatform) { p -> progress = p }
                            isDownloading = false
                            isCoreInstalled = CoreManager.isCoreInstalled(context, selectedPlatform)
                            res.onSuccess {
                                Toast.makeText(context, "Ядро ${selectedPlatform.displayName} скачано!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, "Ошибка загрузки: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E6AE1))
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_download_core), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF24242C)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "${stringResource(R.string.graphics_section)} (${selectedPlatform.displayName})",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))
                Text(stringResource(R.string.renderer_label), color = Color(0xFFB0B0BC), fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Vulkan", "OpenGL ES").forEach { api ->
                        FilterChip(
                            selected = config.renderer == api,
                            onClick = {
                                config = config.copy(renderer = api)
                                CoreManager.saveConfig(context, selectedPlatform, config)
                            },
                            label = { Text(api) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.resolution_label), color = Color(0xFFB0B0BC), fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("1x", "2x", "3x").forEach { scale ->
                        FilterChip(
                            selected = config.resolutionScale == scale,
                            onClick = {
                                config = config.copy(resolutionScale = scale)
                                CoreManager.saveConfig(context, selectedPlatform, config)
                            },
                            label = { Text(scale) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.fps_label), color = Color(0xFFB0B0BC), fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("30", "60", "120").forEach { fps ->
                        FilterChip(
                            selected = config.fpsLimit == fps,
                            onClick = {
                                config = config.copy(fpsLimit = fps)
                                CoreManager.saveConfig(context, selectedPlatform, config)
                            },
                            label = { Text("$fps FPS") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.vsync_label), color = Color.White, fontSize = 15.sp)
                    Switch(
                        checked = config.vsync,
                        onCheckedChange = { checked ->
                            config = config.copy(vsync = checked)
                            CoreManager.saveConfig(context, selectedPlatform, config)
                        }
                    )
                }
            }
        }
    }
}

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

fun detectByFileName(fileName: String): ConsolePlatform? {
    val lower = fileName.lowercase()
    return when {
        lower.endsWith(".wbfs") || lower.endsWith(".rvz") || lower.endsWith(".ciso") -> ConsolePlatform.WII
        lower.endsWith(".vpk") -> ConsolePlatform.VITA
        lower.endsWith(".3ds") || lower.endsWith(".cia") || lower.endsWith(".cci") -> ConsolePlatform.N3DS
        lower.endsWith(".pkg") -> ConsolePlatform.PS3
        lower.endsWith(".iso") || lower.endsWith(".mdf") -> ConsolePlatform.WII
        lower == "rayman origins.exe" || lower.endsWith(".ipk") -> ConsolePlatform.PC
        else -> null
    }
}

fun detectFolderSignature(dir: DocumentFile): ConsolePlatform? {
    val files = dir.listFiles().mapNotNull { it.name?.lowercase() }
    return when {
        "ps3_game" in files || ("eboot.bin" in files && "param.sfo" in files) -> ConsolePlatform.PS3
        "default.xex" in files || "00007000" in files -> ConsolePlatform.XBOX360
        "eboot.bin" in files && "sce_sys" in files -> ConsolePlatform.VITA
        "rayman origins.exe" in files || files.any { it.endsWith(".ipk") } -> ConsolePlatform.PC
        else -> null
    }
}

fun scanDumpsList(context: Context, treeUri: Uri): List<DetectedDump> {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
    val result = mutableListOf<DetectedDump>()
    for (entry in root.listFiles()) {
        val name = entry.name ?: continue
        if (entry.isFile) {
            detectByFileName(name)?.let { plat ->
                result.add(DetectedDump(name = name, platform = plat, uri = entry.uri, isFolder = false))
            }
        } else if (entry.isDirectory) {
            detectFolderSignature(entry)?.let { plat ->
                result.add(DetectedDump(name = name, platform = plat, uri = entry.uri, isFolder = true))
            }
        }
    }
    return result
}
