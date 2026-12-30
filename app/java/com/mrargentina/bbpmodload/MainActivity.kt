package com.mrargentina.bbpmodload

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.io.File

class MainActivity : Activity() {

    private val targetPackage = "bbp.android.port"
    private val portUrl = "https://chenqingmua.itch.io/0147"
    private lateinit var profilesDir: File
    private var activeProfileName = "Default"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            profilesDir = File(filesDir, "profiles")
            if (!profilesDir.exists()) profilesDir.mkdirs()
            ensureProfileExists("Default")

            val isInstalled = isTargetAppInstalled(targetPackage)

            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(48, 64, 48, 48)
                gravity = Gravity.TOP
            }

            val banner = ImageView(this).apply {
                setImageResource(R.drawable.title_banner)
                adjustViewBounds = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 32
                }
            }

            val statusText = TextView(this).apply {
                text = if (isInstalled) {
                    "Estado: Juego base detectado ($targetPackage)"
                } else {
                    "Estado: No se encontró $targetPackage instalado"
                }
                textSize = 16f
                setPadding(0, 0, 0, 24)
            }

            val profileInfo = TextView(this).apply {
                text = getProfileStatusText(activeProfileName)
                textSize = 14f
                setPadding(0, 0, 0, 24)
            }

            val btnNewProfile = Button(this).apply {
                text = "Crear Perfil Nuevo (Prueba)"
                setOnClickListener {
                    val newName = "Perfil_${System.currentTimeMillis() % 1000}"
                    ensureProfileExists(newName)
                    activeProfileName = newName
                    profileInfo.text = getProfileStatusText(activeProfileName)
                    Toast.makeText(this@MainActivity, "Perfil creado: $newName", Toast.LENGTH_SHORT).show()
                }
            }

            val btnPlay = Button(this).apply {
                text = "Jugar con Mods"
                setOnClickListener {
                    if (!isTargetAppInstalled(targetPackage)) {
                        showMissingGameDialog()
                        return@setOnClickListener
                    }

                    val config = loadProfileConfig(activeProfileName)
                    if (!config.optBoolean("save_imported", false)) {
                        config.put("save_imported", true)
                        saveProfileConfig(activeProfileName, config)
                        profileInfo.text = getProfileStatusText(activeProfileName)
                        Toast.makeText(
                            this@MainActivity,
                            "Guardado inicial importado y bloqueado para este perfil",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        Toast.makeText(
                            this@MainActivity,
                            "Iniciando con el progreso propio de $activeProfileName",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            root.addView(banner)
            root.addView(statusText)
            root.addView(profileInfo)
            root.addView(btnNewProfile)
            root.addView(btnPlay)

            setContentView(ScrollView(this).apply { addView(root) })

            if (!isInstalled) {
                showMissingGameDialog()
            }
        } catch (e: Exception) {
            val errorView = TextView(this).apply {
                text = "Error exacto:\n${e.stackTraceToString()}"
                setPadding(32, 32, 32, 32)
            }
            setContentView(ScrollView(this).apply { addView(errorView) })
        }
    }

    private fun showMissingGameDialog() {
        AlertDialog.Builder(this)
            .setTitle("ERROR")
            .setMessage("Parece que no tienes Baldi's Basics Plus instalado, asegúrese de tener el port exacto bbp.android.port al tocar el botón \"IR\"")
            .setCancelable(false)
            .setPositiveButton("IR") { _, _ ->
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(portUrl))
                startActivity(intent)
            }
            .setNegativeButton("Cerrar", null)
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

    private fun getProfileStatusText(name: String): String {
        val config = loadProfileConfig(name)
        val imported = config.optBoolean("save_imported", false)
        return "Perfil activo: $name\n" +
               "Estado de guardado: " + if (imported) "Progreso propio con mods (Bloqueado)" else "Listo para importar partida original"
    }
}
