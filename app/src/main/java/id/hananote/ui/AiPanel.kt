package id.hananote.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Jendela kecil melayang berisi situs chat AI (ChatGPT, Claude, Gemini, Grok, dll). Tanpa kunci API dan tanpa biaya
 * dari aplikasi: pengguna memakai akunnya sendiri di situs itu. Bisa digeser dan diperbesar; catatan di belakangnya
 * tetap bisa dipakai.
 */
object AiPanel {
    class Site(val name: String, val url: String)

    val sites = listOf(
        Site("ChatGPT", "https://chatgpt.com/"),
        Site("Claude", "https://claude.ai/"),
        Site("Gemini", "https://gemini.google.com/"),
        Site("Grok", "https://grok.com/"),
        Site("DeepSeek", "https://chat.deepseek.com/"),
        Site("Perplexity", "https://www.perplexity.ai/"),
    )

    val visible = MutableStateFlow(false)

    /** Rekaman dari catatan yang menunggu dilampirkan ke chat. */
    class Recording(val file: java.io.File, val language: String, val durationMs: Long)

    val recording = MutableStateFlow<Recording?>(null)

    fun uriOf(c: Context, f: java.io.File): Uri = androidx.core.content.FileProvider.getUriForFile(c, c.packageName + ".files", f)

    /** Diisi editor yang sedang terbuka: teks terpilih (atau teks halaman) untuk dikirim ke AI. */
    @Volatile var textSource: (() -> String)? = null

