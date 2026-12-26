package com.storevani.smartrouter.scr01

import androidx.core.content.edit
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowInsets
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.core.graphics.PathParser
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

val zone = ZoneId.of("Asia/Ho_Chi_Minh")
val LocalWideMode = staticCompositionLocalOf { false }
val accent @Composable get() = MaterialTheme.colorScheme.primary
val violet @Composable get() = MaterialTheme.colorScheme.secondary
val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val tile = RoundedCornerShape(18.dp)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RouterJournal.attach(this)
        finishInterruptedRestore()
        ShareSession.attach(this)
        Guard.attach(this)
        RootCheck.start(this)
        Cellular.attach(this)
        orient(getSharedPreferences("layout", MODE_PRIVATE).getBoolean("wide", false))
        setContent { Router(this) }
        window.decorView.post { window.insetsController?.hide(WindowInsets.Type.statusBars()) }
    }

    var homeEvent by mutableIntStateOf(0)
        private set

    override fun onResume() {
        super.onResume()
        coverStarted=false
        LauncherGuard.sync(this)
    }

    // Only cover this launcher when it was visible at screen-off. Never display router controls over keyguard.
    private var coverStarted=false
    private fun showClockIfSleeping() {
        if (coverStarted || isFinishing || isChangingConfigurations ||
            getSystemService(android.os.PowerManager::class.java).isInteractive ||
            !getSharedPreferences("screen",MODE_PRIVATE).getBoolean("lock_face",false)) return
        coverStarted=runCatching { startActivity(Intent(this,LockFaceActivity::class.java)) }.isSuccess
    }
    override fun onPause() {
        super.onPause()
        showClockIfSleeping()
    }
    override fun onStop() {
        super.onStop()
        showClockIfSleeping()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homeEvent++
    }

    fun orient(landscape: Boolean) {
        requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        getSharedPreferences("layout", MODE_PRIVATE).edit { putBoolean("wide", landscape) }
    }
}

fun Context.launchApp(intent: Intent?) {
    if (intent == null || runCatching { startActivity(intent) }.isFailure)
        Toast.makeText(this, "Không mở được ứng dụng", Toast.LENGTH_SHORT).show()
}

