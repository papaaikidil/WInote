package id.hananote.ink

import id.hananote.data.PageContent
import id.hananote.data.PageIO
import id.hananote.data.PageMeta
import id.hananote.data.PageText
import id.hananote.data.Repository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Membuat indeks pencarian tiap halaman: teks ketik ditambah hasil baca tulisan tangan.
 * Berjalan di latar, satu halaman demi satu halaman, supaya tidak mengganggu menulis.
 */
object PageIndexer {
    private val lock = Mutex()

    /** Indeks satu halaman dari isinya saat ini. */
    suspend fun index(repo: Repository, noteId: String, page: PageMeta, content: PageContent) {
        lock.withLock { indexLocked(repo, noteId, page, content) }
    }

    private suspend fun indexLocked(repo: Repository, noteId: String, page: PageMeta, content: PageContent) {
        val typed = PageText.typed(content)
        val ink = content.strokes.filter { it.tool.isWriting && !it.clip && !it.area && it.size > 0 }
        var complete = true
        var hand = ""
        val lines = StringBuilder()
        if (ink.isNotEmpty()) {
            val ready = runCatching { Handwriting.isReady() }.getOrDefault(false)
            if (ready) {
                val sb = StringBuilder()
                var before = ""
                for (line in LineGrouper.group(ink, page)) {
                    val pre = if (before.isEmpty()) "" else "$before "
                    val text = try {
                        Handwriting.recognizeAll(line, pre).firstOrNull()?.trim().orEmpty()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        complete = false
                        ""
                    }
                    if (text.isNotEmpty()) {
                        sb.append(text).append('\n')
                        before = text
                        val bx = line.box
                        lines.append(bx.left).append(' ').append(bx.top).append(' ').append(bx.right).append(' ').append(bx.bottom)
                            .append('\t').append(text.replace('\n', ' ').replace('\t', ' ')).append('\n')
                    }
                }
                hand = sb.toString().trimEnd()
            } else {
                complete = false
            }
        }
        val composed = PageText.compose(typed, hand, complete)
        // Ditulis lewat jalur simpan, jadi selalu sesudah isi halaman yang sedang disimpan.
        withContext(repo.writeDispatcher) {
            repo.writeIndex(noteId, page.id, composed)
            if (complete || ink.isEmpty()) repo.writeLines(noteId, page.id, lines.toString())
        }
    }

    /** Lengkapi indeks semua halaman yang belum punya atau sudah tertinggal. */
    suspend fun indexMissing(repo: Repository) {
        val ready = runCatching { Handwriting.isReady() }.getOrDefault(false)
        // Pembacaan huruf Arab baru dinyalakan (atau dimatikan): tulisan tangan lama dibaca ulang, supaya tulisan
        // Arab yang dulu terbaca sebagai huruf Latin ikut bisa dicari.
        val arabic = Handwriting.readsArabic()
        val redo = ready && repo.prefs.getBoolean(PREF_ARABIC, false) != arabic
        val todo = repo.pagesNeedingIndex(ready, redo)
        for ((noteId, page) in todo) {
            val content = withContext(repo.writeDispatcher) { PageIO.read(repo.pageFile(noteId, page.id)) }
            lock.withLock { indexLocked(repo, noteId, page, content) }
        }
        if (redo) repo.prefs.edit().putBoolean(PREF_ARABIC, arabic).apply()
    }

    private const val PREF_ARABIC = "index_reads_arabic"
}
