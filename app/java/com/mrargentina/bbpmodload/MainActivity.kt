package com.mrargentina.bbpmodload

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.File

class MainActivity : AppCompatActivity() {

    private val targetPackage = "bbp.android.port"
    private val portUrl = "https://chenqingmua.itch.io/0147"
    private lateinit var profilesDir: File
    private var activeProfileName = "Default"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            val baseDir = getExternalFilesDir(null) ?: filesDir
            profilesDir = File(baseDir, "profiles")
            if (!profilesDir.exists()) profilesDir.mkdirs()
            ensureProfileExists("Default")

            val isInstalled = isTargetAppInstalled(targetPackage)

            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(48, 64, 48, 48)
                gravity = Gravity.TOP
            }

            val title = TextView(this).apply {
                text = "BB+ ModLoader"
                textSize = 26f
                setPadding(0, 0, 0, 16)
            }

            val statusText = TextView(this).apply {
                text = if (isInstalled) {
                    "Estado: Juego base detectado ($targetPackage)"
                } else {
                    "Estado: No se encontró $targetPackage instalado"
                }
                textSize = 15f
                setPadding(0, 0, 0, 32)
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

            root.addView(title)
            root.addView(statusText)
            root.addView(profileInfo)
            root.addView(btnNewProfile)
            root.addView(btnPlay)

            setContentView(root)

            if (!isInstalled) {
                showMissingGameDialog()
            }
        } catch (e: Exception) {
            val errorView = TextView(this).apply {
                text = "Error al iniciar:\n${e.stackTraceToString()}"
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
