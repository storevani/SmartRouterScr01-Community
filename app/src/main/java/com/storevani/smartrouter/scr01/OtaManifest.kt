package com.storevani.smartrouter.scr01

import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.InputStream
import java.io.OutputStream
import java.io.StringReader
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.util.Base64

// Updates come from the public releases of the Community repository. The feed is signed with the key that signs the APK,
// so an installed app needs no other key, and a build signed by anyone else rejects this feed.
internal const val OTA_BASE = "https://github.com/storevani/SmartRouterScr01-Community/releases"
internal const val OTA_FEED = "$OTA_BASE/latest/download/update.json"
internal const val MANIFEST_MAX = 16384
internal fun apkUrl(name: String) = "$OTA_BASE/download/v$name/SmartRouter-SCR01-$name.apk"
internal data class OtaRelease(val version: Long, val name: String, val size: Long, val hash: String, val url: String,
                               val notes: String = "")
internal fun ByteArray.sha256Hex() = MessageDigest.getInstance("SHA-256").digest(this).hexDigest()
private fun ByteArray.hexDigest() = joinToString("") { "%02x".format(it) }

// The signed bytes are never reserialized. Do not use a map parser that drops duplicate keys.
internal fun otaFields(bytes: ByteArray, strings: Set<String>, numbers: Set<String> = emptySet()): Map<String,String> {
    require(bytes.size in 1..MANIFEST_MAX)
    val text = bytes.decodeToString(throwOnInvalidSequence = true)
    require(!text.startsWith('\uFEFF'))
    val fields = mutableMapOf<String,String>()
    JsonReader(StringReader(text)).use { reader ->
        reader.strictness = Strictness.STRICT
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            require(name !in fields)
            val numeric = name in numbers
            require(numeric || name in strings)
            require(reader.peek() == if (numeric) JsonToken.NUMBER else JsonToken.STRING)
            val value = reader.nextString()
            if (numeric) require(value.matches(Regex("[1-9][0-9]{0,9}")))
            fields[name] = value
        }
        reader.endObject()
        require(reader.peek() == JsonToken.END_DOCUMENT && fields.keys == strings + numbers)
    }
    return fields
}

internal fun decodeOtaBase64(text: String): ByteArray = Base64.getDecoder().decode(text).also {
    require(Base64.getEncoder().encodeToString(it) == text)
}

private val feedTexts = setOf("app","channel","name","notes","sha256","url","toolbox","toolboxSha256","toolboxUrl")
private val feedNumbers = setOf("versionCode","size","toolboxSize")

internal fun verifyOtaManifest(bytes: ByteArray, key: PublicKey): OtaRelease {
    val env = otaFields(bytes, setOf("payload","signature"))
    val payload = decodeOtaBase64(env.getValue("payload"))
    val signature = decodeOtaBase64(env.getValue("signature"))
    require(Signature.getInstance("SHA256withRSA").run { initVerify(key); update(payload); verify(signature) })
    // The desktop Toolbox reads its own fields from the same feed.
    val m = otaFields(payload, feedTexts, feedNumbers)
    require(m["app"] == "scr01" && m["channel"] == "community")
    val version = m.getValue("versionCode").toLong()
    val name = m.getValue("name")
    val size = m.getValue("size").toLong()
    val hash = m.getValue("sha256")
    require(name.matches(Regex("[0-9]{1,3}(\\.[0-9]{1,3}){2}")))
    require(version in 1..2100000000L && size in 1..536870912L && hash.matches(Regex("[0-9a-f]{64}")))
    require(m["url"] == apkUrl(name))
    return OtaRelease(version, name, size, hash, apkUrl(name), m.getValue("notes").take(800))
}

internal fun OtaRelease.copyVerified(input: InputStream, output: OutputStream, progress: (Long) -> Unit) {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(65536)
    var total = 0L
    while (total < size) {
        val n = input.read(buffer, 0, minOf(size-total,buffer.size.toLong()).toInt())
        require(n > 0)
        digest.update(buffer,0,n)
        output.write(buffer,0,n)
        total += n
        progress(total)
    }
    require(input.read() == -1 && digest.digest().hexDigest() == hash)
}

internal fun OtaRelease.acceptsApk(id: String?, expected: String, code: Long, current: Long,
                                  signer: ByteArray?, installed: ByteArray?): Boolean =
    id == expected && code == version && code > current && signer != null &&
        signer.isNotEmpty() && installed != null && signer.contentEquals(installed)
