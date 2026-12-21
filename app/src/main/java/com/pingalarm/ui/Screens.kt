package com.pingalarm.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pingalarm.engine.TextUtils
import com.pingalarm.model.Contact
import com.pingalarm.model.Rule
import com.pingalarm.service.AlarmService
import com.pingalarm.service.RuntimeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToInt

private val messengers = listOf(
    "org.telegram.messenger" to "Telegram",
    "com.whatsapp" to "WhatsApp",
    "com.google.android.apps.messaging" to "پیامک (Messages)",
    "com.discord" to "Discord",
    "com.instagram.android" to "Instagram",
    "com.facebook.orca" to "Messenger",
    "com.viber.voip" to "Viber",
    "org.thoughtcrime.securesms" to "Signal",
)

fun hasListenerAccess(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

fun formatTime(millis: Long): String =
    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(millis))

@Composable
fun PingApp(vm: AppViewModel = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        "خانه" to Icons.Filled.Home,
        "مخاطبان" to Icons.Filled.Person,
        "تاریخچه" to Icons.Filled.Notifications,
    )
    LaunchedEffect(tab) { vm.refreshHistory() }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { inner ->
        Box(Modifier.padding(inner)) {
            when (tab) {
                0 -> HomeScreen(vm)
                1 -> ContactsScreen(vm)
                else -> HistoryScreen(vm)
            }
        }
    }
}

@Composable
fun HomeScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val history by vm.history.collectAsState()

    var hasAccess by remember { mutableStateOf(hasListenerAccess(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasAccess = hasListenerAccess(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val last = history.firstOrNull()
    val activeCount = settings.contacts.count { it.enabled }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("وضعیت سرویس", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        !hasAccess -> "نیازمند مجوز: دسترسی اعلان‌ها خاموش است"
                        RuntimeState.soundError -> "آخرین پخش ناموفق بود (فایل صوتی در دسترس نیست)"
                        settings.globalEnabled -> "فعال"
                        else -> "غیرفعال (کلید اصلی خاموش است)"
                    }
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("آلارم‌ها", style = MaterialTheme.typography.titleMedium)
                    Text("مخاطبان فعال: $activeCount از ${settings.contacts.size}")
                }
                Switch(checked = settings.globalEnabled, onCheckedChange = vm::setGlobalEnabled)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("آخرین اعلان تشخیص‌داده‌شده", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (last == null) "هنوز چیزی تشخیص داده نشده"
                    else "${last.contactName} از ${last.packageName} · ${formatTime(last.timeMillis)}"
                )
            }
        }

        if (!hasAccess) {
            Button(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("فعال‌سازی دسترسی اعلان‌ها") }
        }

        Button(
            onClick = {
                val c = settings.contacts.firstOrNull { it.enabled }
                if (c == null) Toast.makeText(context, "اول یک مخاطب فعال اضافه کن", Toast.LENGTH_SHORT).show()
                else AlarmService.start(context, c.id)
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("تست آلارم") }

        OutlinedButton(onClick = { AlarmService.stop(context) }, modifier = Modifier.fillMaxWidth()) {
            Text("توقف آلارم")
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("نکته برای Redmi Note 13 و HyperOS", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Autostart را روشن کن، بخش Battery saver برنامه را روی «No restrictions» بگذار، " +
                        "و برنامه را در Recents قفل کن. بدون این‌ها HyperOS سرویس را می‌بندد."
                )
            }
        }
    }
}

