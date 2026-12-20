package com.snigironamyar.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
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
            SnigiroNamyarStartScreen()
        }
    }
}

@Composable
fun SnigiroNamyarStartScreen() {
    val context = LocalContext.current
    var statusText by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }

    LaunchedEffect(Unit) {
        availableUpdate = UpdateChecker.checkForUpdate()
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            keepPermission(context, uri)
            val result = detectPlatformFromFile(context, uri)
            statusText = result
            Toast.makeText(context, result, Toast.LENGTH_LONG).show()
        }
    }

    val singleFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            keepPermission(context, treeUri)
            val result = detectPlatformFromFolder(context, treeUri)
            statusText = result
            Toast.makeText(context, result, Toast.LENGTH_LONG).show()
        }
    }

    val libraryFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            keepPermission(context, treeUri)
            val result = scanAllDumpsFolder(context, treeUri)
            statusText = result
            Toast.makeText(context, result, Toast.LENGTH_LONG).show()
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
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                    context.startActivity(intent)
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

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF16161B)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.welcome_text),
                color = Color(0xFFD0D0DC),
                fontSize = 16.sp,
                lineHeight = 23.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = { filePicker.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E6AE1)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.btn_import_file), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = { singleFolderPicker.launch(null) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.btn_single_folder), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(26.dp))
            HorizontalDivider(color = Color(0xFF2D2D38))
            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.all_dumps_hint),
                color = Color(0xFF9E9EA8),
                fontSize = 14.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { libraryFolderPicker.launch(null) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2A35)),
                border = BorderStroke(1.5.dp, Color(0xFF5A5A6E)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.FolderCopy, contentDescription = null, tint = Color(0xFF9AB4FF))
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.btn_all_dumps), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            if (statusText != null) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(statusText!!, color = Color(0xFF7CE38B), fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

private fun keepPermission(context: Context, uri: Uri) {
    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: Exception) {}
}

private fun detectByFileName(fileName: String): String? {
    val lower = fileName.lowercase()
    return when {
        lower.endsWith(".wbfs") || lower.endsWith(".rvz") || lower.endsWith(".ciso") -> "Nintendo Wii"
        lower.endsWith(".vpk") -> "PlayStation Vita"
        lower.endsWith(".3ds") || lower.endsWith(".cia") || lower.endsWith(".cci") -> "Nintendo 3DS"
        lower.endsWith(".pkg") -> "PS3 / PS Vita (PKG)"
        lower.endsWith(".iso") || lower.endsWith(".mdf") -> "ISO / MDF (PS3 / Xbox 360 / Wii / PC)"
        lower == "rayman origins.exe" || lower.endsWith(".ipk") -> "PC (Windows)"
        else -> null
    }
}

private fun detectPlatformFromFile(context: Context, uri: Uri): String {
    var fileName = "unknown"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst() && idx >= 0) fileName = cursor.getString(idx) ?: "unknown"
    }
    val platform = detectByFileName(fileName)
    return if (platform != null) "✓ $platform: $fileName" else "✗ $fileName"
}

private fun detectFolderSignature(dir: DocumentFile): String? {
    val files = dir.listFiles().mapNotNull { it.name?.lowercase() }
    return when {
        "ps3_game" in files || ("eboot.bin" in files && "param.sfo" in files) -> "PlayStation 3"
        "default.xex" in files || "00007000" in files -> "Xbox 360"
        "eboot.bin" in files && "sce_sys" in files -> "PlayStation Vita"
        "rayman origins.exe" in files || files.any { it.endsWith(".ipk") } -> "PC (Windows)"
        else -> null
    }
}

private fun detectPlatformFromFolder(context: Context, treeUri: Uri): String {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return "Error"
    val platform = detectFolderSignature(root)
    return if (platform != null) "✓ $platform (${root.name})" else "✗ ${root.name}"
}

private fun scanAllDumpsFolder(context: Context, treeUri: Uri): String {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return "Error"
    val found = mutableListOf<String>()
    for (entry in root.listFiles()) {
        val name = entry.name ?: continue
        if (entry.isFile) {
            detectByFileName(name)?.let { found.add("• $it: $name") }
        } else if (entry.isDirectory) {
            detectFolderSignature(entry)?.let { found.add("• $it: [$name]") }
        }
    }
    return if (found.isEmpty()) "0 dumps found in ${root.name}"
    else "Found (${found.size}):\n" + found.joinToString("\n")
}
