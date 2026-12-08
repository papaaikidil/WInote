package id.hananote.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.util.Log
import androidx.core.app.NotificationCompat
import id.hananote.MainActivity
import id.hananote.R
import id.hananote.widget.HanaWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.TimeZone

/**
 * Pengingat tenggat daftar centang ("☐ Kirim laporan ⏰ 14 Des 2026 09.00"): notifikasi pada waktunya, dengan tombol
 * Selesai, dan (bila dinyalakan) acara di kalender HP. Kalender akun Google di HP tersinkron sendiri ke Google
 * Calendar, jadi tenggat muncul juga di Google Calendar web dan perangkat lain.
 */
object Reminders {
    private const val TAG = "WInoteTenggat"
    const val CHANNEL = "tenggat"
    const val ACTION_FIRE = "id.hananote.action.TENGGAT"
    const val ACTION_DONE = "id.hananote.action.TENGGAT_SELESAI"
    private const val PREF_FIRED = "tenggat_fired"
    const val PREF_CAL_ON = "tenggat_kalender"
    const val PREF_CAL_ID = "tenggat_kalender_id"
    /** Tenggat tanpa jam diingatkan pukul 08.00 pada harinya. */
    private const val ALL_DAY_HOUR = 8
    /** Pengingat yang terlewat lebih lama dari ini (misalnya HP mati) tidak dimunculkan lagi. */
    private const val STALE_MS = 6 * 60 * 60_000L

    /** Satu tugas bertenggat beserta letaknya (untuk tombol Selesai dan membuka halamannya). */
    data class Entry(
        val noteId: String,
        val pageId: String,
        val pageIndex: Int,
        val sticky: Boolean,
        val index: Int,
        val itemId: Long,
        val at: Int,
        val full: String,
        val text: String,
        val done: Boolean,
        val due: DeadlineText.Due,
    ) {
        val key get() = "$noteId/$pageId/$text"
    }

    private val _open = kotlinx.coroutines.flow.MutableStateFlow<List<Entry>>(emptyList())
    /** Tugas bertenggat yang belum dicentang, urut dari yang paling dekat (untuk daftar Tenggat di rak). */
    val open: kotlinx.coroutines.flow.StateFlow<List<Entry>> = _open

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pending: Job? = null

    /** Ada perubahan (halaman disimpan, sinkron, HP baru menyala): periksa ulang sebentar lagi. */
    fun poke(ctx: Context, delayMs: Long = 3_000L) {
        val app = ctx.applicationContext
        pending?.cancel()
        pending = scope.launch {
            delay(delayMs)
            runCatching { refresh(app) }.onFailure { Log.w(TAG, "gagal: ${it.message}") }
        }
    }

    /** Halaman yang pada pemeriksaan terakhir memuat tenggat. */
    @Volatile private var pagesWithDeadlines: Set<String> = emptySet()

    /**
     * Halaman disimpan: periksa ulang hanya bila halaman itu memuat (atau tadinya memuat) tenggat, supaya menulis
     * biasa tidak memicu pemeriksaan semua catatan.
     */
    fun pageSaved(ctx: Context, noteId: String, pageId: String, content: PageContent) {
        val has = content.texts.any { it.text.indexOf(DeadlineText.MARK) >= 0 } ||
            content.items.any { it is StickyItem && it.text.indexOf(DeadlineText.MARK) >= 0 }
        if (has || "$noteId/$pageId" in pagesWithDeadlines) poke(ctx)
    }

    /** Waktu tenggat (tanpa jam: awal hari itu), waktu setempat. */
    fun dueMillis(d: DeadlineText.Due): Long = Calendar.getInstance().apply {
        clear()
        set(d.year, d.month - 1, d.day, if (d.hasTime) d.hour else 0, d.minute, 0)
    }.timeInMillis

