package com.storevani.smartrouter.scr01

import androidx.lifecycle.repeatOnLifecycle
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import android.widget.Toast
import java.util.concurrent.TimeUnit

internal fun rate(value:Float?) = value?.let { String.format(vietnamese, if(it>=1000)"%.0f" else if(it>=10)"%.1f" else "%.2f",it) } ?: "—"

@Composable
fun Heading(name:String) {
    if (!LocalWideMode.current) Text(name, fontSize=23.sp, fontWeight=FontWeight.Bold,
        color=if(LocalSeason.current==Season.CLASSIC) LocalContentColor.current else Color.White)
}

@Composable
private fun DashboardSwitch(
    label: String,
    tag: String,
    value: Boolean?,
    pending: Boolean,
    locked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit,
) {
    val selected = value == true
    val canChange = value != null && !locked && !pending
    val state = when {
        pending -> "Đang thay đổi"
        selected -> "Bật"
        value == false -> "Tắt"
        else -> "Chưa xác định"
    }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    val track = if (selected && !pending) accent.copy(alpha = if (canChange) 1f else .45f)
        else MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier.size(48.dp).testTag(tag).toggleable(
            value = selected, enabled = canChange, role = Role.Switch, onValueChange = onCheckedChange,
        ).semantics {
            contentDescription = label
            stateDescription = state
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(34.dp, 20.dp).background(track, shape), contentAlignment = Alignment.Center) {
            when {
                pending -> CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp)
                value == null -> Box(Modifier.size(9.dp, 2.dp).background(muted, shape))
                else -> Box(
                    Modifier.align(if (selected) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 3.dp).size(14.dp)
                        .background(if (selected) MaterialTheme.colorScheme.onPrimary else muted, shape),
                )
            }
        }
    }
}

