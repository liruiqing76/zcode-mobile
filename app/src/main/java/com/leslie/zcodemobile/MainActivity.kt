package com.leslie.zcodemobile

import android.annotation.SuppressLint
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/**
 * 主界面:全屏 WebView 加载官方远程页面。
 * 壳只负责三件事:配置持久化、断线自动重连、扫码更新密钥。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var errorOverlay: View
    private lateinit var errorDetail: TextView
    private lateinit var btnMenu: ImageButton

    private var targetUrl: String? = null
    private var failed = false
    private var attempt = 0
    private val handler = Handler(Looper.getMainLooper())
    private var retryRunnable: Runnable? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            // 网络恢复时若处于失败态,立即重连
            runOnUiThread { if (failed) retryNow() }
        }
    }

    private val scanLauncher = registerForActivityResult(ScanContract()) { result ->
        val url = result.contents?.trim()
        if (!url.isNullOrEmpty() && url.startsWith("http")) {
            ConnectionStore.save(this, url)
            targetUrl = url
            retryNow()
        }
    }

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val cb = pendingFileChooser
            pendingFileChooser = null
            cb?.onReceiveValue(
                WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            )
        }

    private var pendingFileChooser: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        errorOverlay = findViewById(R.id.errorOverlay)
        errorDetail = findViewById(R.id.errorDetail)
        btnMenu = findViewById(R.id.btnMenu)

        targetUrl = ConnectionStore.load(this)
        if (targetUrl == null) {
            startActivity(Intent(this, ConnectActivity::class.java))
            finish()
            return
        }

        setupWebView()
        btnMenu.setOnClickListener { showMenu() }
        findViewById<View>(R.id.btnRetry).setOnClickListener { retryNow() }
        findViewById<View>(R.id.btnUpdate).setOnClickListener { launchScan() }

        registerNetworkCallback()
        webView.loadUrl(targetUrl!!)
    }

    override fun onResume() {
        super.onResume()
        // 锁屏/切后台回来时,若已失联则自动恢复
        if (failed) retryNow()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try {
            (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager)
                .unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        webView.destroy()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // 有历史则网页内后退;否则退到后台而非退出,保持连接
        if (webView.canGoBack()) webView.goBack() else moveTaskToBack(true)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        webView.setBackgroundColor(0xFF0F1419.toInt())

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                return when (request.url.scheme) {
                    "http", "https" -> false // 官方页面内跳转留在壳里
                    else -> {
                        // mailto:/intent: 等交给系统
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, request.url))
                        } catch (_: Exception) {
                        }
                        true
                    }
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (!failed) {
                    attempt = 0
                    hideOverlay()
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    showFailed("网络错误：${error.description}")
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse
            ) {
                if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                    showFailed(
                        "服务返回 ${errorResponse.statusCode}。\n" +
                            "若电脑端重新生成过远程链接或已升级，请点「更新连接」重新扫码。"
                    )
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                pendingFileChooser?.onReceiveValue(null)
                pendingFileChooser = callback
                return try {
                    fileChooserLauncher.launch(params.createIntent())
                    true
                } catch (_: Exception) {
                    pendingFileChooser = null
                    false
                }
            }
        }
    }

    // ---- 重连 ----

    private fun showFailed(detail: String) {
        failed = true
        errorDetail.text = detail
        errorOverlay.visibility = View.VISIBLE
        scheduleRetry()
    }

    private fun hideOverlay() {
        failed = false
        cancelRetry()
        errorOverlay.visibility = View.GONE
    }

    private fun scheduleRetry() {
        cancelRetry()
        val delays = intArrayOf(5_000, 15_000, 30_000, 60_000)
        val delay = delays[attempt.coerceAtMost(delays.lastIndex)].toLong()
        val r = Runnable {
            if (failed) {
                attempt++
                loadTarget()
            }
        }
        retryRunnable = r
        handler.postDelayed(r, delay)
    }

    private fun retryNow() {
        attempt = 0
        cancelRetry()
        loadTarget()
    }

    private fun loadTarget() {
        val url = targetUrl ?: return
        failed = false
        webView.loadUrl(url)
    }

    private fun cancelRetry() {
        retryRunnable?.let { handler.removeCallbacks(it) }
        retryRunnable = null
    }

    private fun registerNetworkCallback() {
        try {
            (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager)
                .registerDefaultNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
    }

    // ---- 菜单 ----

    private fun showMenu() {
        val popup = PopupMenu(this, btnMenu)
        popup.menu.add(getString(R.string.update_connection))
        popup.menu.add("重新加载")
        popup.menu.add("重新配置")
        popup.menu.add(getString(R.string.check_update))
        popup.menu.add(getString(R.string.about))
        popup.setOnMenuItemClickListener { item ->
            when (item.title) {
                getString(R.string.update_connection) -> launchScan()
                getString(R.string.check_update) -> checkForUpdate()
                getString(R.string.about) -> showAbout()
                "重新配置" -> {
                    ConnectionStore.clear(this)
                    startActivity(Intent(this, ConnectActivity::class.java))
                    finish()
                }
                else -> retryNow()
            }
            true
        }
        popup.show()
    }

    // ---- 检查更新 / 关于 ----

    private fun checkForUpdate() {
        Toast.makeText(this, "正在检查更新…", Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val info = UpdateChecker.fetchLatest()
                val isNewer = UpdateChecker.compareVersion(info.tagName, BuildConfig.VERSION_NAME) > 0
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (isNewer) showUpdateDialog(info)
                    else Toast.makeText(
                        this,
                        "已是最新版本（v${BuildConfig.VERSION_NAME}）",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    Toast.makeText(
                        this,
                        "检查更新失败：${e.message ?: "网络错误"}\n请检查网络后重试",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }

    private fun showUpdateDialog(info: UpdateChecker.ReleaseInfo) {
        val notes = info.body.trim().lines().take(8).joinToString("\n")
        val message = buildString {
            append("最新版本：${info.tagName}\n")
            append("当前版本：v${BuildConfig.VERSION_NAME}\n")
            if (notes.isNotBlank()) append("\n").append(notes)
        }
        AlertDialog.Builder(this)
            .setTitle("发现新版本")
            .setMessage(message)
            .setPositiveButton("下载 APK") { _, _ -> openExternal(info.apkUrl ?: info.htmlUrl) }
            .setNeutralButton("Releases 页面") { _, _ -> openExternal(info.htmlUrl) }
            .setNegativeButton("稍后", null)
            .show()
    }

    private fun showAbout() {
        val message = "ZCode Mobile v${BuildConfig.VERSION_NAME}\n\n" +
            "把 ZCode 电脑端的「远程访问」装进独立 Android App 的开源 WebView 壳。\n\n" +
            "GitHub：github.com/liruiqing76/zcode-mobile\n" +
            "开源协议：MIT\n\n" +
            "非官方工具，与 ZCode / Z.ai 官方无隶属关系。"
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.about))
            .setMessage(message)
            .setPositiveButton("打开 GitHub") { _, _ ->
                openExternal("https://github.com/liruiqing76/zcode-mobile")
            }
            .setNegativeButton("关闭", null)
            .show()
    }

    private fun openExternal(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchScan() {
        scanLauncher.launch(ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("对准电脑端 ZCode 显示的二维码")
            setBeepEnabled(false)
            setOrientationLocked(true)
        })
    }
}
