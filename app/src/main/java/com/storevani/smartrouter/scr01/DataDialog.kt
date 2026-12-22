package com.storevani.smartrouter.scr01

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
internal fun DataDialog(ledger: DataHistory, info: DeviceInfo, close:()->Unit) {
    var edit by remember { mutableStateOf(false) }
    var count by remember { mutableIntStateOf(7) }
    var manualEntry by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { ledger.sample(true) }
    RouterToolDialog(if(edit) "Cấu hình gói SIM" else "Lịch sử data",close) {
        if (edit) {
            PlanEditor(ledger) { edit=false }
            return@RouterToolDialog
        }
        val report = ledger.report ?: return@RouterToolDialog
        val period = report.window
        Text("${period.start.format(dateFormat)} – ${period.endExclusive.minusDays(1).format(dateFormat)}")
        Label(gb(report.count) + " / ${ledger.limit} GB",18,accent,true)
        LinearProgressIndicator(progress={ (report.count.toFloat()/report.limit).coerceIn(0f,1f) },
            modifier=Modifier.fillMaxWidth())
        Text(if(report.count>report.limit) "Vượt ${gb(report.count-report.limit)}" else "Còn ${gb(report.limit-report.count)}")
        report.level?.let { Text("Đã đạt ngưỡng $it%",color=MaterialTheme.colorScheme.error) }
        if (report.corrected) Text("Đã hiệu chỉnh tổng kỳ theo số bạn nhập.")
        if (report.estimated) Text("Thiếu mẫu · tổng chỉ tính phần ghi nhận. Hãy đối chiếu với nhà mạng.",color=muted)
        Text("Đo dữ liệu di động trên SCR01, không phân biệt SIM khi thay thẻ. Số liệu không dùng để tính cước.",
            style=MaterialTheme.typography.bodySmall,color=muted)
        OutlinedButton(onClick={edit=true}) { Text("Cài hạn mức và chu kỳ") }
        OutlinedTextField(value=manualEntry,onValueChange={ if(it.length<=9) manualEntry=it },
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),
            singleLine=true,label={Text("Đã dùng theo nhà mạng (GB)")})
        val manual = usageCorrection(manualEntry)
        TextButton(enabled=manual!=null && !ledger.unavailable,onClick={confirm=manual}) { Text("Hiệu chỉnh tổng kỳ") }
        confirm?.let { bytes ->
            AlertDialog(onDismissRequest={confirm=null},title={Text("Dùng ${gb(bytes)} cho kỳ này?")},
                text={Text("Chỉ thay đổi tổng kỳ hiện tại. Giữ nguyên lịch sử từng ngày.")},
                confirmButton={TextButton(onClick={
                    runCatching { ledger.reconcile(bytes) }.onFailure { HealthLog.event("Không thể hiệu chỉnh data") }
                    confirm=null; manualEntry=""
                }){Text("Xác nhận")}}, dismissButton={TextButton(onClick={confirm=null}){Text("Hủy")}})
        }
        HorizontalDivider()
        Label("Từ lúc khởi động",15,bold=true)
        Text("↓ ${info.mobileRx}  ·  ↑ ${info.mobileTx}")
        Label("Theo ngày · tối đa 90 ngày",15,bold=true)
        Text("Bỏ khoảng chuyển ngày, khởi động lại hoặc bộ đếm giảm khi thiếu mẫu. * Ngày có khoảng trống.",
            style=MaterialTheme.typography.bodySmall,color=muted)
        report.days.take(count).forEach {
            Text(it.date.format(dateFormat) + if(it.gap) " *" else "", color=muted)
            Text("↓ ${gb(it.rx)}  ·  ↑ ${gb(it.tx)}")
        }
        if (report.days.size>count) TextButton(onClick={count+=14}) { Text("Xem thêm") }
    }
}

@Composable
private fun PlanEditor(ledger:DataHistory,close:()->Unit) {
    var gb by remember { mutableStateOf(ledger.limit.toString()) }
    var day by remember { mutableStateOf(ledger.billingDay.toString()) }
    var rolling by remember { mutableStateOf(ledger.anchor!=null) }
    val today=LocalDate.now(zone)
    var anchor by remember { mutableStateOf((ledger.anchor ?: today).toString()) }
    val first=runCatching { LocalDate.parse(anchor) }.getOrNull()?.takeIf { it<=today && it.year>=1970 }
    val amount=gb.toIntOrNull() ?: 0
    val monthDay=day.toIntOrNull() ?: 0
    OutlinedTextField(gb,{if(it.length<=5 && it.all(Char::isDigit))gb=it},label={Text("Hạn mức (GB)")},
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true)
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        FilterChip(!rolling,{rolling=false},{Text("Tháng")})
        FilterChip(rolling,{rolling=true},{Text("30 ngày")})
    }
    if (rolling) OutlinedTextField(anchor,{if(it.length<=10)anchor=it},
        label={Text("Ngày đầu · yyyy-MM-dd")},singleLine=true)
    else OutlinedTextField(day,{if(it.length<=2 && it.all(Char::isDigit))day=it},label={Text("Ngày bắt đầu (1–31)")},
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true)
    Text("Đổi chu kỳ sẽ bỏ hiệu chỉnh kỳ cũ. Cảnh báo trong ứng dụng tại 50, 80, 90 và 100%. Không tự ngắt mạng.",color=muted)
    Button(enabled=amount in 1..99999 && (if(rolling) first!=null else monthDay in 1..31),onClick={
        ledger.configure(amount,if(rolling) ledger.billingDay else monthDay,if(rolling)first else null)
        close()
    }) { Text("Lưu gói SIM") }
    TextButton(onClick=close){ Text("Hủy") }
}