@Composable
private fun OverviewTraffic(info: DeviceInfo, samples: State<List<Rate>>, open: (String) -> Unit) {
    val wide = LocalWideMode.current
    val history = samples.value
    val green=Color(0xFFB5FB72)
    val purple=Color(0xFFBBABFF)
    val gradient=listOf(Color(0xFF253343),Color(0xFF172335))
    Column(Modifier.fillMaxWidth().height(if(wide)136.dp else 198.dp)
        .background(Brush.linearGradient(gradient),tile)
        .padding(horizontal=14.dp,vertical=10.dp).clickable {open("traffic")}) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.weight(1f)){Label(info.carrier+" · "+info.radio,15,Color.White,true)}
            Label("SIM · 60s · Mb/s",12,Color(0xFFC9D6E7))
        }
        Spacer(Modifier.height(if(wide)5.dp else 12.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            listOf("↓ Tải xuống" to history.lastOrNull()?.down,"↑ Tải lên" to history.lastOrNull()?.up).forEachIndexed {i,(name,n)->
                val tint=if(i==0)green else purple
                if(wide) Row(Modifier.weight(1f),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                    Label(name,12,tint)
                    Label(rate(n),22,Color.White,true)
                } else Column(Modifier.weight(1f)){
                    Label(name,14,tint)
                    Label(rate(n),32,Color.White,true)
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(top=9.dp,bottom=3.dp)) {
            repeat(3){i->
                val y=size.height*i/2
                drawLine(Color.White.copy(alpha=.12f),Offset(0f,y),Offset(size.width,y))
            }
            val max=maxOf(.01f,history.maxOfOrNull {maxOf(it.down,it.up)}?:0f)
            fun point(i:Int,v:Float)=Offset(size.width*(60-history.size+i)/59,size.height*(1-v/max))
            for(i in 1 until history.size){
                val a=history[i-1]; val b=history[i]
                drawLine(green,point(i-1,a.down),point(i,b.down),2.3.dp.toPx(),StrokeCap.Round)
                drawLine(purple,point(i-1,a.up),point(i,b.up),1.6.dp.toPx(),StrokeCap.Round)
            }
        }
    }
}

internal data class StatusChip(val key: String, val label: String, val text: String, val good: Boolean?)

/** good: true is on, false needs attention, null is off or not known yet. */
internal fun statusChips(root: RootState, network: QuickNetworkStatus, vpn: Boolean?, link: Link): List<StatusChip> {
    val unread = if (root == RootState.READY) "Đang đọc" else "Chờ root"
    fun flag(value: Boolean?) = when (value) { true -> "Bật"; false -> "Tắt"; else -> unread }
    val sim = when {
        network.mobile == false -> "Tắt" to null
        link == Link.ONLINE -> "Có mạng" to true
        link == Link.UNKNOWN -> "Đang đọc" to null
        else -> "Mất mạng" to false
    }
    return listOf(
        StatusChip("health","Root",when (root) {
            RootState.READY -> "Sẵn sàng"; RootState.WAITING -> "Đang chờ"; else -> "Lỗi"
        },when (root) { RootState.READY -> true; RootState.WAITING -> null; else -> false }),
        StatusChip("hotspot-tools","Điểm phát",flag(network.hotspot),network.hotspot?.takeIf { it }),
        StatusChip("network","VPN",when (vpn) { true -> "Bật"; false -> "Tắt"; else -> "Chưa rõ" },vpn?.takeIf { it }),
        StatusChip("mobile","SIM",sim.first,sim.second),
    )
}

@Composable
internal fun StatusStrip(root: RootState, network: QuickNetworkStatus, vpn: Boolean?, link: Link, signal: SignalPoint?,
                         open: (String) -> Unit) {
    val context = LocalContext.current
    val reason = rootReason(root)
    Surface(Modifier.fillMaxWidth().testTag("overview-status"), shape = tile) {
        Column(Modifier.padding(horizontal = 6.dp)) {
            Row(Modifier.fillMaxWidth()) {
                statusChips(root,network,vpn,link).forEach { chip ->
                    val tint = when (chip.good) {
                        true -> accent
                        false -> MaterialTheme.colorScheme.error
                        null -> muted
                    }
                    Column(Modifier.weight(1f).height(48.dp).clickable(role = Role.Button) { open(chip.key) }
                        .semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Label(chip.label, 11, muted)
                        Label(chip.text, 13, tint, true)
                    }
                }
            }
            // Readings need root, so without it the reason below already says why there are none.
            if (reason == null) {
                val note = signalNote(signal)
                val tint = if (note.weak) MaterialTheme.colorScheme.error else accent
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().height(38.dp).testTag("overview-signal")
                    .clickable(role = Role.Button, onClickLabel = "Mở Tìm sóng") { open("signal") }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Symbol("signal", tint, 16)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) { Label(note.text, 13, bold = true) }
                    Label(note.hint, 12, if (note.weak) tint else muted, note.weak)
                    Symbol("arrow", if (note.weak) tint else muted, 14)
                }
            }
            if (reason != null) {
                Row(Modifier.padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(reason, Modifier.weight(1f), fontSize = 13.sp, lineHeight = 17.sp,
                        color = if (root == RootState.WAITING) muted else MaterialTheme.colorScheme.error)
                    if (!RootCheck.checking) TextButton(onClick = { RootCheck.start(context,true) }) { Text("Thử lại") }
                }
            }
        }
    }
}

/** Keeps the hotspot state fresh while a tab that shows it is open. */
@Composable
private fun WatchHotspot(conserve: Boolean) {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    LaunchedEffect(lifecycle, context, conserve) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (isActive) {
                QuickNetworkSession.refresh(context)
                delay(sampleInterval(false, conserve))
            }
        }
    }
}

internal fun hotspotText(status: QuickNetworkStatus, radio: RadioStatus?) = when {
    status.hotspot == false -> "Đang tắt"
    radio != null -> "${radio.band} · kênh ${radio.channel}"
    else -> "Quản lý"
}

internal fun clientsText(status: QuickNetworkStatus, radio: RadioStatus?) = when {
    status.hotspot == false -> "Điểm phát tắt"
    radio == null -> "Xem kết nối"
    radio.count == 0 -> "Chưa có máy"
    else -> "${radio.count} máy"
}

