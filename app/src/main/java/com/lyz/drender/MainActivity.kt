package com.lyz.drender

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lyz.drender.backend.BatteryHelper
import com.lyz.drender.backend.CoinManager
import com.lyz.drender.backend.ProjectStore
import com.lyz.drender.backend.RenderService
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var coinManager: CoinManager
    private lateinit var projectStore: ProjectStore

    private val renderReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                RenderService.ACTION_BROADCAST_PROGRESS -> {
                    val p = intent.getIntExtra(RenderService.EXTRA_PROGRESS, 0)
                    val m = intent.getStringExtra(RenderService.EXTRA_MESSAGE) ?: ""
                    sendEventToWeb("progress", JSONObject().put("progress", p).put("message", m))
                }
                RenderService.ACTION_BROADCAST_DONE -> {
                    val html = intent.getStringExtra(RenderService.EXTRA_HTML) ?: ""
                    val slug = intent.getStringExtra(RenderService.EXTRA_SLUG) ?: ""
                    val mode = intent.getStringExtra(RenderService.EXTRA_MODE) ?: "generate"
                    val msg = intent.getStringExtra(RenderService.EXTRA_MESSAGE) ?: "Selesai!"
                    sendEventToWeb(
                        "done",
                        JSONObject()
                            .put("mode", mode)
                            .put("slug", slug)
                            .put("message", msg)
                            .put("html", html)
                            .put("coins", JSONObject(coinManager.getStatusJson()))
                    )
                }
                RenderService.ACTION_BROADCAST_ERROR -> {
                    val m = intent.getStringExtra(RenderService.EXTRA_MESSAGE) ?: "Error"
                    sendEventToWeb("error", JSONObject().put("message", m))
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        hideSystemBars()

        coinManager = CoinManager(this)
        projectStore = ProjectStore(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        webView = findViewById(R.id.webView)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = WebViewClient()
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        webView.loadUrl("file:///android_asset/www/index.html")
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(RenderService.ACTION_BROADCAST_PROGRESS)
            addAction(RenderService.ACTION_BROADCAST_DONE)
            addAction(RenderService.ACTION_BROADCAST_ERROR)
        }
        ContextCompat.registerReceiver(this, renderReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        try { unregisterReceiver(renderReceiver) } catch (_: Exception) {}
        super.onStop()
    }

    private fun sendEventToWeb(type: String, payload: JSONObject) {
        val js = "window.onNativeEvent && window.onNativeEvent(${JSONObject.quote(type)}, ${payload});"
        runOnUiThread { webView.evaluateJavascript(js, null) }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun getCoins(): String = coinManager.getStatusJson()

        @JavascriptInterface
        fun spendCoins(amount: Int): Boolean = coinManager.spend(amount)

        @JavascriptInterface
        fun isBatteryUnrestricted(): Boolean = BatteryHelper.isIgnoringBatteryOptimizations(this@MainActivity)

        @JavascriptInterface
        fun requestBatteryUnrestricted(): Boolean = BatteryHelper.requestIgnoreBatteryOptimization(this@MainActivity)

        @JavascriptInterface
        fun saveProject(slug: String, title: String, genre: String, story: String, styleTier: String, html: String): Boolean {
            projectStore.saveProject(slug, title, genre, story, styleTier, html)
            return true
        }

        @JavascriptInterface
        fun listProjects(): String = projectStore.listProjectsJson()

        @JavascriptInterface
        fun readProjectHtml(slug: String): String = projectStore.readProjectHtml(slug)

        @JavascriptInterface
        fun startBackgroundTask(jsonStr: String): Boolean {
            val j = JSONObject(jsonStr)
            val mode = j.optString("mode", "generate")
            val styleTier = j.optString("styleTier", "ps1_photobash")

            val cost = when {
                mode == "audit" -> CoinManager.AI_AUDIT_COST
                styleTier == "ps3_semi" -> CoinManager.PS3_RENDER_COST
                else -> CoinManager.SYSTEM_RENDER_COST
            }

            if (cost > 0 && !coinManager.spend(cost)) {
                sendEventToWeb("error", JSONObject().put("message", "Koin tidak cukup (butuh $cost Koin)."))
                return false
            }

            val intent = Intent(this@MainActivity, RenderService::class.java).apply {
                action = RenderService.ACTION_START_TASK
                putExtra(RenderService.EXTRA_MODE, mode)
                putExtra(RenderService.EXTRA_SLUG, j.optString("slug", "game_burik"))
                putExtra(RenderService.EXTRA_TITLE, j.optString("title", "Game 3D Burik"))
                putExtra(RenderService.EXTRA_GENRE, j.optString("genre", "Horor Lokal"))
                putExtra(RenderService.EXTRA_STORY, j.optString("story", ""))
                putExtra(RenderService.EXTRA_SCRIPT, j.optString("script", ""))
                putExtra(RenderService.EXTRA_CONTROLS, j.optString("controls", ""))
                putExtra(RenderService.EXTRA_STYLE_TIER, styleTier)
                putExtra(RenderService.EXTRA_APP_TYPE, j.optString("appType", "game"))
                putExtra(RenderService.EXTRA_FACE_URL, j.optString("faceUrl", ""))
                putExtra(RenderService.EXTRA_BASE_URL, j.optString("baseUrl", ""))
                putExtra(RenderService.EXTRA_API_KEY, j.optString("apiKey", ""))
                putExtra(RenderService.EXTRA_MODEL, j.optString("model", ""))
                putExtra(RenderService.EXTRA_CURRENT_HTML, j.optString("currentHtml", ""))
            }
            RenderService.start(this@MainActivity, intent)
            return true
        }
    }
}