@Composable
fun ContactsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()

    var editing by remember { mutableStateOf<Contact?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var ruleFor by remember { mutableStateOf<Contact?>(null) }
    var editingRule by remember { mutableStateOf<Rule?>(null) }
    var soundFor by remember { mutableStateOf<String?>(null) }

    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = soundFor
        if (uri != null && id != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            settings.contacts.find { it.id == id }?.let { c ->
                vm.upsertContact(c.copy(profile = c.profile.copy(soundUri = uri.toString())))
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(onClick = { showNew = true }, modifier = Modifier.fillMaxWidth()) { Text("افزودن مخاطب") }
        }
        if (settings.contacts.isEmpty()) {
            item { Text("هنوز مخاطبی نداری.") }
        }
        items(settings.contacts, key = { it.id }) { c ->
            val rules = settings.rules.filter { it.contactId == c.id }
            val p = c.profile
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Switch(checked = c.enabled, onCheckedChange = { vm.upsertContact(c.copy(enabled = it)) })
                    }
                    Text(
                        "صدا: ${if (p.soundUri != null) "فایل انتخابی" else "آلارم پیش‌فرض"} · " +
                            "حجم ${(p.volume * 100).toInt()}% · " +
                            "مدت ${if (p.durationSec == 0) "تا توقف دستی" else "${p.durationSec} ثانیه"} · " +
                            "تکرار ${if (p.repeatCount <= 0) "نامحدود" else p.repeatCount.toString()}"
                    )
                    rules.forEach { r ->
                        Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = .25f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.name, style = MaterialTheme.typography.titleSmall)
                                val appLabel = if (r.packages.isEmpty()) "همه برنامه‌ها" else r.packages.size.toString() + " برنامه"
                                val dayLabel = if (r.weekdays.isEmpty()) "همه روزها" else r.weekdays.size.toString() + " روز"
                                Text(appLabel + " · اولویت " + r.priority + " · " + dayLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = r.enabled, onCheckedChange = { vm.upsertRule(r.copy(enabled = it)) })
                            IconButton(onClick = { ruleFor = c; editingRule = r }) { Icon(Icons.Filled.Edit, contentDescription = "ویرایش قانون") }
                            IconButton(onClick = { vm.deleteRule(r.id) }) { Icon(Icons.Filled.Delete, contentDescription = "حذف قانون") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { soundFor = c.id; soundPicker.launch(arrayOf("audio/*")) }) { Text("صدا") }
                        TextButton(onClick = { ruleFor = c }) { Text("قانون") }
                        TextButton(onClick = { editing = c }) { Text("ویرایش") }
                        TextButton(onClick = { vm.deleteContact(c.id) }) { Text("حذف") }
                    }
                }
            }
        }
    }

    if (showNew) {
        ContactDialog(
            initial = null,
            onSave = { vm.upsertContact(it); showNew = false },
            onDismiss = { showNew = false },
        )
    }
    editing?.let { c ->
        ContactDialog(initial = c, onSave = { vm.upsertContact(it); editing = null }, onDismiss = { editing = null })
    }
    ruleFor?.let { c ->
        RuleDialog(contact = c, initial = editingRule,
            onSave = { vm.upsertRule(it); ruleFor = null; editingRule = null },
            onDismiss = { ruleFor = null; editingRule = null })
    }
}

