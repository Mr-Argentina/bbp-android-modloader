package com.mrargentina.bbpmodload

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private val targetPackage = "bbp.android.port"
    private val portUrl = "https://chenqingmua.itch.io/0147"
    private val githubRepo = "Mr-Argentina/bbp-android-modloader"

    private lateinit var profilesDir: File
    private lateinit var contentContainer: FrameLayout
    private lateinit var navHome: LinearLayout
    private lateinit var navMods: LinearLayout
    private lateinit var navNews: LinearLayout
    private var currentTab = 0
    private var missingDialog: AlertDialog? = null

    private val safRequestCode = 1001
    private val importModRequestCode = 1002
    private var pendingProfileForSave: String? = null
    private var editingProfileName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        profilesDir = File(filesDir, "profiles")
        if (!profilesDir.exists()) profilesDir.mkdirs()
        ensureProfileExists("Default")

        val mainLayout = RelativeLayout(this).apply {
            setBackgroundColor(Color.parseColor("#F7F6F2"))
        }

        val topBar = LinearLayout(this).apply {
            id = View.generateViewId()
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(40, 36, 40, 24)
            setBackgroundColor(Color.WHITE)
        }

        val appIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher)
            layoutParams = LinearLayout.LayoutParams(76, 76).apply { rightMargin = 24 }
        }

        val appTitle = TextView(this).apply {
            text = "BB+ ModLoader"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        topBar.addView(appIcon)
        topBar.addView(appTitle)

        val topParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        ).apply { addRule(RelativeLayout.ALIGN_PARENT_TOP) }
        mainLayout.addView(topBar, topParams)

        val bottomBar = LinearLayout(this).apply {
            id = View.generateViewId()
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.WHITE)
            setPadding(16, 20, 16, 24)
            elevation = 16f
        }

        navHome = createNavItem("🏠", "Hogar", 0)
        navMods = createNavItem("🧩", "Mods", 1)
        navNews = createNavItem("📰", "Noticias", 2)

        bottomBar.addView(navHome)
        bottomBar.addView(navMods)
        bottomBar.addView(navNews)

        val bottomParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        ).apply { addRule(RelativeLayout.ALIGN_PARENT_BOTTOM) }
        mainLayout.addView(bottomBar, bottomParams)

        contentContainer = FrameLayout(this)
        val contentParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT
        ).apply {
            addRule(RelativeLayout.BELOW, topBar.id)
            addRule(RelativeLayout.ABOVE, bottomBar.id)
        }
        mainLayout.addView(contentContainer, contentParams)

        setContentView(mainLayout)
        selectTab(0)
    }

    override fun onResume() {
        super.onResume()
        val isInstalled = isTargetAppInstalled(targetPackage)
        if (isInstalled) {
            missingDialog?.dismiss()
        } else if (missingDialog?.isShowing != true) {
            showMissingGameDialog()
        }
        if (currentTab == 0) renderHomeTab()
    }
    private fun createNavItem(iconSymbol: String, label: String, index: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { selectTab(index) }

            val pill = TextView(this@MainActivity).apply {
                tag = "pill"
                text = iconSymbol
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding(40, 8, 40, 8)
            }
            val textView = TextView(this@MainActivity).apply {
                tag = "label"
                text = label
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, 6, 0, 0)
            }
            addView(pill)
            addView(textView)
        }
    }

    private fun selectTab(index: Int) {
        currentTab = index
        val items = listOf(navHome, navMods, navNews)
        items.forEachIndexed { i, item ->
            val pill = item.findViewWithTag<TextView>("pill")
            val label = item.findViewWithTag<TextView>("label")
            if (i == index) {
                pill.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 40f
                    setColor(Color.parseColor("#E8C547"))
                }
                label.typeface = Typeface.DEFAULT_BOLD
                label.setTextColor(Color.parseColor("#1C1B1F"))
            } else {
                pill.background = null
                label.typeface = Typeface.DEFAULT
                label.setTextColor(Color.parseColor("#666666"))
            }
        }

        when (index) {
            0 -> renderHomeTab()
            1 -> renderModsTab()
            2 -> renderNewsTab()
        }
    }

    private fun renderHomeTab() {
        contentContainer.removeAllViews()
        val wrapper = RelativeLayout(this)
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 180)
        }

        val banner = ImageView(this).apply {
            setImageResource(R.drawable.title_banner)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 24 }
        }
        body.addView(banner)

        val isInstalled = isTargetAppInstalled(targetPackage)
        val statusBar = TextView(this).apply {
            text = if (isInstalled) "🕒  Base detectada: $targetPackage" else "⚠️  Falta instalar: $targetPackage"
            textSize = 14f
            setTextColor(Color.parseColor("#1C1B1F"))
            setPadding(36, 26, 36, 26)
            background = GradientDrawable().apply {
                cornerRadius = 32f
                setColor(Color.WHITE)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 28 }
        }
        body.addView(statusBar)

        val profiles = profilesDir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name } ?: emptyList()
        var rowLayout: LinearLayout? = null

        profiles.forEachIndexed { idx, dir ->
            if (idx % 2 == 0) {
                rowLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = 24 }
                }
                body.addView(rowLayout)
            }

            val card = createProfileCard(dir.name)
            val cardParams = LinearLayout.LayoutParams(0, 420, 1f).apply {
                if (idx % 2 == 0) rightMargin = 12 else leftMargin = 12
            }
            rowLayout?.addView(card, cardParams)
        }

        if (profiles.size % 2 != 0) {
            rowLayout?.addView(View(this), LinearLayout.LayoutParams(0, 420, 1f).apply { leftMargin = 12 })
        }

        scroll.addView(body)
        wrapper.addView(scroll, RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT
        ))

        val fabNewProfile = Button(this).apply {
            text = "+  Nuevo Perfil"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            setPadding(44, 28, 44, 28)
            background = GradientDrawable().apply {
                cornerRadius = 36f
                setColor(Color.parseColor("#E8C547"))
            }
            elevation = 12f
            setOnClickListener { showCreateProfileDialog() }
        }
        val fabParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
            addRule(RelativeLayout.ALIGN_PARENT_END)
            setMargins(0, 0, 36, 36)
        }
        wrapper.addView(fabNewProfile, fabParams)

        contentContainer.addView(wrapper)
    }

    private fun createProfileCard(profileName: String): RelativeLayout {
        val card = RelativeLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = 36f
                setColor(Color.WHITE)
                setStroke(2, Color.parseColor("#E2DFD7"))
            }
            elevation = 6f
        }

        val img = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(48, 48, 48, 84)
        }
        card.addView(img, RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT
        ))

        val btnLaunch = TextView(this).apply {
            text = "🚀"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(32, 12, 32, 12)
            background = GradientDrawable().apply {
                cornerRadius = 32f
                setColor(Color.parseColor("#E8C547"))
            }
            setOnClickListener { launchProfile(profileName) }
        }
        val launchParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            addRule(RelativeLayout.ALIGN_PARENT_TOP)
            addRule(RelativeLayout.ALIGN_PARENT_END)
            setMargins(0, 20, 20, 0)
        }
        card.addView(btnLaunch, launchParams)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 14, 16, 14)
            background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, 36f, 36f, 36f, 36f)
                setColor(Color.parseColor("#EEEDE8"))
            }
        }

        val nameText = TextView(this).apply {
            text = profileName
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnMenu = TextView(this).apply {
            text = "⋮"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            setPadding(16, 4, 16, 4)
            setOnClickListener { showProfileOptions(profileName) }
        }

        footer.addView(nameText)
        footer.addView(btnMenu)

        val footerParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        ).apply { addRule(RelativeLayout.ALIGN_PARENT_BOTTOM) }
        card.addView(footer, footerParams)

        return card
    }
    private fun renderModsTab() {
        contentContainer.removeAllViews()

        val swipeRefresh = SwipeRefreshLayout(this).apply {
            setColorSchemeColors(Color.parseColor("#E8C547"), Color.parseColor("#1C1B1F"))
        }

        val scroll = ScrollView(this).apply { isFillViewport = true }
        val modsListLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 48)
        }

        scroll.addView(modsListLayout)
        swipeRefresh.addView(scroll)
        contentContainer.addView(swipeRefresh)

        fun fetchIndexFromGitHub() {
            swipeRefresh.isRefreshing = true
            modsListLayout.removeAllViews()

            val header = TextView(this).apply {
                text = "Index de Mods (.bbpaml) - Desliza para actualizar"
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                setPadding(0, 0, 0, 24)
            }
            modsListLayout.addView(header)

            Thread {
                try {
                    val apiUrl = URL("https://api.github.com/repos/$githubRepo/contents/index")
                    val conn = apiUrl.openConnection() as HttpURLConnection
                    conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
                    conn.setRequestProperty("User-Agent", "BBPlus-ModLoader")
                    conn.connectTimeout = 8000
                    conn.readTimeout = 8000

                    if (conn.responseCode == 200) {
                        val itemsArray = JSONArray(conn.inputStream.bufferedReader().readText())
                        val loadedMods = mutableListOf<JSONObject>()

                        for (i in 0 until itemsArray.length()) {
                            val item = itemsArray.getJSONObject(i)
                            if (item.getString("type") == "dir") {
                                val folderName = item.getString("name")
                                val rawBase = "https://raw.githubusercontent.com/$githubRepo/main/index/$folderName"
                                try {
                                    val modJsonText = URL("$rawBase/mod.json").readText()
                                    val modObj = JSONObject(modJsonText)
                                    val fileName = modObj.optString("file", "$folderName.bbpaml")
                                    if (!modObj.has("download_url")) {
                                        modObj.put("download_url", "$rawBase/$fileName")
                                    }
                                    loadedMods.add(modObj)
                                } catch (_: Exception) { }
                            }
                        }

                        runOnUiThread {
                            swipeRefresh.isRefreshing = false
                            if (loadedMods.isEmpty()) {
                                modsListLayout.addView(createInfoCard("No hay mods publicados todavía en index/<carpeta>/mod.json."))
                            } else {
                                loadedMods.forEach { mod ->
                                    modsListLayout.addView(createIndexModCard(mod))
                                }
                            }
                        }
                    } else {
                        runOnUiThread {
                            swipeRefresh.isRefreshing = false
                            modsListLayout.addView(createInfoCard("Carpeta /index no encontrada (HTTP ${conn.responseCode})."))
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        swipeRefresh.isRefreshing = false
                        modsListLayout.addView(createInfoCard("Error de conexión:\n${e.message}"))
                    }
                }
            }.start()
        }

        swipeRefresh.setOnRefreshListener { fetchIndexFromGitHub() }
        fetchIndexFromGitHub()
    }
    private fun createIndexModCard(mod: JSONObject): LinearLayout {
        val name = mod.optString("name", "Mod sin nombre")
        val author = mod.optString("author", "Desconocido")
        val version = mod.optString("version", "1.0")
        val desc = mod.optString("description", "")
        val fileName = mod.optString("file", "mod.bbpaml")
        val downloadUrl = mod.optString("download_url", "")

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 28)
            background = GradientDrawable().apply {
                cornerRadius = 32f
                setColor(Color.WHITE)
                setStroke(2, Color.parseColor("#E2DFD7"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 }

            val titleRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val titleView = TextView(this@MainActivity).apply {
                text = "$name  (v$version)"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val btnInstall = Button(this@MainActivity).apply {
                text = "Descargar"
                isAllCaps = false
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                background = GradientDrawable().apply {
                    cornerRadius = 24f
                    setColor(Color.parseColor("#E8C547"))
                }
                setOnClickListener {
                    if (downloadUrl.isNotEmpty()) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)))
                    } else {
                        Toast.makeText(this@MainActivity, "Archivo .bbpaml no encontrado", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            titleRow.addView(titleView)
            titleRow.addView(btnInstall)

            val authorView = TextView(this@MainActivity).apply {
                text = "Por $author  •  $fileName"
                textSize = 12f
                setTextColor(Color.parseColor("#777777"))
                setPadding(0, 4, 0, 12)
            }

            val descView = TextView(this@MainActivity).apply {
                text = desc
                textSize = 14f
                setTextColor(Color.parseColor("#333333"))
            }

            addView(titleRow)
            addView(authorView)
            addView(descView)
        }
    }

    private fun renderNewsTab() {
        contentContainer.removeAllViews()

        val swipeRefresh = SwipeRefreshLayout(this).apply {
            setColorSchemeColors(Color.parseColor("#E8C547"), Color.parseColor("#1C1B1F"))
        }

        val scroll = ScrollView(this).apply { isFillViewport = true }
        val newsListLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 48)
        }

        scroll.addView(newsListLayout)
        swipeRefresh.addView(scroll)
        contentContainer.addView(swipeRefresh)

        fun fetchNewsFromGitHub() {
            swipeRefresh.isRefreshing = true
            newsListLayout.removeAllViews()

            val header = TextView(this).apply {
                text = "Noticias (Desliza para actualizar)"
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                setPadding(0, 0, 0, 24)
            }
            newsListLayout.addView(header)

            Thread {
                try {
                    val apiUrl = URL("https://api.github.com/repos/$githubRepo/contents/news")
                    val conn = apiUrl.openConnection() as HttpURLConnection
                    conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
                    conn.setRequestProperty("User-Agent", "BBPlus-ModLoader")
                    conn.connectTimeout = 8000
                    conn.readTimeout = 8000

                    if (conn.responseCode == 200) {
                        val filesArray = JSONArray(conn.inputStream.bufferedReader().readText())
                        val newsItems = mutableListOf<Pair<String, String>>()

                        for (i in 0 until filesArray.length()) {
                            val item = filesArray.getJSONObject(i)
                            val fileName = item.getString("name")
                            if (fileName.endsWith(".txt")) {
                                val rawTitle = fileName.removeSuffix(".txt")
                                val content = URL(item.getString("download_url")).readText()
                                newsItems.add(Pair(rawTitle, content))
                            }
                        }

                        runOnUiThread {
                            swipeRefresh.isRefreshing = false
                            if (newsItems.isEmpty()) {
                                newsListLayout.addView(createInfoCard("No hay noticias publicadas en /news todavía."))
                            } else {
                                newsItems.reversed().forEach { (rawTitle, content) ->
                                    newsListLayout.addView(createNewsCard(rawTitle, content))
                                }
                            }
                        }
                    } else {
                        runOnUiThread {
                            swipeRefresh.isRefreshing = false
                            newsListLayout.addView(createInfoCard("Carpeta /news no encontrada (HTTP ${conn.responseCode})."))
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        swipeRefresh.isRefreshing = false
                        newsListLayout.addView(createInfoCard("Error al cargar noticias:\n${e.message}"))
                    }
                }
            }.start()
        }

        swipeRefresh.setOnRefreshListener { fetchNewsFromGitHub() }
        fetchNewsFromGitHub()
    }
    private fun createNewsCard(rawFileName: String, content: String): LinearLayout {
        val parts = rawFileName.split("-")
        val formattedHeader = if (parts.size >= 5) {
            "📅  ${parts[0]}/${parts[1]}/${parts[2]}  •  🕒 ${parts[3]}:${parts[4]}"
        } else if (parts.size == 4) {
            "📅  ${parts[0]}/${parts[1]}/${parts[2]}  •  🕒 ${parts[3]}:00"
        } else {
            "📅  $rawFileName"
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 28)
            background = GradientDrawable().apply {
                cornerRadius = 32f
                setColor(Color.WHITE)
                setStroke(2, Color.parseColor("#E2DFD7"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 }

            val dateView = TextView(this@MainActivity).apply {
                text = formattedHeader
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                setPadding(0, 0, 0, 12)
            }

            val bodyView = TextView(this@MainActivity).apply {
                text = content.trim()
                textSize = 14f
                setTextColor(Color.parseColor("#333333"))
            }

            addView(dateView)
            addView(bodyView)
        }
    }

    private fun createInfoCard(message: String): TextView {
        return TextView(this).apply {
            text = message
            textSize = 14f
            setTextColor(Color.parseColor("#444444"))
            setPadding(32, 32, 32, 32)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.WHITE)
            }
        }
    }

    private fun showCreateProfileDialog() {
        val input = EditText(this).apply { hint = "Nombre del perfil" }
        AlertDialog.Builder(this)
            .setTitle("Nuevo Perfil")
            .setView(input)
            .setPositiveButton("Crear") { _, _ ->
                val raw = input.text.toString().trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
                val name = if (raw.isNotEmpty()) raw else "Perfil_${System.currentTimeMillis() % 1000}"
                ensureProfileExists(name)
                renderHomeTab()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showProfileOptions(profileName: String) {
        val config = loadProfileConfig(profileName)
        val saveLocked = config.optBoolean("save_imported", false)
        val statusMsg = if (saveLocked) "Progreso propio (Bloqueado)" else "Sin partida importada"

        val options = arrayOf(
            "Editar perfil (Activar / Instalar mods)",
            "Estado: $statusMsg",
            "Eliminar perfil"
        )
        AlertDialog.Builder(this)
            .setTitle(profileName)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditProfileDialog(profileName)
                    2 -> {
                        if (profileName == "Default") {
                            Toast.makeText(this, "No se puede eliminar el perfil Default", Toast.LENGTH_SHORT).show()
                        } else {
                            File(profilesDir, profileName).deleteRecursively()
                            renderHomeTab()
                        }
                    }
                }
            }
            .show()
    }

    private fun showEditProfileDialog(profileName: String) {
        val modsDir = File(File(profilesDir, profileName), "mods")
        if (!modsDir.exists()) modsDir.mkdirs()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 24, 40, 16)
        }

        val btnImport = Button(this).apply {
            text = "+  Instalar mod (.bbpaml)"
            isAllCaps = false
            setOnClickListener {
                editingProfileName = profileName
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(intent, importModRequestCode)
            }
        }
        container.addView(btnImport)

        val modFiles = modsDir.listFiles()?.filter {
            it.isFile && (it.name.endsWith(".bbpaml") || it.name.endsWith(".bbpaml.disabled"))
        }?.sortedBy { it.name } ?: emptyList()

        if (modFiles.isEmpty()) {
            val emptyTxt = TextView(this).apply {
                text = "No hay mods instalados en este perfil."
                setPadding(0, 24, 0, 8)
            }
            container.addView(emptyTxt)
        } else {
            modFiles.forEach { file ->
                val isEnabled = file.name.endsWith(".bbpaml")
                val cleanName = file.name.removeSuffix(".disabled").removeSuffix(".bbpaml")

                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 16, 0, 16)
                }

                val switchMod = Switch(this).apply {
                    text = cleanName
                    isChecked = isEnabled
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnCheckedChangeListener { _, checked ->
                        val baseName = file.name.removeSuffix(".disabled")
                        val targetFile = File(modsDir, if (checked) baseName else "$baseName.disabled")
                        if (file.exists() && file != targetFile) {
                            file.renameTo(targetFile)
                        }
                    }
                }

                val btnDelete = TextView(this).apply {
                    text = "🗑️"
                    textSize = 18f
                    setPadding(24, 8, 8, 8)
                    setOnClickListener {
                        file.delete()
                        File(modsDir, "${cleanName}.bbpaml").delete()
                        File(modsDir, "${cleanName}.bbpaml.disabled").delete()
                        Toast.makeText(this@MainActivity, "Mod eliminado: $cleanName", Toast.LENGTH_SHORT).show()
                        showEditProfileDialog(profileName)
                    }
                }

                row.addView(switchMod)
                row.addView(btnDelete)
                container.addView(row)
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Mods de $profileName")
            .setView(ScrollView(this).apply { addView(container) })
            .setPositiveButton("Listo", null)
            .show()
    }
    private fun launchProfile(profileName: String) {
        if (!isTargetAppInstalled(targetPackage)) {
            showMissingGameDialog()
            return
        }

        val config = loadProfileConfig(profileName)
        val promptShown = config.optBoolean("save_prompt_shown", false)

        if (!promptShown) {
            AlertDialog.Builder(this)
                .setTitle("Importar progreso guardado")
                .setMessage(
                    "Se detectó la ruta de datos de Baldi's Basics Plus (/Android/data/bbp.android.port/files).\n\n" +
                    "¿Deseas permitir cargar tu progreso guardado en el perfil \"$profileName\"?\n\n" +
                    "⚠️ Aviso: Esta ventana solo aparecerá una única vez para este perfil."
                )
                .setCancelable(false)
                .setPositiveButton("Permitir") { _, _ ->
                    pendingProfileForSave = profileName
                    openSafForBaldiFiles()
                }
                .setNegativeButton("Rechazar") { _, _ ->
                    config.put("save_prompt_shown", true)
                    config.put("save_imported", false)
                    saveProfileConfig(profileName, config)
                    Toast.makeText(
                        this,
                        "Permiso rechazado. El perfil iniciará con partida nueva.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                .show()
        } else {
            val hasSave = config.optBoolean("save_imported", false)
            val msg = if (hasSave) {
                "Iniciando $profileName con su progreso guardado..."
            } else {
                "Iniciando $profileName (sin progreso importado)..."
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSafForBaldiFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            val initialUri = Uri.parse(
                "content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fdata%2Fbbp.android.port%2Ffiles"
            )
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivityForResult(intent, safRequestCode)
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo abrir el selector: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == safRequestCode) {
            val profileName = pendingProfileForSave ?: return
            val config = loadProfileConfig(profileName)

            if (resultCode == RESULT_OK && data?.data != null) {
                val pickedDir = DocumentFile.fromTreeUri(this, data.data!!)
                val destSavesDir = File(File(profilesDir, profileName), "saves")
                if (!destSavesDir.exists()) destSavesDir.mkdirs()

                var copiedFiles = 0
                pickedDir?.listFiles()?.forEach { docFile ->
                    if (docFile.isFile && docFile.name != null) {
                        val outFile = File(destSavesDir, docFile.name!!)
                        contentResolver.openInputStream(docFile.uri)?.use { input ->
                            outFile.outputStream().use { output ->
                                input.copyTo(output)
                                copiedFiles++
                            }
                        }
                    }
                }

                config.put("save_prompt_shown", true)
                config.put("save_imported", copiedFiles > 0)
                saveProfileConfig(profileName, config)

                val feedback = if (copiedFiles > 0) {
                    "Progreso importado ($copiedFiles archivos) y bloqueado para $profileName."
                } else {
                    "No se encontraron archivos de guardado en la carpeta."
                }
                Toast.makeText(this, feedback, Toast.LENGTH_LONG).show()
            } else {
                config.put("save_prompt_shown", true)
                config.put("save_imported", false)
                saveProfileConfig(profileName, config)
                Toast.makeText(this, "Importación cancelada para $profileName.", Toast.LENGTH_SHORT).show()
            }
            pendingProfileForSave = null
        }

        if (requestCode == importModRequestCode && resultCode == RESULT_OK && data?.data != null) {
            val profileName = editingProfileName ?: return
            val uri = data.data!!
            val docFile = DocumentFile.fromSingleUri(this, uri)
            val fileName = docFile?.name ?: "mod_${System.currentTimeMillis()}.bbpaml"

            if (!fileName.endsWith(".bbpaml")) {
                Toast.makeText(this, "Selecciona un archivo válido con extensión .bbpaml", Toast.LENGTH_LONG).show()
                return
            }

            val destFile = File(File(File(profilesDir, profileName), "mods"), fileName)
            contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            Toast.makeText(this, "Mod instalado en $profileName: $fileName", Toast.LENGTH_SHORT).show()
            showEditProfileDialog(profileName)
        }
    }

    private fun showMissingGameDialog() {
        missingDialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.error_title))
            .setMessage(getString(R.string.error_missing_game))
            .setCancelable(false)
            .setPositiveButton(getString(R.string.btn_go)) { _, _ ->
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portUrl)))
            }
            .setNegativeButton(getString(R.string.btn_close), null)
            .show()
    }

    private fun isTargetAppInstalled(pkg: String): Boolean {
        return try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun ensureProfileExists(name: String) {
        val dir = File(profilesDir, name)
        if (!dir.exists()) {
            dir.mkdirs()
            File(dir, "mods").mkdirs()
            File(dir, "saves").mkdirs()
            val initialConfig = JSONObject().apply {
                put("profile_name", name)
                put("save_imported", false)
                put("save_prompt_shown", false)
            }
            File(dir, "profile.json").writeText(initialConfig.toString(2))
        }
    }

    private fun loadProfileConfig(name: String): JSONObject {
        val file = File(File(profilesDir, name), "profile.json")
        return if (file.exists()) JSONObject(file.readText()) else JSONObject()
    }

    private fun saveProfileConfig(name: String, json: JSONObject) {
        val file = File(File(profilesDir, name), "profile.json")
        file.writeText(json.toString(2))
    }
}
    private fun launchProfile(profileName: String) {
        if (!isTargetAppInstalled(targetPackage)) {
            showMissingGameDialog()
            return
        }

        val config = loadProfileConfig(profileName)
        val promptShown = config.optBoolean("save_prompt_shown", false)

        if (!promptShown) {
            AlertDialog.Builder(this)
                .setTitle("Importar progreso guardado")
                .setMessage(
                    "Se detectó la ruta de datos de Baldi's Basics Plus (/Android/data/bbp.android.port/files).\n\n" +
                    "¿Deseas permitir cargar tu progreso guardado en el perfil \"$profileName\"?\n\n" +
                    "⚠️ Aviso: Esta ventana solo aparecerá una única vez para este perfil."
                )
                .setCancelable(false)
                .setPositiveButton("Permitir") { _, _ ->
                    pendingProfileForSave = profileName
                    openSafForBaldiFiles()
                }
                .setNegativeButton("Rechazar") { _, _ ->
                    config.put("save_prompt_shown", true)
                    config.put("save_imported", false)
                    saveProfileConfig(profileName, config)
                    Toast.makeText(
                        this,
                        "Permiso rechazado. El perfil iniciará con partida nueva.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                .show()
        } else {
            val hasSave = config.optBoolean("save_imported", false)
            val msg = if (hasSave) {
                "Iniciando $profileName con su progreso guardado..."
            } else {
                "Iniciando $profileName (sin progreso importado)..."
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSafForBaldiFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            val initialUri = Uri.parse(
                "content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fdata%2Fbbp.android.port%2Ffiles"
            )
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivityForResult(intent, safRequestCode)
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo abrir el selector: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == safRequestCode) {
            val profileName = pendingProfileForSave ?: return
            val config = loadProfileConfig(profileName)

            if (resultCode == RESULT_OK && data?.data != null) {
                val pickedDir = DocumentFile.fromTreeUri(this, data.data!!)
                val destSavesDir = File(File(profilesDir, profileName), "saves")
                if (!destSavesDir.exists()) destSavesDir.mkdirs()

                var copiedFiles = 0
                pickedDir?.listFiles()?.forEach { docFile ->
                    if (docFile.isFile && docFile.name != null) {
                        val outFile = File(destSavesDir, docFile.name!!)
                        contentResolver.openInputStream(docFile.uri)?.use { input ->
                            outFile.outputStream().use { output ->
                                input.copyTo(output)
                                copiedFiles++
                            }
                        }
                    }
                }

                config.put("save_prompt_shown", true)
                config.put("save_imported", copiedFiles > 0)
                saveProfileConfig(profileName, config)

                val feedback = if (copiedFiles > 0) {
                    "Progreso importado ($copiedFiles archivos) y bloqueado para $profileName."
                } else {
                    "No se encontraron archivos de guardado en la carpeta."
                }
                Toast.makeText(this, feedback, Toast.LENGTH_LONG).show()
            } else {
                config.put("save_prompt_shown", true)
                config.put("save_imported", false)
                saveProfileConfig(profileName, config)
                Toast.makeText(this, "Importación cancelada para $profileName.", Toast.LENGTH_SHORT).show()
            }
            pendingProfileForSave = null
        }

        if (requestCode == importModRequestCode && resultCode == RESULT_OK && data?.data != null) {
            val profileName = editingProfileName ?: return
            val uri = data.data!!
            val docFile = DocumentFile.fromSingleUri(this, uri)
            val fileName = docFile?.name ?: "mod_${System.currentTimeMillis()}.bbpaml"

            if (!fileName.endsWith(".bbpaml")) {
                Toast.makeText(this, "Selecciona un archivo válido con extensión .bbpaml", Toast.LENGTH_LONG).show()
                return
            }

            val destFile = File(File(File(profilesDir, profileName), "mods"), fileName)
            contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            Toast.makeText(this, "Mod instalado en $profileName: $fileName", Toast.LENGTH_SHORT).show()
            showEditProfileDialog(profileName)
        }
    }

    private fun showMissingGameDialog() {
        missingDialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.error_title))
            .setMessage(getString(R.string.error_missing_game))
            .setCancelable(false)
            .setPositiveButton(getString(R.string.btn_go)) { _, _ ->
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portUrl)))
            }
            .setNegativeButton(getString(R.string.btn_close), null)
            .show()
    }

    private fun isTargetAppInstalled(pkg: String): Boolean {
        return try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun ensureProfileExists(name: String) {
        val dir = File(profilesDir, name)
        if (!dir.exists()) {
            dir.mkdirs()
            File(dir, "mods").mkdirs()
            File(dir, "saves").mkdirs()
            val initialConfig = JSONObject().apply {
                put("profile_name", name)
                put("save_imported", false)
                put("save_prompt_shown", false)
            }
            File(dir, "profile.json").writeText(initialConfig.toString(2))
        }
    }

    private fun loadProfileConfig(name: String): JSONObject {
        val file = File(File(profilesDir, name), "profile.json")
        return if (file.exists()) JSONObject(file.readText()) else JSONObject()
    }

    private fun saveProfileConfig(name: String, json: JSONObject) {
        val file = File(File(profilesDir, name), "profile.json")
        file.writeText(json.toString(2))
    }
}
