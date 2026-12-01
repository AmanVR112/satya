package com.amanvr112.satya

import android.app.*
import androidx.compose.runtime.mutableStateOf
import com.amanvr112.satya.capture.ConsentActivity
import android.content.pm.ServiceInfo
import androidx.core.app.ServiceCompat
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.ViewConfiguration
import android.widget.TextView
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.Toast
import android.util.Log
import androidx.compose.runtime.snapshotFlow
import com.amanvr112.satya.data.Checks
import kotlinx.coroutines.*
import kotlin.math.roundToInt

class FloatingButtonService : Service() {

    companion object {
        val visible = mutableStateOf(false)
    }

    private lateinit var windowManager: WindowManager
    private var floatingButton: TextView? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    override fun onCreate() {
        super.onCreate()

        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("overlay", "Floating button", NotificationManager.IMPORTANCE_LOW))
        val notification = Notification.Builder(this, "overlay").setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Satya floating button is on").setOngoing(true).build()
        ServiceCompat.startForeground(this, 1003, notification,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val button = TextView(this).apply {
            text = "✓ Verify"
            textSize = 15f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(0, 107, 69))
                cornerRadius = dp(24).toFloat()
            }
            minimumHeight = dp(48)
            gravity = Gravity.CENTER
            setPadding(dp(14), 0, dp(14), 0)
            elevation = dp(4).toFloat()
        }

        val layoutType =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = (resources.displayMetrics.widthPixels - dp(120)).coerceAtLeast(0)
            y = dp(108)
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop

        button.setOnClickListener {
            val stage = Checks.stage
            if (stage != null) {
                Toast.makeText(this, stage, Toast.LENGTH_SHORT).show()
            } else if (ConsentActivity.awaitingConsent) {
                val task = getSystemService(ActivityManager::class.java).appTasks.firstOrNull {
                    it.taskInfo?.baseIntent?.component?.className == ConsentActivity::class.java.name
                }
                task?.moveToFront()
                Toast.makeText(this, "Choose what to share in the Android prompt.", Toast.LENGTH_SHORT).show()
            } else {
                Log.d("SatyaOverlay", "Tap requested screen consent")
                startActivity(Intent(this, ConsentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        button.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    view.isPressed = true
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.rawX - initialTouchX
                    val deltaY = event.rawY - initialTouchY
                    if (kotlin.math.abs(deltaX) > touchSlop ||
                        kotlin.math.abs(deltaY) > touchSlop
                    ) {
                        moved = true
                    }
                    if (moved) {
                        view.isPressed = false
                        val bounds = android.graphics.Rect()
                        view.getWindowVisibleDisplayFrame(bounds)
                        params.x = (initialX + deltaX.roundToInt()).coerceIn(0, (bounds.width() - view.width).coerceAtLeast(0))
                        params.y = (initialY + deltaY.roundToInt()).coerceIn(0, (bounds.height() - view.height).coerceAtLeast(0))
                        windowManager.updateViewLayout(view, params)
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    view.isPressed = false
                    if (!moved) {
                        view.performClick()
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    true
                }
                else -> false
            }
        }

        windowManager.addView(button, params)
        floatingButton = button
        visible.value = true
        scope.launch {
            snapshotFlow { Checks.stage to ConsentActivity.awaitingConsent }.collect { (stage, pending) ->
                button.text = when {
                    pending -> "Awaiting consent"
                    stage != null -> "Checking…"
                    else -> "✓ Verify"
                }
                button.contentDescription = stage ?: button.text
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_NOT_STICKY

    override fun onDestroy() {
        scope.cancel()
        floatingButton?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        visible.value = false
        floatingButton = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
