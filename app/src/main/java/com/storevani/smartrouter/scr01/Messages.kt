package com.storevani.smartrouter.scr01

import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.core.net.toUri

/** The default SMS app, else one that can write an SMS. "android" is the system chooser, not an app. */
internal fun messagesPackage(default: String?, composer: String?, opens: (String) -> Boolean) =
    listOfNotNull(default, composer).firstOrNull { it != "android" && opens(it) }

/** Opens the conversation list. No message is read here, so no SMS permission is needed. */
internal fun Context.openMessages(): Boolean {
    val default = runCatching { Telephony.Sms.getDefaultSmsPackage(this) }.getOrNull()
    val composer = Intent(Intent.ACTION_SENDTO, "smsto:".toUri()).resolveActivity(packageManager)?.packageName
    val target = messagesPackage(default, composer) { packageManager.getLaunchIntentForPackage(it) != null }
    val intent = target?.let(packageManager::getLaunchIntentForPackage) ?: return false
    return runCatching { startActivity(intent) }.isSuccess
}

@Composable
internal fun MessagesDialog(close: () -> Unit) {
    RouterToolDialog("Tin nhắn", close) {
        Text("Máy chưa có ứng dụng nhắn tin. Cài một ứng dụng SMS như Fossify Messages rồi đặt làm mặc định.", color = muted)
    }
}
