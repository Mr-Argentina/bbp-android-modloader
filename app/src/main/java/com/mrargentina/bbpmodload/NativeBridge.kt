package com.mrargentina.bbpmodload

object NativeBridge {
    init {
        System.loadLibrary("bbpaml")
    }

    external fun initLoader(modsPath: String, savesPath: String)
}
