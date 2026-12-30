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

    private lateinit var statusText: TextView
    private lateinit var profileInfo: TextView
    private lateinit var btnPlay: Button
    private var missingDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        profilesDir = File(filesDir, "profiles")
        if (!profilesDir.exists()) profilesDir.mkdirs()
        ensureProfileExists("Default")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            gravity = Gravity.TOP
        }

        val banner = ImageView(this).apply {
            setImageResource(R.drawable.title_banner)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 32
            }
        }

        statusText = TextView(this).apply {
            textSize = 16f
            setPadding(0, 0, 0, 24)
        }

        profileInfo = TextView(this).apply {
            text = getProfileStatusText(activeProfileName)
            textSize = 14f
            setPadding(0, 0, 0, 24)
        }

        val btnNewProfile = Button(this).apply {
            text = getString(R.string.btn_new_profile)
            setOnClickListener {
                val newName = "Perfil_${System.currentTimeMillis() % 1000}"
                ensureProfileExists(newName)
                activeProfileName = newName
                profileInfo.text = getProfileStatusText(activeProfileName)
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.toast_profile_created, newName),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        btnPlay = Button(this).apply {
            text = getString(R.string.btn_play)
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
                        getString(R.string.toast_save_imported),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.toast_starting_profile, activeProfileName),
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
    }

    override fun onResume() {
        super.onResume()
        val isInstalled = isTargetAppInstalled(targetPackage)
        btnPlay.isEnabled = isInstalled

        if (isInstalled) {
            statusText.text = getString(R.string.status_detected, targetPackage)
            missingDialog?.dismiss()
        } else {
            statusText.text = getString(R.string.status_missing, targetPackage)
            if (missingDialog?.isShowing != true) {
                showMissingGameDialog()
            }
        }
    }

    private fun showMissingGameDialog() {
        missingDialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.error_title))
            .setMessage(getString(R.string.error_missing_game))
            .setCancelable(false)
            .setPositiveButton(getString(R.string.btn_go)) { _, _ ->
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(portUrl))
                startActivity(intent)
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

    private fun getProfileStatusText(name: String): String {
        val config = loadProfileConfig(name)
        val imported = config.optBoolean("save_imported", false)
        val stateLabel = if (imported) getString(R.string.save_locked) else getString(R.string.save_ready)
        return getString(R.string.profile_info, name, stateLabel)
    }
}
