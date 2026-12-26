package com.storevani.smartrouter.scr01

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.SystemClock
import android.telephony.TelephonyManager
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import java.io.File
import java.util.Locale

val vietnamese = Locale.forLanguageTag("vi-VN")

data class DeviceInfo(
    val carrier: String = "Không khả dụng",
    val bars: Int? = null,
    val radio: String = "Sóng di động",
    val summary: String = "Đang cập nhật…",
    val signal: String = "Không khả dụng",
    internal val placementSignal: SignalPoint? = null,
    val mobileRx: String = "—",
    val mobileTx: String = "—",
    val battery: String = "—",
    val plugged: Boolean = false,
    val charging: String = "—",
    val temperature: String = "—",
    val thermal: Int? = null,
    val hot: Boolean = false,
    val low: Boolean = false,
    val conserve: Boolean = false,
    val vpn: Boolean? = null,
    val sms: Boolean? = null
)

internal fun Context.readInfo(serving: ServingRadio? = null): DeviceInfo {
    val tel = getSystemService(TelephonyManager::class.java)
    val cm = getSystemService(ConnectivityManager::class.java)
    val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    fun extra(key: String) = battery?.getIntExtra(key, -1) ?: -1
    val scale = extra(BatteryManager.EXTRA_SCALE)
    val level = extra(BatteryManager.EXTRA_LEVEL)
    val temp = extra(BatteryManager.EXTRA_TEMPERATURE)
    val power = getSystemService(android.os.PowerManager::class.java)
    val thermal = runCatching { power.currentThermalStatus }.getOrNull()
    val low = scale > 0 && level >= 0 && level * 100 <= 20 * scale && !externalPower(extra(BatteryManager.EXTRA_PLUGGED), Guard.state)
    val hot = (thermal ?: 0) >= android.os.PowerManager.THERMAL_STATUS_MODERATE ||
        extra(BatteryManager.EXTRA_HEALTH) == BatteryManager.BATTERY_HEALTH_OVERHEAT
    val strength = runCatching { tel.signalStrength }.getOrNull()
    val lte = strength?.getCellSignalStrengths(CellSignalStrengthLte::class.java)?.firstOrNull()
    val nr = strength?.getCellSignalStrengths(CellSignalStrengthNr::class.java)?.firstOrNull()
    fun db(value: Int?, unit: String) = if (value == null || value == Int.MAX_VALUE) "N/A" else "$value $unit"
    fun amount(bytes: Long) = if (bytes < 0) "N/A" else String.format(vietnamese, "%.2f MB", bytes / 1e6)
    val mobile = MobileBytes.read()
    val summary = serving?.summary(lte?.rsrp,nr?.ssRsrp,nr?.ssSinr)
    val lines = buildList {
        serving?.let {
            add(it.description(lte?.rsrp,nr?.ssRsrp,nr?.ssSinr))
            add("")
        }
        if (lte != null) {
            add("LTE  ·  RSRP " + db(lte.rsrp, "dBm"))
            add("RSRQ " + db(lte.rsrq, "dB") + "   RSSI " + db(lte.rssi, "dBm"))
        }
        if (nr != null && serving?.connected==true) {
            add("NR  ·  SS-RSRP " + db(nr.ssRsrp, "dBm"))
            add("SS-RSRQ " + db(nr.ssRsrq, "dB") + "   SINR " + db(nr.ssSinr, "dB"))
        }
    }
    return DeviceInfo(
        placementSignal = signalPoint(serving,lte?.rsrp,nr?.ssRsrp,nr?.ssSinr),
        thermal = thermal, hot = hot, low = low,
        conserve = low || hot || power.isPowerSaveMode || getSharedPreferences("screen",0).getBoolean("eco",false),
        radio = serving?.label ?: "Đang xác minh",
        summary = summary ?: "Chưa rõ mạng đang phục vụ",
        signal = lines.joinToString("\n").ifBlank { "Không khả dụng" },
        mobileRx = amount(mobile.rx),
        mobileTx = amount(mobile.tx),
        carrier = runCatching { tel.networkOperatorName }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Không khả dụng",
        bars = strength?.level,
        battery = if (scale > 0 && level >= 0) "${level * 100 / scale}%" else "—",
        plugged = externalPower(extra(BatteryManager.EXTRA_PLUGGED), Guard.state),
        charging = when (extra(BatteryManager.EXTRA_STATUS)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Đang sạc"
            BatteryManager.BATTERY_STATUS_FULL -> "Đã đầy"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Dùng pin"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Không sạc"
            else -> "—"
        },
        temperature = if (temp == -1) "—" else String.format(vietnamese, "%.1f °C", temp / 10f),
        vpn = runCatching { cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }.getOrNull(),
        sms = runCatching { tel.isSmsCapable }.getOrNull()
    )
}

data class Counters(val time: Long, val rx: Long, val tx: Long)
data class Rate(val down: Float, val up: Float)

/** While the charge limit drains the battery Android reports no power, though the cable is plugged in. */
internal fun externalPower(plugged: Int, guard: GuardState?) = plugged > 0 || guard?.drain == true

internal data class ByteTotals(val rx: Long, val tx: Long)

/** Totals of every mobile interface. Android 11 forwards IPv6 downloads of hotspot clients inside the kernel
 * (BPF tethering), before the point where TrafficStats counts, so only the interface counters see them. */
internal object MobileBytes {
    private val names = Regex("(rmnet|ccmni)[0-9]+")
    internal fun sum(root: File): ByteTotals? = runCatching {
        val links = root.list().orEmpty().filter { it.matches(names) }
        fun total(name: String) = links.sumOf { File(root,"$it/statistics/$name").readText().trim().toLong() }
        if (links.isEmpty()) null else ByteTotals(total("rx_bytes"),total("tx_bytes"))
    }.getOrNull()
    private val root = File("/sys/class/net")
    // Decided once. Switching sources between two samples would look like a jump in traffic.
    val direct by lazy { sum(root) != null }
    fun read(): ByteTotals = if (direct) sum(root) ?: ByteTotals(-1,-1)
        else ByteTotals(TrafficStats.getMobileRxBytes(),TrafficStats.getMobileTxBytes())
}

fun counters(): Counters = MobileBytes.read().let { Counters(SystemClock.elapsedRealtime(), it.rx, it.tx) }

fun measure(before: Counters, now: Counters): Rate? {
    val elapsed = now.time - before.time
    if (elapsed <= 0 || before.rx < 0 || before.tx < 0 || now.rx < before.rx || now.tx < before.tx) return null
    val factor = 0.008f / elapsed
    return Rate((now.rx - before.rx) * factor, (now.tx - before.tx) * factor)
}
