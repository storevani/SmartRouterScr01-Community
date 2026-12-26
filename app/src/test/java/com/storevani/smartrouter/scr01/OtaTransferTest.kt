package com.storevani.smartrouter.scr01

import java.io.File
import java.io.ByteArrayOutputStream
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OtaTransferTest {
    @get:Rule val folder = TemporaryFolder()
    private val data="abcdef".toByteArray()
    private val update=OtaRelease(14,"1.6.0",6,data.sha256Hex(),apkUrl("1.6.0"))
    private fun response(code:Int, text:String, range:String?=null) = Response.Builder()
        .request(otaRequest(update)).protocol(Protocol.HTTP_1_1).code(code).message("test")
        .body(text.toResponseBody()).apply { if(range!=null)header("Content-Range",range) }.build()
    private fun prefix()=folder.newFile().apply { writeText("abc") }
    private fun verify(file:File) {
        file.inputStream().use { update.copyVerified(it,ByteArrayOutputStream()) {} }
    }
    @Test fun onlyGithubOverHttps() {
        assertFalse(publicOtaClient.followSslRedirects)
        assertSame(Dns.SYSTEM,publicOtaClient.dns)
        assertTrue(publicOtaClient.connectionSpecs.all { it.isTls })
        assertEquals(OTA_FEED,otaRequest().url.toString())
        for (good in listOf(OTA_FEED,"https://release-assets.githubusercontent.com/a?sig=1")) assertTrue(trustedHost(good.toHttpUrl()))
        for (bad in listOf("http://github.com/","https://github.com.example.net/","https://githubusercontent.com.evil.net/",
            "https://evilgithubusercontent.com/","https://github.com:8443/")) assertFalse(bad,trustedHost(bad.toHttpUrl()))
        assertEquals("bytes=3-",otaRequest(update,3).header("Range"))
        assertThrows(Exception::class.java) { otaRequest(update.copy(url=update.url.replace("https:","http:"))) }
        for(code in listOf(301,302,303,307,308,404,500)) {
            assertThrows(OtaError::class.java) { response(code,"").validateOtaStatus(true) }
        }
    }
    @Test fun appendOnlyExactSuffix() {
        val part=prefix()
        update.receive(part,3,response(206,"def","bytes 3-5/6")) {}
        verify(part)
        assertArrayEquals(data,part.readBytes())
    }
    @Test fun serverIgnoringRangeReplacesPrefix() {
        val part=prefix().apply { writeText("bad") }
        update.receive(part,3,response(200,"abcdef")) {}
        verify(part)
    }
    @Test fun missingOrWrongRangesAndEncodingLeaveOriginalUntouched() {
        val part=prefix()
        for (header in listOf(null,"bytes 2-5/6","bytes 3-4/6","bytes 3-5/7","bytes 3-5/*")) {
            assertThrows(Exception::class.java) { update.receive(part,3,response(206,"def",header)) {} }
            assertEquals("abc",part.readText())
        }
        val encoded=response(206,"def","bytes 3-5/6").newBuilder().header("Content-Encoding","gzip").build()
        assertThrows(Exception::class.java) { update.receive(part,3,encoded) {} }
        assertThrows(Exception::class.java) { update.receive(part,3,response(206,"de","bytes 3-5/6")) {} }
        assertEquals("abc",part.readText())
        assertThrows(OtaError::class.java) { update.receive(part,3,response(416,"")) {} }
        assertFalse(part.exists())
    }
    @Test fun cachedPrefixAlsoCoveredByDigest() {
        val part=prefix().apply { writeText("bad") }
        update.receive(part,3,response(206,"def","bytes 3-5/6")) {}
        assertThrows(Exception::class.java) { verify(part) }
    }
    @Test fun themesKeepIdentityAndRestore() {
        assertTrue(darkTheme(0,true))
        assertFalse(darkTheme(0,false))
        for (id in 1..6) {
            val expected = when(id) { 1,2 -> Season.CLASSIC; 3,4 -> Season.NOEL; else -> Season.TET }
            assertEquals(expected,season(id))
            for (system in listOf(true,false)) assertEquals(id%2==0,darkTheme(id,system))
            val settings=RouterSettings(theme=id)
            assertEquals(settings,decodeSettings(settings.encode(),RouterSettings()))
            assertTrue(settings.preview().contains(themeNames[id]))
        }
        assertThrows(Exception::class.java) { RouterSettings(theme=7) }
    }
}