@Composable
fun Symbol(key: String, tint: Color = LocalContentColor.current, size: Int = 21) {
    val path = remember(key) { PathParser.createPathFromPathData(symbols.getValue(key)).asComposePath() }
    Canvas(Modifier.size(size.dp)) {
        val factor = this.size.width / 24
        drawContext.canvas.save()
        drawContext.canvas.scale(factor, factor)
        drawPath(path, tint, style = androidx.compose.ui.graphics.drawscope.Stroke(
            1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawContext.canvas.restore()
    }
}

/** Label of a button that leaves this app. The arrow is drawn, the text one shows up as a coloured emoji. */
@Composable
internal fun Outside(text: String) {
    Text(text)
    Spacer(Modifier.width(6.dp))
    Symbol("outside", size = 15)
}

@Composable
fun Label(value: String, size: Int = 14, color: Color = LocalContentColor.current, bold: Boolean = false) {
    Text(value, color = color, fontSize = size.sp, lineHeight = (size+4).sp, maxLines = 1,
        overflow = TextOverflow.Ellipsis, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
}

@Composable
fun Panel(modifier: Modifier = Modifier, click: (() -> Unit)? = null, vertical: Dp = if (LocalWideMode.current) 9.dp else 14.dp,
          content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = tile) {
        Column(Modifier.then(if (click == null) Modifier else Modifier.clickable(onClick = click))
            .padding(horizontal = 14.dp, vertical = vertical),
            verticalArrangement = Arrangement.Center, content = content)
    }
}

private val tabs = listOf("home" to "Tổng quan","route" to "Mạng","speed" to "Đo tốc độ","apps" to "Ứng dụng")
private val clock = DateTimeFormatter.ofPattern("HH:mm")
private val date = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
internal fun rememberRouterClock(context: Context, lifecycle: Lifecycle): State<ZonedDateTime> =
    produceState(ZonedDateTime.now(zone).truncatedTo(ChronoUnit.MINUTES), context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            fun readClock() {
                value = ZonedDateTime.now(zone).truncatedTo(ChronoUnit.MINUTES)
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) { readClock() }
            }
            val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply {
                addAction(Intent.ACTION_TIME_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            try {
                readClock()
                awaitCancellation()
            } finally {
                context.unregisterReceiver(receiver)
            }
        }
    }

@Composable
private fun RouterClock(moment: State<ZonedDateTime>, lunar: Lunar, modifier: Modifier, openCalendar: () -> Unit) {
    val now = moment.value
    val today = now.toLocalDate()
    val wide = LocalWideMode.current
    Row(modifier.fillMaxHeight().clickable(onClick = openCalendar),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(now.format(clock),24,bold=true)
        Column {
            val day = listOf("T2","T3","T4","T5","T6","T7","CN")[now.dayOfWeek.value-1]
            Label("$day, "+now.format(date),12,bold=true)
            val lunarDate = remember(lunar, today) { lunar.label(today) }
            val prefix = if (!wide && lunarDate.endsWith("nhuận")) "Âm " else "Âm lịch · "
            Label(prefix + lunarDate,12,violet)
        }
    }
}

@Composable
private fun RouterCalendar(moment: State<ZonedDateTime>, lunar: Lunar, close: () -> Unit) {
    val today by remember(moment) { derivedStateOf(structuralEqualityPolicy()) { moment.value.toLocalDate() } }
    CalendarDialog(today, lunar, close)
}

@Composable
private fun rememberDashboardTraffic(lifecycle: Lifecycle, visible: Boolean): State<List<Rate>> {
    val history = remember(lifecycle, visible) { mutableStateOf(emptyList<Rate>()) }
    LaunchedEffect(lifecycle, visible) {
        if (!visible) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            history.value = emptyList()
            var previous = withContext(Dispatchers.IO) { counters() }
            while (isActive) {
                delay(1000)
                val next = withContext(Dispatchers.IO) { counters() }
                history.value = measure(previous, next)?.let { (history.value + it).takeLast(60) }.orEmpty()
                previous = next
            }
        }
    }
    return history
}

@Composable
private fun Router(activity: MainActivity) {
    val prefs = remember { activity.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var mode by remember { mutableIntStateOf(prefs.getInt("theme",0).coerceIn(themeNames.indices)) }
    var motion by remember { mutableStateOf(prefs.getBoolean("motion",true)) }
    val night = darkTheme(mode,isSystemInDarkTheme())
    val style = season(mode)
    val classic = if (night) darkColorScheme(background = Color(0xFF0B101B), surface = Color(0xFF1B2332),
        onPrimary = Color(0xFF14270D), primary = Color(0xFFB5FB72), secondary = Color(0xFFBBABFF), onSurface = Color(0xFFF3F6FC),
        onSurfaceVariant = Color(0xFFB0BDD0), primaryContainer = Color(0xFF2E4235))
    else lightColorScheme(background = Color(0xFFEDF3F8), surface = Color.White,
        primary = Color(0xFF176137), secondary = Color(0xFF6840AC), onSurface = Color(0xFF102438),
        onSurfaceVariant = Color(0xFF4D6076), primaryContainer = Color(0xFFDAF5CD))
    val palette = seasonalPalette(style,night,classic)
    val config = LocalConfiguration.current
    val wide = config.screenWidthDp > config.screenHeightDp
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val speedScope = rememberCoroutineScope()
    val speed = remember(speedScope) { ProbeSession(speedScope) }
    var info by remember { mutableStateOf(DeviceInfo()) }
    var sampleId by remember { mutableLongStateOf(0L) }
    var dialog by remember { mutableStateOf("") }
    val lunar = remember { activity.resources.openRawResource(R.raw.lunar).bufferedReader().use { Lunar(it.readText()) } }
    LaunchedEffect(info.plugged) { activity.applyScreen(info.plugged) }
    val share = ShareSession
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val moment = rememberRouterClock(activity.applicationContext, lifecycle)
    val ledger = remember { DataHistory(activity.applicationContext) }
    DisposableEffect(lifecycle, ledger) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_RESUME) ledger.sample(true)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val inspecting = dialog == "signal" || dialog == "mobile"
    val findingSignal = dialog == "signal"
    LaunchedEffect(lifecycle, inspecting, findingSignal) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                val started = android.os.SystemClock.elapsedRealtime()
                // First, so that power cut by the charge limit is not mistaken for an unplugged cable.
                Guard.refresh(activity)
                info = withContext(Dispatchers.IO) { activity.readInfo(currentRadio()) }
                sampleId++
                HealthLog.record(info)
                ledger.sample()
                delay(if (findingSignal) signalDelay(android.os.SystemClock.elapsedRealtime() - started)
                    else sampleInterval(inspecting,info.conserve))
            }
        }
    }
    val history = rememberDashboardTraffic(lifecycle, visible = tab == 0 && dialog.isEmpty())

    LaunchedEffect(activity.homeEvent) {
        if (activity.homeEvent > 0) {
            dialog = ""
            tab = 0
        }
    }
    val home = remember(activity.homeEvent) { activity.isRouterHome() }
    BackHandler(tab != 0 || home) {
        if (dialog.isNotEmpty()) dialog = "" else tab = 0
    }
    MaterialTheme(colorScheme = palette) {
        CompositionLocalProvider(LocalSeason provides style, LocalNight provides night, LocalWideMode provides wide,
            LocalMotion provides (motion && !info.conserve && !info.hot && !info.low && dialog.isEmpty()),
            LocalContentColor provides palette.onSurface) {
            RouterFrame(info,moment,lunar,tab,{tab=it},{dialog=it},{activity.orient(!wide)}) {
                when(tab){
                    0 -> Overview(info,history,ledger.report) { if(it=="network") tab=1 else dialog=it }
                    1 -> Network(info, share) {dialog=it}
                    2 -> SpeedPage(speed, info.hot)
                    3 -> Drawer({tab=it},{ if(it!="sms" || !activity.openMessages()) dialog=it })
                }
            }
            when(dialog){
                "coffee" -> CoffeeDialog { dialog="" }
                "about" -> AboutDialog({ dialog=it }) { dialog="" }
                "signal" -> SignalFinder(info,sampleId) { dialog="" }
                "pulse" -> NetworkHealth(info, speed.busy, {dialog=it}) { dialog="" }
                "journal" -> JournalDialog { dialog="" }
                "ttl" -> TtlDialog { dialog="" }
                "lock" -> LockStudio(mode,moment) { dialog="" }
                "art" -> CompositionLocalProvider(LocalMotion provides (motion && !info.conserve && !info.hot && !info.low)) {
                    ArtworkClock(moment) { dialog="" }
                }
                "qr" -> HotspotQrDialog { dialog="" }
                "hotspot-tools", "clients" -> HotspotToolsDialog(dialog == "clients", { dialog = it }) { dialog="" }
                "launcher" -> LauncherDialog { dialog="" }
                "mobile" -> MobileDialog(info) { dialog="" }
                "battery" -> ScreenDialog(activity,info) { dialog="" }
                "health" -> HealthDialog(info) { dialog="" }
                "traffic" -> DataDialog(ledger, info) { dialog="" }
                "profiles" -> ProfileDialog(activity,info.plugged) { dialog="" }
                "ota" -> OtaDialog(activity) { dialog="" }
                "backup" -> BackupDialog(activity, { restored ->
                    mode = restored.theme
                    LauncherGuard.sync(activity)
                    activity.applyScreen(info.plugged)
                    activity.orient(restored.wide)
                }) { dialog="" }
                "sms" -> MessagesDialog { dialog="" }
                "route" -> ShareDialog(share) { dialog="" }
                "calendar" -> RouterCalendar(moment, lunar) { dialog = "" }
                "theme" -> ThemePicker(mode, motion, { on -> motion=on; prefs.edit { putBoolean("motion",on) } }, { choice ->
                    mode=choice
                    prefs.edit { putInt("theme",choice) }
                    dialog=""
                }) { dialog="" }
                "" -> Unit
                else -> InfoDialog(dialog,info){dialog=""}
            }
        }
    }
}

