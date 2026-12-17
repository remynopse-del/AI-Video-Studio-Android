package com.aivideostudio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import androidx.media3.common.util.UnstableApi

@UnstableApi
class CancelNativeExportReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == "com.aivideostudio.CANCEL_NATIVE_EXPORT") {
            WorkManager.getInstance(context).cancelUniqueWork(NativeExportWorker.UNIQUE)
        }
    }
}
