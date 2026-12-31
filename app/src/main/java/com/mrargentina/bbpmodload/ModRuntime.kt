package com.mrargentina.bbpmodload

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream

class ModRuntime(private val activity: Activity, private val overlayRoot: FrameLayout) {

    private val windowsMap = mutableMapOf<String, LinearLayout>()
    private val toggleStates = mutableMapOf<String, Boolean>()
    private val sliderValues = mutableMapOf<String, Float>()

    fun loadActiveMods(modsDir: File, cacheUnpackDir: File, nativeLibDir: String) {
        if (cacheUnpackDir.exists()) cacheUnpackDir.deleteRecursively()
        cacheUnpackDir.mkdirs()

        val activeFiles = modsDir.listFiles()?.filter {
            it.isFile && it.name.endsWith(".bbpaml")
        }?.sortedBy { it.name } ?: return

        activeFiles.forEach { bbpamlFile ->
            val modWorkDir = File(cacheUnpackDir, bbpamlFile.nameWithoutExtension).apply { mkdirs() }
            unzipFile(bbpamlFile, modWorkDir)

            val modJsonFile = File(modWorkDir, "mod.json")
            val modMeta = if (modJsonFile.exists()) JSONObject(modJsonFile.readText()) else JSONObject()
            val entryScript = modMeta.optString("entry", "main.lua")
            val nativeLib = modMeta.optString("native_lib", "")

            // Cargar librería nativa C++ del mod si existe para la arquitectura actual
            if (nativeLib.isNotEmpty()) {
                val abi = android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
                val soFile = File(modWorkDir, "lib/$abi/$nativeLib")
                if (soFile.exists()) {
                    try {
                        System.load(soFile.absolutePath)
                    } catch (_: Exception) { }
                }
            }

            // Parsear y ejecutar declaraciones UI del script Lua (main.lua)
            val scriptFile = File(modWorkDir, entryScript)
            if (scriptFile.exists()) {
                parseLuaUiScript(scriptFile.readText())
            }
        }
    }

    private fun unzipFile(zipFile: File, targetDir: File) {
        ZipInputStream(zipFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(targetDir, entry.name)
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { out -> zis.copyTo(out) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
    private fun parseLuaUiScript(luaCode: String) {
        // Detectar ui.addFloatingButton("TEXTO", ...)
        val btnRegex = Regex("""ui\.addFloatingButton\s*\(\s*"([^"]+)" """)
        btnRegex.findAll(luaCode).forEach { match ->
            val btnLabel = match.groupValues[1]
            addFloatingButton(btnLabel)
        }

        // Detectar ui.createWindow("id", "Titulo", ...)
        val winRegex = Regex("""ui\.createWindow\s*\(\s*"([^"]+)"\s*,\s*"([^"]+)" """)
        winRegex.findAll(luaCode).forEach { match ->
            createModWindow(match.groupValues[1], match.groupValues[2])
        }

        // Detectar ui.addToggle("win_id", "Etiqueta", defaultBool, ...)
        val toggleRegex = Regex("""ui\.addToggle\s*\(\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*(true|false)""")
        toggleRegex.findAll(luaCode).forEach { match ->
            addToggleToWindow(
                match.groupValues[1],
                match.groupValues[2],
                match.groupValues[3] == "true"
            )
        }

        // Detectar ui.addSlider("win_id", "Etiqueta", min, max, defaultVal, ...)
        val sliderRegex = Regex("""ui\.addSlider\s*\(\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*([0-9.]+)\s*,\s*([0-9.]+)\s*,\s*([0-9.]+)""")
        sliderRegex.findAll(luaCode).forEach { match ->
            addSliderToWindow(
                match.groupValues[1],
                match.groupValues[2],
                match.groupValues[3].toFloat(),
                match.groupValues[4].toFloat(),
                match.groupValues[5].toFloat()
            )
        }

        // Detectar ui.addButton("win_id", "Etiqueta", ...)
        val actionBtnRegex = Regex("""ui\.addButton\s*\(\s*"([^"]+)"\s*,\s*"([^"]+)" """)
        actionBtnRegex.findAll(luaCode).forEach { match ->
            addButtonToWindow(match.groupValues[1], match.groupValues[2])
        }
    }

    private fun addFloatingButton(label: String) {
        val btn = TextView(activity).apply {
            text = label
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            setPadding(28, 16, 28, 16)
            background = GradientDrawable().apply {
                cornerRadius = 32f
                setColor(Color.parseColor("#E8C547"))
                setStroke(3, Color.WHITE)
            }
            elevation = 20f
        }

        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            setMargins(40, 40, 0, 0)
        }

        // Permitir arrastrar el botón flotante o tocarlo para abrir la ventana
        var dX = 0f
        var dY = 0f
        var startX = 0f
        var startY = 0f
        btn.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    dX = v.x - event.rawX
                    dY = v.y - event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    v.x = event.rawX + dX
                    v.y = event.rawY + dY
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = Math.abs(event.rawX - startX) > 15 || Math.abs(event.rawY - startY) > 15
                    if (!moved) {
                        windowsMap.values.firstOrNull()?.let { win ->
                            win.visibility = if (win.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                        }
                    }
                    true
                }
                else -> false
            }
        }

        overlayRoot.addView(btn, params)
    }

