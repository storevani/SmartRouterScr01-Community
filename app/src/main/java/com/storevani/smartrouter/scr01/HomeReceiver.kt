package com.storevani.smartrouter.scr01

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Only the two fixed actions are accepted. The sender must hold android.permission.DUMP. */
class HomeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val state = when (intent.action) {
            "${context.packageName}.OFFER_HOME" -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            "${context.packageName}.RESTORE_HOME" -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            else -> return
        }
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, "${context.packageName}.RouterHome"),
            state, PackageManager.DONT_KILL_APP
        )
        if (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) LauncherGuard.sync(context)
        resultCode = 1
    }
}
