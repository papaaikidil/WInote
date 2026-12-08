package id.hananote.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Arrangement
import id.hananote.data.DeadlineText
import id.hananote.data.Reminders
import id.hananote.data.Repository
import java.util.Calendar
import java.util.TimeZone

/** Pilih tanggal (dan jam) tenggat untuk tugas di baris kursor; bisa ikut dimasukkan ke Google Calendar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeadlineDialog(initial: DeadlineText.Due?, onDismiss: () -> Unit, onSet: (DeadlineText.Due?) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Repository.get(ctx).prefs }
    val today = remember { Calendar.getInstance() }
    val startUtc = remember(initial) {
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            if (initial != null) set(initial.year, initial.month - 1, initial.day)
            else set(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
    val date = rememberDatePickerState(initialSelectedDateMillis = startUtc)
    var withTime by remember { mutableStateOf(initial?.hasTime ?: true) }
    val time = rememberTimePickerState(
        initialHour = initial?.takeIf { it.hasTime }?.hour ?: 9,
        initialMinute = initial?.takeIf { it.hasTime }?.minute ?: 0,
        is24Hour = true,
    )
    var calOn by remember { mutableStateOf(prefs.getBoolean(Reminders.PREF_CAL_ON, false) && Reminders.calendarAllowed(ctx)) }
    var cals by remember { mutableStateOf(if (calOn) Reminders.calendars(ctx) else emptyList()) }
    var calId by remember { mutableStateOf(prefs.getLong(Reminders.PREF_CAL_ID, -1L)) }
    var calNote by remember { mutableStateOf<String?>(null) }
    val askCal = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) {
            cals = Reminders.calendars(ctx)
            if (cals.isEmpty()) {
                calNote = "Belum ada kalender di HP ini. Tambahkan akun Google di Pengaturan › Akun, lalu coba lagi."
            } else {
                calOn = true
                prefs.edit().putBoolean(Reminders.PREF_CAL_ON, true).apply()
                Reminders.poke(ctx, 500L)
            }
        } else {
            calNote = "Izin kalender ditolak, jadi tenggat tidak bisa dimasukkan ke Google Calendar."
        }
    }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun save() {
        val ms = date.selectedDateMillis ?: return
        val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = ms }
        val due = DeadlineText.Due(
            u.get(Calendar.YEAR), u.get(Calendar.MONTH) + 1, u.get(Calendar.DAY_OF_MONTH),
            if (withTime) time.hour else -1, if (withTime) time.minute else 0,
        )
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(ctx)) runCatching { askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }
        onSet(due)
    }

    val conf = LocalConfiguration.current
    // Tablet mendatar: kalender di kiri, jam dan Google Calendar di kanan (semua terlihat tanpa menggulir).
    val wide = conf.screenWidthDp >= 720 && conf.screenWidthDp > conf.screenHeightDp
    val options: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Pakai jam", Modifier.weight(1f))
            Switch(checked = withTime, onCheckedChange = { withTime = it })
        }
        if (withTime) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) { TimeInput(state = time) }
        } else {
            Text(
                "Tanpa jam: diingatkan pukul 08.00 pada harinya.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Masukkan ke Google Calendar")
                Text(
                    "Semua tenggat ikut muncul di kalender akun Google di HP ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = calOn, onCheckedChange = { on ->
                calNote = null
                if (on) {
                    if (Reminders.calendarAllowed(ctx)) {
                        cals = Reminders.calendars(ctx)
                        if (cals.isEmpty()) {
                            calNote = "Belum ada kalender di HP ini. Tambahkan akun Google di Pengaturan › Akun, lalu coba lagi."
                        } else {
                            calOn = true
                            prefs.edit().putBoolean(Reminders.PREF_CAL_ON, true).apply()
                            Reminders.poke(ctx, 500L)
                        }
                    } else {
                        runCatching { askCal.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)) }
                    }
                } else {
                    calOn = false
                    prefs.edit().putBoolean(Reminders.PREF_CAL_ON, false).apply()
                    // Acara yang dibuat WInote dihapus dari kalender.
                    Reminders.poke(ctx, 500L)
                }
            })
        }
        if (calOn && cals.isNotEmpty()) {
            Box(Modifier.padding(start = 12.dp)) {
                var open by remember { mutableStateOf(false) }
                val cur = cals.firstOrNull { it.id == calId } ?: cals.first()
                TextButton(onClick = { open = true }) { Text("Kalender: ${cur.name}" + if (cur.account != cur.name) " (${cur.account})" else "") }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    cals.forEach { cal ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(cal.name)
                                    if (cal.account != cal.name) {
                                        Text(cal.account, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            },
                            onClick = {
                                open = false
                                calId = cal.id
                                prefs.edit().putLong(Reminders.PREF_CAL_ID, cal.id).apply()
                                Reminders.poke(ctx, 500L)
                            },
                        )
                    }
                }
            }
        }
        calNote?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.padding(16.dp).widthIn(max = if (wide) 880.dp else 420.dp),
        ) {
            Column {
                if (wide) {
                    Row(Modifier.weight(1f, fill = false)) {
                        Box(Modifier.width(380.dp).verticalScroll(rememberScrollState())) {
                            DatePicker(
                                state = date,
                                title = { Text("Tenggat tugas", Modifier.padding(start = 24.dp, top = 16.dp)) },
                                showModeToggle = true,
                            )
                        }
                        VerticalDivider()
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp)) { options() }
                    }
                } else {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        DatePicker(
                            state = date,
                            title = { Text("Tenggat tugas", Modifier.padding(start = 24.dp, top = 16.dp)) },
                            showModeToggle = true,
                        )
                        HorizontalDivider()
                        options()
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
                    if (initial != null) TextButton(onClick = { onSet(null) }) { Text("Hapus tenggat") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    TextButton(onClick = { save() }, enabled = date.selectedDateMillis != null) { Text("Simpan") }
                }
            }
        }
    }
}
