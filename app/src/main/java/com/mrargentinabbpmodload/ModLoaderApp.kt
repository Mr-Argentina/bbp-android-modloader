package com.mrargentina.bbpmodload

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import kotlin.system.exitProcess

class ModLoaderApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("CrashLog", throwable.stackTraceToString())
            clipboard.setPrimaryClip(clip)
            exitProcess(1)
        }
    }
}
