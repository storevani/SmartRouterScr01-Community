package com.storevani.smartrouter.scr01

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.format.DateTimeFormatter
import org.json.JSONArray

// Only application-authored status strings. No client records, raw network replies or location.
internal object RouterJournal {
    private var prefs:SharedPreferences?=null
    var entries by mutableStateOf(emptyList<RouterEvent>())
        private set
    fun attach(context:Context) {
        if (prefs!=null) return
        val store=context.applicationContext.getSharedPreferences("router_journal",0)
        prefs=store
        entries=runCatching {
            val list=JSONArray(store.getString("events","[]"))
            List(minOf(150,list.length())) { i ->
                val row=list.getJSONArray(i)
                RouterEvent(row.getLong(0),LogGroup.valueOf(row.getString(1)),row.getString(2).take(160))
            }
        }.getOrDefault(emptyList())
    }
    fun record(text:String, group:LogGroup) {
        val updated=appendEvent(entries,RouterEvent(System.currentTimeMillis(),group,text.take(160)))
        if(updated===entries) return
        entries=updated
        val list=JSONArray()
        for(e in entries) list.put(JSONArray().put(e.at).put(e.group.name).put(e.message))
        prefs?.edit { putString("events",list.toString()) }
    }
    fun clear() {
        entries=emptyList()
        prefs?.edit { remove("events") }
        HealthLog.events.clear()
    }
}

@Composable
internal fun JournalDialog(close:()->Unit) {
    var group by remember { mutableStateOf<LogGroup?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val clock=remember { DateTimeFormatter.ofPattern("dd/MM · HH:mm:ss").withZone(zone) }
    val list=RouterJournal.entries.filter { group==null || it.group==group }
    RouterToolDialog("Nhật ký sự kiện",close) {
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for(item in listOf(null)+LogGroup.entries) {
                FilterChip(selected=group==item,onClick={group=item},label={Text(item?.label ?: "Tất cả")})
            }
        }
        Text("Lưu tối đa 150 sự kiện trên máy. Chỉ ghi khi ứng dụng đang hoạt động.",style=MaterialTheme.typography.bodySmall,color=muted)
        if (confirm) {
            Text("Xóa toàn bộ nhật ký của cả ba nhóm?")
            Row {
                TextButton(onClick={confirm=false}) { Text("Hủy") }
                TextButton(onClick={RouterJournal.clear();confirm=false}) { Text("Xóa tất cả",color=MaterialTheme.colorScheme.error) }
            }
        } else if(RouterJournal.entries.isNotEmpty()) TextButton(onClick={confirm=true}) { Text("Xóa nhật ký") }
        if(list.isEmpty()) Text("Chưa có sự kiện.")
        for (entry in list) {
            HorizontalDivider()
            Label(clock.format(Instant.ofEpochMilli(entry.at))+"  ·  "+entry.group.label,12,accent,true)
            Text(entry.message)
        }
    }
}
