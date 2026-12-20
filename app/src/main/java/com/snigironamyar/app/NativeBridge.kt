package com.snigironamyar.app

object NativeBridge {
    init {
        System.loadLibrary("snigiro_emu")
    }

    var activePausedRomName: String? = null

    external fun loadCoreAndGame(corePath: String, romPath: String, sysDir: String): Boolean
    external fun setPaused(paused: Boolean)
    external fun stopEmulation()
    external fun initGraphics()
    external fun stepFrame(width: Int, height: Int)
    external fun setButton(id: Int, pressed: Int)
}
