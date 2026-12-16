package com.offlinelabs.nutcracker.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.content.Context
import android.os.ParcelFileDescriptor

/** Whether Android may back up or transfer the app's data: only when the user opted in. */
object BackupPolicy {
    const val PREFS_NAME = "app_settings"
    const val KEY_CLOUD_BACKUP = "cloud_backup_enabled"

    /** Pure decision: nothing is backed up unless the switch is on. */
    fun shouldBackUp(cloudBackupEnabled: Boolean): Boolean = cloudBackupEnabled

    /** Reads the switch straight from SharedPreferences (the agent can run without the app's singletons). */
    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_CLOUD_BACKUP, false)
}

/**
 * Gates Android Auto Backup / device-to-device transfer behind the in-app "Android backup" switch.
 * Switch off: nothing is written. Switch on: the default full backup runs with the include/exclude
 * rules from backup_rules.xml and data_extraction_rules.xml (no pictures, exports or logs).
 */
class AppBackupAgent : BackupAgent() {

    override fun onFullBackup(data: FullBackupDataOutput) {
        if (!BackupPolicy.shouldBackUp(BackupPolicy.isEnabled(this))) return
        super.onFullBackup(data)
    }

    // The app only uses full backup; key-value backup is intentionally unused.
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit
}
