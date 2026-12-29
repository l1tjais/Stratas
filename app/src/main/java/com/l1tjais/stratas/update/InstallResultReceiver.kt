package com.l1tjais.stratas.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

/** Hears back from Android after an update install was started. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android wants one confirmation tap this time. Show its prompt.
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    com.l1tjais.stratas.Away.markOwnTrip()
                    context.startActivity(confirm)
                } catch (_: Exception) {
                    Updater.setState(UpdateState.Idle)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // The app restarts on the new version.
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.setState(UpdateState.Idle)
            else -> Updater.setState(
                UpdateState.Failed("The update couldn't be installed. It will try again later."),
            )
        }
    }
}
