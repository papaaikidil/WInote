package id.hananote

import android.app.Application
import id.hananote.data.CrashLog

/** Titik mulai aplikasi: penangkap galat dipasang paling awal supaya galat apa pun tercatat. */
class HanaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        id.hananote.data.Repository.applyTestRoots(this)
        // Rumus 187 bentuk preset PowerPoint, dibaca saat pertama kali dibutuhkan.
        val am = assets
        id.hananote.slide.PresetGeometry.source = { am.open("geom/preset-shapes.xml") }
    }
}
