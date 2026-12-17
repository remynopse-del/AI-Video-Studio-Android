package com.aivideostudio

import android.net.Uri
import android.content.Intent
import android.os.Bundle
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.media3.common.util.UnstableApi
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.webkit.WebViewAssetLoader
import java.io.File
import java.io.IOException

@UnstableApi
class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private lateinit var pickMedia: ActivityResultLauncher<Array<String>>
    private lateinit var createDocument: ActivityResultLauncher<String>
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var pendingBytes: ByteArray? = null
    private var pendingNativeFile: File? = null
    private var selectedMediaUri: Uri? = null
    private var nativeExporter: NativeMediaExporter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pickMedia = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            selectedMediaUri = uri
            if (uri != null) {
                try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) { }
                getSharedPreferences("media_selection", MODE_PRIVATE).edit().putString("selected_uri", uri.toString()).apply()
            }
            fileChooserCallback?.onReceiveValue(uri?.let { arrayOf(it) })
            fileChooserCallback = null
        }
        selectedMediaUri = savedInstanceState?.getString("selectedMediaUri")?.let(Uri::parse)
            ?: getSharedPreferences("media_selection", MODE_PRIVATE).getString("selected_uri", null)?.let(Uri::parse)
        createDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
            val bytes = pendingBytes
            val file = pendingNativeFile
            pendingBytes = null
            pendingNativeFile = null
            var saved = false
            if (uri != null) {
                try {
                    val output = contentResolver.openOutputStream(uri) ?: throw IOException("The document provider did not open an output stream.")
                    output.use {
                        when {
                            bytes != null -> it.write(bytes)
                            file != null -> file.inputStream().use { input -> input.copyTo(it) }
                        }
                    }
                    saved = true
                } catch (error: Exception) {
                    notifyWeb("Could not save the export: ${error.message ?: "storage error"}.")
                }
            }
            if (saved) file?.delete()
            notifyWeb(if (saved) "Export saved." else if (uri == null) "Export save cancelled." else "Export was not saved; the temporary output was retained where possible.")
        }

        nativeExporter = NativeMediaExporter(
            this,
            onStatus = { notifyWeb(it) },
            onComplete = { file ->
                runOnUiThread {
                    pendingNativeFile = file
                    createDocument.launch("open-media-studio.mp4")
                }
            },
            onFailure = { message -> notifyWeb(message) }
        )

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = true
            settings.mediaPlaybackRequiresUserGesture = true
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
                    assetLoader.shouldInterceptRequest(request.url)
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView,
                    filePathCallback: ValueCallback<Array<Uri>>,
                    fileChooserParams: FileChooserParams
                ): Boolean {
                    this@MainActivity.fileChooserCallback?.onReceiveValue(null)
                    this@MainActivity.fileChooserCallback = filePathCallback
                    pickMedia.launch(arrayOf("*/*"))
                    return true
                }
            }
            addJavascriptInterface(AndroidMediaBridge(), "AndroidMedia")
            loadUrl("https://appassets.androidplatform.net/assets/studio/index.html")
        }
        setContentView(webView)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }

    private fun notifyWeb(message: String) {
        runOnUiThread {
            if (::webView.isInitialized) {
                val safe = org.json.JSONObject.quote(message)
                webView.evaluateJavascript("window.onNativeExportStatus && window.onNativeExportStatus($safe)", null)
            }
        }
    }

    inner class AndroidMediaBridge {
        @JavascriptInterface
        fun saveFile(name: String, mime: String, base64: String) {
            if (base64.length > 28_000_000) {
                notifyWeb("This file is too large for the WebView save bridge. Use the browser download link or native MP4 export.")
                return
            }
            try {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                if (bytes.size > 20 * 1024 * 1024) {
                    notifyWeb("This file is too large for the WebView save bridge. Use the browser download link or native MP4 export.")
                    return
                }
                val safeName = name.replace(92.toChar(), '/').substringAfterLast('/')
                    .replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "open-media-export" }
                runOnUiThread {
                    pendingBytes = bytes
                    createDocument.launch(safeName)
                }
            } catch (error: Exception) {
                notifyWeb("Could not prepare the file for saving: ${error.message ?: "invalid file data"}.")
            }
        }

        @JavascriptInterface
        fun exportNativeMp4(startMs: Long, endMs: Long, outputWidth: Int, removeAudio: Boolean, targetSizeMb: Double) {
            val uri = selectedMediaUri
            if (uri == null) {
                notifyWeb("Re-select the source video using the Android picker, then try native export.")
                return
            }
            runOnUiThread {
                nativeExporter?.exportMp4(uri, startMs, endMs, outputWidth, removeAudio, targetSizeMb)
            }
        }

        @JavascriptInterface
        fun cancelNativeExport() {
            runOnUiThread { nativeExporter?.cancel() }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        selectedMediaUri?.let { outState.putString("selectedMediaUri", it.toString()) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        nativeExporter?.cancel()
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