    /** Skrip yang memasukkan teks ke kolom chat situs (kolom yang sedang aktif, atau kolom isian pertama yang tampak). */
    fun insertScript(text: String): String {
        val q = org.json.JSONObject.quote(text)
        return "(function(t){function vis(e){var r=e.getBoundingClientRect();return r.width>0&&r.height>0}" +
            "var a=document.activeElement,el=null;" +
            "if(a&&(a.isContentEditable||a.tagName==='TEXTAREA'||(a.tagName==='INPUT'&&a.type==='text')))el=a;" +
            "if(!el){var c=document.querySelectorAll('textarea,[contenteditable=\"true\"],[contenteditable=\"\"],input[type=text]');" +
            "for(var i=0;i<c.length;i++){if(vis(c[i])){el=c[i];break}}}" +
            "if(!el)return 'tidak ada';el.focus();var ok=false;" +
            "try{ok=document.execCommand('insertText',false,t)}catch(e){}" +
            "if(!ok&&(el.tagName==='TEXTAREA'||el.tagName==='INPUT')){" +
            "var p=el.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;" +
            "Object.getOwnPropertyDescriptor(p,'value').set.call(el,(el.value||'')+t);" +
            "el.dispatchEvent(new Event('input',{bubbles:true}));ok=true}" +
            "return ok?'ok':'gagal'})(" + q + ")"
    }
    fun open() { visible.value = true }
    /**
     * Buka situs sebagai panel bawah Chrome (Custom Tab). Memakai login Chrome yang sudah ada, jadi tidak perlu masuk
     * ulang dan login Google berfungsi; tingginya bisa diseret. Bila Chrome tak mendukung panel, tampil layar penuh.
     */
    fun openInChrome(ctx: Context, url: String) {
        val h = (ctx.resources.displayMetrics.heightPixels * 0.62f).toInt()
        val intent = CustomTabsIntent.Builder()
            .setInitialActivityHeightPx(h, CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE)
            .setShowTitle(true)
            .build()
        runCatching { intent.launchUrl(ctx, Uri.parse(url)) }
            .onFailure { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    fun close() { visible.value = false; runCatching { CookieManager.getInstance().flush() } }

    private fun prefs(c: Context) = c.getSharedPreferences("ai_panel", Context.MODE_PRIVATE)
    fun lastSite(c: Context): Int = prefs(c).getInt("situs", 0).coerceIn(0, sites.size - 1)
    fun saveSite(c: Context, i: Int) { prefs(c).edit().putInt("situs", i).apply() }
    fun big(c: Context): Boolean = prefs(c).getBoolean("besar", false)
    fun saveBig(c: Context, b: Boolean) { prefs(c).edit().putBoolean("besar", b).apply() }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AiPanelHost() {
    val show by AiPanel.visible.collectAsState()
    if (!show) return
    val ctx = LocalContext.current
    var site by remember { mutableStateOf(AiPanel.lastSite(ctx)) }
    var big by remember { mutableStateOf(AiPanel.big(ctx)) }
    var drag by remember { mutableStateOf(IntOffset.Zero) }
    var reload by remember { mutableStateOf(0) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var err by remember { mutableStateOf("") }
    var popup by remember { mutableStateOf<WebView?>(null) }
    var info by remember { mutableStateOf("") }
    // Tombol unggah/lampiran di halaman AI (mis. "Unggah" di Claude): buka pemilih berkas Android, hasilnya dikirim ke halaman.
    val uploadPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val cb = WebUpload.callback
        WebUpload.callback = null
        val data = res.data
        val uris: Array<Uri>? = if (res.resultCode == android.app.Activity.RESULT_OK && data != null) {
            data.clipData?.let { c -> Array(c.itemCount) { i -> c.getItemAt(i).uri } }?.takeIf { it.isNotEmpty() }
                ?: data.data?.let { arrayOf(it) }
        } else null
        cb?.onReceiveValue(uris)
    }
    androidx.compose.runtime.DisposableEffect(uploadPicker) {
        val launch: (Intent) -> Boolean = { i -> runCatching { uploadPicker.launch(i) }.isSuccess }
        WebUpload.launch = launch
        onDispose {
            if (WebUpload.launch === launch) WebUpload.launch = null
            // Panel ditutup saat pemilih berkas terbuka: halaman diberi jawaban kosong supaya tombolnya tidak macet.
            WebUpload.callback?.onReceiveValue(null)
            WebUpload.callback = null
        }
    }

    BackHandler {
        val pw = popup
        if (pw != null) { popup = null; pw.destroy(); return@BackHandler }
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else AiPanel.close()
    }

    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val w = if (big) minOf(maxWidth - 24.dp, 720.dp) else minOf(maxWidth - 24.dp, 380.dp)
        val h = if (big) maxHeight - 72.dp else minOf(maxHeight - 72.dp, 520.dp)
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 64.dp, end = 12.dp)
                .offset { drag }
                .width(w)
                .height(h)
                .semantics { contentDescription = "Jendela asisten AI" },
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 12.dp,
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                // Kepala: seret untuk memindah.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(Unit) {
                            detectDragGestures { change, amount ->
                                change.consume()
                                drag = IntOffset(drag.x + amount.x.roundToInt(), drag.y + amount.y.roundToInt())
                            }
                        }
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Asisten AI", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp).weight(1f))
                    IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang") }
                    IconButton(onClick = { AiPanel.openInChrome(ctx, AiPanel.sites[site].url) }) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = "Buka sebagai panel Chrome")
                    }
                    IconButton(onClick = { big = !big; AiPanel.saveBig(ctx, big) }) {
                        Icon(if (big) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull, contentDescription = if (big) "Perkecil" else "Perbesar")
                    }
                    IconButton(onClick = { AiPanel.close() }) { Icon(Icons.Filled.Close, contentDescription = "Tutup asisten AI") }
                }
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AiPanel.sites.forEachIndexed { i, s ->
                        FilterChip(selected = i == site, onClick = { site = i; AiPanel.saveSite(ctx, i) }, label = { Text(s.name) })
                    }
                }
                val rec by AiPanel.recording.collectAsState()
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                var reading by remember { mutableStateOf(false) }
                rec?.let { r ->
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 12.dp, vertical = 4.dp)) {
                        val secs = r.durationMs / 1000
                        Text(
                            "Rekaman ${secs / 60}:${(secs % 60).toString().padStart(2, '0')} siap. Ketuk tombol lampiran di chat, rekamannya terpasang sendiri.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                enabled = !reading,
                                onClick = {
                                    reading = true
                                    info = "Mengubah rekaman jadi teks…"
                                    scope.launch {
                                        val res = id.hananote.voice.FileTranscriber.transcribe(ctx.applicationContext, r.file, r.language) {}
                                        reading = false
                                        val said = res.text
                                        if (said == null) info = res.problem ?: "Rekaman tidak bisa dibaca."
                                        else {
                                            val text = "Olah transkrip rekaman berikut:\n\n" + said
                                            runCatching {
                                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Transkrip", text))
                                            }
                                            val w = web
                                            if (w == null) info = "Transkrip disalin. Tempel di kolom chat."
                                            else w.evaluateJavascript(AiPanel.insertScript(text)) { out ->
                                                info = if (out != null && out.contains("ok")) "Transkrip dimasukkan ke kolom chat. Tekan kirim."
                                                else "Transkrip disalin. Ketuk kolom chat lalu tempel."
                                            }
                                        }
                                    }
                                },
                                label = { Text("Kirim sebagai teks") },
                            )
                            AssistChip(
                                onClick = {
                                    val send = Intent(Intent.ACTION_SEND).setType("audio/*")
                                        .putExtra(Intent.EXTRA_STREAM, AiPanel.uriOf(ctx, r.file))
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    send.clipData = android.content.ClipData.newRawUri("Rekaman", AiPanel.uriOf(ctx, r.file))
                                    runCatching { ctx.startActivity(Intent.createChooser(send, "Kirim rekaman ke").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                },
                                label = { Text("Bagikan ke aplikasi AI") },
                            )
                            AssistChip(onClick = { AiPanel.recording.value = null; info = "" }, label = { Text("Batal") })
                        }
                    }
                }
                // Kirim teks terpilih dari catatan ke kolom chat (juga disalin ke papan klip).
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "Kirim teks" to "",
                        "Ringkas" to "Ringkas teks berikut:\n\n",
                        "Perbaiki" to "Perbaiki ejaan dan tata bahasa teks berikut, tanpa mengubah maknanya:\n\n",
                        "Terjemahkan" to "Terjemahkan teks berikut ke bahasa Inggris:\n\n",
                    ).forEach { (label, prefix) ->
                        AssistChip(
                            onClick = {
                                val raw = AiPanel.textSource?.invoke().orEmpty().take(20_000)
                                if (raw.isBlank()) {
                                    info = "Pilih kotak teks di catatan dulu (atau tulis teks di halaman)."
                                } else {
                                    val text = prefix + raw
                                    runCatching {
                                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Teks catatan", text))
                                    }
                                    val w = web
                                    if (w == null) info = "Teks disalin. Tempel di kolom chat."
                                    else w.evaluateJavascript(AiPanel.insertScript(text)) { r ->
                                        info = if (r != null && r.contains("ok")) "Teks dimasukkan ke kolom chat (juga disalin). Tekan kirim."
                                        else "Teks disalin. Ketuk kolom chat lalu tempel."
                                    }
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }
                if (info.isNotEmpty()) {
                    Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                }
                Text(
                    "Login gagal atau halaman kosong? Ketuk ikon peramban di atas: situs dibuka sebagai panel Chrome dengan login Chrome Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                )
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { c ->
                            WebView(c).apply {
                                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                                setupWeb(this, ctx, { err = it }, { popup = it })
                                web = this
                            }
                        },
                        update = { v ->
                            val want = AiPanel.sites[site].url
                            val key = want + "#" + reload
                            if (v.tag != key) {
                                v.tag = key
                                v.loadUrl(want)
                            }
                        },
                        onRelease = { v -> CookieManager.getInstance().flush(); web = null; v.stopLoading(); v.destroy() },
                    )
                    // Jendela pop-up (mis. login Google) tampil di atas halaman utama dan menutup dirinya sendiri.
                    val pw = popup
                    if (pw != null) {
                        androidx.compose.runtime.key(pw) {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { pw },
                                    onRelease = { v -> (v.parent as? ViewGroup)?.removeView(v) },
                                )
                                IconButton(onClick = { popup = null; pw.destroy() }, modifier = Modifier.align(Alignment.TopEnd)) {
                                    Icon(Icons.Filled.Close, contentDescription = "Tutup jendela login")
                                }
                            }
                        }
                    }
                    if (err.isNotEmpty()) {
                        Text(
                            err + " Coba ikon peramban di atas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        )
                    }
                }
            }
        }
    }
}


