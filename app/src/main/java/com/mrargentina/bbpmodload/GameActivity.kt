package com.mrargentina.bbpmodload

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.res.AssetManager
import android.content.res.Resources
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File

class GameActivity : Activity() {

    private var unityPlayerInstance: Any? = null
    private var unityPlayerClass: Class<*>? = null
    private var gameResources: Resources? = null
    private var gameAssets: AssetManager? = null
    private var targetAppInfo: ApplicationInfo? = null
    private var gameClassLoader: ClassLoader? = null
    private var isolatedSaveDir: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        )

        val profileName = intent.getStringExtra("profile_name") ?: "Default"
        val profileDir = File(File(super.getFilesDir(), "profiles"), profileName)
        val modsDir = File(profileDir, "mods").apply { if (!exists()) mkdirs() }
        val savesDir = File(profileDir, "saves").apply { if (!exists()) mkdirs() }
        isolatedSaveDir = savesDir

        NativeBridge.initLoader(modsDir.absolutePath, savesDir.absolutePath)

        try {
            launchExternalUnityGame("bbp.android.port", modsDir)
        } catch (e: Exception) {
            showCrashDetails(e)
        }
    }

    private fun launchExternalUnityGame(targetPkg: String, modsDir: File) {
        val appInfo = packageManager.getApplicationInfo(targetPkg, 0)
        targetAppInfo = appInfo
        val apkPath = appInfo.sourceDir
        val nativeLibDir = appInfo.nativeLibraryDir

        val assetManager = AssetManager::class.java.newInstance()
        val addAssetPath = AssetManager::class.java.getMethod("addAssetPath", String::class.java)
        addAssetPath.invoke(assetManager, apkPath)
        appInfo.splitSourceDirs?.forEach { splitPath ->
            addAssetPath.invoke(assetManager, splitPath)
        }

        gameAssets = assetManager
        gameResources = Resources(
            assetManager,
            super.getResources().displayMetrics,
            super.getResources().configuration
        )

        val fullDexPath = buildString {
            append(apkPath)
            appInfo.splitSourceDirs?.forEach { append(File.pathSeparator).append(it) }
        }
        gameClassLoader = PathClassLoader(
            fullDexPath,
            nativeLibDir,
            super.getClassLoader()
        )

        unityPlayerClass = gameClassLoader!!.loadClass("com.unity3d.player.UnityPlayer")
        val constructor = unityPlayerClass!!.getConstructor(Context::class.java)
        unityPlayerInstance = constructor.newInstance(this)

        val unityView = unityPlayerInstance as View
        val rootContainer = FrameLayout(this).apply {
            addView(unityView)
        }

        // Cargar mods .bbpaml activos y dibujar su interfaz flotante sobre Unity
        val unpackCache = File(cacheDir, "unpacked_mods")
        val runtime = ModRuntime(this, rootContainer)
        runtime.loadActiveMods(modsDir, unpackCache, nativeLibDir)

        setContentView(rootContainer)

        unityPlayerClass!!.getMethod("requestFocus").invoke(unityPlayerInstance)
        unityPlayerClass!!.getMethod("windowFocusChanged", Boolean::class.javaPrimitiveType)
            .invoke(unityPlayerInstance, true)
    }
    override fun getFilesDir(): File {
        return isolatedSaveDir ?: super.getFilesDir()
    }

    override fun getExternalFilesDir(type: String?): File? {
        return isolatedSaveDir ?: super.getExternalFilesDir(type)
    }

    override fun getClassLoader(): ClassLoader {
        return gameClassLoader ?: super.getClassLoader()
    }

    override fun getPackageName(): String {
        return if (targetAppInfo != null) "bbp.android.port" else super.getPackageName()
    }

    override fun getPackageResourcePath(): String {
        return targetAppInfo?.sourceDir ?: super.getPackageResourcePath()
    }

    override fun getPackageCodePath(): String {
        return targetAppInfo?.sourceDir ?: super.getPackageCodePath()
    }

    override fun getApplicationInfo(): ApplicationInfo {
        return targetAppInfo ?: super.getApplicationInfo()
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
            text = "Error al iniciar Baldi's Basics Plus:\n\n${e.stackTraceToString()}"
            setPadding(36, 36, 36, 36)
            textSize = 13f
        }
        setContentView(ScrollView(this).apply { addView(tv) })
    }
}
