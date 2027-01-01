package com.mrargentina.bbpmodload

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.DocumentsContract
import android.view.Gravity
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.File
import java.net.URL

fun MainActivity.createProfileCard(profileName: String): RelativeLayout {
    val card = RelativeLayout(this).apply {
        background = GradientDrawable().apply {
            cornerRadius = 36f
            setColor(Color.WHITE)
            setStroke(2, Color.parseColor("#E2DFD7"))
        }
        elevation = 6f
    }

    val img = ImageView(this).apply {
        setImageResource(R.drawable.default_icon)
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

fun MainActivity.createIndexModCard(mod: JSONObject): LinearLayout {
    val name = mod.optString("name", "Mod sin nombre")
    val author = mod.optString("author", "Desconocido")
    val version = mod.optString("version", "1.0")
    val desc = mod.optString("description", "")
    val rawBaseUrl = mod.optString("raw_base_url", "")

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

        val titleRow = LinearLayout(this@createIndexModCard).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleView = TextView(this@createIndexModCard).apply {
            text = "$name  (v$version)"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnDetails = Button(this@createIndexModCard).apply {
            text = "Detalles"
            isAllCaps = false
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(Color.parseColor("#E8C547"))
            }
            setOnClickListener {
                val intent = Intent(this@createIndexModCard, ModDetailsActivity::class.java).apply {
                    putExtra("mod_json", mod.toString())
                    putExtra("raw_base_url", rawBaseUrl)
                }
                startActivity(intent)
            }
        }

        titleRow.addView(titleView)
        titleRow.addView(btnDetails)

        val authorView = TextView(this@createIndexModCard).apply {
            text = "Por $author"
            textSize = 12f
            setTextColor(Color.parseColor("#777777"))
            setPadding(0, 4, 0, 12)
        }

        val descView = TextView(this@createIndexModCard).apply {
            text = desc
            textSize = 14f
            maxLines = 2
            setTextColor(Color.parseColor("#333333"))
        }

        addView(titleRow)
        addView(authorView)
        addView(descView)
    }
}
fun MainActivity.createNewsCard(rawFileName: String, content: String): LinearLayout {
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

        addView(TextView(this@createNewsCard).apply {
            text = formattedHeader
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            setPadding(0, 0, 0, 12)
        })

        addView(TextView(this@createNewsCard).apply {
            text = content.trim()
            textSize = 14f
            setTextColor(Color.parseColor("#333333"))
        })
    }
}

fun MainActivity.createInfoCard(message: String): TextView {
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

fun MainActivity.showCreateProfileDialog() {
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

fun MainActivity.showProfileOptions(profileName: String) {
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
                    File(profilesDir, profileName).deleteRecursively()
                    renderHomeTab()
                }
            }
        }
        .show()
}

