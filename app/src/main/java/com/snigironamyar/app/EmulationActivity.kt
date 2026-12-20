package com.snigironamyar.app

import android.content.Intent
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.roundToInt

class EmulationActivity : ComponentActivity() {

    private var glView: GLSurfaceView? = null
    private var currentRomName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                pauseAndReturnToLibrary()
            }
        })

        handleLaunchIntent(intent)

        setContent {
            EmulationOverlay(
                onGlViewReady = { glView = it },
                onExitToMenu = { pauseAndReturnToLibrary() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(launchIntent: Intent) {
        val corePath = launchIntent.getStringExtra("core_path") ?: ""
        val romUriString = launchIntent.getStringExtra("rom_uri") ?: ""
        val romName = launchIntent.getStringExtra("rom_name") ?: "game.rom"
        val platformId = launchIntent.getStringExtra("platform_id") ?: "vita"

        if (NativeBridge.activePausedRomName == romName) {
            NativeBridge.setPaused(false)
            glView?.onResume()
            return
        }

        currentRomName = romName
        val localRomFile = File(cacheDir, romName)
        if (!localRomFile.exists() && romUriString.isNotEmpty()) {
            try {
                contentResolver.openInputStream(Uri.parse(romUriString))?.use { input ->
                    localRomFile.outputStream().use { output -> input.copyTo(output) }
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Ошибка чтения файла: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }

        val sysDir = File(filesDir, "sysdata/$platformId").apply { if (!exists()) mkdirs() }.absolutePath

        val loaded = if (corePath.isNotEmpty() && localRomFile.exists()) {
            NativeBridge.loadCoreAndGame(corePath, localRomFile.absolutePath, sysDir)
        } else {
            false
        }

        if (loaded) {
            NativeBridge.activePausedRomName = romName
            NativeBridge.setPaused(false)
        } else {
            Toast.makeText(this, "Ядро не загрузило образ (проверь .so в Настройках)", Toast.LENGTH_LONG).show()
        }
    }

    private fun pauseAndReturnToLibrary() {
        NativeBridge.setPaused(true)
        glView?.onPause()
        val libraryIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        startActivity(libraryIntent)
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        NativeBridge.setPaused(false)
    }

    override fun onPause() {
        super.onPause()
        NativeBridge.setPaused(true)
        glView?.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        NativeBridge.activePausedRomName = null
        NativeBridge.stopEmulation()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun EmulationOverlay(
    onGlViewReady: (GLSurfaceView) -> Unit,
    onExitToMenu: () -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setRenderer(object : GLSurfaceView.Renderer {
                        private var surfaceW = 1280
                        private var surfaceH = 720

                        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                            NativeBridge.initGraphics()
                        }

                        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                            surfaceW = width
                            surfaceH = height
                        }

                        override fun onDrawFrame(gl: GL10?) {
                            NativeBridge.stepFrame(surfaceW, surfaceH)
                        }
                    })
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    onGlViewReady(this)
                }
            }
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .size(46.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                .pointerInteropFilter {
                    if (it.action == MotionEvent.ACTION_UP) onExitToMenu()
                    true
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Home, contentDescription = "Пауза и меню", tint = Color.White)
        }

        Row(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            RetroPadButton(label = "-", retroId = 2, width = 56, height = 34)
            RetroPadButton(label = "+", retroId = 3, width = 56, height = 34)
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(28.dp)
                .size(140.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            knobOffset = Offset.Zero
                            NativeBridge.setButton(4, 0)
                            NativeBridge.setButton(5, 0)
                            NativeBridge.setButton(6, 0)
                            NativeBridge.setButton(7, 0)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val maxRadius = 110f
                            val next = knobOffset + dragAmount
                            knobOffset = if (next.getDistance() > maxRadius) {
                                next * (maxRadius / next.getDistance())
                            } else next

                            NativeBridge.setButton(6, if (knobOffset.x < -30f) 1 else 0)
                            NativeBridge.setButton(7, if (knobOffset.x > 30f) 1 else 0)
                            NativeBridge.setButton(4, if (knobOffset.y < -30f) 1 else 0)
                            NativeBridge.setButton(5, if (knobOffset.y > 30f) 1 else 0)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.65f))
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .size(170.dp)
        ) {
            Box(Modifier.align(Alignment.TopCenter)) { RetroPadButton("X", 9, 54, 54) }
            Box(Modifier.align(Alignment.BottomCenter)) { RetroPadButton("B", 0, 54, 54) }
            Box(Modifier.align(Alignment.CenterStart)) { RetroPadButton("Y", 1, 54, 54) }
            Box(Modifier.align(Alignment.CenterEnd)) { RetroPadButton("A", 8, 54, 54) }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RetroPadButton(label: String, retroId: Int, width: Int, height: Int) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(width.dp, height.dp)
            .clip(RoundedCornerShape(50))
            .background(if (pressed) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.18f))
            .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(50))
            .pointerInteropFilter { event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        pressed = true
                        NativeBridge.setButton(retroId, 1)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        pressed = false
                        NativeBridge.setButton(retroId, 0)
                    }
                }
                true
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}
