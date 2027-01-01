package com.mrargentina.bbpmodload

import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppLogger {
    data class LogEntry(val source: String, val text: String)

    private val logs = mutableListOf<LogEntry>()
    private var isCapturing = false

    fun logBbpaml(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        synchronized(logs) {
            logs.add(LogEntry("BBPAML", "[$time] $message"))
            if (logs.size > 400) logs.removeAt(0)
        }
    }

    fun startUnityLogcatCapture() {
        if (isCapturing) return
        isCapturing = true
        Thread {
            try {
                Runtime.getRuntime().exec("logcat -c")
                val process = Runtime.getRuntime().exec("logcat -v tag Unity:I BBPAML_Core:E *:S")
                val reader = BufferedReader(InputStreamReader(process.inputStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val clean = line ?: continue
                    val src = if (clean.contains("Unity")) "Unity" else "BBPAML"
                    synchronized(logs) {
                        logs.add(LogEntry(src, clean))
                        if (logs.size > 400) logs.removeAt(0)
                    }
                }
            } catch (_: Exception) { }
        }.start()
    }

    fun getLogs(filter: String): String {
        synchronized(logs) {
            return logs.filter { filter == "ALL" || it.source == filter }
                .joinToString("\n") { it.text }
        }
    }
}
