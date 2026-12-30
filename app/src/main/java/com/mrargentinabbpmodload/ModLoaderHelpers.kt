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

fun MainActivity.createIndexModCard(mod: JSONObject): LinearLayout {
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

        val btnInstall = Button(this@createIndexModCard).apply {
            text = "Instalar"
            isAllCaps = false
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1C1B1F"))
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(Color.parseColor("#E8C547"))
            }
            setOnClickListener {
                if (downloadUrl.isEmpty()) {
                    Toast.makeText(this@createIndexModCard, "Archivo .bbpaml no encontrado", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val profiles = profilesDir.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted()?.toTypedArray() ?: arrayOf("Default")
                AlertDialog.Builder(this@createIndexModCard)
                    .setTitle("Instalar $name en perfil:")
                    .setItems(profiles) { _, which ->
                        val chosenProfile = profiles[which]
                        Toast.makeText(this@createIndexModCard, "Descargando $fileName...", Toast.LENGTH_SHORT).show()
                        Thread {
                            try {
                                val destDir = File(File(profilesDir, chosenProfile), "mods")
                                if (!destDir.exists()) destDir.mkdirs()
                                val destFile = File(destDir, fileName)
                                java.net.URL(downloadUrl).openStream().use { input ->
                                    destFile.outputStream().use { output -> input.copyTo(output) }
                                }
                                runOnUiThread {
                                    Toast.makeText(this@createIndexModCard, "Instalado en $chosenProfile!", Toast.LENGTH_LONG).show()
                                }
                            } catch (e: Exception) {
                                runOnUiThread {
                                    Toast.makeText(this@createIndexModCard, "Error al descargar: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }.start()
                    }
                    .show()
            }
        }

        titleRow.addView(titleView)
        titleRow.addView(btnInstall)

        val authorView = TextView(this@createIndexModCard).apply {
            text = "Por $author  •  $fileName"
            textSize = 12f
            setTextColor(Color.parseColor("#777777"))
            setPadding(0, 4, 0, 12)
        }

        val descView = TextView(this@createIndexModCard).apply {
            text = desc
            textSize = 14f
            setTextColor(Color.parseColor("#333333"))
        }

        addView(titleRow)
        addView(authorView)
        addView(descView)
    }
}

        val authorView = TextView(this@createIndexModCard).apply {
            text = "Por $author  •  $fileName"
            textSize = 12f
            setTextColor(Color.parseColor("#777777"))
            setPadding(0, 4, 0, 12)
        }

        val descView = TextView(this@createIndexModCard).apply {
            text = desc
            textSize = 14f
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

fun MainActivity.showEditProfileDialog(profileName: String) {
    val modsDir = File(File(profilesDir, profileName), "mods")
    if (!modsDir.exists()) modsDir.mkdirs()

    val container = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(40, 24, 40, 16)
    }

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
        .setTitle("Mods de $profileName")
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
            .setNegativeButton("Rechazar") { _, _ ->
                config.put("save_prompt_shown", true)
                config.put("save_imported", false)
                saveProfileConfig(profileName, config)
                Toast.makeText(this, "Permiso rechazado. El perfil iniciará con partida nueva.", Toast.LENGTH_LONG).show()
            }
            .show()
    } else {
        val hasSave = config.optBoolean("save_imported", false)
        val msg = if (hasSave) "Iniciando $profileName con su progreso guardado..." else "Iniciando $profileName..."
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}

fun MainActivity.handleActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    if (requestCode == safRequestCode) {
        val profileName = pendingProfileForSave ?: return
        val config = loadProfileConfig(profileName)

        if (resultCode == Activity.RESULT_OK && data?.data != null) {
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
            Toast.makeText(this, "Progreso importado ($copiedFiles archivos) para $profileName.", Toast.LENGTH_LONG).show()
        } else {
            config.put("save_prompt_shown", true)
            config.put("save_imported", false)
            saveProfileConfig(profileName, config)
            Toast.makeText(this, "Importación cancelada para $profileName.", Toast.LENGTH_SHORT).show()
        }
        pendingProfileForSave = null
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
