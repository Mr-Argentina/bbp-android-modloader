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
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    val targetPackage = "bbp.android.port"
    val portUrl = "https://chenqingmua." + "itch" + ".io/0147"
    val githubRepo = "Mr-Argentina/bbp-android-modloader"

    lateinit var profilesDir: File
    private lateinit var contentContainer: FrameLayout
    private lateinit var navHome: LinearLayout
    private lateinit var navMods: LinearLayout
    private lateinit var navNews: LinearLayout
    private var currentTab = 0
    private var missingDialog: AlertDialog? = null

    val safRequestCode = 1001
    val importModRequestCode = 1002
    var pendingProfileForSave: String? = null
    var editingProfileName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        profilesDir = File(filesDir, "profiles")
        if (!profilesDir.exists()) profilesDir.mkdirs()
        val prefs = getSharedPreferences("bbp_launcher_prefs", MODE_PRIVATE)
        if (!prefs.getBoolean("default_created", false)) {
            ensureProfileExists("Default")
            prefs.edit().putBoolean("default_created", true).apply()
        }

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

        val btnSettings = TextView(this).apply {
            text = "⚙️"
            textSize = 22f
            setPadding(20, 8, 8, 8)
            setOnClickListener { showLauncherSettingsDialog() }
        }

        topBar.addView(appIcon)
        topBar.addView(appTitle)
        topBar.addView(btnSettings)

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

    fun renderHomeTab() {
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
            modsListLayout.addView(TextView(this).apply {
                text = "Index de Mods (.bbpaml) - Desliza para actualizar"
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                setPadding(0, 0, 0, 24)
            })

            Thread {
                try {
                    val apiUrl = URL("https://api." + "github" + ".com/repos/$githubRepo/contents/index")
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
                                val rawBase = "https://raw." + "githubusercontent" + ".com/$githubRepo/main/index/$folderName"
                                try {
                                    val modObj = JSONObject(URL("$rawBase/mod.json").readText())
                                    val fileName = modObj.optString("file", "$folderName.bbpaml")
                                    if (!modObj.has("download_url")) {
                                        modObj.put("download_url", "$rawBase/$fileName")
                                    }
                                    modObj.put("raw_base_url", rawBase)
                                    loadedMods.add(modObj)
                                } catch (_: Exception) { }
                            }
                        }

                        runOnUiThread {
                            swipeRefresh.isRefreshing = false
                            if (loadedMods.isEmpty()) {
                                modsListLayout.addView(createInfoCard("No hay mods publicados todavía en index/<carpeta>/mod.json."))
                            } else {
                                loadedMods.forEach { mod -> modsListLayout.addView(createIndexModCard(mod)) }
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
            newsListLayout.addView(TextView(this).apply {
                text = "Noticias (Desliza para actualizar)"
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                setPadding(0, 0, 0, 24)
            })

            Thread {
                try {
                    val apiUrl = URL("https://api." + "github" + ".com/repos/$githubRepo/contents/news")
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

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        handleActivityResult(requestCode, resultCode, data)
    }

    fun showMissingGameDialog() {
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

    fun isTargetAppInstalled(pkg: String): Boolean {
        return try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
}
