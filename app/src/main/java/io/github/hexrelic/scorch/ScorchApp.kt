package io.github.hexrelic.scorch

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import io.github.hexrelic.scorch.core.FreeSpaceWiper
import io.github.hexrelic.scorch.data.FileRepository
import io.github.hexrelic.scorch.util.CrashLogger

class ScorchApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // First, before anything that can throw, so a launch crash is always captured.
        CrashLogger.install(this)

        runCatching {
            val manager = getSystemService(NotificationManager::class.java) ?: return@runCatching
            val channel = NotificationChannel(
                PROGRESS_CHANNEL,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }

        // A free space wipe cut off by power loss or a force stop leaves its filler behind and
        // the storage full. No wipe can be running in a process that is only starting.
        Thread({
            runCatching { FileRepository.volumes(this).forEach { FreeSpaceWiper.removeLeftover(it.root) } }
        }, "scorch-leftovers").start()
    }

    companion object {
        const val PROGRESS_CHANNEL = "scorch.progress"
    }
}
