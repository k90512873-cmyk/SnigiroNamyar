package com.snigironamyar.app

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler { onBack() }

    var selectedPlatform by remember { mutableStateOf(ConsolePlatform.VITA) }
    var config by remember(selectedPlatform) { mutableStateOf(CoreManager.loadConfig(context, selectedPlatform)) }
    var isCoreInstalled by remember(selectedPlatform) { mutableStateOf(CoreManager.isCoreInstalled(context, selectedPlatform)) }
    var installedFirmware by remember(selectedPlatform) { mutableStateOf(CoreManager.getInstalledFirmwareName(context, selectedPlatform)) }
    var isDownloading by remember { mutableStateOf(false) }
    var isImportingSys by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val firmwarePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isImportingSys = true
            scope.launch {
                val res = CoreManager.importFirmwareFile(context, selectedPlatform, uri)
                isImportingSys = false
                installedFirmware = CoreManager.getInstalledFirmwareName(context, selectedPlatform)
                res.onSuccess { name ->
                    Toast.makeText(context, "Импортировано для ${selectedPlatform.displayName}: $name", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Ошибка: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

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

        Spacer(modifier = Modifier.height(20.dp))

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
                                Toast.makeText(context, "Готово!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, "Ошибка: ${err.message}", Toast.LENGTH_LONG).show()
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

        val fwButtonLabel = selectedPlatform.requiredFirmwareLabel
        if (fwButtonLabel != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF24242C)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Системные файлы (${selectedPlatform.displayName})",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = selectedPlatform.firmwareHint, color = Color(0xFF9E9EA8), fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (installedFirmware != null) "✓ Установлено: $installedFirmware"
                        else "✗ Файл ещё не импортирован",
                        color = if (installedFirmware != null) Color(0xFF4CD964) else Color(0xFFFF6B6B),
                        fontSize = 14.sp
                    )

                    if (isImportingSys) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { firmwarePicker.launch(arrayOf("*/*")) },
                        enabled = !isImportingSys,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.SystemUpdateAlt, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(fwButtonLabel, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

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
