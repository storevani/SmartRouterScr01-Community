package com.storevani.smartrouter.scr01

import android.net.TrafficStats
import android.os.Process
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlinx.coroutines.*

internal const val MiB = 1024 * 1024
private const val HOST = "speed.cloudflare.com"

internal data class Measurement(
    val latency: Double? = null,
    val jitter: Double? = null,
    val down: Double? = null,
    val up: Double? = null,
    val progress: Float = 0f,
    val status: String = "Sẵn sàng",
    /** Latency while the link is full. The larger of both directions. */
    val loaded: Double? = null,
    /** Cloudflare location that answered, such as HAN or SIN. */
    val server: String? = null
)

internal fun throughput(bytes: Long, nanos: Long): Double {
    require(bytes > 0 && nanos > 0)
    return bytes * 8000.0 / nanos
}

internal fun median(samples: List<Double>): Double = samples.sorted().let {
    require(it.isNotEmpty())
    (it[(it.size - 1) / 2] + it[it.size / 2]) / 2
}

internal fun timing(samples: List<Double>): Measurement {
    require(samples.size >= 5)
    return Measurement(latency = median(samples), jitter = samples.zipWithNext { a, b -> abs(b - a) }.average())
}

/** Time-boxed, so a fast link is measured at full speed and a slow one still finishes. The MiB values
 * only cap the SIM data one run may use. */
internal data class ProbePlan(val name: String, val lanes: Int, val seconds: Int, val warmMillis: Int,
                              val downMiB: Int, val upMiB: Int) {
    val totalMiB get() = downMiB + upMiB
}
internal val probeScales = listOf(1,8,32)
internal fun probePlan(scale: Int) = when (scale) {
    1 -> ProbePlan("Tiết kiệm",4,5,1500,40,15)
    8 -> ProbePlan("Chuẩn",6,8,2500,200,80)
    32 -> ProbePlan("Mạng nhanh",8,12,3000,800,250)
    else -> error("Invalid probe size")
}

/** A counter reading: time and total bytes moved. */
internal data class Tick(val nanos: Long, val bytes: Long)

/** Average rate after TCP has ramped up. A run that hit its data cap early uses its second half. */
internal fun steadyRate(ticks: List<Tick>, warmNanos: Long): Double? {
    val first = ticks.firstOrNull { it.bytes > ticks.first().bytes } ?: return null
    val last = ticks.last()
    val span = last.nanos - first.nanos
    val from = first.nanos + if (span - warmNanos >= 1_000_000_000L) warmNanos else span / 2
    val base = ticks.first { it.nanos >= from }
    if (last.nanos <= base.nanos || last.bytes <= base.bytes) return null
    return throughput(last.bytes - base.bytes, last.nanos - base.nanos)
}

private class ProbeLimited : IOException()

private fun check(connection: HttpURLConnection) {
    val code = connection.responseCode
    if (code == 429) throw ProbeLimited()
    if (code !in 200..299 || connection.contentType?.contains("text/html", true) == true) throw IOException("HTTP $code")
}

private fun open(path: String) = (URL("https://$HOST/$path").openConnection() as HttpURLConnection).apply {
    useCaches = false
    instanceFollowRedirects = false
    connectTimeout = 6000
    readTimeout = 8000
    setRequestProperty("Accept-Encoding", "identity")
}

private const val CHUNK = 25_000_000

/** One connection that keeps moving data until [stop]. No redirects are followed. */
private fun lane(upload: Boolean, stop: AtomicBoolean, moved: AtomicLong, live: MutableSet<HttpURLConnection>) {
    val buffer = ByteArray(65536)
    if (upload) kotlin.random.Random.nextBytes(buffer)
    while (!stop.get()) {
        val connection = open((if (upload) "__up?" else "__down?bytes=$CHUNK&") + "t=${System.nanoTime()}")
        live += connection
        try {
            if (stop.get()) return
            if (upload) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(CHUNK)
                connection.setRequestProperty("Content-Type", "application/octet-stream")
                connection.outputStream.use { output ->
                    var left = CHUNK
                    while (left > 0) {
                        if (stop.get()) return
                        val n = minOf(left, buffer.size)
                        output.write(buffer, 0, n)
                        left -= n
                        moved.addAndGet(n.toLong())
                    }
                }
                check(connection)
            } else {
                check(connection)
                connection.inputStream.use { input ->
                    while (true) {
                        if (stop.get()) return
                        val n = input.read(buffer)
                        if (n < 0) break
                        moved.addAndGet(n.toLong())
                    }
                }
            }
        } catch (failure: Exception) {
            // Closing the sockets at the deadline ends blocked reads and writes with an exception.
            if (stop.get()) return
            throw failure as? IOException ?: IOException(failure)
        } finally {
            live -= connection
            connection.disconnect()
        }
    }
}

/** One TCP handshake is exactly one round trip: no TLS, HTTP or server time is included. */
private fun handshake(address: InetAddress): Double = Socket().use { socket ->
    val start = System.nanoTime()
    socket.connect(InetSocketAddress(address, 443), 3000)
    (System.nanoTime() - start) / 1e6
}