@Composable
internal fun RouterFrame(info:DeviceInfo, moment:State<ZonedDateTime>, lunar:Lunar, tab:Int,
                         select:(Int)->Unit, open:(String)->Unit, rotate:()->Unit, content:@Composable ()->Unit) {
    val wide=LocalWideMode.current
    val palette=MaterialTheme.colorScheme
    val festive=LocalSeason.current!=Season.CLASSIC
    Box(Modifier.fillMaxSize().background(palette.background)) {
        if (festive) FestiveBackdrop(tab==0)
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if(festive) FestivalHeader(info,moment,lunar,wide && tab==0,rotate,open)
            else Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                RouterClock(moment, lunar, Modifier.weight(1f)) { open("calendar") }
                if (wide) Label(info.charging+"  ·  "+info.temperature+"    ",13, muted)
                Row(Modifier.fillMaxHeight().clickable { open("battery") }, verticalAlignment = Alignment.CenterVertically) {
                    Label((if (info.low || info.hot) "! " else "") + info.battery,12,
                        if (info.low || info.hot) palette.error else LocalContentColor.current,true)
                    Symbol("battery",size=19)
                }
                Spacer(Modifier.width(7.dp))
                Surface(onClick = { rotate() }, shape = tile) {
                    Row(Modifier.height(48.dp).padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
                        Symbol("rotate",accent,20)
                        Label(if (wide) " Dọc" else " Ngang",12,accent,true)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).pointerInput(tab) {
                var delta = Offset.Zero
                detectDragGestures(onDragStart={delta=Offset.Zero},onDragEnd={
                    if (abs(delta.x)>abs(delta.y) && abs(delta.x)>65.dp.toPx())
                        select((tab+if(delta.x<0)1 else -1).coerceIn(0,3))
                    else if (tab==0 && delta.y < -60.dp.toPx()) select(3)
                }) { _, d -> delta+=d }
            }) {
                content()
            }
            if (festive) FestivalNavigation(tabs,tab,select)
            else Row(Modifier.fillMaxWidth().background(palette.surface,tile).padding(4.dp)) {
                tabs.forEachIndexed { index,(key,name) ->
                    val color=if(tab==index) accent else muted
                    Box(Modifier.weight(1f).height(if(wide)48.dp else 56.dp)
                        .background(if(tab==index) palette.primaryContainer else Color.Transparent,tile)
                        .clickable { select(index) },contentAlignment=Alignment.Center) {
                        if(wide) Row(verticalAlignment=Alignment.CenterVertically){
                            Symbol(key,color)
                            Label("  $name",14,color,true)
                        } else Column(horizontalAlignment=Alignment.CenterHorizontally){
                            Symbol(key,color)
                            Label(name,12,color,true)
                        }
                    }
                }
            }
        }
    }
}