fun MainActivity.showEditProfileDialog(profileName: String) {
    val modsDir = File(File(profilesDir, profileName), "mods")
    if (!modsDir.exists()) modsDir.mkdirs()

    val container = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(40, 24, 40, 16)
    }

    // Botón para cambiar el nombre del perfil
    container.addView(Button(this).apply {
        text = "✏️  Cambiar nombre del perfil"
        isAllCaps = false
        setOnClickListener {
            val input = EditText(this@showEditProfileDialog).apply {
                setText(profileName)
                hint = "Nuevo nombre"
            }
            AlertDialog.Builder(this@showEditProfileDialog)
                .setTitle("Renombrar perfil")
                .setView(input)
                .setPositiveButton("Guardar") { _, _ ->
                    val raw = input.text.toString().trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
                    if (raw.isEmpty()) {
                        Toast.makeText(this@showEditProfileDialog, "Nombre no válido", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                    if (raw == profileName) return@setPositiveButton

                    val oldDir = File(profilesDir, profileName)
                    val newDir = File(profilesDir, raw)
                    if (newDir.exists()) {
                        Toast.makeText(this@showEditProfileDialog, "Ya existe un perfil con ese nombre", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }

                    if (oldDir.renameTo(newDir)) {
                        val cfg = loadProfileConfig(raw)
                        cfg.put("profile_name", raw)
                        saveProfileConfig(raw, cfg)
                        renderHomeTab()
                        Toast.makeText(this@showEditProfileDialog, "Perfil renombrado a $raw", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this@showEditProfileDialog, "No se pudo renombrar la carpeta", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    })

    // Botón para instalar mod .bbpaml
    container.addView(Button(this).apply {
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
    })

    val modFiles = modsDir.listFiles()?.filter {
        it.isFile && (it.name.endsWith(".bbpaml") || it.name.endsWith(".bbpaml.disabled"))
    }?.sortedBy { it.name } ?: emptyList()

    if (modFiles.isEmpty()) {
        container.addView(TextView(this).apply {
            text = "No hay mods instalados en este perfil."
            setPadding(0, 24, 0, 8)
        })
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
                    if (file.exists() && file != targetFile) file.renameTo(targetFile)
                }
            }

            val btnDelete = TextView(this).apply {
                text = "🗑️"
                textSize = 18f
                setPadding(24, 8, 8, 8)
                setOnClickListener {
                    File(modsDir, "${cleanName}.bbpaml").delete()
                    File(modsDir, "${cleanName}.bbpaml.disabled").delete()
                    Toast.makeText(this@showEditProfileDialog, "Mod eliminado: $cleanName", Toast.LENGTH_SHORT).show()
                    showEditProfileDialog(profileName)
                }
            }

            row.addView(switchMod)
            row.addView(btnDelete)
            container.addView(row)
        }
    }

    AlertDialog.Builder(this)
        .setTitle("Editar $profileName")
        .setView(ScrollView(this).apply { addView(container) })
        .setPositiveButton("Listo", null)
        .show()
}
fun MainActivity.launchProfile(profileName: String) {
    if (!isTargetAppInstalled(targetPackage)) {
        showMissingGameDialog()
        return
    }

    val config = loadProfileConfig(profileName)
    if (!config.optBoolean("save_prompt_shown", false)) {
        val zarchiverUrl = "https://play." + "google" + ".com/store/apps/details?id=ru.zdevs.zarchiver"
        val shizukuUrl = "https://" + "github" + ".com/RikkaApps/Shizuku/releases"

        val fullText = "¿Deseas importar tu progreso guardado al perfil \"$profileName\"?\n\n" +
            "Por seguridad de Android, usa ZArchiver y copia los archivos de Android/data/bbp.android.port/files a una carpeta en Download para cargarlos correctamente, si no puedes acceder a data usa Shizuku.\n\n" +
            "⚠️ Aviso: Esta ventana solo aparecerá una única vez para este perfil."

        val spannable = android.text.SpannableString(fullText)

        // Enlace clicable en "ZArchiver"
        val zStart = fullText.indexOf("ZArchiver")
        if (zStart >= 0) {
            spannable.setSpan(
                object : android.text.style.ClickableSpan() {
                    override fun onClick(widget: android.view.View) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(zarchiverUrl)))
                    }
                },
                zStart,
                zStart + "ZArchiver".length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        // Enlace clicable en "Shizuku"
        val sStart = fullText.indexOf("Shizuku")
        if (sStart >= 0) {
            spannable.setSpan(
                object : android.text.style.ClickableSpan() {
                    override fun onClick(widget: android.view.View) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(shizukuUrl)))
                    }
                },
                sStart,
                sStart + "Shizuku".length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        val msgView = TextView(this).apply {
            text = spannable
            textSize = 15f
            setPadding(56, 36, 56, 16)
            movementMethod = android.text.method.LinkMovementMethod.getInstance()
        }

        AlertDialog.Builder(this)
            .setTitle("Importar progreso guardado")
            .setView(msgView)
            .setCancelable(false)
            .setPositiveButton("Seleccionar archivos") { _, _ ->
                pendingProfileForSave = profileName
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                try {
                    startActivityForResult(intent, safRequestCode)
                } catch (e: Exception) {
                    Toast.makeText(this, "No se pudo abrir el selector: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Iniciar partida nueva") { _, _ ->
                config.put("save_prompt_shown", true)
                config.put("save_imported", false)
                saveProfileConfig(profileName, config)
                val intent = Intent(this, GameActivity::class.java).apply {
                    putExtra("profile_name", profileName)
                }
                startActivity(intent)
            }
            .show()
    } else {
        val intent = Intent(this, GameActivity::class.java).apply {
            putExtra("profile_name", profileName)
        }
        startActivity(intent)
    }
}

fun MainActivity.handleActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    if (requestCode == safRequestCode) {
        val profileName = pendingProfileForSave ?: return
        val config = loadProfileConfig(profileName)
        val destSavesDir = File(File(profilesDir, profileName), "saves")
        if (!destSavesDir.exists()) destSavesDir.mkdirs()

        var copiedFiles = 0

        if (resultCode == Activity.RESULT_OK && data != null) {
            val clipData = data.clipData
            if (clipData != null) {
                for (i in 0 until clipData.itemCount) {
                    val uri = clipData.getItemAt(i).uri
                    val docFile = DocumentFile.fromSingleUri(this, uri)
                    val name = docFile?.name ?: continue
                    contentResolver.openInputStream(uri)?.use { input ->
                        File(destSavesDir, name).outputStream().use { output ->
                            input.copyTo(output)
                            copiedFiles++
                        }
                    }
                }
            } else if (data.data != null) {
                val uri = data.data!!
                val docFile = DocumentFile.fromSingleUri(this, uri)
                val name = docFile?.name ?: "save_data"
                contentResolver.openInputStream(uri)?.use { input ->
                    File(destSavesDir, name).outputStream().use { output ->
                        input.copyTo(output)
                        copiedFiles++
                    }
                }
            }
        }

        config.put("save_prompt_shown", true)
        config.put("save_imported", copiedFiles > 0)
        saveProfileConfig(profileName, config)

        val msg = if (copiedFiles > 0) {
            "Progreso importado ($copiedFiles archivos) y bloqueado para $profileName."
        } else {
            "Iniciando $profileName con partida nueva."
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        pendingProfileForSave = null

        val gameIntent = Intent(this, GameActivity::class.java).apply {
            putExtra("profile_name", profileName)
        }
        startActivity(gameIntent)
    }

    if (requestCode == importModRequestCode && resultCode == Activity.RESULT_OK && data?.data != null) {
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
            destFile.outputStream().use { output -> input.copyTo(output) }
        }
        Toast.makeText(this, "Mod instalado en $profileName: $fileName", Toast.LENGTH_SHORT).show()
        showEditProfileDialog(profileName)
    }
}

fun MainActivity.ensureProfileExists(name: String) {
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

fun MainActivity.loadProfileConfig(name: String): JSONObject {
    val file = File(File(profilesDir, name), "profile.json")
    return if (file.exists()) JSONObject(file.readText()) else JSONObject()
}

fun MainActivity.saveProfileConfig(name: String, json: JSONObject) {
    val file = File(File(profilesDir, name), "profile.json")
    file.writeText(json.toString(2))
}
fun MainActivity.showLauncherSettingsDialog() {
    val prefs = getSharedPreferences("bbp_launcher_prefs", android.content.Context.MODE_PRIVATE)
    val currentState = prefs.getBoolean("show_ingame_log_btn", true)

    val container = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(48, 32, 48, 24)
    }

    val swLogs = Switch(this).apply {
        text = "Mostrar Botón de Logs En-el-Juego\nMuestra el botón flotante de consola BBPAML/Unity"
        isChecked = currentState
        textSize = 15f
        setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("show_ingame_log_btn", checked).apply()
        }
    }
    container.addView(swLogs)

    AlertDialog.Builder(this)
        .setTitle("Ajustes de BB+ ModLoader")
        .setView(container)
        .setPositiveButton("Listo", null)
        .show()
}
