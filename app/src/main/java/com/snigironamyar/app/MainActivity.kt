package com.snigironamyar.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SnigiroNamyarRoot()
        }
    }
}

@Composable
fun SnigiroNamyarRoot() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("snigiro_prefs", Context.MODE_PRIVATE) }

    var savedAllDumpsUri by remember {
        mutableStateOf(prefs.getString("all_dumps_uri", null)?.let { Uri.parse(it) })
    }
    var currentScreen by remember {
        mutableStateOf(if (savedAllDumpsUri != null) "library" else "setup")
    }
    var detectedDumps by remember { mutableStateOf<List<DetectedDump>>(emptyList()) }
    var availableUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }

    LaunchedEffect(Unit) {
        availableUpdate = UpdateChecker.checkForUpdate()
        savedAllDumpsUri?.let { uri ->
            detectedDumps = scanDumpsList(context, uri)
        }
    }

    val update = availableUpdate
    if (update != null) {
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text(stringResource(R.string.update_title, update.tagName)) },
            text = { Text(stringResource(R.string.update_body)) },
            confirmButton = {
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl)))
                    availableUpdate = null
                }) {
                    Text(stringResource(R.string.update_download))
                }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) {
                    Text(stringResource(R.string.update_later))
                }
            }
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF16161B)) {
        when (currentScreen) {
            "setup" -> SetupScreen(
                selectedAllDumpsUri = savedAllDumpsUri,
                onAllDumpsSelected = { uri ->
                    keepPermission(context, uri)
                    prefs.edit().putString("all_dumps_uri", uri.toString()).apply()
                    savedAllDumpsUri = uri
                    detectedDumps = scanDumpsList(context, uri)
                },
                onNextClicked = { currentScreen = "library" }
            )
            "library" -> LibraryScreen(
                dumps = detectedDumps,
                onOpenSettings = { currentScreen = "settings" },
                onChangeFolder = { currentScreen = "setup" }
            )
            "settings" -> SettingsScreen(
                onBack = { currentScreen = "library" }
            )
        }
    }
}

@Composable
fun SetupScreen(
    selectedAllDumpsUri: Uri?,
    onAllDumpsSelected: (Uri) -> Unit,
    onNextClicked: () -> Unit
) {
    val context = LocalContext.current
    var statusText by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            keepPermission(context, uri)
            val name = getDisplayName(context, uri)
            val plat = detectByFileName(name)
            statusText = if (plat != null) "✓ ${plat.displayName}: $name" else "✗ $name"
        }
    }

    val singleFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            keepPermission(context, uri)
            val doc = DocumentFile.fromTreeUri(context, uri)
            val plat = doc?.let { detectFolderSignature(it) }
            statusText = if (plat != null) "✓ ${plat.displayName} (${doc.name})" else "✗ ${doc?.name}"
        }
    }

    val allDumpsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            onAllDumpsSelected(uri)
            val doc = DocumentFile.fromTreeUri(context, uri)
            statusText = "✓ Папка выбрана: ${doc?.name ?: "OK"}"
        }
    }

    val isReady = selectedAllDumpsUri != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "SnigiroNamyar",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                color = Color(0xFF888896),
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.welcome_text),
                color = Color(0xFFD0D0DC),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(26.dp))

            Button(
                onClick = { filePicker.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E6AE1)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.btn_import_file), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { singleFolderPicker.launch(null) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.btn_single_folder), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(color = Color(0xFF2D2D38))
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.all_dumps_hint),
                color = Color(0xFF9E9EA8),
                fontSize = 14.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { allDumpsPicker.launch(null) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isReady) Color(0xFF2B4C38) else Color(0xFF2A2A35)
                ),
                border = BorderStroke(1.5.dp, if (isReady) Color(0xFF28A745) else Color(0xFF5A5A6E)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.FolderCopy, contentDescription = null, tint = Color(0xFF9AB4FF))
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.btn_all_dumps), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            if (statusText != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(statusText!!, color = Color(0xFF7CE38B), fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onNextClicked,
            enabled = isReady,
            modifier = Modifier.fillMaxWidth().height(58.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF28A745),
                contentColor = Color.White,
                disabledContainerColor = Color(0xFF3A3A42),
                disabledContentColor = Color(0xFF8A8A94)
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(stringResource(R.string.btn_next), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