@Composable
fun ContactDialog(initial: Contact?, onSave: (Contact) -> Unit, onDismiss: () -> Unit) {
    val base = initial ?: Contact(id = UUID.randomUUID().toString(), name = "")
    var name by remember { mutableStateOf(base.name) }
    var aliases by remember { mutableStateOf(base.aliases.joinToString(", ")) }
    var volume by remember { mutableFloatStateOf(base.profile.volume) }
    var durationText by remember { mutableStateOf(base.profile.durationSec.toString()) }
    var repeatText by remember { mutableStateOf(base.profile.repeatCount.toString()) }
    var delayText by remember { mutableStateOf(base.profile.delayMs.toString()) }
    var vibrate by remember { mutableStateOf(base.profile.vibrate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "مخاطب جدید" else "ویرایش مخاطب") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام دقیقاً مثل پیام‌رسان") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = aliases,
                    onValueChange = { aliases = it },
                    label = { Text("نام‌های دیگر (با کاما)") },
                    singleLine = true,
                )
                Text("حجم پخش: ${(volume * 100).toInt()}%")
                Slider(value = volume, onValueChange = { volume = it }, valueRange = 0f..1f)
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it },
                    label = { Text("مدت (ثانیه، ۰ = تا توقف دستی)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = repeatText,
                    onValueChange = { repeatText = it },
                    label = { Text("تعداد تکرار (۰ = نامحدود)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = delayText,
                    onValueChange = { delayText = it },
                    label = { Text("تأخیر قبل از پخش (میلی‌ثانیه)") },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("لرزش", modifier = Modifier.weight(1f))
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        base.copy(
                            name = name.trim(),
                            aliases = aliases.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                            profile = base.profile.copy(
                                volume = volume,
                                durationSec = durationText.toIntOrNull()?.coerceAtLeast(0) ?: 30,
                                repeatCount = repeatText.toIntOrNull()?.coerceAtLeast(0) ?: 1,
                                delayMs = delayText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                                vibrate = vibrate,
                            ),
                        )
                    )
                },
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}

@Composable
fun RuleDialog(contact: Contact, initial: Rule? = null, onSave: (Rule) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val base = initial ?: Rule(id = UUID.randomUUID().toString(), contactId = contact.id, name = "")
    var name by remember(initial?.id) { mutableStateOf(base.name) }
    var keyword by remember(initial?.id) { mutableStateOf(base.keyword.orEmpty()) }
    var start by remember(initial?.id) { mutableStateOf(base.startMinute?.let { "%02d:%02d".format(it / 60, it % 60) }.orEmpty()) }
    var end by remember(initial?.id) { mutableStateOf(base.endMinute?.let { "%02d:%02d".format(it / 60, it % 60) }.orEmpty()) }
    var groups by remember(initial?.id) { mutableStateOf(base.allowGroups) }
    var notSilent by remember(initial?.id) { mutableStateOf(base.requireNotSilent) }
    var firstOnly by remember(initial?.id) { mutableStateOf(base.firstInWindowMinutes != null) }
    var firstWindow by remember(initial?.id) { mutableStateOf((base.firstInWindowMinutes ?: 10).toString()) }
    var apps by remember(initial?.id) { mutableStateOf(base.packages) }
    var weekdays by remember(initial?.id) { mutableStateOf(base.weekdays) }
    var priority by remember(initial?.id) { mutableIntStateOf(base.priority.coerceIn(0, 10)) }
    var enabled by remember(initial?.id) { mutableStateOf(base.enabled) }
    var error by remember { mutableStateOf<String?>(null) }
    val dayLabels = listOf(6 to "ش", 7 to "ی", 1 to "د", 2 to "س", 3 to "چ", 4 to "پ", 5 to "ج")
    fun chooseTime(value: String, onChosen: (String) -> Unit) {
        val parts = value.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        android.app.TimePickerDialog(context, { _, hour, minute -> onChosen("%02d:%02d".format(hour, minute)) }, h, m, true).show()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text((if (initial == null) "قانون جدید برای " else "ویرایش قانون ") + contact.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام قانون") }, singleLine = true)
                OutlinedTextField(value = keyword, onValueChange = { keyword = it }, label = { Text("کلمه کلیدی (اختیاری)") }, singleLine = true)
                Text("بازه زمانی (اختیاری)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { chooseTime(start) { start = it } }, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Schedule, null); Text(if (start.isBlank()) "از ساعت" else start) }
                    OutlinedButton(onClick = { chooseTime(end) { end = it } }, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Schedule, null); Text(if (end.isBlank()) "تا ساعت" else end) }
                }
                if (start.isNotBlank() || end.isNotBlank()) TextButton(onClick = { start = ""; end = "" }) { Text("حذف محدودیت زمانی") }
                Text("برنامه‌های مجاز؛ انتخاب نکردن یعنی همهٔ برنامه‌ها", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    messengers.take(4).forEach { (pkg, label) -> FilterChip(selected = pkg in apps, onClick = { apps = if (pkg in apps) apps - pkg else apps + pkg }, label = { Text(label) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    messengers.drop(4).forEach { (pkg, label) -> FilterChip(selected = pkg in apps, onClick = { apps = if (pkg in apps) apps - pkg else apps + pkg }, label = { Text(label) }) }
                }
                Text("روزهای فعال؛ خالی = همهٔ روزها", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayLabels.take(4).forEach { (day, label) -> FilterChip(selected = day in weekdays, onClick = { weekdays = if (day in weekdays) weekdays - day else weekdays + day }, label = { Text(label) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayLabels.drop(4).forEach { (day, label) -> FilterChip(selected = day in weekdays, onClick = { weekdays = if (day in weekdays) weekdays - day else weekdays + day }, label = { Text(label) }) }
                    FilterChip(selected = weekdays.isEmpty(), onClick = { weekdays = emptySet() }, label = { Text("همه") })
                }
                Text("اولویت قانون: " + priority + " از ۱۰", style = MaterialTheme.typography.titleSmall)
                Slider(value = priority.toFloat(), onValueChange = { priority = it.roundToInt() }, valueRange = 0f..10f, steps = 9)
                ToggleRow("قانون فعال باشد", enabled) { enabled = it }
                ToggleRow("گروه‌ها هم بررسی شوند", groups) { groups = it }
                ToggleRow("فقط وقتی گوشی بی‌صدا نیست", notSilent) { notSilent = it }
                ToggleRow("فقط اولین پیام در بازه", firstOnly) { firstOnly = it }
                if (firstOnly) OutlinedTextField(value = firstWindow, onValueChange = { firstWindow = it.filter(Char::isDigit).take(3) }, label = { Text("فاصله (دقیقه، ۱ تا ۱۲۰)") }, singleLine = true)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = if (start.isBlank()) null else TextUtils.parseHm(start)
                val e = if (end.isBlank()) null else TextUtils.parseHm(end)
                if (name.isBlank()) { error = "برای قانون یک نام انتخاب کن."; return@TextButton }
                if ((start.isNotBlank() || end.isNotBlank()) && (s == null || e == null)) { error = "برای بازهٔ زمانی، هر دو ساعت را انتخاب کن."; return@TextButton }
                val cooldown = firstWindow.toIntOrNull()
                if (firstOnly && (cooldown == null || cooldown !in 1..120)) { error = "فاصله باید بین ۱ تا ۱۲۰ دقیقه باشد."; return@TextButton }
                onSave(base.copy(name = name.trim(), enabled = enabled, priority = priority, packages = apps, weekdays = weekdays,
                    keyword = keyword.trim().ifEmpty { null }, startMinute = s, endMinute = e, allowGroups = groups,
                    requireNotSilent = notSilent, firstInWindowMinutes = if (firstOnly) cooldown else null))
            }) { Text("ذخیره قانون") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun HistoryScreen(vm: AppViewModel) {
    val history by vm.history.collectAsState()
    var confirmWipe by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("تاریخچه", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    TextButton(onClick = vm::clearHistory) { Text("پاک کردن") }
                }
            }
        }
        if (history.isEmpty()) {
            item { Text("هنوز آلارمی فعال نشده. متن پیام‌ها ذخیره نمی‌شود.") }
        }
        items(history) { e ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(e.contactName, style = MaterialTheme.typography.titleMedium)
                    Text(formatTime(e.timeMillis))
                    Text("برنامه: ${e.packageName} · قانون: ${e.ruleName}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            OutlinedButton(onClick = { confirmWipe = true }) { Text("حذف همه داده‌ها") }
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("حذف همه داده‌ها؟") },
            text = { Text("مخاطبان، قوانین، تنظیمات صدا و تاریخچه پاک می‌شوند. این کار برگشت‌پذیر نیست.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteAllData(); confirmWipe = false }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("انصراف") } },
        )
    }
}
