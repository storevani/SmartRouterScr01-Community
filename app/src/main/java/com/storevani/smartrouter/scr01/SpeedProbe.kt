package com.storevani.smartrouter.scr01

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.*

internal const val MiB = 1024 * 1024

internal data class Measurement(
    val latency: Double? = null,
    val jitter: Double? = null,
    val down: Double? = null,
    val up: Double? = null,
    val progress: Float = 0f,
    val status: String = "Sẵn sàng"
)

internal fun throughput(bytes: Int, nanos: Long): Double {
    require(bytes > 0 && nanos > 0)
    return bytes * 8000.0 / nanos
}

internal fun timing(samples: List<Double>): Measurement {
    require(samples.size == 5)
    return Measurement(latency = samples.sorted()[2],
        jitter = samples.zipWithNext { a, b -> abs(b - a) }.average())
}

// No redirects. Mark the start of body transfer separately from DNS, TLS and HTTP headers.
private suspend fun transfer(bytes: Int, upload: Boolean, buffer: ByteArray,
    started: () -> Unit = {}, moved: (Int) -> Unit = {}): Long {
    currentCoroutineContext().ensureActive()
    val path = if (upload) "__up?" else "__down?bytes=$bytes&"
    val connection = URL("https://speed.cloudflare.com/${path}t=${System.nanoTime()}")
        .openConnection() as HttpURLConnection
    with(connection) {
        useCaches = false
        instanceFollowRedirects = false
        connectTimeout = 6000
        readTimeout = 8000
        setRequestProperty("Accept-Encoding", "identity")
        if (upload) {
            requestMethod = "POST"
            doOutput = true
            setFixedLengthStreamingMode(bytes)
            setRequestProperty("Content-Type", "application/octet-stream")
        }
    }
    try {
        val start = System.nanoTime()
        if (upload) {
            connection.outputStream.use { output ->
                started()
                var remaining = bytes
                while (remaining > 0) {
                    currentCoroutineContext().ensureActive()
                    val n = minOf(remaining, buffer.size)
                    output.write(buffer, 0, n)
                    remaining -= n
                    moved(n)
                }
            }
        }
        val code = connection.responseCode
        if (code !in 200..299 || connection.contentType?.contains("text/html", true) == true)
            throw IOException("HTTP $code")
        connection.inputStream.use { input ->
            if (!upload) {
                started()
                var remaining = bytes
                while (remaining > 0) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer, 0, minOf(remaining, buffer.size))
                    if (n < 0) throw IOException("Short response")
                    remaining -= n
                    moved(n)
                }
                if (input.read() != -1) throw IOException("Unexpected response")
            }
        }
        return System.nanoTime() - start
    } finally {
        connection.disconnect()
    }
}

private suspend fun runProbe(scale: Int, update: (Measurement) -> Unit): Measurement {
    if (scale != 1) return parallelProbe(scale,update)
    val buffer = ByteArray(65536)
    return measureBatches(scale, update) { bytes, upload ->
        withContext(Dispatchers.IO) {
            if (upload) kotlin.random.Random.nextBytes(buffer)
            transfer(bytes, upload, buffer)
        }
    }
}

// Publish a terminal result only after the timed scope and its transport have returned.
internal suspend fun runProbeAttempt(
    scale: Int,
    timeoutMillis: Long = if (scale > 1) 150000L else 45000L,
    probe: suspend ((Measurement) -> Unit) -> Measurement = { runProbe(scale, it) },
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
            } catch (_: IOException) {
                attempt.ensureActive()
                Measurement(status = "Lỗi mạng. Không có kết quả. Hãy thử lại.")
            }
        } ?: Measurement(status = "Quá thời gian. Thử lại với gói nhanh.")
        currentCoroutineContext().ensureActive()
        update(result)
    } catch (cancelled: CancellationException) {
        update(Measurement(status = "Đã dừng"))
        throw cancelled
    }
}

