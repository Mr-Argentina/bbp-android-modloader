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
import org.json.JSONObject
import java.io.File

class MainActivity : Activity() {

    private val targetPackage = "bbp.android.port"
    private val portUrl = "https://itch.io"
    private lateinit var profilesDir: File

    private lateinit var contentContainer: FrameLayout
    private lateinit var navHome: LinearLayout
    private lateinit var navMods: LinearLayout
    private lateinit var navNews: LinearLayout
    private var currentTab = 0
    private var missingDialog: AlertDialog? = null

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

        navHome = createNavItem("★", "Hogar", 0)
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
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }
        val title = TextView(this).apply {
            text = "Gestor de Mods & Index"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
        }
        val desc = TextView(this).apply {
            text = "Próximamente en Fase 2: Aquí podrás activar, desactivar e instalar mods desde el Index de GitHub."
            textSize = 14f
            setTextColor(Color.parseColor("#555555"))
            setPadding(0, 16, 0, 0)
        }
        layout.addView(title)
        layout.addView(desc)
        contentContainer.addView(layout)
    }

    private fun renderNewsTab() {
        contentContainer.removeAllViews()
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }
        val title = TextView(this).apply {
            text = "Noticias y Comunidad"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
        }
        val desc = TextView(this).apply {
            text = "BB+ ModLoader v0.1.0-alpha\n• Interfaz estilo Starlight integrada.\n• Detección de bbp.android.port y perfiles independientes activos."
            textSize = 14f
            setTextColor(Color.parseColor("#555555"))
            setPadding(0, 16, 0, 0)
        }
        layout.addView(title)
        layout.addView(desc)
        contentContainer.addView(layout)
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
        val statusMsg = if (saveLocked) "Progreso propio con mods (Bloqueado)" else "Listo para importar partida original"

        val options = arrayOf("Estado: $statusMsg", "Eliminar perfil")
        AlertDialog.Builder(this)
            .setTitle(profileName)
            .setItems(options) { _, which ->
                if (which == 1) {
                    if (profileName == "Default") {
                        Toast.makeText(this, "No se puede eliminar el perfil Default", Toast.LENGTH_SHORT).show()
                    } else {
                        File(profilesDir, profileName).deleteRecursively()
                        renderHomeTab()
                    }
                }
            }
            .show()
    }

    private fun launchProfile(profileName: String) {
        if (!isTargetAppInstalled(targetPackage)) {
            showMissingGameDialog()
            return
        }
        val config = loadProfileConfig(profileName)
        if (!config.optBoolean("save_imported", false)) {
            config.put("save_imported", true)
            saveProfileConfig(profileName, config)
            Toast.makeText(this, "[$profileName] Guardado original importado y bloqueado", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "Iniciando $profileName con su progreso guardado", Toast.LENGTH_SHORT).show()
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
