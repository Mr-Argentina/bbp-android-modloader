package com.mrargentina.bbpmodload

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*

class InGameConsoleOverlay(private val activity: Activity, private val root: FrameLayout) {

    private var currentFilter = "BBPAML"
    private lateinit var logTextView: TextView
    private lateinit var logScroll: ScrollView
    private val handler = Handler(Looper.getMainLooper())
    private var isConsoleOpen = false

    fun attach() {
        val prefs = activity.getSharedPreferences("bbp_launcher_prefs", Activity.MODE_PRIVATE)
        if (!prefs.getBoolean("show_ingame_log_btn", true)) return

        AppLogger.startUnityLogcatCapture()

        val consolePanel = RelativeLayout(activity).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#D9121212"))
            setPadding(24, 24, 24, 24)
            elevation = 50f
        }

        logScroll = ScrollView(activity).apply {
            id = View.generateViewId()
        }
        logTextView = TextView(activity).apply {
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#E0E0E0"))
        }
        logScroll.addView(logTextView)

        val bottomControls = LinearLayout(activity).apply {
            id = View.generateViewId()
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 12, 0, 0)
        }

        val btnClose = Button(activity).apply {
            text = "Cerrar"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#333333"))
            setOnClickListener {
                isConsoleOpen = false
                consolePanel.visibility = View.GONE
            }
        }

        val spacer = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }

        val btnTabBbpaml = Button(activity).apply {
            text = "BBPAML"
            isAllCaps = false
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#E8C547"))
        }

        val btnTabUnity = Button(activity).apply {
            text = "Unity"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#2A2A2A"))
        }

        btnTabBbpaml.setOnClickListener {
            currentFilter = "BBPAML"
            btnTabBbpaml.setBackgroundColor(Color.parseColor("#E8C547"))
            btnTabBbpaml.setTextColor(Color.BLACK)
            btnTabUnity.setBackgroundColor(Color.parseColor("#2A2A2A"))
            btnTabUnity.setTextColor(Color.WHITE)
            refreshLogs()
        }

        btnTabUnity.setOnClickListener {
            currentFilter = "Unity"
            btnTabUnity.setBackgroundColor(Color.parseColor("#E8C547"))
            btnTabUnity.setTextColor(Color.BLACK)
            btnTabBbpaml.setBackgroundColor(Color.parseColor("#2A2A2A"))
            btnTabBbpaml.setTextColor(Color.WHITE)
            refreshLogs()
        }

        bottomControls.addView(btnClose)
        bottomControls.addView(spacer)
        bottomControls.addView(btnTabBbpaml)
        bottomControls.addView(btnTabUnity)
        val bottomParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        ).apply { addRule(RelativeLayout.ALIGN_PARENT_BOTTOM) }

        val scrollParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT
        ).apply { addRule(RelativeLayout.ABOVE, bottomControls.id) }

        consolePanel.addView(bottomControls, bottomParams)
        consolePanel.addView(logScroll, scrollParams)
        root.addView(consolePanel, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

        val floatingIcon = ImageView(activity).apply {
            try {
                val ownRes = activity.packageManager.getResourcesForApplication("com.mrargentina.bbpmodload")
                val resId = ownRes.getIdentifier("ic_launcher", "drawable", "com.mrargentina.bbpmodload")
                if (resId != 0) setImageDrawable(ownRes.getDrawable(resId, null))
            } catch (_: Exception) { }
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 0.75f
            elevation = 45f
        }

        var dX = 0f
        var dY = 0f
        var startX = 0f
        var startY = 0f
        floatingIcon.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    dX = v.x - event.rawX
                    dY = v.y - event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    v.x = event.rawX + dX
                    v.y = event.rawY + dY
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = Math.abs(event.rawX - startX) > 15 || Math.abs(event.rawY - startY) > 15
                    if (!moved) {
                        isConsoleOpen = !isConsoleOpen
                        consolePanel.visibility = if (isConsoleOpen) View.VISIBLE else View.GONE
                        if (isConsoleOpen) {
                            consolePanel.bringToFront()
                            floatingIcon.bringToFront()
                            refreshLogs()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        val iconParams = FrameLayout.LayoutParams(110, 110).apply {
            gravity = Gravity.TOP or Gravity.START
            setMargins(36, 130, 0, 0)
        }
        root.addView(floatingIcon, iconParams)
        floatingIcon.bringToFront()

        handler.post(object : Runnable {
            override fun run() {
                if (isConsoleOpen) refreshLogs()
                handler.postDelayed(this, 800)
            }
        })
    }

    private fun refreshLogs() {
        val text = AppLogger.getLogs(currentFilter)
        logTextView.text = if (text.isEmpty()) "[Esperando registros de $currentFilter...]" else text
        logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
    }
}
