package com.snigironamyar.app

object NativeBridge {
    init {
        System.loadLibrary("snigiro_emu")
    }

    // Имя дампа, который сейчас висит в памяти на паузе (null — если ничего не запущено)
    var activePausedRomName: String? = null

    external fun loadCoreAndGame(corePath: String, romPath: String): Boolean
    external fun setPaused(paused: Boolean)
    external fun stopEmulation()
    external fun initGraphics()
    external fun stepFrame(width: Int, height: Int)
    external fun setButton(id: Int, pressed: Int)
}
