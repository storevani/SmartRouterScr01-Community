package com.storevani.smartrouter.scr01

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.core.content.edit
import java.time.LocalDate

// Local totals for the mobile line. No SIM identifiers, hostnames, addresses or packet logs.
internal class DataHistory(context: Context) {
    private val store = context.getSharedPreferences("data_history",0)
    private val boot = Settings.Global.getInt(context.contentResolver,Settings.Global.BOOT_COUNT,-1)
    private var sampled = -1L
    var report by mutableStateOf<UsageReport?>(null)
        private set
    var limit by mutableIntStateOf(store.getInt("limit",500))
        private set
    var billingDay by mutableIntStateOf(store.getInt("billingDay",1))
        private set
    var anchor by mutableStateOf(store.getString("anchor",null)?.let(LocalDate::parse))
        private set
    var unavailable by mutableStateOf(false)
        private set

    private fun rows(): List<DayUsage> = store.all.mapNotNull { (key, raw) ->
        if (!key.startsWith("day_") || raw !is String) return@mapNotNull null
        val parts = raw.split(',')
        DayUsage(LocalDate.ofEpochDay(key.drop(4).toLong()),parts[0].toLong(),parts[1].toLong(),parts[2]=="1")
    }

    private fun readPoint(): UsagePoint? {
        if (!store.contains("date")) return null
        return UsagePoint(LocalDate.ofEpochDay(store.getLong("date",0)),store.getInt("boot",-1),
            store.getLong("time",0),store.getLong("rx",0),store.getLong("tx",0))
    }

    fun sample(force: Boolean=false) {
        val elapsed = SystemClock.elapsedRealtime()
        val date = LocalDate.now(zone)
        // 1.5.0 moved to interface counters. The two totals cannot be compared, so start a new baseline.
        val bytes = MobileBytes.read()
        val source = if (bytes.direct) 1 else 0
        val old = readPoint()?.takeIf { store.getInt("source",0) == source }
        if (!force && old?.date==date && sampled>=0 && elapsed-sampled < 60_000L) return
        sampled = elapsed
        val point=UsagePoint(date,boot,elapsed,bytes.rx,bytes.tx)
        val delta=usageDelta(old,point)
        unavailable=delta==null
        if(delta!=null) {
            val day = date.toEpochDay()
            val previous = rows().firstOrNull { it.date==date }
            val rx = (previous?.rx ?: 0L)+delta.rx
            val tx = (previous?.tx ?: 0L)+delta.tx
            val gap = delta.gap || previous?.gap==true
            store.edit {
                putLong("time",elapsed)
                putInt("boot",boot)
                putInt("source",source)
                putLong("date",day)
                putLong("rx",point.rx)
                putLong("tx",point.tx)
                putString("day_$day","$rx,$tx,${if(gap) 1 else 0}")
                if (delta.gap && store.getLong("since",-1)==day) putBoolean("afterGap",true)
                if(old?.date!=date) {
                    store.all.keys.filter { it.startsWith("day_") && it.drop(4).toLong() < day-89 }
                        .forEach { remove(it) }
                }
            }
        }
        compute(date)
    }

    private fun compute(date:LocalDate) {
        val cycle = anchor?.takeIf { it<=date }?.let { SimBillingCycle.Every30Days(it) }
            ?: SimBillingCycle.Monthly(billingDay)
        val plan = SimDataPlan(cycle,limit*GB)
        val start=cycle.windowAt(date)!!.start.toEpochDay()
        val correction = store.getLong("adjustment",0).takeIf { store.getLong("period",-1)==start }
        val since = correction?.let { LocalDate.ofEpochDay(store.getLong("since",start)) }
        val result = usageReport(date,plan,rows(),correction,since)
        report = result.copy(estimated = result.estimated || unavailable ||
            (correction != null && store.getBoolean("afterGap",false)))
        val threshold = result.level ?: return
        if (store.getLong("alertPeriod",-1)!=start || threshold > store.getInt("alert",0)) {
            store.edit { putLong("alertPeriod",start); putInt("alert",threshold) }
            HealthLog.event("SIM đã đạt $threshold% mốc data")
        }
    }

    fun configure(gb:Int, day:Int, first:LocalDate?) {
        require(gb in 1..99999 && day in 1..31 && (first==null || first<=LocalDate.now(zone)))
        val changed = day!=billingDay || first!=anchor
        store.edit {
            if(changed) { remove("period"); remove("since"); remove("adjustment"); remove("afterGap") }
            if(changed || gb!=limit) remove("alertPeriod")
            putInt("limit",gb)
            putInt("billingDay",day)
            putString("anchor",first?.toString())
        }
        limit=gb
        billingDay=day
        anchor=first
        sample(true)
    }

    fun reconcile(bytes: Long) {
        require(bytes in 0..100000L*GB)
        sample(true)
        check(!unavailable)
        val snapshot=requireNotNull(report)
        val date=LocalDate.now(zone)
        val recorded=snapshot.days.filter { it.date in snapshot.window.start..date }.sumOf { it.total }
        store.edit {
            putLong("period",snapshot.window.start.toEpochDay())
            putLong("since",date.toEpochDay())
            putLong("adjustment",bytes-recorded)
            putBoolean("afterGap",false)
        }
        compute(date)
    }
}
