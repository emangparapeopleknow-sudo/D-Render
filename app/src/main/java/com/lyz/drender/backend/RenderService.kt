package com.lyz.drender.backend

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.util.concurrent.Executors

class RenderService : Service() {
    companion object {
        const val CHANNEL_ID = "drender_render_channel"
        const val NOTIF_ID = 7001

        const val ACTION_START_TASK = "com.lyz.drender.START_TASK"
        const val ACTION_BROADCAST_PROGRESS = "com.lyz.drender.PROGRESS"
        const val ACTION_BROADCAST_DONE = "com.lyz.drender.DONE"
        const val ACTION_BROADCAST_ERROR = "com.lyz.drender.ERROR"

        const val EXTRA_MODE = "mode"
        const val EXTRA_SLUG = "slug"
        const val EXTRA_TITLE = "title"
        const val EXTRA_GENRE = "genre"
        const val EXTRA_STORY = "story"
        const val EXTRA_SCRIPT = "script"
        const val EXTRA_CONTROLS = "controls"
        const val EXTRA_STYLE_TIER = "style_tier"
        const val EXTRA_APP_TYPE = "app_type"
        const val EXTRA_FACE_URL = "face_url"
        const val EXTRA_BASE_URL = "base_url"
        const val EXTRA_API_KEY = "api_key"
        const val EXTRA_MODEL = "model"
        const val EXTRA_CURRENT_HTML = "current_html"

        const val EXTRA_PROGRESS = "progress"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_HTML = "html"

        fun start(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val executor = Executors.newSingleThreadExecutor()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START_TASK) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = buildNotification(5, "Menyiapkan render di latar belakang...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        executor.execute {
            try {
                runTask(intent)
            } catch (e: Exception) {
                val msg = e.message ?: "Error tidak diketahui"
                updateNotification(100, "Gagal: $msg")
                sendBroadcast(
                    Intent(ACTION_BROADCAST_ERROR)
                        .setPackage(packageName)
                        .putExtra(EXTRA_MESSAGE, msg)
                )
            } finally {
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun styleDirective(tier: String): String = when (tier) {
        "ps3_semi" -> """
            GAYA VISUAL WAJIB: Semi-Realistis Era PS3 (Agak berat, kualitas tinggi).
            - Resolusi canvas tinggi & tajam (tanpa pixelated kasar), pencahayaan dinamis, shading halus (ambient + rim light + specular), bayangan lembut, kabut atmosferik tipis, serta detail material beton/aspal/logam yang kaya.
            - Tetap jaga performa agar stabil di WebView Android.
        """.trimIndent()
        else -> """
            GAYA VISUAL WAJIB: PS1/Retro 3D Photo-Bashed Lokal Indonesia (halus, JANGAN terlalu pixel/pecah).
            - Kamera eye-level di dalam gang sempit berperspektif 3D kuat (tembok semen kiri-kanan + kawat berduri berkarat, rumah atap segitiga + toren air oranye, daun pisang mencuat, kabel listrik hitam melintang).
            - Model karakter/bangunan low-poly kaku (bahu tegas, wajah bersudut) dengan tekstur foto asli yang tetap terbaca jelas & cukup halus (hindari pixelation kasar berlebihan).
            - Langit senja biru-kusam berawan oranye hangat dengan shading flat natural.
        """.trimIndent()
    }

    private fun runTask(intent: Intent) {
        val mode = intent.getStringExtra(EXTRA_MODE) ?: "generate"
        val slug = intent.getStringExtra(EXTRA_SLUG) ?: "game_burik"
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Game 3D Burik"
        val genre = intent.getStringExtra(EXTRA_GENRE) ?: "Horor Lokal"
        val story = intent.getStringExtra(EXTRA_STORY) ?: ""
        val script = intent.getStringExtra(EXTRA_SCRIPT) ?: ""
        val controls = intent.getStringExtra(EXTRA_CONTROLS) ?: "D-pad sentuh + tombol aksi"
        val styleTier = intent.getStringExtra(EXTRA_STYLE_TIER) ?: "ps1_photobash"
        val appType = intent.getStringExtra(EXTRA_APP_TYPE) ?: "game"
        val faceUrl = intent.getStringExtra(EXTRA_FACE_URL) ?: ""
        val baseUrl = intent.getStringExtra(EXTRA_BASE_URL) ?: ""
        val apiKey = intent.getStringExtra(EXTRA_API_KEY) ?: ""
        val model = intent.getStringExtra(EXTRA_MODEL) ?: ""
        val currentHtml = intent.getStringExtra(EXTRA_CURRENT_HTML) ?: ""

        val store = ProjectStore(this)
        val cfg = AiClient.Config(baseUrl, apiKey, model)

        emitProgress(15, if (mode == "audit") "AI sedang memeriksa bug & syntax..." else "Menghubungi AI generator...")

        val sysPrompt = when (appType) {
            "shop" -> """
                Kamu adalah pembuat aplikasi toko online / kasir UMKM HTML5 untuk layar sentuh Android.
                Balas HANYA dengan 1 blok kode ```html ... ``` single-file offline-ready tanpa CDN wajib.
                Wajib sertakan: katalog produk responsif, pencarian produk, keranjang belanja (tambah/kurang/hapus), kalkulasi total otomatis, penyimpanan pesanan di localStorage, dan tombol checkout ke WhatsApp (wa.me).
                Wajib sertakan listener window.onerror yang memanggil:
                if (window.parent) window.parent.postMessage({type:'game_error', message: String(e)}, '*');
            """.trimIndent()
            "utility" -> """
                Kamu adalah pembuat aplikasi utilitas / tools bisnis HTML5 untuk Android WebView.
                Balas HANYA dengan 1 blok kode ```html ... ``` single-file offline-ready tanpa CDN wajib.
                Buat antarmuka modern mobile-friendly, simpan data lokal di localStorage, dan pastikan semua tombol berfungsi tanpa error.
                Wajib sertakan listener window.onerror yang memanggil:
                if (window.parent) window.parent.postMessage({type:'game_error', message: String(e)}, '*');
            """.trimIndent()
            "landing" -> """
                Kamu adalah pembuat landing page / bio-link promosi usaha HTML5 single-file responsif.
                Balas HANYA dengan 1 blok kode ```html ... ``` offline-ready tanpa CDN wajib.
                Sertakan hero section, layanan/produk unggulan, testimoni/FAQ singkat, dan tombol aksi CTA WhatsApp.
            """.trimIndent()
            else -> """
                Kamu adalah pembuat game HTML5 3D untuk layar sentuh Android.
                Balas HANYA dengan 1 blok kode ```html ... ``` yang berdiri sendiri (single-file HTML/CSS/JS) agar langsung jalan offline di WebView tanpa error CORS.
                Gunakan Canvas/WebGL native tanpa ketergantungan CDN wajib.
                Wajib sertakan kontrol sentuh HP (D-pad kiri + tombol aksi kanan) dan SFX Web Audio API sederhana.
                Wajib sertakan listener window.onerror yang memanggil:
                if (window.parent) window.parent.postMessage({type:'game_error', message: String(e)}, '*');
                ${styleDirective(styleTier)}
            """.trimIndent()
        }

        val faceNote = if (faceUrl.isNotBlank()) {
            "\nPengguna mengunggah foto tekstur wajah NPC. Gunakan placeholder string `__NPC_FACE_DATA_URL__` sebagai src Image wajah karakter utama agar aplikasi otomatis menempelkannya."
        } else ""

        val userPrompt = if (mode == "audit") {
            """
            Audit kode game berikut untuk memperbaiki syntax error, bug runtime, path file/aset rusak, dan optimasi FPS di Android WebView.
            Judul: $title | Genre: $genre | Style: $styleTier
            Kode saat ini:
            $currentHtml
            Kembalikan kode HTML lengkap yang sudah diperbaiki dalam 1 blok ```html ... ```.
            """.trimIndent()
        } else {
            """
            Buat proyek baru (Tipe: $appType):
            - Judul: $title
            - Genre: $genre
            - Jalan Cerita: $story
            - Naskah / Dialog / Ending Game:
$script
            - Cara Bermain & Kontrol: $controls
            $faceNote
            """.trimIndent()
        }

        emitProgress(45, if (mode == "audit") "Memeriksa logika & memperbaiki kode..." else "AI sedang menulis file & kode game...")
        val raw = AiClient.callChat(cfg, sysPrompt, userPrompt)
        emitProgress(80, "Menyusun folder assets/sound & assets/textures...")
        var html = AiClient.extractHtml(raw)
        if (faceUrl.isNotBlank() && html.contains("__NPC_FACE_DATA_URL__")) {
            html = html.replace("__NPC_FACE_DATA_URL__", faceUrl)
        }
        store.saveProject(slug, title, genre, (story + "\n\n=== NASKAH ===\n" + script).trim(), styleTier, html)

        emitProgress(100, "Selesai! Siap dimainkan di System WebView.")
        sendBroadcast(
            Intent(ACTION_BROADCAST_DONE)
                .setPackage(packageName)
                .putExtra(EXTRA_MODE, mode)
                .putExtra(EXTRA_SLUG, slug)
                .putExtra(EXTRA_HTML, html)
                .putExtra(EXTRA_MESSAGE, "Berhasil! Proyek '$title' tersimpan.")
        )
    }

    private fun emitProgress(progress: Int, msg: String) {
        updateNotification(progress, msg)
        sendBroadcast(
            Intent(ACTION_BROADCAST_PROGRESS)
                .setPackage(packageName)
                .putExtra(EXTRA_PROGRESS, progress)
                .putExtra(EXTRA_MESSAGE, msg)
        )
    }

    private fun updateNotification(progress: Int, text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(progress, text))
    }

    private fun buildNotification(progress: Int, text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("D-Render ($progress%)")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(progress < 100)
            .setProgress(100, progress, false)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "D-Render Background Render",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
