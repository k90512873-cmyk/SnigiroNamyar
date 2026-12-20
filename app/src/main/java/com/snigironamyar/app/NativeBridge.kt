package com.snigironamyar.app

object NativeBridge {
    init {
        System.loadLibrary("snigiro_emu")
    }

    external fun loadCoreAndGame(corePath: String, romPath: String): Boolean
    external fun initGraphics()
    external fun stepFrame(width: Int, height: Int)
    external fun setButton(id: Int, pressed: Int)
}
