package com.mrargentina.bbpmodload

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL

class ModDetailsActivity : Activity() {

    private lateinit var modJson: JSONObject
    private lateinit var rawBaseUrl: String
    private lateinit var profilesDir: File
    private lateinit var tabContentContainer: LinearLayout
    private lateinit var tabInfoBtn: TextView
    private lateinit var tabVersionsBtn: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        profilesDir = File(filesDir, "profiles")
        val jsonStr = intent.getStringExtra("mod_json") ?: "{}"
        rawBaseUrl = intent.getStringExtra("raw_base_url") ?: ""
        modJson = JSONObject(jsonStr)

        val name = modJson.optString("name", "Mod")
        val author = modJson.optString("author", "Unknown")
        val version = modJson.optString("version", "1.0.0")
        val desc = modJson.optString("description", "")
        val fileName = modJson.optString("file", "mod.bbpaml")
        val downloadUrl = modJson.optString("download_url", "$rawBaseUrl/$fileName")

        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F7F6F2"))
        }

        // Barra superior con flecha atrás
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(32, 36, 32, 24)
            setBackgroundColor(Color.WHITE)
        }
        val btnBack = TextView(this).apply {
            text = "←"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            setPadding(16, 8, 32, 8)
            setOnClickListener { finish() }
        }
        val barTitle = TextView(this).apply {
            text = "Detalles del Mod"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
        }
        topBar.addView(btnBack)
        topBar.addView(barTitle)
        mainLayout.addView(topBar)

        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 48)
        }

        // Cabecera del Mod (Ícono + Autor + Título)
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 28)
        }

        val iconView = ImageView(this).apply {
            setImageResource(R.drawable.default_icon)
            layoutParams = LinearLayout.LayoutParams(170, 170).apply { rightMargin = 28 }
        }
        // Intentar cargar icon.png remoto si existe
        Thread {
            try {
                val iconName = modJson.optString("icon", "icon.png")
                val bmp = BitmapFactory.decodeStream(URL("$rawBaseUrl/$iconName").openStream())
                if (bmp != null) runOnUiThread { iconView.setImageBitmap(bmp) }
            } catch (_: Exception) { }
        }.start()

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = author
            textSize = 13f
            setTextColor(Color.parseColor("#666666"))
        })
        titleCol.addView(TextView(this).apply {
            text = name
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
        })
        titleCol.addView(TextView(this).apply {
            text = desc
            textSize = 13f
            maxLines = 2
            setTextColor(Color.parseColor("#444444"))
            setPadding(0, 4, 0, 0)
        })

        headerRow.addView(iconView)
        headerRow.addView(titleCol)
        body.addView(headerRow)

        // Botón dorado grande "+ Instalar en el perfil (versión)"
        val btnInstallMain = Button(this).apply {
            text = "+   Instalar en el perfil ($version)"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            setPadding(32, 28, 32, 28)
            background = GradientDrawable().apply {
                cornerRadius = 32f
                setColor(Color.parseColor("#E8C547"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 28 }
            setOnClickListener { installModToProfile(name, fileName, downloadUrl) }
        }
        body.addView(btnInstallMain)
        // Selector de pestañas: Información (ⓘ) e Historial de versiones (📥)
        val tabsBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.WHITE)
                setStroke(2, Color.parseColor("#E2DFD7"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 24 }
        }

        tabInfoBtn = TextView(this).apply {
            text = "ⓘ  Información"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(16, 24, 16, 24)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { switchDetailsTab(0) }
        }

        tabVersionsBtn = TextView(this).apply {
            text = "📥  Versiones"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(16, 24, 16, 24)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { switchDetailsTab(1) }
        }

        tabsBar.addView(tabInfoBtn)
        tabsBar.addView(tabVersionsBtn)
        body.addView(tabsBar)

        tabContentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        body.addView(tabContentContainer)

        scroll.addView(body)
        mainLayout.addView(scroll)
        setContentView(mainLayout)

        switchDetailsTab(0)
    }

    private fun switchDetailsTab(tabIndex: Int) {
        if (tabIndex == 0) {
            tabInfoBtn.typeface = Typeface.DEFAULT_BOLD
            tabInfoBtn.setTextColor(Color.parseColor("#B8961E"))
            tabVersionsBtn.typeface = Typeface.DEFAULT
            tabVersionsBtn.setTextColor(Color.parseColor("#666666"))
            renderInfoSection()
        } else {
            tabVersionsBtn.typeface = Typeface.DEFAULT_BOLD
            tabVersionsBtn.setTextColor(Color.parseColor("#B8961E"))
            tabInfoBtn.typeface = Typeface.DEFAULT
            tabInfoBtn.setTextColor(Color.parseColor("#666666"))
            renderVersionsSection()
        }
    }

    private fun renderInfoSection() {
        tabContentContainer.removeAllViews()

        val sourceUrl = modJson.optString("source_code", "")
        val websiteUrl = modJson.optString("website", "")

        // Fila de botones: Código Fuente y Sitio Web
        if (sourceUrl.isNotEmpty() || websiteUrl.isNotEmpty()) {
            val linksRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 24 }
            }

            if (sourceUrl.isNotEmpty()) {
                linksRow.addView(createLinkChip("<>  Código Fuente", sourceUrl))
            }
            if (websiteUrl.isNotEmpty()) {
                linksRow.addView(createLinkChip("🌐  Sitio Web", websiteUrl))
            }
            tabContentContainer.addView(linksRow)
        }

        // Tarjeta de descripción completa
        val descCard = TextView(this).apply {
            text = modJson.optString("description", "Sin descripción.")
            textSize = 14f
            setTextColor(Color.parseColor("#222222"))
            setPadding(32, 28, 32, 28)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.WHITE)
                setStroke(2, Color.parseColor("#E2DFD7"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 24 }
        }
        tabContentContainer.addView(descCard)

        // Tarjeta de metadatos (Última versión, ID de Mod, Creado)
        val metaCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.WHITE)
                setStroke(2, Color.parseColor("#E2DFD7"))
            }
        }

        metaCard.addView(createMetaRow("Última versión", modJson.optString("version", "1.0.0")))
        metaCard.addView(createMetaRow("ID de Mod", modJson.optString("id", "unknown")))
        metaCard.addView(createMetaRow("Creado", modJson.optString("created_at", "Reciente")))

        tabContentContainer.addView(metaCard)
    }
    private fun renderVersionsSection() {
        tabContentContainer.removeAllViews()
        val versionsArray = modJson.optJSONArray("versions") ?: JSONArray()

        if (versionsArray.length() == 0) {
            // Si no hay array de versiones, mostrar la versión actual como única entrada
            val single = JSONObject().apply {
                put("version", modJson.optString("version", "1.0.0"))
                put("date", modJson.optString("created_at", "Actual"))
                put("file", modJson.optString("file", "mod.bbpaml"))
                put("changelog", "Versión actual disponible.")
            }
            tabContentContainer.addView(createVersionCard(single))
        } else {
            for (i in 0 until versionsArray.length()) {
                tabContentContainer.addView(createVersionCard(versionsArray.getJSONObject(i)))
            }
        }
    }

    private fun createVersionCard(verObj: JSONObject): LinearLayout {
        val ver = verObj.optString("version", "1.0.0")
        val date = verObj.optString("date", "")
        val fileName = verObj.optString("file", modJson.optString("file", "mod.bbpaml"))
        val changelog = verObj.optString("changelog", "")
        val dlUrl = verObj.optString("download_url", "$rawBaseUrl/$fileName")

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.WHITE)
                setStroke(2, Color.parseColor("#E2DFD7"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }

            val top = LinearLayout(this@ModDetailsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            top.addView(TextView(this@ModDetailsActivity).apply {
                text = "v$ver   ($date)"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            top.addView(Button(this@ModDetailsActivity).apply {
                text = "Instalar"
                isAllCaps = false
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
                background = GradientDrawable().apply {
                    cornerRadius = 20f
                    setColor(Color.parseColor("#E8C547"))
                }
                setOnClickListener {
                    installModToProfile(modJson.optString("name", "Mod"), fileName, dlUrl)
                }
            })

            addView(top)
            if (changelog.isNotEmpty()) {
                addView(TextView(this@ModDetailsActivity).apply {
                    text = changelog
                    textSize = 13f
                    setTextColor(Color.parseColor("#555555"))
                    setPadding(0, 12, 0, 0)
                })
            }
        }
    }

    private fun createLinkChip(label: String, url: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            setPadding(32, 16, 32, 16)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.parseColor("#F2E5B5"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(12, 0, 12, 0) }
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    private fun createMetaRow(label: String, value: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 10, 0, 10)
            addView(TextView(this@ModDetailsActivity).apply {
                text = label
                textSize = 14f
                setTextColor(Color.parseColor("#666666"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(TextView(this@ModDetailsActivity).apply {
                text = value
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1C1B1F"))
            })
        }
    }

    private fun installModToProfile(modName: String, fileName: String, downloadUrl: String) {
        val profiles = profilesDir.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted()?.toTypedArray() ?: arrayOf("Default")
        AlertDialog.Builder(this)
            .setTitle("Instalar $modName en:")
            .setItems(profiles) { _, which ->
                val chosenProfile = profiles[which]
                Toast.makeText(this, "Descargando $fileName...", Toast.LENGTH_SHORT).show()
                Thread {
                    try {
                        val destDir = File(File(profilesDir, chosenProfile), "mods")
                        if (!destDir.exists()) destDir.mkdirs()
                        val destFile = File(destDir, fileName)
                        URL(downloadUrl).openStream().use { input ->
                            destFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        runOnUiThread {
                            Toast.makeText(this, "Instalado en $chosenProfile!", Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            Toast.makeText(this, "Error al descargar: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }.start()
            }
            .show()
    }
}
