package com.jeremy.dashcam.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import com.jeremy.dashcam.MainActivity
import com.jeremy.dashcam.R
import com.jeremy.dashcam.core.DashcamController
import com.jeremy.dashcam.data.ProStore
import com.jeremy.dashcam.data.SettingsStore

/**
 * PRO "dashcam mode": when the device powers on, open Jeremy and start recording automatically — so a
 * phone mounted in the car becomes a dashcam the moment it boots. Starting the camera needs the app in
 * the foreground, so Jeremy briefly opens (allowed by the "display over other apps" permission) and then
 * steps back; where the system blocks that, a tap-to-start notification is shown instead.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON", "com.htc.intent.action.QUICKBOOT_POWERON" -> Unit
            else -> return
        }
        SettingsStore.init(context); ProStore.init(context)
        if (!ProStore.state.value.isPro || !SettingsStore.current.bootAutoStart) return
        if (DashcamController.state.value.driveActive) return
        Log.i("Jeremy", "device booted → dashcam-mode auto start")
        val open = Intent().setClassName(context, MainActivity.AUTO_START_ALIAS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MainActivity.EXTRA_AUTO_START, true)
        if (Settings.canDrawOverlays(context)) {
            runCatching { context.startActivity(open) }.onFailure { notifyTapToStart(context, open) }
        } else notifyTapToStart(context, open)
    }

    private fun notifyTapToStart(c: Context, open: Intent) {
        val pi = PendingIntent.getActivity(c, 78, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, Notifications.CH_EVENTS)
            .setSmallIcon(R.drawable.ic_stat_jeremy)
            .setContentTitle("מצב מצלמת דרך")
            .setContentText("הקש כדי להתחיל צילום")
            .setContentIntent(pi).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        Notifications.notify(c, 3002, n)
    }
}