    private fun createModWindow(id: String, title: String) {
        val winCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(32, 24, 32, 24)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.parseColor("#EE1C1B1F"))
                setStroke(3, Color.parseColor("#E8C547"))
            }
            elevation = 24f
        }

        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 16)
        }
        header.addView(TextView(activity).apply {
            text = title
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E8C547"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(activity).apply {
            text = "✕"
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(16, 4, 8, 4)
            setOnClickListener { winCard.visibility = View.GONE }
        })

        val contentScroll = ScrollView(activity)
        val itemsContainer = LinearLayout(activity).apply {
            tag = "items"
            orientation = LinearLayout.VERTICAL
        }
        contentScroll.addView(itemsContainer)

        winCard.addView(header)
        winCard.addView(contentScroll)

        val params = FrameLayout.LayoutParams(680, 540).apply {
            gravity = Gravity.CENTER
        }
        overlayRoot.addView(winCard, params)
        windowsMap[id] = winCard
    }

    private fun addToggleToWindow(winId: String, label: String, defaultVal: Boolean) {
        val items = windowsMap[winId]?.findViewWithTag<LinearLayout>("items") ?: return
        toggleStates[label] = defaultVal

        val sw = Switch(activity).apply {
            text = label
            isChecked = defaultVal
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, 12, 0, 12)
            setOnCheckedChangeListener { _, checked ->
                toggleStates[label] = checked
                NativeBridge.onModToggle(label, checked)
            }
        }
        items.addView(sw)
    }

    private fun addSliderToWindow(winId: String, label: String, min: Float, max: Float, def: Float) {
        val items = windowsMap[winId]?.findViewWithTag<LinearLayout>("items") ?: return
        sliderValues[label] = def

        val lbl = TextView(activity).apply {
            text = "$label: ${def.toInt()}"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(0, 12, 0, 4)
        }

        val seek = SeekBar(activity).apply {
            this.max = (max - min).toInt()
            progress = (def - min).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val realVal = min + p
                    lbl.text = "$label: ${realVal.toInt()}"
                    sliderValues[label] = realVal
                    NativeBridge.onModSlider(label, realVal)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        items.addView(lbl)
        items.addView(seek)
    }

    private fun addButtonToWindow(winId: String, label: String) {
        val items = windowsMap[winId]?.findViewWithTag<LinearLayout>("items") ?: return
        val btn = Button(activity).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.parseColor("#1C1B1F"))
            background = GradientDrawable().apply {
                cornerRadius = 20f
                setColor(Color.parseColor("#E8C547"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 12 }
            setOnClickListener { NativeBridge.onModAction(label) }
        }
        items.addView(btn)
    }
}
