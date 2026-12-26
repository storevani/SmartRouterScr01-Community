package com.storevani.smartrouter.scr01

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri

internal const val AUTHOR = "Nguyễn Mạnh Cường"

/** Shown as text too, because a router without a browser cannot open them. */
internal val authorLinks = listOf(
    Triple("Trang web", "luomdeal.com", "https://luomdeal.com/"),
    Triple("Facebook", "fb.com/huntercomeback123", "https://www.facebook.com/huntercomeback123"),
)

internal fun versionText(name: String?, code: Long) = "Phiên bản ${name ?: "chưa rõ"} · mã $code"

private fun Context.versionText() = runCatching {
    packageManager.getPackageInfo(packageName, 0).let { versionText(it.versionName, it.longVersionCode) }
}.getOrDefault("Chưa đọc được phiên bản")

@Composable
internal fun AboutDialog(open: (String) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val version = remember { context.versionText() }
    RouterToolDialog("Giới thiệu", close) {
        Label("Smart Router SCR01", 18, bold = true)
        Label(version, 14, accent, true)
        OutlinedButton(onClick = { open("ota") }) { Text("Kiểm tra cập nhật") }
        Text("Màn hình chính tiếng Việt cho Samsung SCR01: điểm phát, sóng, dữ liệu, VPN và tin nhắn ở cùng một chỗ.",
            color = muted, style = MaterialTheme.typography.bodyMedium)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Label("Tác giả", 12, muted)
        Label(AUTHOR, 16, bold = true)
        authorLinks.forEach { (title, shown, url) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Mở $title") {
                context.launchApp(Intent(Intent.ACTION_VIEW, url.toUri()))
            }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(title, 12, muted)
                    Label(shown, 14, accent, true)
                }
                Symbol("outside", accent, 16)
            }
        }
        TextButton(onClick = { open("coffee") }) { Text("Mời tác giả một ly cà phê") }
    }
}
