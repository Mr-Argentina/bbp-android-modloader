package com.mrargentina.bbpmodload

object NativeBridge {
    init {
        System.loadLibrary("bbpaml")
    }

    external fun initLoader(modsPath: String, savesPath: String)
    external fun onModToggle(featureName: String, enabled: Boolean)
    external fun onModSlider(featureName: String, value: Float)
    external fun onModAction(actionName: String)
}