@Composable
internal fun Overview(info:DeviceInfo, history:State<List<Rate>>, usage:UsageReport?, open:(String)->Unit) {
    val context = LocalContext.current
    val network = QuickNetworkSession
    val status = network.status
    var confirmHotspotOff by remember { mutableStateOf(false) }
    WatchHotspot(info.conserve)
    val notice = network.notice
    LaunchedEffect(notice) {
        notice?.let {
            if (it.needsHotspotOffConfirmation && network.status.hotspot == true) {
                confirmHotspotOff = true
            } else {
                Toast.makeText(context, it.message, Toast.LENGTH_LONG).show()
            }
            network.clearNotice()
        }
    }
    if (confirmHotspotOff && status.hotspot == true) {
        val count = network.freshHotspotClients
        AlertDialog(
            onDismissRequest = { confirmHotspotOff = false },
            title = { Text("Tắt điểm phát Wi-Fi?") },
            text = {
                Text(if (count != null && count > 0)
                    "$count máy đang kết nối sẽ mất Wi-Fi."
                else "Các máy đang kết nối có thể mất Wi-Fi.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmHotspotOff = false
                        network.change(context, QuickNetwork.HOTSPOT, false, confirmedHotspotOff = true)
                    },
                    enabled = !network.locked,
                ) { Text("Tắt điểm phát") }
            },
            dismissButton = { TextButton(onClick = { confirmHotspotOff = false }) { Text("Hủy") } },
        )
    }
    LaunchedEffect(status.hotspot) {
        if (status.hotspot != true) confirmHotspotOff = false
    }
    val bytes=remember(info.mobileRx,info.mobileTx) {
        val (rx,tx)=MobileBytes.read()
        if(rx>=0 && tx>=0)rx+tx else null
    }
    OverviewContent(RootCheck.status,info,history,usage,status,network.radio,network.pending,network.locked,bytes,open) { kind, enabled ->
        if (kind==QuickNetwork.HOTSPOT && !enabled && network.freshHotspotClients != 0) confirmHotspotOff=true
        else network.change(context,kind,enabled)
    }
}

