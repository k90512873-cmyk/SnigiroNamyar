package com.snigironamyar.app

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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

data class DetectedDump(
    val name: String,
    val platform: ConsolePlatform,
    val uri: Uri,
    val isFolder: Boolean,
    val gameId: String = "VERIFIED"
)

@Composable
fun LibraryScreen(
    dumps: List<DetectedDump>,
    onOpenSettings: () -> Unit,
    onChangeFolder: () -> Unit
) {
    val context = LocalContext.current
    var pausedRom by remember { mutableStateOf(NativeBridge.activePausedRomName) }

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
                    val corePath = CoreManager.getCorePath(context, dump.platform)
                    val coreReady = corePath != null
                    val firmwareReady = CoreManager.areAllFirmwareSlotsReady(context, dump.platform)
                    val isThisGamePaused = pausedRom == dump.name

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
                                Text(text = "ID: ${dump.gameId}", color = Color(0xFF7CE38B), fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (coreReady) "● ${stringResource(R.string.core_installed)}" else "● ${stringResource(R.string.core_missing)}",
                                    color = if (coreReady) Color(0xFF4CD964) else Color(0xFFFF9F43),
                                    fontSize = 12.sp
                                )
                                if (dump.platform.firmwareSlots.isNotEmpty()) {
                                    Text(
                                        text = if (firmwareReady) "● Системные файлы готовы" else "● Укажи прошивку и шрифты в Настройках",
                                        color = if (firmwareReady) Color(0xFF4CD964) else Color(0xFFFF6B6B),
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Button(
                                    onClick = {
                                        if (!coreReady || !firmwareReady) {
                                            Toast.makeText(context, "Проверь ядро и системные файлы для ${dump.platform.displayName} в Настройках!", Toast.LENGTH_LONG).show()
                                            onOpenSettings()
                                        } else {
                                            val intent = Intent(context, EmulationActivity::class.java).apply {
                                                putExtra("core_path", corePath)
                                                putExtra("rom_uri", dump.uri.toString())
                                                putExtra("rom_name", dump.name)
                                                putExtra("platform_id", dump.platform.id)
                                            }
                                            context.startActivity(intent)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isThisGamePaused) Color(0xFF3E6AE1) else Color(0xFF28A745)
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                                    Text(
                                        text = if (isThisGamePaused) "Продолжить" else stringResource(R.string.btn_play),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (isThisGamePaused) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = {
                                            NativeBridge.activePausedRomName = null
                                            NativeBridge.stopEmulation()
                                            pausedRom = null
                                        }
                                    ) {
                                        Text("Закрыть игру", color = Color(0xFFFF6B6B), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
