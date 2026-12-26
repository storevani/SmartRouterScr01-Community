package com.storevani.smartrouter.scr01

import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import okhttp3.*

internal class OtaError(message: String) : java.io.IOException(message)

/** GitHub answers a release download with a redirect to its own file host. Nothing else may serve the bytes. */
internal fun trustedHost(url: HttpUrl) = url.isHttps && url.port == 443 &&
    (url.host == "github.com" || url.host.endsWith(".githubusercontent.com"))

// Keep default platform DNS, hostname verification and certificate trust.
internal val publicOtaClient by lazy {
    OkHttpClient.Builder()
        .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
        .followRedirects(true).followSslRedirects(false).retryOnConnectionFailure(false)
        .addNetworkInterceptor { chain ->
            if (!trustedHost(chain.request().url)) throw OtaError("Đã chặn chuyển hướng lạ khi cập nhật.")
            chain.proceed(chain.request())
        }
        .connectTimeout(12,TimeUnit.SECONDS).readTimeout(20,TimeUnit.SECONDS)
        .callTimeout(10,TimeUnit.MINUTES).build()
}

internal fun otaRequest(update: OtaRelease? = null, offset: Long = 0): Request {
    val path = if (update == null) OTA_FEED else apkUrl(update.name)
    require(update?.url == null || update.url == path)
    require(offset == 0L || (update != null && offset in 1 until update.size))
    return Request.Builder().url(path).header("Accept-Encoding","identity").apply {
        if (update == null) header("Cache-Control","no-cache")
        if (offset > 0L) header("Range","bytes=$offset-")
    }.build()
}

internal fun Response.validateOtaStatus(manifest: Boolean) {
    if (code == 404) throw OtaError(if (manifest) "Chưa có thông tin cập nhật trên GitHub. Thử lại sau."
        else "Chưa tìm thấy tệp cập nhật. Thử lại sau.")
    if (isRedirect) throw OtaError("Đã chặn chuyển hướng khi cập nhật.")
    if (code != 200 && (manifest || code != 206)) throw OtaError("Máy chủ trả mã $code. Đã dừng.")
    require(headers("Content-Encoding").all { it.equals("identity",true) })
}

// A 200 after Range replaces the partial file. Only an exact remaining suffix may append.
internal fun OtaRelease.receive(part: File, offset: Long, response: Response, progress: (Int)->Unit) {
    if (response.code == 416) part.delete()
    response.validateOtaStatus(false)
    val append = response.code == 206
    val start = if (append) offset else 0L
    if (append) {
        require(offset in 1 until size && part.length() == offset)
        require(response.headers("Content-Range") == listOf("bytes $offset-${size-1}/$size"))
    } else require(response.headers("Content-Range").isEmpty())
    val body = requireNotNull(response.body)
    require(body.contentLength() == -1L || body.contentLength() == size-start)
    val input = body.byteStream()
    val buffer = ByteArray(65536)
    var position = start
    FileOutputStream(part,append).use { output ->
        while (position < size) {
            val n = input.read(buffer,0,minOf(buffer.size.toLong(),size-position).toInt())
            if (n <= 0) throw EOFException()
            output.write(buffer,0,n)
            position += n
            progress((position*100/size).toInt())
        }
        if (input.read() != -1) {
            part.delete()
            throw OtaError("APK vượt quá dung lượng đã ký.")
        }
    }
}
