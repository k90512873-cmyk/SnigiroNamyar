package com.snigironamyar.app

import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val corePath = intent.getStringExtra("core_path") ?: ""
        val romUriString = intent.getStringExtra("rom_uri") ?: ""
        val romName = intent.getStringExtra("rom_name") ?: "game.rom"

        // Кэшируем файл во внутреннюю папку, чтобы C++ dlopen/fopen получил прямой POSIX-путь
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

        val loaded = if (corePath.isNotEmpty() && localRomFile.exists()) {
            NativeBridge.loadCoreAndGame(corePath, localRomFile.absolutePath)
        } else {
            false
        }

        if (!loaded) {
            Toast.makeText(this, "Ядро не загрузило образ (проверь .so в Настройках)", Toast.LENGTH_LONG).show()
        }

        setContent {
            EmulationOverlay(onExitToMenu = { finish() })
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun EmulationOverlay(onExitToMenu: () -> Unit) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Полноэкранный OpenGL ES рендер C++ ядра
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
                }
            }
        )

        // Кнопка Домик (выход в меню) сверху слева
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
            Icon(Icons.Default.Home, contentDescription = "Меню", tint = Color.White)
        }

        // Системные кнопки "-" и "+" сверху по центру (Libretro ID: 2 = Select, 3 = Start)
        Row(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            RetroPadButton(label = "-", retroId = 2, width = 56, height = 34)
            RetroPadButton(label = "+", retroId = 3, width = 56, height = 34)
        }

        // Виртуальный стик / D-pad слева снизу (ID: 4=Up, 5=Down, 6=Left, 7=Right)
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

                            NativeBridge.setButton(6, if (knobOffset.x < -30f) 1 else 0) // Left
                            NativeBridge.setButton(7, if (knobOffset.x > 30f) 1 else 0)  // Right
                            NativeBridge.setButton(4, if (knobOffset.y < -30f) 1 else 0) // Up
                            NativeBridge.setButton(5, if (knobOffset.y > 30f) 1 else 0)  // Down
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

        // Кнопки X, Y, A, B справа снизу (Libretro ID: 0=B, 8=A, 1=Y, 9=X)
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
