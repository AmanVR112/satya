package com.amanvr112.satya.capture

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.amanvr112.satya.data.Checks
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf

class ConsentActivity : ComponentActivity() {
    companion object {
        var awaitingConsent by mutableStateOf(false)
            private set
    }
    private val consent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            startForegroundService(Intent(this, ScreenCaptureService::class.java).apply {
                putExtra("resultCode", result.resultCode)
                putExtra("data", result.data)
            })
        } else {
            Toast.makeText(this, "Screen access cancelled", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        awaitingConsent = true
        if (savedInstanceState == null) {
            if (Checks.stage == null) {
                consent.launch(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
            } else {
                Toast.makeText(this, "A check is in progress", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    override fun onDestroy() {
        awaitingConsent = false
        super.onDestroy()
    }
}
