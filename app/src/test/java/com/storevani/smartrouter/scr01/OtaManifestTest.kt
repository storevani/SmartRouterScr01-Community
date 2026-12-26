package com.storevani.smartrouter.scr01

import java.io.ByteArrayOutputStream
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class OtaManifestTest {
    private val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val pub = pair.public
    private val data = "sample".toByteArray()
    private val hash = data.sha256Hex()
    private val url = apkUrl("1.6.0")
    private val body = """{"size":6, "versionCode":13,"app":"scr01","channel":"community","name":"1.6.0","notes":"Mới","sha256":"$hash","url":"$url",
        "toolbox":"0.7","toolboxSha256":"$hash","toolboxUrl":"$OTA_BASE/x.exe","toolboxSize":7}"""
    private fun b64(bytes:ByteArray) = Base64.getEncoder().encodeToString(bytes)
    private fun signed(text:String = body):String {
        val bytes = text.toByteArray()
        val sig = Signature.getInstance("SHA256withRSA").run { initSign(pair.private); update(bytes); sign() }
        return """{"signature":"${b64(sig)}","payload":"${b64(bytes)}"}"""
    }
    private fun read(text:String) = verifyOtaManifest(text.toByteArray(),pub)
    private fun reject(action:()->Unit) { assertThrows(Exception::class.java) { action() } }

    @Test fun signedExactBytesAndVerifyDownload() {
        val update=read(signed())
        assertEquals(OtaRelease(13,"1.6.0",6,hash,url,"Mới"),update)
        val out=ByteArrayOutputStream()
        update.copyVerified(data.inputStream(),out) {}
        assertArrayEquals(data,out.toByteArray())
    }

    @Test fun rejectTamperedSignatureDuplicateUnknownKeysAndEncoding() {
        val json=signed()
        listOf(json.replace(b64(body.toByteArray()),b64(body.replace("13","14").toByteArray())),
            json.replaceFirst("=",""), json.replaceFirst("{","""{"payload":"AA==","""),
            json.replaceFirst("{","""{"extra":false,"""),json+"{}", "\uFEFF$json",
            " ".repeat(MANIFEST_MAX)+json).forEach { reject { read(it) } }
        // A feed signed by somebody else must not pass, even when everything else fits.
        val other = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair().public
        reject { verifyOtaManifest(json.toByteArray(),other) }
    }

    @Test fun signedUnexpectedPayloadIsRejected() {
        listOf(body.replace("community","beta"),body.replace("\"name\":\"1.6.0\"","\"name\":\"1.6.1\""),body.replace("\"app\":\"scr01\"","\"app\":\"other\""),
            body.replace(url,"$url?token=0"), body.replace("https:", "http:"),body.replace("storevani/","someone/"),
            body.replace("13","0"),body.replace("13","2100000001"),
            body.replace(":13",":\"13\""),body.replace(":13",":13.0"),
            body.replace(":6",":536870913"),body.replace(":6",":-1"),body.replace(":6",":true"),
            body.replace(hash,hash.uppercase()),body.replaceFirst("{","""{"size":6,"""),
            body.replaceFirst("{","""{"new":1,"""),body+"{}").forEach { reject { read(signed(it)) } }
    }

    @Test fun rejectTruncatedOversizeOrWrongHash() {
        val update=read(signed())
        for (bad in listOf("sampl","samples","samplX")) {
            reject { update.copyVerified(bad.byteInputStream(),ByteArrayOutputStream()) {} }
        }
    }

    @Test fun checkApplicationIdentityAndStrictUpgrade() {
        val u=read(signed())
        assertTrue(u.acceptsApk("a","a",13,12,data,data))
        assertFalse(u.acceptsApk("x","a",13,12,data,data))
        assertFalse(u.acceptsApk("a","a",12,11,data,data))
        assertFalse(u.acceptsApk("a","a",13,13,data,data))
        assertFalse(u.acceptsApk("a","a",13,14,data,data))
        assertFalse(u.acceptsApk("a","a",13,12,null,null))
        assertFalse(u.acceptsApk("a","a",13,12,data,byteArrayOf(1)))
    }
}