@Composable
internal fun OverviewContent(root: RootState, info: DeviceInfo, history: State<List<Rate>>, usage: UsageReport?,
                            status: QuickNetworkStatus, radio:RadioStatus?, pending:QuickNetwork?,
                            locked:Boolean, bytes:Long?, open:(String)->Unit, change:(QuickNetwork,Boolean)->Unit) {
    val strip: @Composable ()->Unit = { StatusStrip(root,status,info.vpn,Cellular.state,info.placementSignal,open) }
    val wide=LocalWideMode.current
    val festive=LocalSeason.current!=Season.CLASSIC
    // Portrait festive cards are a little lower so that everything up to the shortcuts fits on one screen.
    val dense=festive && !wide
    val cardHeight=if(dense)86.dp else if(festive)94.dp else if(wide)110.dp else 108.dp
    val cardPadding=if(dense)10.dp else if(wide)9.dp else 14.dp
    val iconGap=if(dense)4.dp else 6.dp
    val links: @Composable ()->Unit = {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
            Surface(Modifier.weight(1f).height(cardHeight).winterDetail(), shape = tile) {
                Box(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().testTag("overview-hotspot-details")
                            .clickable(onClickLabel = "Mở quản lý Wi-Fi", role = Role.Button) {
                                open("hotspot-tools")
                            }.padding(horizontal = 14.dp, vertical = cardPadding),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Symbol("wifi", accent)
                        Spacer(Modifier.height(iconGap))
                        Label("Điểm phát", 15, bold = true)
                        Label(radio?.let { it.band+" · Kênh "+it.channel } ?: if (root == RootState.READY) "Quản lý Wi-Fi" else "Chờ root", 12, muted)
                    }
                    DashboardSwitch(
                        label = "Điểm phát Wi-Fi",
                        tag = "overview-hotspot-toggle",
                        value = status.hotspot,
                        pending = pending == QuickNetwork.HOTSPOT,
                        locked = locked,
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 8.dp),
                    ) { enabled ->
                        change(QuickNetwork.HOTSPOT,enabled)
                    }
                }
            }
            Panel(Modifier.weight(1f).height(cardHeight).winterDetail(), click = { open("clients") }, vertical = cardPadding) {
                Symbol("pc", accent)
                Spacer(Modifier.height(iconGap))
                Label("Thiết bị", 15, bold = true)
                Label(radio?.let { it.count.toString()+" máy Wi-Fi" } ?: "Xem kết nối", 12, muted)
            }
        }
    }
    val plan: @Composable ()->Unit = {
        Surface(Modifier.fillMaxWidth(), shape = tile) {
            Box(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().testTag("overview-mobile-details")
                        .clickable(onClickLabel = "Mở chi tiết dữ liệu SIM", role = Role.Button) {
                            open("mobile")
                        }.padding(horizontal = 14.dp, vertical = if (wide) 9.dp else 14.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(end = 42.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Label("Dữ liệu SIM", 14, bold = true)
                        Label(bytes?.let { String.format(vietnamese, "%.2f GB", it / 1e9) } ?: "N/A", 13, muted)
                    }
                    Spacer(Modifier.height(5.dp))
                    Label("Từ lần khởi động gần nhất", 12, muted)
                    if (usage != null) TextButton(onClick={open("traffic")}) {
                        Text("Kỳ này · " + (if (usage.estimated) "≈ " else "") + gb(usage.count) +
                            " / ${usage.limit/GB} GB" + (usage.level?.let { " · $it%" } ?: ""),
                            style=MaterialTheme.typography.bodySmall,
                            color=if ((usage.level ?: 0)>=90) MaterialTheme.colorScheme.error else accent)
                    }
                }
                DashboardSwitch(
                    label = "Dữ liệu SIM",
                    tag = "overview-mobile-toggle",
                    value = status.mobile,
                    pending = pending == QuickNetwork.MOBILE,
                    locked = locked,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 8.dp),
                ) { enabled -> change(QuickNetwork.MOBILE,enabled) }
            }
        }
    }
    val quick: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            listOf("qr" to "Mã QR", "home" to "HOME").forEach { (icon,text) ->
                Surface(onClick={open(if(icon=="home") "launcher" else icon)},shape=tile,modifier=Modifier.weight(1f)){
                    Row(Modifier.height(48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
                        Symbol(icon,accent,17)
                        Label(" $text",13,bold=true)
                    }
                }
            }
        }
    }
    val gap=Arrangement.spacedBy(10.dp)
    if (festive) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val space = ((maxWidth+24.dp)*.625f-64.dp).coerceIn(114.dp,240.dp)
            if(wide) Row(Modifier.fillMaxSize(),horizontalArrangement=gap) {
                ArtShortcut(Modifier.fillMaxHeight().weight(.36f),open)
                Column(Modifier.weight(.64f).verticalScroll(rememberScrollState()),verticalArrangement=gap) {
                    strip()
                    FestivalTraffic(info,history,open)
                    links()
                    quick()
                    plan()
                    HealthLine(info,open)
                }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                // 408 dp is everything from the status strip to the shortcuts.
                ArtShortcut(Modifier.fillMaxWidth().height(minOf(space,maxOf(114.dp,this@BoxWithConstraints.maxHeight-408.dp))),open)
                strip()
                FestivalTraffic(info,history,open)
                links()
                quick()
                plan()
                HealthLine(info,open)
                TextButton(onClick={open("theme")}) { Text("Giao diện") }
            }
        }
    } else if(wide) Row(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),horizontalArrangement=gap){
        Column(Modifier.weight(1.27f),verticalArrangement=gap){OverviewTraffic(info, history, open);plan()}
        Column(Modifier.weight(1f),verticalArrangement=gap){strip();links();quick();HealthLine(info,open)}
    } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=gap){
        Heading("Tổng quan");strip();OverviewTraffic(info, history, open);links();quick();plan();HealthLine(info,open)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            TextButton(onClick={open("battery")}){Text(info.charging+" · "+info.temperature)}
            TextButton(onClick={open("theme")}){Text("Giao diện")}
        }
    }
}

// No parameters from external intents, UI or network. Return counts only.
private fun rootStatus():String {
    val script = """
        [ "$(id -u)" = 0 ] || exit 1
        set -o pipefail
        cat /proc/sys/net/ipv4/ip_forward || exit 1
        dumpsys tethering | awk '/(swlan|wlan|ap)[0-9]+ - TetheredState/{n++} END{print n+0}' || exit 1
        dumpsys wifi | grep -Eo 'mConnectedClients.size\(\): [0-9]+' | cut -d ' ' -f 2 | tail -1 || echo NA
        ls /sys/class/net | awk '/^tun[0-9]+$/{n++} END{print n+0}' || exit 1
        ip -4 route show table all | awk '/ dev tun[0-9]+( |$)/{n++} END{print n+0}' || exit 1
    """.trimIndent()
    val p=ProcessBuilder("/system/bin/su","-c",script).start()
    try {
        if(!p.waitFor(10,TimeUnit.SECONDS)||p.exitValue()!=0)return "Không truy cập được root"
        val rows=p.inputStream.bufferedReader().use {it.readLines()}
        if(rows.size!=5)return "Thiếu dữ liệu hệ thống"
        val values=rows.map {it.toIntOrNull()?.takeIf {v->v>=0}?.toString()?:"N/A"}
        return "Điểm phát: ${values[1]} · Máy khách: ${values[2]}\nIPv4: ${values[0]} · TUN: ${values[3]} · Tuyến IPv4: ${values[4]}"
    } finally { p.destroyForcibly() }
}