    /** Kapan diingatkan: tepat pada jamnya, atau pukul 08.00 bila tanpa jam. */
    fun remindAt(d: DeadlineText.Due): Long =
        if (d.hasTime) dueMillis(d) else dueMillis(d) + ALL_DAY_HOUR * 3_600_000L

    /** "Sen, 14 Des 09.00" / "Sen, 14 Des" (tahun ditulis bila bukan tahun ini). */
    fun label(d: DeadlineText.Due): String {
        val c = Calendar.getInstance().apply { timeInMillis = dueMillis(d) }
        val days = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
        val year = if (d.year != Calendar.getInstance().get(Calendar.YEAR)) " ${d.year}" else ""
        val time = if (d.hasTime) String.format(java.util.Locale.ROOT, " %02d.%02d", d.hour, d.minute) else ""
        return "${days[c.get(Calendar.DAY_OF_WEEK) - 1]}, ${d.day} ${DeadlineText.MONTHS[d.month - 1]}$year$time"
    }

    // ---------- membaca semua tenggat (dengan simpanan per halaman) ----------

    private fun cacheFile(ctx: Context) = File(ctx.filesDir, "tenggat.json")

    private fun entryJson(e: Entry) = JSONObject()
        .put("s", e.sticky).put("i", e.index).put("id", e.itemId).put("at", e.at).put("f", e.full)
        .put("t", e.text).put("d", e.done)
        .put("y", e.due.year).put("mo", e.due.month).put("da", e.due.day).put("h", e.due.hour).put("mi", e.due.minute)

    private fun entryFrom(o: JSONObject, noteId: String, pageId: String, pageIndex: Int) = Entry(
        noteId, pageId, pageIndex, o.optBoolean("s"), o.optInt("i"), o.optLong("id"), o.optInt("at"), o.optString("f"),
        o.optString("t"), o.optBoolean("d"),
        DeadlineText.Due(o.optInt("y"), o.optInt("mo"), o.optInt("da"), o.optInt("h", -1), o.optInt("mi")),
    )

