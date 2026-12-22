package com.storevani.smartrouter.scr01

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.TelephonyManager
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

// No recipient, message body, or SMS permission; Android opens its existing composer.
private fun smsComposerIntent() = Intent(Intent.ACTION_SENDTO, "smsto:".toUri())

@Suppress("DEPRECATION")
private fun Context.deviceSupportsSms(): Boolean? {
    if (!packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) return false
    val phone = getSystemService(TelephonyManager::class.java) ?: return null
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            phone.isDeviceSmsCapable
        } else {
            phone.isSmsCapable
        }
    } catch (_: SecurityException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}

private fun Context.detectSmsComposer(): SmsComposerStatus =
    smsComposerStatus(smsComposerIntent().resolveActivity(packageManager) != null) {
        deviceSupportsSms()
    }

private fun Context.openSmsComposer(): SmsComposerStatus {
    val status = detectSmsComposer()
    if (status != SmsComposerStatus.Available) return status
    return try {
        startActivity(smsComposerIntent())
        SmsComposerStatus.Available
    } catch (_: ActivityNotFoundException) {
        SmsComposerStatus.NoComposer
    } catch (_: SecurityException) {
        SmsComposerStatus.OpenFailed
    }
}

@Composable
internal fun SmsToolsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var status by remember(context) { mutableStateOf(context.detectSmsComposer()) }
    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) status = context.detectSmsComposer()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    Panel(modifier.fillMaxWidth()) {
        Label("Tin nhắn SMS", 15, bold = true)
        Spacer(Modifier.height(4.dp))
        Text(
            when (status) {
                SmsComposerStatus.Available ->
                    "Soạn và tự gửi trong ứng dụng Tin nhắn. Khả năng gửi tùy SIM và nhà mạng."
                SmsComposerStatus.NoComposer ->
                    "Không thấy ứng dụng soạn SMS trên thiết bị này."
                SmsComposerStatus.UnsupportedDevice ->
                    "Thiết bị báo không hỗ trợ SMS."
                SmsComposerStatus.UnverifiedDevice ->
                    "Chưa xác minh được thiết bị hỗ trợ SMS."
                SmsComposerStatus.OpenFailed ->
                    "Không mở được ứng dụng Tin nhắn."
            },
            color = muted
        )
        if (status == SmsComposerStatus.Available) {
            TextButton(onClick = { status = context.openSmsComposer() }) {
                Text("Mở ứng dụng Tin nhắn")
            }
        }
    }
}