// Bytes this app really put on the network. Bytes written to a socket also count its send buffer,
// which can hold seconds of a slow uplink. Headers are about 4 % of a full packet.
private fun sentBytes(): Long? = TrafficStats.getUidTxBytes(Process.myUid()).takeIf { it >= 0 }?.let { it * 96 / 100 }

private class PhaseResult(val rate: Double, val loaded: Double?)

private suspend fun phase(plan: ProbePlan, upload: Boolean, address: InetAddress, update: (Double?, Float) -> Unit): PhaseResult =
    coroutineScope {
        val stop = AtomicBoolean(false)
        val moved = AtomicLong(0)
        val live = ConcurrentHashMap.newKeySet<HttpURLConnection>()
        val base = if (upload) sentBytes() else null
        fun count() = base?.let { start -> sentBytes()?.minus(start) } ?: moved.get()
        val cap = (if (upload) plan.upMiB else plan.downMiB) * MiB.toLong()
        val warm = plan.warmMillis * 1_000_000L
        val begin = System.nanoTime()
        val ticks = mutableListOf(Tick(begin, 0))
        val delays = mutableListOf<Double>()
        val lanes = List(plan.lanes) { launch(Dispatchers.IO) { lane(upload, stop, moved, live) } }
        val pings = launch(Dispatchers.IO) {
            delay(plan.warmMillis.toLong())
            while (isActive) {
                runCatching { handshake(address) }.onSuccess { synchronized(delays) { delays += it } }
                delay(300)
            }
        }
        try {
            while (true) {
                delay(100)
                ticks += Tick(System.nanoTime(), count())
                val elapsed = ticks.last().nanos - begin
                val part = maxOf(elapsed / (plan.seconds * 1e9), moved.get().toDouble() / cap)
                update(steadyRate(ticks, warm), part.toFloat().coerceAtMost(1f))
                if (part >= 1) break
            }
        } finally {
            stop.set(true)
            pings.cancel()
            // Unblocks lanes that wait on the network, also when the owner stops the run.
            withContext(NonCancellable + Dispatchers.IO) { live.toList().forEach { runCatching { it.disconnect() } } }
        }
        lanes.joinAll()
        PhaseResult(steadyRate(ticks, warm) ?: throw IOException("No data"),
            synchronized(delays) { delays.takeIf { it.size >= 3 }?.let(::median) })
    }

private fun location(): String? = runCatching {
    val connection = open("cdn-cgi/trace")
    try {
        connection.inputStream.bufferedReader().useLines { lines ->
            lines.firstOrNull { it.startsWith("colo=") }?.removePrefix("colo=")?.takeIf { it.matches(Regex("[A-Z]{3}")) }
        }
    } finally { connection.disconnect() }
}.getOrNull()

private suspend fun runProbe(plan: ProbePlan, update: (Measurement) -> Unit): Measurement {
    update(Measurement(status = "Đang đo độ trễ…"))
    val address = withContext(Dispatchers.IO) { InetAddress.getByName(HOST) }
    val server = withContext(Dispatchers.IO) { location() }
    val idle = mutableListOf<Double>()
    // The first handshake may also wake the radio.
    repeat(11) { i ->
        val value = withContext(Dispatchers.IO) { handshake(address) }
        if (i > 0) idle += value
        delay(80)
    }
    var reading = timing(idle).copy(server = server)
    for (upload in listOf(false, true)) {
        val label = (if (upload) "Tải lên" else "Tải xuống") + " · ${plan.lanes} luồng"
        val done = phase(plan, upload, address) { rate, part ->
            update(reading.copy(down = if (upload) reading.down else rate, up = if (upload) rate else null,
                status = label, progress = ((if (upload) 1f else 0f) + part).div(2).coerceAtMost(.999f)))
        }
        reading = reading.copy(down = if (upload) reading.down else done.rate, up = if (upload) done.rate else null,
            loaded = listOfNotNull(reading.loaded, done.loaded).maxOrNull())
        delay(300)
    }
    return reading.copy(progress = 1f, status = "Đo xong" + (server?.let { " · máy chủ $it" } ?: ""))
}

// Publish a terminal result only after the timed scope and its transport have returned.
internal suspend fun runProbeAttempt(
    scale: Int,
    timeoutMillis: Long = 60000L,
    probe: suspend ((Measurement) -> Unit) -> Measurement = { runProbe(probePlan(scale), it) },
    update: (Measurement) -> Unit
) {
    try {
        val result = withTimeoutOrNull(timeoutMillis) {
            val attempt = currentCoroutineContext()
            try {
                probe { reading ->
                    attempt.ensureActive()
                    update(reading)
                }
            } catch (failure: IOException) {
                attempt.ensureActive()
                Measurement(status = if (failure is ProbeLimited) "Cloudflare tạm giới hạn lượt đo. Thử lại sau vài phút."
                    else "Lỗi mạng. Không có kết quả. Hãy thử lại.")
            }
        } ?: Measurement(status = "Quá thời gian. Thử lại với gói nhanh.")
        currentCoroutineContext().ensureActive()
        update(result)
    } catch (cancelled: CancellationException) {
        update(Measurement(status = "Đã dừng"))
        throw cancelled
    }
}
