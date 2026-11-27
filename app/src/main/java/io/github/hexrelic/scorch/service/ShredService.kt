package io.github.hexrelic.scorch.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import io.github.hexrelic.scorch.MainActivity
import io.github.hexrelic.scorch.ScorchApp
import io.github.hexrelic.scorch.core.JobEngine
import io.github.hexrelic.scorch.core.JobRequest
import io.github.hexrelic.scorch.core.JobState
import io.github.hexrelic.scorch.util.MediaIndex
import io.github.hexrelic.scorch.util.formatBytes
import io.github.hexrelic.scorch.util.formatEta
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground host for the destruction worker. The work itself never touches the UI thread and
 * survives the activity being backgrounded, which matters: a partially overwritten file that
 * was never unlinked is the worst possible outcome.
 */
class ShredService : Service() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            JobEngine.requestCancel()
            return START_NOT_STICKY
        }
        val request = JobEngine.pending
        if (request == null || JobEngine.busy) {
            if (request == null) stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat(buildNotification("Starting", "Preparing", 0, true))
        acquireWakeLock()

        scope.launch {
            while (JobEngine.busy || JobEngine.state.value is JobState.Idle) {
                updateNotification()
                delay(700)
                if (!JobEngine.busy && JobEngine.state.value !is JobState.Idle) break
            }
        }

        scope.launch {
            try {
                JobEngine.run(request)
            } finally {
                val produced = (JobEngine.state.value as? JobState.Finished)?.producedPaths.orEmpty()
                MediaIndex.refresh(this@ShredService, touchedPaths(request) + produced)
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    /** Paths whose MediaStore rows are now stale. Free space wiping touches no indexed file. */
    private fun touchedPaths(request: JobRequest): List<String> = when (request) {
        is JobRequest.Shred -> request.paths
        is JobRequest.Metadata -> request.paths
        is JobRequest.FreeSpace -> emptyList()
    }

    override fun onDestroy() {
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    private fun updateNotification() {
        val state = JobEngine.state.value as? JobState.Running ?: return
        val progress = if (state.bytesTotal > 0) {
            ((state.bytesDone.toDouble() / state.bytesTotal) * 100).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        val title = "${state.kind.label}: ${state.itemIndex}/${state.itemCount}"
        val text = buildString {
            append(formatBytes(state.bytesDone))
            append(" of ")
            append(formatBytes(state.bytesTotal))
            if (state.passCount > 0) append("  ·  pass ${state.passIndex}/${state.passCount}")
            append("  ·  ")
            append(formatEta(state.etaSeconds))
            append(" left")
        }
        val notification = buildNotification(title, text, progress, state.indeterminate)
        val manager = getSystemService(android.app.NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ShredService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, ScorchApp.PROGRESS_CHANNEL)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setOngoing(true)
            .setSilent(true)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(openIntent)
            .addAction(0, "Cancel", cancelIntent)
            .build()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "scorch:job").also {
            it.setReferenceCounted(false)
            it.acquire(MAX_WAKELOCK_MS)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    companion object {
        private const val NOTIFICATION_ID = 0x9105
        private const val MAX_WAKELOCK_MS = 6L * 60 * 60 * 1000
        const val ACTION_CANCEL = "io.github.hexrelic.scorch.CANCEL"

        /** Hands the request to the engine and starts the foreground host. */
        fun start(context: Context, request: JobRequest) {
            JobEngine.pending = request
            val intent = Intent(context, ShredService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancel(context: Context) {
            JobEngine.requestCancel()
            context.startService(
                Intent(context, ShredService::class.java).setAction(ACTION_CANCEL),
            )
        }
    }
}
