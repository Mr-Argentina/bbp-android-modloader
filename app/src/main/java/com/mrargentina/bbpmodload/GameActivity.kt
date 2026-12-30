package com.mrargentina.bbpmodload

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.AssetManager
import android.content.res.Resources
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.DexClassLoader
import java.io.File

class GameActivity : Activity() {

    private var unityPlayerInstance: Any? = null
    private var unityPlayerClass: Class<*>? = null
    private var gameResources: Resources? = null
    private var gameAssets: AssetManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Pantalla completa horizontal como Baldi's Basics Plus
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        )

        val profileName = intent.getStringExtra("profile_name") ?: "Default"
        val profileDir = File(File(filesDir, "profiles"), profileName)
        val modsPath = File(profileDir, "mods").absolutePath
        val savesPath = File(profileDir, "saves").absolutePath

        // Inicializar puente nativo C++ con los mods y guardados del perfil
        NativeBridge.initLoader(modsPath, savesPath)

        try {
            launchExternalUnityGame("bbp.android.port")
        } catch (e: Exception) {
            showCrashDetails(e)
        }
    }

    private fun launchExternalUnityGame(targetPkg: String) {
        val appInfo = packageManager.getApplicationInfo(targetPkg, 0)
        val apkPath = appInfo.sourceDir
        val nativeLibDir = appInfo.nativeLibraryDir

        // Cargar recursos y assets del APK original de Baldi's Basics Plus
        val targetContext = createPackageContext(targetPkg, Context.CONTEXT_INCLUDE_CODE or Context.CONTEXT_IGNORE_SECURITY)
        gameResources = targetContext.resources
        gameAssets = targetContext.assets

        // Cargar clases Java/Dex del juego instalado sin tocar su APK
        val dexOutDir = File(cacheDir, "bbp_dex").apply { if (!exists()) mkdirs() }
        val gameClassLoader = DexClassLoader(
            apkPath,
            dexOutDir.absolutePath,
            nativeLibDir,
            classLoader
        )

        // Cargar librerías nativas de Unity del port original
        val libsToLoad = listOf("main", "unity", "il2cpp")
        for (lib in libsToLoad) {
            val libFile = File(nativeLibDir, "lib$lib.so")
            if (libFile.exists()) {
                System.load(libFile.absolutePath)
            }
        }

        // Instanciar com.unity3d.player.UnityPlayer usando el contexto hospedado
        unityPlayerClass = gameClassLoader.loadClass("com.unity3d.player.UnityPlayer")
        val constructor = unityPlayerClass!!.getConstructor(Context::class.java)
        unityPlayerInstance = constructor.newInstance(this)

        val unityView = unityPlayerInstance as View
        val rootContainer = FrameLayout(this).apply {
            addView(unityView)
        }
        setContentView(rootContainer)

        unityPlayerClass!!.getMethod("requestFocus").invoke(unityPlayerInstance)
        unityPlayerClass!!.getMethod("windowFocusChanged", Boolean::class.javaPrimitiveType)
            .invoke(unityPlayerInstance, true)
    }

    override fun getResources(): Resources {
        return gameResources ?: super.getResources()
    }

    override fun getAssets(): AssetManager {
        return gameAssets ?: super.getAssets()
    }

    override fun onResume() {
        super.onResume()
        try {
            unityPlayerClass?.getMethod("resume")?.invoke(unityPlayerInstance)
        } catch (_: Exception) { }
    }

    override fun onPause() {
        super.onPause()
        try {
            unityPlayerClass?.getMethod("pause")?.invoke(unityPlayerInstance)
        } catch (_: Exception) { }
    }

    override fun onDestroy() {
        try {
            unityPlayerClass?.getMethod("quit")?.invoke(unityPlayerInstance)
        } catch (_: Exception) { }
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        try {
            unityPlayerClass?.getMethod("windowFocusChanged", Boolean::class.javaPrimitiveType)
                ?.invoke(unityPlayerInstance, hasFocus)
        } catch (_: Exception) { }
    }

    private fun showCrashDetails(e: Exception) {
        val tv = TextView(this).apply {
            text = "Error al iniciar Baldi's Basics Plus en el contenedor:\n\n${e.stackTraceToString()}"
            setPadding(36, 36, 36, 36)
            textSize = 13f
        }
        setContentView(ScrollView(this).apply { addView(tv) })
    }
}
