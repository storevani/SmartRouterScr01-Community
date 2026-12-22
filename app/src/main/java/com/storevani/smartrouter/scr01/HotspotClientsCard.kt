package com.storevani.smartrouter.scr01

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun HotspotClientsCard(radio: RadioStatus?) {
    Label("Thiết bị Wi-Fi", 17, bold = true)
    Text(hotspotWifiClientSummary(radio?.count), color = muted)
    if (radio != null && radio.stations == null)
        Text("Danh sách vừa thay đổi hoặc chưa đọc được. Hãy làm mới.")
    radio?.stations?.forEachIndexed { index, client ->
        Panel(Modifier.fillMaxWidth()) {
            Text(client.hostname ?: "Máy ${index+1} · Chưa có hostname",style=MaterialTheme.typography.titleMedium,color=accent)
            Text("IP   ${client.ip ?: "Chưa xác định"}")
            Text("MAC   ${client.mac}",style=MaterialTheme.typography.bodyMedium)
            val details = listOfNotNull(client.signal?.let { "$it dBm" },
                client.seconds?.let { "${it/60} phút ${it%60} giây" })
            if (details.isNotEmpty()) Text(details.joinToString("  ·  "), color = muted)
            if (client.rx != null && client.tx != null) {
                Text(String.format(vietnamese, "↓ %.2f MB   ↑ %.2f MB",client.tx/1e6,client.rx/1e6), color = accent)
            }
        }
    }
    if (radio != null) Text("Chỉ tính máy đang kết nối qua Wi-Fi. Tên do máy khách cung cấp qua DHCP. Lưu lượng tính theo phiên.", style = MaterialTheme.typography.bodySmall, color = muted)
}
