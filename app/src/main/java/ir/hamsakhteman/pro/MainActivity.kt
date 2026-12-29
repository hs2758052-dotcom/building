package ir.hamsakhteman.pro

import android.content.Intent
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF14243A)
private val Teal = Color(0xFF16A6A1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashReporter(applicationContext)
        val db = BuildingDb(this)
        setContent {
            var dark by remember { mutableStateOf(false) }
            val scheme = if (dark) darkColorScheme(primary = Color(0xFF5DD6CE), secondary = Teal) else lightColorScheme(primary = Navy, secondary = Teal, background = Color(0xFFF5F7FA))
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { BuildingApp(db, dark, { dark = it }) }
            }
        }
    }
}

@Composable
private fun BuildingApp(db: BuildingDb, dark: Boolean, onDark: (Boolean) -> Unit) {
    val context = LocalContext.current
    var page by remember { mutableStateOf("خانه") }
    var units by remember { mutableStateOf(db.allUnits()) }
    var showAdd by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<UnitRecord?>(null) }
    Scaffold(
        topBar = {
            Row(Modifier.fillMaxWidth().background(Navy).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("هم‌ساختمان Pro", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("مدیریت هوشمند ساختمان", color = Color(0xFFB8C7D9), fontSize = 12.sp)
                }
                Text("●", color = Teal, fontSize = 20.sp)
            }
        },
        bottomBar = {
            NavigationBar {
                listOf("خانه" to "⌂", "واحدها" to "▦", "پیامک" to "✉", "تنظیمات" to "⚙").forEach { item ->
                    NavigationBarItem(selected = page == item.first, onClick = { page = item.first }, icon = { Text(item.second, fontSize = 19.sp) }, label = { Text(item.first) })
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            when (page) {
                "خانه" -> {
                    Text("سلام مدیر ساختمان 👋", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("خلاصه وضعیت ساختمان شما", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryCard("تعداد واحدها", units.size.toString(), Modifier.weight(1f))
                        SummaryCard("جمع شارژ ماهانه", money(units.sumOf { it.monthlyCharge }), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("واحدهای ثبت‌شده", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { page = "واحدها" }) { Text("مشاهده همه") }
                    }
                    if (units.isEmpty()) EmptyState("هنوز واحدی ثبت نشده است", "از بخش واحدها، اولین واحد ساختمان را اضافه کنید.")
                    else units.take(3).forEach { UnitRow(it) { selected = it } }
                }
                "واحدها" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("مدیریت واحدها", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Button(onClick = { showAdd = true }, enabled = units.size < 9) { Text("＋ افزودن") }
                    }
                    Text("اطلاعات ساکنان و شارژ هر واحد", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    if (units.isEmpty()) EmptyState("لیست واحدها خالی است", "برای شروع، واحدهای ساختمان را ثبت کنید.")
                    else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(units, key = { it.id }) { u -> UnitRow(u) { selected = u } } }
                }
                "پیامک" -> {
                    Text("مرکز پیامک", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("ارسال از سیم‌کارت یا اتصال پنل پیامکی", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(18.dp))
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ارسال با سیم‌کارت", fontWeight = FontWeight.Bold)
                            Text("متن پیامک در برنامه پیام‌رسان گوشی آماده می‌شود و ارسال نهایی با تأیید مدیر انجام می‌شود.")
                            Button(onClick = {
                                val first = units.firstOrNull()
                                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + (first?.phone ?: ""))).putExtra("sms_body", "ساکن محترم، لطفاً نسبت به پرداخت شارژ ساختمان اقدام فرمایید.")
                                runCatching { context.startActivity(intent) }
                            }, modifier = Modifier.fillMaxWidth()) { Text("آماده‌سازی پیامک برای اولین واحد") }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("اتصال پنل پیامکی", fontWeight = FontWeight.Bold)
                            Text("برای اتصال واقعی باید نام سرویس‌دهنده و قالب API آن مشخص شود.")
                            OutlinedButton(onClick = { page = "تنظیمات" }, modifier = Modifier.fillMaxWidth()) { Text("تنظیمات اتصال") }
                        }
                    }
                }
                else -> {
                    Text("تنظیمات برنامه", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("ظاهر برنامه", fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("حالت تاریک", modifier = Modifier.weight(1f))
                                Switch(checked = dark, onCheckedChange = onDark)
                            }
                            HorizontalDivider()
                            Text("واحد پول: تومان", modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider()
                            Text("ذخیره‌سازی: فقط روی همین گوشی", modifier = Modifier.padding(vertical = 12.dp))
                        }
                    }
                    Text("نسخه 1.0.0 • نسخه آزمایشی اولیه", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
    }
    if (showAdd) AddUnitDialog({ showAdd = false }) { n, r, p, a, c ->
        db.saveUnit(n, r, p, a, c); units = db.allUnits(); showAdd = false
    }
    selected?.let { u ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("واحد " + u.number) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("ساکن: " + u.resident)
                Text("موبایل: " + u.phone.ifBlank { "ثبت نشده" })
                Text("متراژ: " + u.area + " متر")
                Text("شارژ ماهانه: " + money(u.monthlyCharge) + " تومان")
            } },
            confirmButton = { TextButton(onClick = {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + u.phone)).putExtra("sms_body", "ساکن محترم واحد " + u.number + "، یادآوری پرداخت شارژ ساختمان.")
                runCatching { context.startActivity(intent) }
            }) { Text("ارسال پیامک") } },
            dismissButton = { TextButton(onClick = { db.deleteUnit(u.id); units = db.allUnits(); selected = null }) { Text("حذف واحد") } }
        )
    }
}

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable
private fun UnitRow(unit: UnitRecord, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(Color(0xFFE2F5F3), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Text(unit.number, color = Color(0xFF087F79), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(unit.resident, fontWeight = FontWeight.Bold)
                Text("واحد " + unit.number + " • " + unit.phone, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Text(money(unit.monthlyCharge), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}
@Composable
private fun EmptyState(title: String, subtitle: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 34.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🏢", fontSize = 38.sp)
            Spacer(Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}
@Composable
private fun AddUnitDialog(onDismiss: () -> Unit, onSave: (String, String, String, Int, Long) -> Unit) {
    var number by remember { mutableStateOf("") }
    var resident by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var charge by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افزودن واحد جدید") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(number, { number = it }, label = { Text("شماره واحد") }, singleLine = true)
            OutlinedTextField(resident, { resident = it }, label = { Text("نام ساکن / مالک") }, singleLine = true)
            OutlinedTextField(phone, { phone = it }, label = { Text("شماره موبایل") }, singleLine = true)
            OutlinedTextField(area, { area = it }, label = { Text("متراژ (متر)") }, singleLine = true)
            OutlinedTextField(charge, { charge = it }, label = { Text("شارژ ماهانه (تومان)") }, singleLine = true)
        } },
        confirmButton = { Button(onClick = {
            if (number.isNotBlank() && resident.isNotBlank()) onSave(number.trim(), resident.trim(), phone.trim(), area.toIntOrNull() ?: 0, charge.toLongOrNull() ?: 0L)
        }, enabled = number.isNotBlank() && resident.isNotBlank()) { Text("ذخیره واحد") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
private fun money(value: Long): String = "%,d".format(value)

private fun installCrashReporter(context: Context) {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        try {
            val report = buildString {
                appendLine("هم‌ساختمان Pro - گزارش خطا")
                appendLine("Android SDK: ${android.os.Build.VERSION.SDK_INT}")
                appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                appendLine("Thread: ${thread.name}")
                appendLine()
                append(error.stackTraceToString())
            }
            context.openFileOutput("last_crash.txt", Context.MODE_PRIVATE).use { it.write(report.toByteArray(Charsets.UTF_8)) }
            val intent = Intent(context, CrashReportActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            context.startActivity(intent)
            android.os.SystemClock.sleep(700)
        } catch (_: Throwable) { }
        previous?.uncaughtException(thread, error)
    }
}

class CrashReportActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = runCatching { openFileInput("last_crash.txt").bufferedReader().use { it.readText() } }
            .getOrElse { "گزارش خطا ذخیره نشد." }
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
            setBackgroundColor(android.graphics.Color.WHITE)
        }
        root.addView(android.widget.TextView(this).apply {
            text = "برنامه هنگام اجرا با خطا روبه‌رو شد"
            textSize = 20f
            setTextColor(android.graphics.Color.BLACK)
        })
        root.addView(android.widget.TextView(this).apply {
            text = "برای پیدا کردن علت بسته‌شدن، گزارش زیر را ارسال کنید."
            textSize = 15f
            setTextColor(android.graphics.Color.DKGRAY)
            setPadding(0, 20, 0, 20)
        })
        root.addView(android.widget.ScrollView(this).apply {
            addView(android.widget.TextView(this@CrashReportActivity).apply {
                text = report
                textSize = 12f
                setTextColor(android.graphics.Color.BLACK)
                setTextIsSelectable(true)
            })
        }, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(android.widget.Button(this).apply {
            text = "اشتراک‌گذاری گزارش خطا"
            setOnClickListener {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
                startActivity(Intent.createChooser(send, "ارسال گزارش خطا"))
            }
        })
        setContentView(root)
    }
}
