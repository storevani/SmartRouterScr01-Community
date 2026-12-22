package com.storevani.smartrouter.scr01

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.YearMonth

class Lunar(table: String) {
    private val months = table.trim().split(',').map(String::toInt).toIntArray()
    fun label(day: LocalDate, compact: Boolean = false): String {
        if (day.year !in 2000..2099) return "—"
        val epoch = day.toEpochDay().toInt()
        val index = months.binarySearch((epoch shl 5) + 31).let { if (it < 0) -it-2 else it }
        if (index < 0) return "—"
        val month = (months[index] and 31) - 12
        val number = epoch - (months[index] shr 5) + 1
        if (compact && number != 1 && day.dayOfMonth != 1) return number.toString()
        val suffix = if (month >= 0) "" else if (compact) "N" else " nhuận"
        return "$number/${kotlin.math.abs(month)}$suffix"
    }
}

@Composable
fun CalendarDialog(today: LocalDate, lunar: Lunar, close: () -> Unit) {
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    val first = month.atDay(1).dayOfWeek.value-1
    androidx.compose.ui.window.Dialog(onDismissRequest=close,
        properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        Panel(Modifier.padding(6.dp).widthIn(max=470.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    TextButton(enabled=month>YearMonth.of(2000,1),onClick={month=month.minusMonths(1)}){Text("‹",fontSize=24.sp)}
                    Label("Tháng ${month.monthValue} · ${month.year}",17,bold=true)
                    TextButton(enabled=month<YearMonth.of(2099,12),onClick={month=month.plusMonths(1)}){Text("›",fontSize=24.sp)}
                }
                Row { listOf("T2","T3","T4","T5","T6","T7","CN").forEach {
                    Box(Modifier.weight(1f), contentAlignment=Alignment.Center){Label(it,12,muted)}
                }}
                repeat((month.lengthOfMonth()+first+6)/7){week ->
                    Row { repeat(7){col ->
                        val n=week*7+col+1-first
                        val day=if(n in 1..month.lengthOfMonth())month.atDay(n) else null
                        Column(Modifier.weight(1f).background(if(day==today) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent, RoundedCornerShape(9.dp)).padding(vertical=3.dp),
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            if(day!=null){
                                Label(n.toString(),14,bold=day==today)
                                Label(lunar.label(day,true),10,violet)
                            }
                        }
                    }}
                }
                Label("Âm lịch màu tím · N là tháng nhuận",12,violet)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    TextButton(onClick={month=YearMonth.from(today)}){Text("Hôm nay")}
                    TextButton(onClick=close){Text("Đóng")}
                }
            }
        }
    }
}
