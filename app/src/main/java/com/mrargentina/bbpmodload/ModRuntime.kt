package com.mrargentina.bbpmodload

import android.app.Activity
import android.graphics.BitmapFactory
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
    private var currentModsDir: File? = null
    private var currentCacheDir: File? = null
    private var floatingBtnIndex = 0

    fun loadActiveMods(modsDir: File, cacheUnpackDir: File, nativeLibDir: String) {
        currentModsDir = modsDir
        currentCacheDir = cacheUnpackDir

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
            val modName = modMeta.optString("name", bbpamlFile.name)
            val modVer = modMeta.optString("version", "1.0.0")
            val entryScript = modMeta.optString("entry", "main.lua")
            val nativeLib = modMeta.optString("native_lib", "")

            AppLogger.logBbpaml("Cargando mod: $modName (v$modVer)")

            if (nativeLib.isNotEmpty()) {
                val abi = android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
                val soFile = File(modWorkDir, "lib/$abi/$nativeLib")
                if (soFile.exists()) {
                    try {
                        System.load(soFile.absolutePath)
                        AppLogger.logBbpaml("Libreria nativa cargada: $nativeLib")
                    } catch (e: Exception) {
                        AppLogger.logBbpaml("Error cargando $nativeLib: ${e.message}")
                    }
                }
            }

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
        var createdWindowId: String? = null

        val winRegex = Regex("""ui\.createWindow\s*\(\s*"([^"]+)"\s*,\s*"([^"]+)"""")
        winRegex.findAll(luaCode).forEach { match ->
            createdWindowId = match.groupValues[1]
            createModWindow(match.groupValues[1], match.groupValues[2])
        }

        val btnRegex = Regex("""ui\.addFloatingButton\s*\(\s*"([^"]+)"""")
        btnRegex.findAll(luaCode).forEach { match ->
            addFloatingButton(match.groupValues[1], createdWindowId)
        }

        val toggleRegex = Regex("""ui\.addToggle\s*\(\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*(true|false)""")
        toggleRegex.findAll(luaCode).forEach { match ->
            addToggleToWindow(
                match.groupValues[1],
                match.groupValues[2],
                match.groupValues[3] == "true"
            )
        }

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

        val actionBtnRegex = Regex("""ui\.addButton\s*\(\s*"([^"]+)"\s*,\s*"([^"]+)"""")
        actionBtnRegex.findAll(luaCode).forEach { match ->
            addButtonToWindow(match.groupValues[1], match.groupValues[2])
        }

        val modListRegex = Regex("""ui\.addModList\s*\(\s*"([^"]+)"""")
        modListRegex.findAll(luaCode).forEach { match ->
            populateModListInWindow(match.groupValues[1])
        }
    }

    private fun addFloatingButton(label: String, targetWindowId: String?) {
        val offsetIndex = floatingBtnIndex++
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
            elevation = 30f
        }

        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            setMargins(48 + (offsetIndex * 230), 36, 0, 0)
        }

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
                        val win = if (targetWindowId != null) windowsMap[targetWindowId] else windowsMap.values.firstOrNull()
                        win?.let {
                            it.visibility = if (it.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                            it.bringToFront()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        overlayRoot.addView(btn, params)
        btn.bringToFront()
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
            elevation = 35f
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

        val params = FrameLayout.LayoutParams(700, 540).apply {
            gravity = Gravity.CENTER
        }
        overlayRoot.addView(winCard, params)
        windowsMap[id] = winCard
    }
    private fun addToggleToWindow(winId: String, label: String, defaultVal: Boolean) {
        val items = windowsMap[winId]?.findViewWithTag<LinearLayout>("items") ?: return
        val sw = Switch(activity).apply {
            text = label
            isChecked = defaultVal
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, 12, 0, 12)
            setOnCheckedChangeListener { _, checked ->
                AppLogger.logBbpaml("Toggle [$label] -> $checked")
                NativeBridge.onModToggle(label, checked)
            }
        }
        items.addView(sw)
    }

    private fun addSliderToWindow(winId: String, label: String, min: Float, max: Float, def: Float) {
        val items = windowsMap[winId]?.findViewWithTag<LinearLayout>("items") ?: return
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
            setOnClickListener {
                AppLogger.logBbpaml("Accion [$label]")
                NativeBridge.onModAction(label)
            }
        }
        items.addView(btn)
    }

    private fun populateModListInWindow(winId: String) {
        val items = windowsMap[winId]?.findViewWithTag<LinearLayout>("items") ?: return
        val modsDir = currentModsDir ?: return
        val cacheDir = currentCacheDir ?: return

        val allMods = modsDir.listFiles()?.filter {
            it.isFile && (it.name.endsWith(".bbpaml") || it.name.endsWith(".bbpaml.disabled"))
        }?.sortedBy { it.name } ?: emptyList()

        allMods.forEach { file ->
            val isEnabled = file.name.endsWith(".bbpaml")
            val cleanId = file.name.removeSuffix(".disabled").removeSuffix(".bbpaml")
            val metaFile = File(File(cacheDir, cleanId), "mod.json")
            val meta = if (metaFile.exists()) JSONObject(metaFile.readText()) else JSONObject()
            val title = meta.optString("name", cleanId)
            val ver = meta.optString("version", "1.0.0")

            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(8, 10, 8, 10)
            }

            val iconImg = ImageView(activity).apply {
                setImageResource(R.drawable.default_icon)
                val iconFile = File(File(cacheDir, cleanId), meta.optString("icon", "icon.png"))
                if (iconFile.exists()) {
                    BitmapFactory.decodeFile(iconFile.absolutePath)?.let { setImageBitmap(it) }
                }
                layoutParams = LinearLayout.LayoutParams(56, 56).apply { rightMargin = 16 }
            }

            val sw = Switch(activity).apply {
                text = "$title (v$ver)"
                isChecked = isEnabled
                setTextColor(Color.WHITE)
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnCheckedChangeListener { _, checked ->
                    val baseName = file.name.removeSuffix(".disabled")
                    val target = File(modsDir, if (checked) baseName else "$baseName.disabled")
                    val current = if (File(modsDir, baseName).exists()) File(modsDir, baseName) else File(modsDir, "$baseName.disabled")
                    if (current.exists() && current != target) {
                        current.renameTo(target)
                        Toast.makeText(activity, "Reinicia el juego para aplicar", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            row.addView(iconImg)
            row.addView(sw)
            items.addView(row)
        }
    }
}
