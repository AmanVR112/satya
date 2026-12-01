package com.amanvr112.satya.capture

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.amanvr112.satya.MainActivity
import com.amanvr112.satya.data.Checks
import com.amanvr112.satya.data.api.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*

class ScreenCaptureService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var started = false
    private var finished = false
    private val callback = object : MediaProjection.Callback() {
        override fun onStop() {
            if (projection != null) complete(error = "Screen sharing ended before the snapshot.")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (started) return START_NOT_STICKY
        started = true
        try {
            val notifications = getSystemService(NotificationManager::class.java)
            notifications.createNotificationChannel(NotificationChannel("satya_capture", "Screen verification", NotificationManager.IMPORTANCE_LOW))
            val ongoing = Notification.Builder(this, "satya_capture")
                .setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("Satya")
                .setContentText("Checking your selected content").setOngoing(true).build()
            ServiceCompat.startForeground(this, 1001, ongoing, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            val token = intent?.let { IntentCompat.getParcelableExtra(it, "data", Intent::class.java) }
            require(intent?.getIntExtra("resultCode", Activity.RESULT_CANCELED) == Activity.RESULT_OK && token != null)
            Checks.stage = "Waiting for a snapshot"
            projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK, token)
            requireNotNull(projection).registerCallback(callback, handler)
            Checks.capturing = true
            handler.postDelayed({ capture() }, 700)
            handler.postDelayed({ complete(error = "No screen frame arrived. Try another window.") }, 10000)
        } catch (e: Exception) {
            complete(error = "Screen capture could not start. Try granting screen access again.")
        }
        return START_NOT_STICKY
    }

    private fun capture() {
        try {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            val bounds = if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds else null
            val width = bounds?.width() ?: metrics.widthPixels
            val height = bounds?.height() ?: metrics.heightPixels
            val input = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            reader = input
            input.setOnImageAvailableListener({ source ->
                if (reader !== source) return@setOnImageAvailableListener
                try {
                    val bitmap = source.acquireLatestImage()?.use { toBitmap(it) } ?: return@setOnImageAvailableListener
                    releaseProjection()
                    recognize(bitmap)
                } catch (e: Exception) {
                    complete(error = "Satya could not read this screen.")
                }
            }, handler)
            display = requireNotNull(projection?.createVirtualDisplay("Satya snapshot", width, height,
                resources.configuration.densityDpi, 0, input.surface, null, handler))
        } catch (e: Exception) {
            complete(error = "Satya could not capture this window.")
        }
    }

    private fun toBitmap(image: Image): Bitmap {
        val plane = image.planes.first()
        val padded = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, image.height, Bitmap.Config.ARGB_8888)
        try {
            padded.copyPixelsFromBuffer(plane.buffer)
            if (padded.width == image.width) return padded
            return Bitmap.createBitmap(padded, 0, 0, image.width, image.height).also { if (it !== padded) padded.recycle() }
        } catch (e: Exception) {
            padded.recycle()
            throw e
        }
    }

    private fun recognize(bitmap: Bitmap) {
        Checks.stage = "Reading text"
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            recognizer.process(InputImage.fromBitmap(bitmap, 0)).addOnCompleteListener { task ->
                recognizer.close()
                bitmap.recycle()
                if (finished) return@addOnCompleteListener
                if (!task.isSuccessful) {
                    complete(error = "Text recognition failed. Try a clearer screen.")
                    return@addOnCompleteListener
                }
                val text = task.result.text.trim()
                if (text.isEmpty()) complete(error = "No readable text was found in this content.")
                else verify(text)
            }
        } catch (e: Exception) {
            recognizer.close()
            bitmap.recycle()
            throw e
        }
    }

    private fun verify(text: String) {
        Checks.stage = "Checking claims and sources"
        scope.launch {
            try {
                val response = RetrofitClient.api.createVerification(VerificationRequest(text))
                complete(response.data.results.filter { it.skipped != true })
            } catch (e: CancellationException) {
                throw e
            } catch (e: java.io.InterruptedIOException) {
                complete(error = "Verification timed out. Check the connection to the backend before retrying.")
            } catch (e: retrofit2.HttpException) {
                complete(error = if (e.code() == 504) "The local model ran out of time identifying claims. Try checking a shorter passage."
                    else "The verification server returned an error (HTTP ${e.code()}).")
            } catch (e: java.io.IOException) {
                complete(error = "Could not communicate with the verification server. Check the connection and try again.")
            } catch (e: Exception) {
                complete(error = "Satya could not read the verification result.")
            }
        }
    }

    private fun releaseProjection() {
        handler.removeCallbacksAndMessages(null)
        reader?.setOnImageAvailableListener(null, null)
        display?.release()
        display = null
        reader?.close()
        reader = null
        projection?.unregisterCallback(callback)
        projection?.stop()
        projection = null
        Checks.capturing = false
    }

    private fun complete(claims: List<ClaimVerificationResult> = emptyList(), error: String? = null) {
        if (finished) return
        finished = true
        releaseProjection()
        val check = Checks.finish(this, claims, error)
        val message = error ?: if (claims.isEmpty()) "No checkable claim was found in this content." else "Your verification result is ready."
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("results", "Verification results", NotificationManager.IMPORTANCE_DEFAULT))
        if (manager.areNotificationsEnabled() && manager.getNotificationChannel("results").importance != NotificationManager.IMPORTANCE_NONE) {
            val open = Intent(this, MainActivity::class.java).putExtra("check", check.id)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val action = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            manager.notify(1002, Notification.Builder(this, "results").setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("Satya").setContentText(message).setContentIntent(action).setAutoCancel(true).build())
        } else Toast.makeText(this, "$message Open Satya for details.", Toast.LENGTH_LONG).show()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (!finished && started) Checks.finish(this, error = "Verification was interrupted.")
        finished = true
        releaseProjection()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