    /** Tenggat di satu halaman. */
    private fun extract(repo: Repository, noteId: String, pageId: String, pageIndex: Int): List<Entry> {
        val content = runCatching { repo.loadContent(noteId, pageId) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Entry>()
        for ((i, t) in content.texts.withIndex()) {
            for (k in DeadlineText.tasks(t.text)) {
                out.add(Entry(noteId, pageId, pageIndex, false, i, 0L, k.start, t.text, k.text, k.done, k.due))
            }
        }
        for (it in content.items) {
            if (it !is StickyItem) continue
            for (k in DeadlineText.tasks(it.text)) {
                out.add(Entry(noteId, pageId, pageIndex, true, -1, it.id, k.start, it.text, k.text, k.done, k.due))
            }
        }
        return out
    }

    /** Semua tugas bertenggat di semua catatan (yang tidak di Sampah). */
    @Synchronized
    fun scan(ctx: Context): List<Entry> {
        val repo = Repository.get(ctx)
        val f = cacheFile(ctx)
        val root = runCatching { JSONObject(f.readText()) }.getOrNull() ?: JSONObject()
        val pages = root.optJSONObject("pages") ?: JSONObject()
        val next = JSONObject()
        val out = ArrayList<Entry>()
        var changed = false
        for (note in repo.notes.value) {
            if (note.art.isNotEmpty()) continue
            for ((pi, p) in repo.loadPages(note.id).withIndex()) {
                val bin = repo.pageFile(note.id, p.id)
                if (!bin.exists()) continue
                val k = "${note.id}/${p.id}"
                val c = pages.optJSONObject(k)
                val list = if (c != null && c.optLong("m") == bin.lastModified() && c.optLong("n") == bin.length()) {
                    val a = c.optJSONArray("e") ?: JSONArray()
                    List(a.length()) { entryFrom(a.getJSONObject(it), note.id, p.id, pi) }
                } else {
                    changed = true
                    extract(repo, note.id, p.id, pi)
                }
                if (list.isNotEmpty() || c != null) {
                    next.put(k, JSONObject().put("m", bin.lastModified()).put("n", bin.length()).put("e", JSONArray().apply { list.forEach { put(entryJson(it)) } }))
                }
                out.addAll(list)
            }
        }
        pagesWithDeadlines = out.mapTo(HashSet()) { "${it.noteId}/${it.pageId}" }
        if (changed || next.length() != pages.length()) {
            root.put("pages", next)
            runCatching { f.writeText(root.toString()) }
        }
        return out
    }

    // ---------- alarm dan notifikasi ----------

    private fun firePending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Baca ulang, pasang alarm berikutnya, dan samakan kalender. */
    fun refresh(ctx: Context) {
        val all = scan(ctx)
        _open.value = all.filter { !it.done }.sortedBy { remindAt(it.due) }
        schedule(ctx, all)
        runCatching { syncCalendar(ctx, all) }.onFailure { Log.w(TAG, "kalender: ${it.message}") }
    }

    private fun schedule(ctx: Context, all: List<Entry>) {
        val prefs = Repository.get(ctx).prefs
        val now = System.currentTimeMillis()
        var fired = prefs.getLong(PREF_FIRED, 0L)
        if (fired == 0L) { fired = now; prefs.edit().putLong(PREF_FIRED, now).apply() }
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val next = all.asSequence().filter { !it.done }.map { remindAt(it.due) }
            .filter { it > fired && it > now - STALE_MS }.minOrNull()
        val pi = firePending(ctx)
        if (next == null) { am.cancel(pi); return }
        val at = maxOf(next, now + 1_000L)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
        Log.i(TAG, "berikutnya ${java.util.Date(at)}")
    }

    /** Alarm berbunyi: munculkan tenggat yang sudah tiba, lalu pasang alarm berikutnya. */
    fun fire(ctx: Context) {
        val prefs = Repository.get(ctx).prefs
        val now = System.currentTimeMillis()
        val fired = prefs.getLong(PREF_FIRED, now)
        val all = scan(ctx)
        var last = fired
        for (e in all) {
            if (e.done) continue
            val t = remindAt(e.due)
            if (t > fired && t <= now + 30_000L) {
                if (t >= now - STALE_MS) notify(ctx, e)
                last = maxOf(last, t)
            }
        }
        prefs.edit().putLong(PREF_FIRED, maxOf(last, now)).apply()
        schedule(ctx, all)
    }

    private fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Tenggat daftar centang", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Pengingat tugas bertenggat di catatan"
            },
        )
    }

    fun canNotify(ctx: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun notifyId(e: Entry) = e.key.hashCode()

    fun notify(ctx: Context, e: Entry) {
        if (!canNotify(ctx)) return
        ensureChannel(ctx)
        val repo = Repository.get(ctx)
        val note = repo.note(e.noteId)
        val locked = note != null && repo.lockedNote(note)
        val open = Intent(ctx, MainActivity::class.java)
            .setAction(HanaWidgets.ACTION_OPEN)
            .setData(Uri.parse("hananote://tenggat/${notifyId(e)}"))
            .putExtra(HanaWidgets.EXTRA_NOTE, e.noteId)
            .putExtra(HanaWidgets.EXTRA_PAGE, e.pageIndex)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val done = Intent(ctx, ReminderReceiver::class.java)
            .setAction(ACTION_DONE)
            .setData(Uri.parse("hananote://tenggat-selesai/${notifyId(e)}"))
            .putExtra("note", e.noteId).putExtra("page", e.pageId).putExtra("sticky", e.sticky)
            .putExtra("index", e.index).putExtra("item", e.itemId).putExtra("at", e.at).putExtra("full", e.full)
            .putExtra("nid", notifyId(e))
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val title = if (locked) "Tugas di catatan terkunci" else e.text.ifBlank { "Tugas" }
        val where = note?.title?.let { " · $it" }.orEmpty()
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tenggat)
            .setContentTitle(title)
            .setContentText("Tenggat ${label(e.due)}$where")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setWhen(dueMillis(e.due))
            .setShowWhen(true)
            .setContentIntent(PendingIntent.getActivity(ctx, notifyId(e), open, flags))
            .addAction(0, "Selesai", PendingIntent.getBroadcast(ctx, notifyId(e), done, flags))
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(CHANNEL, notifyId(e), n)
    }

    /** Tombol Selesai di notifikasi: centang tugasnya di catatan. */
    fun markDone(ctx: Context, i: Intent) {
        val repo = Repository.get(ctx)
        val e = Repository.CheckEdit(
            i.getStringExtra("note") ?: return, i.getStringExtra("page") ?: return, i.getBooleanExtra("sticky", false),
            i.getIntExtra("index", -1), i.getLongExtra("item", 0L), i.getIntExtra("at", -1), i.getStringExtra("full") ?: return,
        )
        ctx.getSystemService(NotificationManager::class.java)?.cancel(CHANNEL, i.getIntExtra("nid", 0))
        val content = runCatching { repo.loadContent(e.noteId, e.pageId) }.getOrNull() ?: return
        // Hanya mencentang (kotak kosong); yang sudah dicentang dibiarkan.
        val text = if (e.sticky) content.items.firstOrNull { it is StickyItem && it.id == e.itemId }?.let { (it as StickyItem).text }
        else content.texts.getOrNull(e.index)?.text
        if (text != null && text == e.text && text.getOrNull(e.at) != TextLists.BOX[0]) return
        if (repo.toggleCheckInFile(e)) {
            runCatching { HanaWidgets.refreshNote(ctx, e.noteId) }
            poke(ctx, 500L)
        }
    }

    // ---------- kalender HP (Google Calendar) ----------

    data class Cal(val id: Long, val name: String, val account: String, val color: Int, val google: Boolean)

    fun calendarAllowed(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Kalender yang bisa ditulisi; kalender akun Google lebih dulu. */
    fun calendars(ctx: Context): List<Cal> {
        if (!calendarAllowed(ctx)) return emptyList()
        val out = ArrayList<Cal>()
        val cols = arrayOf(
            CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.Calendars.IS_PRIMARY,
        )
        val sel = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR} AND " +
            "${CalendarContract.Calendars.VISIBLE} = 1"
        val primary = HashSet<Long>()
        runCatching {
            ctx.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, cols, sel, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    out.add(Cal(id, c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getInt(3), c.getString(4) == "com.google"))
                    if (c.getInt(5) == 1) primary.add(id)
                }
            }
        }
        return out.sortedWith(compareByDescending<Cal> { it.google }.thenByDescending { it.id in primary }.thenBy { it.name })
    }

    /** Kalender pilihan, atau kalender Google utama bila belum dipilih. */
    fun chosenCalendar(ctx: Context): Long? {
        val prefs = Repository.get(ctx).prefs
        val list = calendars(ctx)
        val id = prefs.getLong(PREF_CAL_ID, -1L)
        return list.firstOrNull { it.id == id }?.id ?: list.firstOrNull()?.id
    }

    /** Tenggat → acara kalender: dibuat, diubah, atau dihapus mengikuti daftar centang di catatan. */
    @Synchronized
    fun syncCalendar(ctx: Context, all: List<Entry>) {
        val repo = Repository.get(ctx)
        val on = repo.prefs.getBoolean(PREF_CAL_ON, false) && calendarAllowed(ctx)
        val f = File(ctx.filesDir, "tenggat-kalender.json")
        val map = runCatching { JSONObject(f.readText()) }.getOrNull() ?: JSONObject()
        if (!on && map.length() == 0) return
        if (!calendarAllowed(ctx)) return
        val cr = ctx.contentResolver
        val calId = if (on) chosenCalendar(ctx) else null
        val want = LinkedHashMap<String, Pair<Entry, ContentValues>>()
        if (on && calId != null) {
            val seen = HashMap<String, Int>()
            for (e in all) {
                val n = (seen[e.key] ?: 0) + 1
                seen[e.key] = n
                val key = if (n == 1) e.key else "${e.key}#$n"
                val note = repo.note(e.noteId)
                val title = (if (e.done) "✓ " else "") + (if (note != null && repo.lockedNote(note)) "Tugas (catatan terkunci)" else e.text.ifBlank { "Tugas" })
                val v = ContentValues().apply {
                    put(CalendarContract.Events.CALENDAR_ID, calId)
                    put(CalendarContract.Events.TITLE, title)
                    put(CalendarContract.Events.DESCRIPTION, "Dari WInote" + (note?.title?.let { " · $it" } ?: ""))
                    if (e.due.hasTime) {
                        val s = dueMillis(e.due)
                        put(CalendarContract.Events.DTSTART, s)
                        put(CalendarContract.Events.DTEND, s + 30 * 60_000L)
                        put(CalendarContract.Events.ALL_DAY, 0)
                        put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                    } else {
                        val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                            clear(); set(e.due.year, e.due.month - 1, e.due.day, 0, 0, 0)
                        }.timeInMillis
                        put(CalendarContract.Events.DTSTART, u)
                        put(CalendarContract.Events.DTEND, u + 86_400_000L)
                        put(CalendarContract.Events.ALL_DAY, 1)
                        put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
                    }
                }
                want[key] = e to v
            }
        }
        val next = JSONObject()
        // Hapus acara yang tenggatnya sudah tidak ada (atau kalender dimatikan).
        for (k in map.keys()) {
            if (k in want) continue
            val ev = map.optJSONObject(k)?.optLong("id") ?: continue
            runCatching { cr.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, ev), null, null) }
        }
        for ((k, pair) in want) {
            val v = pair.second
            val sig = v.toString().hashCode()
            val old = map.optJSONObject(k)
            var id = old?.optLong("id", -1L) ?: -1L
            if (id >= 0 && old != null && old.optInt("sig") == sig && old.optLong("cal") == calId) {
                next.put(k, old); continue
            }
            if (id >= 0) {
                val rows = runCatching {
                    if (old?.optLong("cal") != calId) { cr.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), null, null); 0 }
                    else cr.update(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), v, null, null)
                }.getOrDefault(0)
                if (rows == 0) id = -1L
            }
            if (id < 0) {
                id = runCatching { cr.insert(CalendarContract.Events.CONTENT_URI, v)?.lastPathSegment?.toLongOrNull() }.getOrNull() ?: -1L
            }
            if (id >= 0) next.put(k, JSONObject().put("id", id).put("sig", sig).put("cal", calId))
        }
        runCatching { f.writeText(next.toString()) }
    }
}

/** HP menyala ulang, aplikasi diperbarui, atau jam diubah: pasang ulang alarm tenggat. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val app = context.applicationContext
                val result = goAsync()
                Thread {
                    try { Reminders.refresh(app) } catch (e: Throwable) { Log.w("WInoteTenggat", "nyala ulang: ${e.message}") }
                    finally { result.finish() }
                }.start()
            }
        }
    }
}

/** Alarm tenggat dan tombol Selesai di notifikasi. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val result = goAsync()
        Thread {
            try {
                when (intent.action) {
                    Reminders.ACTION_FIRE -> Reminders.fire(app)
                    Reminders.ACTION_DONE -> Reminders.markDone(app, intent)
                    else -> Unit
                }
            } catch (e: Throwable) {
                Log.w("WInoteTenggat", "penerima: ${e.message}")
            } finally {
                result.finish()
            }
        }.start()
    }
}
