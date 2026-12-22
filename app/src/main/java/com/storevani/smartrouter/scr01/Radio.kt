package com.storevani.smartrouter.scr01

import java.util.concurrent.TimeUnit

// Only serving network fields. Do not read subscriber, cell identity or coordinates.
internal fun currentRadio(): ServingRadio? = runCatching {
    val command = """
[ "$(id -u)" = 0 ] || exit 1
getprop gsm.network.type | cut -d, -f1
dumpsys telephony.registry | awk '
    /mServiceState=/ && /domain=PS/ && !seen++ {
        sub(/^.*domain=PS /,"")
        print "PS"
        print
    }
    /mCellInfo=/ {
        if (match($0,/CellInfoNr[^}]+/)) {
            s=substr($0,RSTART,RLENGTH)
            if (s ~ /mRegistered=YES|mCellConnectionStatus=2/) {print "NR";print s}
        }
        exit
    }
' | grep -Eo '^PS$|^NR$|accessNetworkTechnology=[A-Z0-9_]+|registrationState=[A-Z_]+|nrState=[A-Z_]+|isNrAvailable = (true|false)|isEnDcAvailable = (true|false)|mEarfcn=[0-9]+|[mM]?[nN][rR][aA]rfcn[ =]+[0-9]+|mBands=\[[0-9, ]*\]'
    """.trimIndent()
    val p = ProcessBuilder("/system/bin/su","-c",command).start()
    try {
        if (!p.waitFor(5,TimeUnit.SECONDS) || p.exitValue()!=0) return null
        p.inputStream.bufferedReader().use { parseServing(it.readText()) }
    } finally { p.destroyForcibly() }
}.getOrNull()

internal data class ServingRadio(val label:String, val lte:Int?, val lteBand:Int?,
    val nr:Int?, val nrBand:Int?, val connected:Boolean, val available:Boolean) {
    val nrStatus get() = when {
        connected -> "5G đã kết nối"
        available -> "5G sẵn sàng"
        else -> "Chưa kết nối 5G"
    }
}

internal fun parseServing(raw:String):ServingRadio? {
    val rows=raw.lineSequence().map { it.trim() }.toList()
    val ps=rows.drop(1).takeWhile { it!="NR" }
    if ("PS" !in ps) return null
    val nrRows=rows.dropWhile { it!="NR" }
    fun List<String>.bands() = firstOrNull { it.startsWith("mBands=") }
        ?.substringAfter('[')?.substringBefore(']')?.trim()?.toIntOrNull()?.takeIf { it in 1..1024 }
    val access=ps.firstOrNull { it.startsWith("accessNetworkTechnology=") }?.substringAfter('=') ?: rows.first()
    if ("registrationState=HOME" !in ps && "registrationState=ROAMING" !in ps)
        return ServingRadio("Chưa đăng ký",null,null,null,null,false,false)
    val lte=access=="LTE" || access=="LTE_CA"
    val active=access=="NR" || (lte && "nrState=CONNECTED" in ps)
    val available=active || (lte && "nrState=NOT_RESTRICTED" in ps && "isNrAvailable = true" in ps)
    val label=if(lte && available) "4G + 5G NSA" else radioLabel(access,false) ?: return null
    val channel=ps.firstOrNull { it.startsWith("mEarfcn=") }?.substringAfter('=')?.toIntOrNull()
        ?.takeIf { lte && it in 0..262143 }
    val nrData=if (access=="NR") ps+nrRows else nrRows
    val nr=nrData.firstOrNull { it.contains("nrarfcn",true) }?.takeLastWhile { it.isDigit() }
        ?.toIntOrNull()?.takeIf { active && it in 1..3279165 }
    return ServingRadio(label,channel,if(lte) ps.bands() ?: lteBand(channel) else null,
        nr,nrData.bands()?.takeIf { active },active,available)
}

// Downlink EARFCN ranges from 3GPP TS 36.101, table 5.7.3-1. Leave unlisted bands unknown.
internal fun lteBand(earfcn:Int?) = when(earfcn ?: -1) {
    in 0..599 -> 1
    in 600..1199 -> 2
    in 1200..1949 -> 3
    in 1950..2399 -> 4
    in 2400..2649 -> 5
    in 2650..2749 -> 6
    in 2750..3449 -> 7
    in 3450..3799 -> 8
    in 5010..5179 -> 12
    in 5730..5849 -> 17
    in 5850..5999 -> 18
    in 6000..6149 -> 19
    in 6150..6449 -> 20
    in 9210..9659 -> 28
    in 37750..38249 -> 38
    in 38250..38649 -> 39
    in 38650..39649 -> 40
    in 39650..41589 -> 41
    in 41590..43589 -> 42
    else -> null
}

internal fun quality(rsrp:Int?, sinr:Int?=null):String {
    if(rsrp==null || rsrp !in -156..-31) return "chưa có mẫu"
    val power=when { rsrp>=-85 -> 3; rsrp>=-95 -> 2; rsrp>=-105 -> 1; else -> 0 }
    val cap=when { sinr==null || sinr !in -23..40 -> 3; sinr<0 -> 0; sinr<6 -> 1; sinr<15 -> 2; else -> 3 }
    return listOf("kém","trung bình","tốt","rất tốt")[minOf(power,cap)]
}

internal fun ServingRadio.summary(lteDbm:Int?,nrDbm:Int?,sinr:Int?):String = buildList {
    if(label.startsWith("4G")) add("4G " + quality(lteDbm))
    if(connected) add("5G " + quality(nrDbm,sinr)) else if(available) add(nrStatus)
}.joinToString(" · ").ifBlank { label }

internal fun ServingRadio.description(lteDbm:Int?,nrDbm:Int?,sinr:Int?):String = buildList {
    if(label.startsWith("4G")) {
        add("Sóng 4G ${quality(lteDbm)} · ${lteBand?.let { "B$it" } ?: "chưa rõ băng tần"}")
        add("Kênh LTE (EARFCN) · ${lte ?: "chưa có"}")
    }
    if (connected) {
        add("Sóng 5G ${quality(nrDbm,sinr)} · ${nrBand?.let { "n$it" } ?: "chưa rõ băng tần"}")
        add("Kênh NR-ARFCN · ${nr ?: "máy chưa cung cấp"}")
    } else if (available) add("5G sẵn sàng · hiện chỉ kết nối LTE")
    else if (!label.startsWith("4G")) add(label)
}.joinToString("\n")
