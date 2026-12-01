package com.amanvr112.satya

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.view.WindowCompat
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.credentials.*
import androidx.credentials.exceptions.*
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import com.amanvr112.satya.capture.ConsentActivity
import com.amanvr112.satya.data.Checks
import com.amanvr112.satya.ui.*
import com.amanvr112.satya.ui.theme.SatyaTheme

class MainActivity : ComponentActivity() {
    private var selected by mutableStateOf<String?>(null)
    private var overlayAllowed by mutableStateOf(false)
    private val overlayPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Settings.canDrawOverlays(this)) enableButton()
    }
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private fun enableButton() {
        startForegroundService(Intent(this, FloatingButtonService::class.java))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        selected = intent.getStringExtra("check")
    }

    override fun onResume() {
        super.onResume()
        overlayAllowed = Settings.canDrawOverlays(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Checks.load(this)
        selected = if (savedInstanceState == null) intent.getStringExtra("check") else savedInstanceState.getString("selected")
        val prefs = getSharedPreferences("entry", MODE_PRIVATE)
        val profile = getSharedPreferences("local_account", MODE_PRIVATE)
        val credentials = CredentialManager.create(this)
        setContent {
            var entered by remember { mutableStateOf(prefs.getBoolean("guest", false)) }
            var account by remember { mutableStateOf(profile.getString("identifier", null)) }
            var showSignIn by rememberSaveable { mutableStateOf(false) }
            var busy by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            BackHandler(enabled = showSignIn && !busy) { showSignIn = false }
            val systemDark = isSystemInDarkTheme()
            var overrideDark by remember { mutableStateOf(if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null) }
            val dark = overrideDark ?: systemDark
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            SatyaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if ((!entered && account == null) || showSignIn) Onboarding(
                        onGoogle = if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) null else ({
                            busy = true
                            scope.launch {
                                try {
                                    val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
                                    val result = credentials.getCredential(this@MainActivity, GetCredentialRequest(listOf(option)))
                                    val credential = result.credential
                                    if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                        val id = GoogleIdTokenCredential.createFrom(credential.data).id
                                        profile.edit().putString("identifier", id).apply()
                                        account = id
                                        showSignIn = false
                                        if (!entered && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else Toast.makeText(this@MainActivity, "Unexpected sign-in response", Toast.LENGTH_SHORT).show()
                                } catch (_: GetCredentialCancellationException) {
                                    // The account chooser was dismissed.
                                } catch (_: GetCredentialException) {
                                    Toast.makeText(this@MainActivity, "Google sign-in could not finish. Try again.", Toast.LENGTH_LONG).show()
                                } catch (_: com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException) {
                                    Toast.makeText(this@MainActivity, "Unable to read the Google account.", Toast.LENGTH_LONG).show()
                                } finally {
                                    busy = false
                                }
                            }
                        }), busy = busy
                    ) {
                        showSignIn = false
                        if (!entered) {
                            prefs.edit().putBoolean("guest", true).apply()
                            entered = true
                            if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else SatyaHome(
                        account = account, accountAction = {
                            if (account == null) showSignIn = true
                            else {
                                profile.edit().remove("identifier").apply()
                                prefs.edit().remove("guest").apply()
                                entered = false
                                account = null
                                selected = null
                                busy = true
                                scope.launch {
                                    try {
                                        credentials.clearCredentialState(ClearCredentialStateRequest())
                                    } catch (_: ClearCredentialException) {
                                        Toast.makeText(this@MainActivity, "Logged out of Satya. Google could not reset the account chooser.", Toast.LENGTH_LONG).show()
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        },
                        dark = dark, changeTheme = {
                            overrideDark = it
                            prefs.edit().putBoolean("dark", it).apply()
                        },
                        selected = selected, select = { selected = it },
                        overlayAllowed = overlayAllowed, toggleOverlay = {
                            if (FloatingButtonService.visible.value) stopService(Intent(this, FloatingButtonService::class.java))
                            else if (Settings.canDrawOverlays(this)) enableButton()
                            else overlayPermission.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                        },
                        verify = {
                            val launch = Intent(this, ConsentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(launch)
                        }
                    )
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("selected", selected)
    }
}
