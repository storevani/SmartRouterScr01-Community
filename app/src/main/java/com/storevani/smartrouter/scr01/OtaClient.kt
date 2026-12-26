package com.storevani.smartrouter.scr01

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.storage.StorageManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.PublicKey
import java.security.cert.CertificateFactory
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.*

private val downloadLock = Mutex()

private suspend fun <T> getOta(request: Request, consume: (Response)->T): T = coroutineScope {
    val call = publicOtaClient.newCall(request)
    val cancel = launch(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
        try { awaitCancellation() } finally { call.cancel() }
    }
    try {
        call.execute().use(consume)
    } finally { cancel.cancel() }
}

internal suspend fun Context.latestBeta(): OtaRelease = withContext(Dispatchers.IO) {
    val key = installedKey()
    getOta(otaRequest()) { response ->
        response.validateOtaStatus(true)
        val body = requireNotNull(response.body)
        require(body.contentLength() <= MANIFEST_MAX)
        val bytes = ByteArrayOutputStream()
        val buf = ByteArray(2048)
        val input = body.byteStream()
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            require(bytes.size() + n <= MANIFEST_MAX)
            bytes.write(buf,0,n)
        }
        verifyOtaManifest(bytes.toByteArray(),key)
    }
}

@Suppress("DEPRECATION")
internal fun Context.installedBeta(): PackageInfo =
    packageManager.getPackageInfo(packageName,PackageManager.GET_SIGNING_CERTIFICATES)

@Suppress("DEPRECATION")
private fun Context.verifyArchive(file: File, update: OtaRelease) {
    val candidate = requireNotNull(packageManager.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNING_CERTIFICATES))
    val current = installedBeta()
    fun PackageInfo.signer() = signingInfo?.apkContentsSigners?.singleOrNull()?.toByteArray()
    require(update.acceptsApk(candidate.packageName,packageName,candidate.longVersionCode,
        current.longVersionCode,candidate.signer(),current.signer()))
}

/** The feed must be signed by whoever signed this installed app. */
private fun Context.installedKey(): PublicKey {
    val signer = requireNotNull(installedBeta().signingInfo?.apkContentsSigners?.singleOrNull())
    return CertificateFactory.getInstance("X.509").generateCertificate(signer.toByteArray().inputStream()).publicKey
}

private fun Context.otaFolder() = File(cacheDir,"ota")
private fun Context.partial(update: OtaRelease) = File(otaFolder(),"${update.hash}.part")
internal fun Context.partialSize(update: OtaRelease) = partial(update).length().takeIf { it in 1..update.size } ?: 0

internal suspend fun Context.downloadBeta(update: OtaRelease, progress: (Int)->Unit): File =
    withContext(Dispatchers.IO) {
        downloadLock.withLock {
            require(update.version > installedBeta().longVersionCode)
            val dir = otaFolder().apply { mkdirs() }
            val part = partial(update)
            val complete = File(dir, "beta-${update.hash}.apk")
            dir.listFiles()?.filter { it != part && it != complete && (it.name.endsWith(".part") ||
                it.name.startsWith("beta-")) }?.forEach { it.delete() }
            if (complete.exists()) {
                try {
                    checkBeforeInstall(complete,update)
                    return@withLock complete
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { complete.delete() }
            }
            if (part.length() > update.size) check(part.delete())
            val offset = part.length()
            val storage = getSystemService(StorageManager::class.java)
            val available = storage.getAllocatableBytes(storage.getUuidForPath(dir))
            if (available < update.size - offset + 16L*1024*1024) throw OtaError("Thiếu dung lượng trống.")
            val job = coroutineContext.job
            if (offset < update.size) {
                getOta(otaRequest(update,offset)) { response ->
                    update.receive(part,offset,response) {
                        job.ensureActive()
                        progress(it)
                    }
                }
            }
            ensureActive()
            // Hash the full file, including its previously saved prefix, before Android parses the APK.
            try { verifyBytes(part,update) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                part.delete()
                throw OtaError("APK sai dung lượng hoặc SHA-256. Đã xóa bản tải lỗi.")
            }
            check(part.renameTo(complete))
            try { verifyArchive(complete,update) }
            catch (_: Exception) {
                complete.delete()
                throw OtaError("APK không khớp ứng dụng, phiên bản hoặc chữ ký hiện tại.")
            }
            complete
        }
    }

private suspend fun verifyBytes(file: File, update: OtaRelease) {
    require(file.length() == update.size)
    val job = currentCoroutineContext().job
    file.inputStream().use { input ->
        update.copyVerified(input, object: java.io.OutputStream() {
            override fun write(b: Int) = Unit
            override fun write(b: ByteArray, off: Int, len: Int) = Unit
        }) { job.ensureActive() }
    }
}

internal suspend fun Context.checkBeforeInstall(file: File, update: OtaRelease) = withContext(Dispatchers.IO) {
    verifyBytes(file,update)
    verifyArchive(file,update)
}