@Composable
internal fun RoutingReport(){
    val scope=rememberCoroutineScope()
    var report by remember { mutableStateOf("Chưa xác minh tuyến máy khách.") }
    var loading by remember {mutableStateOf(false)}
    Label("Định tuyến trên máy",16,bold=true)
    Text(report,fontSize=13.sp,lineHeight=18.sp)
    OutlinedButton(enabled=!loading,onClick={
        loading=true
        scope.launch {
            report=withContext(Dispatchers.IO){runCatching {rootStatus()}.getOrDefault("Ứng dụng chưa được cấp root")}
            loading=false
        }
    }){Text(if(loading)"Đang đọc…" else "Kiểm tra · chỉ đọc")}
}

@Composable
fun Network(info:DeviceInfo,share:ShareSession,open:(String)->Unit){
    val wide=LocalWideMode.current
    WatchHotspot(info.conserve)
    val status=QuickNetworkSession.status
    val radio=QuickNetworkSession.radio
    val left:@Composable ()->Unit={
        Panel(Modifier.fillMaxWidth()){
            Label("Kết nối trên SCR01",16,bold=true)
            listOf(Triple("signal","Di động",info.radio),
                Triple("wifi","Điểm phát",hotspotText(status,radio)),Triple("pc","Thiết bị",clientsText(status,radio)),Triple("qr","Mã QR","Chia sẻ Wi-Fi"),
                Triple("ttl","TTL máy khách",if(Guard.config.ttl>0)"Đặt ${Guard.config.ttl}" else "Tắt"),
                Triple("pulse","Sức khỏe mạng","Độ trễ, định tuyến")).forEach {(key,name,value)->
                Row(Modifier.fillMaxWidth().height(48.dp).clickable {
                    open(when(key){ "signal"->"mobile"; "wifi"->"hotspot-tools"; "pc"->"clients"; else->key })
                },verticalAlignment=Alignment.CenterVertically){
                    Symbol(key,accent,18); Spacer(Modifier.width(8.dp)); Label(name,14,bold=true)
                    Spacer(Modifier.weight(1f)); Label(value,12,muted)
                }
            }
        }
    }
    val right:@Composable ()->Unit={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        VpnCards()
        RecoveryCard()
        Panel(Modifier.fillMaxWidth()){
            Label("Định tuyến",16,bold=true)
            ShareSwitch(share) { open("route") }
        }
        }
    }
    if(wide) Row(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Box(Modifier.weight(1f)){left()};Box(Modifier.weight(1f)){right()}
    } else Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Heading("Mạng");left();right()
    }
}

fun Context.samsung() {
    android.widget.Toast.makeText(this, "Để quay lại, bấm Đa nhiệm rồi bấm Home", android.widget.Toast.LENGTH_LONG).show()
    launchApp(Intent(Intent.ACTION_MAIN).setClassName("com.samsung.android.mhshome",
    "com.samsung.android.mhshome.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun InfoDialog(id:String,info:DeviceInfo,close:()->Unit){
    val (title,body)=when(id){

        "traffic"->"Thống kê từ khi khởi động" to "SIM tải xuống: ${info.mobileRx}\nSIM tải lên: ${info.mobileTx}\n\nBiểu đồ chỉ tính byte nhận và gửi qua mạng di động. Không cộng lại lưu lượng Wi-Fi và đường hầm VPN. Số liệu có thể lệch do tăng tốc phần cứng."

        else->"Công cụ" to "Chưa khả dụng"
    }
    AlertDialog(onDismissRequest=close,title={Text(title)},text={Text(body,Modifier.verticalScroll(rememberScrollState()))},
        confirmButton={TextButton(onClick=close){Text("Đóng")}})
}
