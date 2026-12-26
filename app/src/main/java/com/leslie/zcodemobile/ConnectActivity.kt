package com.leslie.zcodemobile

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/**
 * 首次配置页:粘贴完整远程链接,或扫描电脑端 ZCode 显示的二维码。
 */
class ConnectActivity : AppCompatActivity() {

    private lateinit var etUrl: EditText
    private lateinit var tvError: TextView

    private val scanLauncher = registerForActivityResult(ScanContract()) { result ->
        result.contents?.trim()?.let { handleUrl(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connect)
        etUrl = findViewById(R.id.etUrl)
        tvError = findViewById(R.id.tvError)

        // 已有配置则回填,方便修改
        ConnectionStore.load(this)?.let { etUrl.setText(it) }

        findViewById<Button>(R.id.btnScan).setOnClickListener { launchScan() }
        findViewById<Button>(R.id.btnPaste).setOnClickListener { pasteFromClipboard() }
        findViewById<Button>(R.id.btnSave).setOnClickListener { handleUrl(etUrl.text.toString().trim()) }
    }

    private fun launchScan() {
        scanLauncher.launch(ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("对准电脑端 ZCode 显示的二维码")
            setBeepEnabled(false)
            setOrientationLocked(true)
        })
    }

    @Suppress("DEPRECATION")
    private fun pasteFromClipboard() {
        val cm = getSystemService(ClipboardManager::class.java)
        val text = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
        if (!text.isNullOrEmpty()) {
            etUrl.setText(text)
            tvError.text = ""
        } else {
            tvError.text = "剪贴板是空的"
        }
    }

    private fun handleUrl(url: String) {
        when {
            url.isEmpty() -> tvError.text = "请先粘贴链接或扫码"
            !url.startsWith("http://") && !url.startsWith("https://") ->
                tvError.text = "链接应以 http(s):// 开头"
            else -> {
                ConnectionStore.save(this, url)
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
        }
    }
}