internal suspend fun measureBatches(
    scale: Int,
    update: (Measurement) -> Unit,
    request: suspend (Int, Boolean) -> Long
): Measurement {
    require(scale == 1 || scale == 8)
    val attempt = currentCoroutineContext()
    suspend fun checkedRequest(bytes: Int, upload: Boolean): Long {
        attempt.ensureActive()
        val elapsed = request(bytes, upload)
        attempt.ensureActive()
        return elapsed
    }

    attempt.ensureActive()
    update(Measurement(status = "Đang đo độ trễ…"))
    checkedRequest(0, false)
    var reading = timing(List(5) { checkedRequest(0, false) / 1e6 })
    var done = 0
    for (upload in listOf(false, true)) {
        val name = if (upload) "Tải lên" else "Tải xuống"
        val batch = if (upload) MiB else 2 * MiB
        var elapsed = 0L
        repeat(scale) { i ->
            attempt.ensureActive()
            update(reading.copy(status = "$name · lượt ${i+1}/$scale"))
            elapsed += checkedRequest(batch, upload)
            done += batch
            val rate = throughput((i + 1) * batch, elapsed)
            reading = reading.copy(
                down = if (upload) reading.down else rate,
                up = if (upload) rate else null,
                progress = done.toFloat() / (3 * scale * MiB)
            )
        }
    }
    return reading.copy(status = "Đo xong · ${scale * 3} MiB")
}

internal data class ProbePlan(val lanes: Int, val downMiB: Int, val upMiB: Int) {
    val totalMiB get() = downMiB + upMiB
}
internal fun probePlan(scale:Int) = when (scale) {
    1 -> ProbePlan(1,2,1)
    8 -> ProbePlan(4,16,8)
    32 -> ProbePlan(8,72,24)
    else -> error("Invalid probe size")
}

internal fun aggregateSpeed(bytes: Long, expected: Int, elapsed: Long): Double {
    if(bytes!=expected.toLong() || elapsed<=0L) throw IOException("Incomplete transfer")
    return throughput(expected,elapsed)
}

private suspend fun parallelProbe(scale:Int, update:(Measurement)->Unit):Measurement {
    val plan=probePlan(scale)
    val scratch=ByteArray(65536)
    update(Measurement(status="Đang đo độ trễ…"))
    suspend fun ping()=withContext(Dispatchers.IO){transfer(0,false,scratch)/1e6}
    ping()
    var reading=timing(List(5){ping()})
    for (upload in listOf(false,true)) {
        val bytes=(if(upload) plan.upMiB else plan.downMiB)*MiB
        val offset=if(upload) plan.downMiB*MiB else 0
        val label=if(upload)"Tải lên" else "Tải xuống"
        val first=AtomicLong(0)
        val last=AtomicLong(0)
        val moved=AtomicLong(0)
        // Use one wall-clock interval for the whole group, never sum independent lane rates.
        coroutineScope {
            val tasks=List(plan.lanes) {
                async(Dispatchers.IO) {
                    val buffer=ByteArray(65536)
                    if(upload) kotlin.random.Random.nextBytes(buffer)
                    transfer(bytes/plan.lanes, upload, buffer,
                        started={ first.compareAndSet(0,System.nanoTime()) },
                        moved={ n -> moved.addAndGet(n.toLong()) })
                    last.updateAndGet { previous -> maxOf(previous,System.nanoTime()) }
                }
            }
            while(tasks.any { !it.isCompleted }) {
                val done=moved.get()
                val start=first.get()
                val elapsed=System.nanoTime()-start
                val live=if(start!=0L && done>0 && elapsed>250000000L) throughput(done.toInt(),elapsed) else null
                update(reading.copy(down=if(upload) reading.down else live,up=if(upload)live else null,
                    status="$label · ${plan.lanes} luồng · ${done/MiB}/${bytes/MiB} MiB",
                    progress=((offset+done).toFloat()/(plan.totalMiB*MiB)).coerceAtMost(.999f)))
                delay(150)
            }
            tasks.awaitAll()
        }
        val rate=aggregateSpeed(moved.get(),bytes,last.get()-first.get())
        reading=reading.copy(down=if(upload)reading.down else rate,up=if(upload)rate else null,
            progress=(offset+bytes).toFloat()/(plan.totalMiB*MiB))
    }
    return reading.copy(status="Đo xong · ${plan.totalMiB} MiB · ${plan.lanes} luồng")
}