/**
 * Pengaturan WebView untuk situs AI: cookie disimpan (login bertahan), jendela pop-up (login Google) dibuka di lapisan
 * sendiri supaya halaman utama tidak tergantikan, dan alamat non-web (intent://, market:, dll.) ditangani, tidak dibiarkan
 * jadi halaman galat.
 */
@SuppressLint("SetJavaScriptEnabled")
private fun setupWeb(wv: WebView, ctx: Context, onErr: (String) -> Unit, onPopup: (WebView?) -> Unit) {
    wv.settings.javaScriptEnabled = true
    wv.settings.domStorageEnabled = true
    wv.settings.databaseEnabled = true
    wv.settings.setSupportMultipleWindows(true)
    wv.settings.javaScriptCanOpenWindowsAutomatically = true
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
    wv.webViewClient = object : WebViewClient() {
        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) { onErr("") }
        override fun onPageFinished(view: WebView?, url: String?) { CookieManager.getInstance().flush() }
        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            if (request?.isForMainFrame == true) onErr("Halaman gagal dimuat (" + (error?.description ?: "galat") + ").")
        }
        override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
            if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) onErr("Situs menjawab galat " + errorResponse?.statusCode + ".")
        }
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val u = request?.url ?: return false
            val scheme = u.scheme?.lowercase().orEmpty()
            if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data" || scheme == "blob" || scheme == "javascript" || scheme == "file") return false
            // intent://, market:, tel:, dll.: pakai alamat cadangan bila ada, atau buka aplikasi yang sesuai.
            runCatching {
                val intent = if (scheme == "intent") Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, u)
                val fallback = intent.getStringExtra("browser_fallback_url")
                if (fallback != null && (fallback.startsWith("https://") || fallback.startsWith("http://"))) {
                    view?.loadUrl(fallback)
                } else {
                    intent.addCategory(Intent.CATEGORY_BROWSABLE)
                    intent.component = null
                    intent.selector = null
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                }
            }.onFailure { onErr("Aplikasi untuk membuka tautan ini tidak ditemukan.") }
            return true
        }
    }
    wv.webChromeClient = object : WebChromeClient() {
        override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean {
            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            val child = WebView(ctx)
            child.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setupWeb(child, ctx, onErr, onPopup)
            transport.webView = child
            resultMsg.sendToTarget()
            onPopup(child)
            return true
        }
        override fun onCloseWindow(window: WebView?) {
            onPopup(null)
            window?.destroy()
        }

        // Tombol "Unggah"/lampiran di halaman (gambar, PDF, dll.): tanpa ini WebView tidak melakukan apa-apa.
        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: android.webkit.ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?,
        ): Boolean {
            AiPanel.recording.value?.let { r ->
                filePathCallback?.onReceiveValue(arrayOf(AiPanel.uriOf(ctx, r.file)))
                AiPanel.recording.value = null
                return true
            }
            val launch = WebUpload.launch ?: return false
            // Permintaan sebelumnya belum dijawab: dijawab kosong dulu.
            WebUpload.callback?.onReceiveValue(null)
            WebUpload.callback = filePathCallback
            val intent = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
            val mimes = WebUpload.mimeTypes(fileChooserParams?.acceptTypes)
            when (mimes.size) {
                0 -> intent.type = "*/*"
                1 -> intent.type = mimes[0]
                else -> { intent.type = "*/*"; intent.putExtra(Intent.EXTRA_MIME_TYPES, mimes.toTypedArray()) }
            }
            if (fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE) intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            if (!launch(Intent.createChooser(intent, "Pilih berkas untuk diunggah"))) {
                WebUpload.callback = null
                filePathCallback?.onReceiveValue(null)
            }
            return true
        }
    }
}

/** Unggah berkas dari halaman web di Asisten AI lewat pemilih berkas Android. */
internal object WebUpload {
    var callback: android.webkit.ValueCallback<Array<Uri>>? = null
    var launch: ((Intent) -> Boolean)? = null

    /** Jenis berkas dari atribut accept halaman (jenis MIME atau akhiran seperti ".pdf"). */
    fun mimeTypes(accept: Array<String>?): List<String> {
        val out = LinkedHashSet<String>()
        var unknown = false
        accept.orEmpty().flatMap { it.split(',') }.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.forEach { a ->
            when {
                a.contains('/') -> out.add(a)
                a.startsWith('.') -> android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(a.drop(1))
                    ?.let { out.add(it) } ?: run { unknown = true }
                else -> unknown = true
            }
        }
        // Semua jenis diizinkan, atau ada jenis yang tidak dikenal Android: jangan dibatasi (supaya berkasnya tetap bisa dipilih).
        if (unknown || out.any { it == "*/*" }) return emptyList()
        return out.toList()
    }
}
