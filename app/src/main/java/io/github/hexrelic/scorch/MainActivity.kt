package io.github.hexrelic.scorch

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hexrelic.scorch.data.AppSettings
import io.github.hexrelic.scorch.data.IncomingFiles
import io.github.hexrelic.scorch.data.SettingsRepository
import io.github.hexrelic.scorch.security.BiometricGate
import io.github.hexrelic.scorch.security.GatePolicy
import io.github.hexrelic.scorch.ui.nav.ScorchNavHost
import io.github.hexrelic.scorch.ui.screens.UnlockScreen
import io.github.hexrelic.scorch.ui.theme.ScorchTheme
import io.github.hexrelic.scorch.util.CrashLogger

/**
 * FragmentActivity rather than ComponentActivity because androidx.biometric's BiometricPrompt
 * hosts itself in a fragment.
 */
class MainActivity : FragmentActivity() {

    private val repository: SettingsRepository by lazy { SettingsRepository(applicationContext) }

    private val locked = mutableStateOf(true)
    private val authError = mutableStateOf<String?>(null)

    @Volatile
    private var currentSettings: AppSettings? = null

    private var backgroundedAt = 0L

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* advisory only */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before Compose, DataStore, the theme or biometric are touched, so a crash in any of
        // them is still reportable on the next launch.
        val previousCrash = CrashLogger.read(this)
        if (previousCrash != null) {
            super.onCreate(savedInstanceState)
            showCrashReport(previousCrash)
            return
        }

        runCatching { enableEdgeToEdge() }
        super.onCreate(savedInstanceState)
        // A link from "Open with" or "Share". Only queued here: the nav host picks it up once
        // the app is unlocked. Not re-read after a recreate, which would ask twice.
        if (savedInstanceState == null) IncomingFiles.accept(intent)

        val activity = this

        setContent {
            val settings by repository.flow.collectAsStateWithLifecycle<AppSettings?>(initialValue = null)
            val snapshot = settings

            if (snapshot == null) {
                // Render nothing until the persisted theme is known, otherwise the first frame
                // flashes the wrong palette.
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {}
                return@setContent
            }

            LaunchedEffect(Unit) { requestNotificationPermissionIfNeeded() }

            SideEffect {
                currentSettings = snapshot
                if (snapshot.blockScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                if (snapshot.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(snapshot.lockOnLaunch) {
                if (!snapshot.lockOnLaunch) locked.value = false
            }

            val availability = BiometricGate.availability(activity, snapshot.allowDeviceCredential)
            val decision = GatePolicy.decide(availability)

            LaunchedEffect(locked.value, decision) {
                if (!locked.value) return@LaunchedEffect
                when (decision) {
                    GatePolicy.Decision.PROMPT -> promptUnlock(snapshot)
                    // Nothing on this device can authenticate: see GatePolicy.
                    GatePolicy.Decision.PASS -> locked.value = false
                }
            }

            ScorchTheme(
                family = snapshot.themeFamily,
                mode = snapshot.themeMode,
                amoled = snapshot.amoledBlack,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (locked.value) {
                        UnlockScreen(
                            availability = availability,
                            lastError = authError.value,
                            allowCredential = snapshot.allowDeviceCredential,
                            onAuthenticate = { promptUnlock(snapshot) },
                        )
                    } else {
                        ScorchNavHost(
                            settings = snapshot,
                            repository = repository,
                            requestAuth = { subtitle, onGranted ->
                                confirmDestructiveAction(snapshot, subtitle, onGranted)
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        IncomingFiles.accept(intent)
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        val settings = currentSettings ?: return
        if (!settings.lockOnLaunch || backgroundedAt == 0L) return
        val awaySeconds = (SystemClock.elapsedRealtime() - backgroundedAt) / 1000
        if (awaySeconds >= settings.autoLockSeconds) {
            locked.value = true
            authError.value = null
        }
    }

    /**
     * Deliberately plain Android views. If the crash is in Compose, the theme, DataStore or
     * biometric, a Compose based reporter would crash too and we would learn nothing.
     */
    private fun showCrashReport(report: String) {
        val pad = (16 * resources.displayMetrics.density).toInt()

        val heading = TextView(this).apply {
            text = "Scorch crashed on the previous launch"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
        }
        val hint = TextView(this).apply {
            text = "Copy this and send it on. Clearing lets the app start normally again."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(0, pad / 2, 0, pad)
        }
        val body = TextView(this).apply {
            text = report
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.BLACK)
            setTextIsSelectable(true)
        }
        val copy = Button(this).apply {
            text = "Copy to clipboard"
            setOnClickListener {
                runCatching {
                    val clipboard = getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("scorch-crash", report))
                    Toast.makeText(this@MainActivity, "Copied", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val proceed = Button(this).apply {
            text = "Clear and continue"
            setOnClickListener {
                CrashLogger.clear(this@MainActivity)
                recreate()
            }
        }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Color.WHITE)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            addView(heading)
            addView(hint)
            addView(copy)
            addView(proceed)
            addView(body)
        }

        setContentView(ScrollView(this).apply { addView(column) })
    }

    private fun promptUnlock(settings: AppSettings) {
        BiometricGate.authenticate(
            activity = this,
            title = "Unlock Scorch",
            subtitle = "Destructive operations require authentication",
            allowCredential = settings.allowDeviceCredential,
            onSuccess = {
                authError.value = null
                locked.value = false
            },
            onFailure = { message -> authError.value = message },
        )
    }

    private fun confirmDestructiveAction(
        settings: AppSettings,
        subtitle: String,
        onGranted: () -> Unit,
    ) {
        val availability = BiometricGate.availability(this, settings.allowDeviceCredential)
        if (GatePolicy.decide(availability) == GatePolicy.Decision.PASS) {
            // No usable authenticator. Blocking here would make the app unusable on devices with
            // no enrolled biometric, so the typed confirmation on the previous screen stands as
            // the sole gate.
            onGranted()
            return
        }
        BiometricGate.authenticate(
            activity = this,
            title = "Confirm",
            subtitle = subtitle,
            allowCredential = settings.allowDeviceCredential,
            onSuccess = onGranted,
            onFailure = { /* silently abort: the user backed out of the prompt */ },
        )
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) runCatching { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}
