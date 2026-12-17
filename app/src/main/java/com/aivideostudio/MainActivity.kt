package com.aivideostudio

import android.net.Uri
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.io.File
import java.io.IOException

@UnstableApi
class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private lateinit var pickMedia: ActivityResultLauncher<Array<String>>
    private lateinit var createDocument: ActivityResultLauncher<String>
    private lateinit var requestNotificationPermission: ActivityResultLauncher<String>
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var pendingBytes: ByteArray? = null
    private var pendingNativeFile: File? = null
    @Volatile private var selectedMediaUri: Uri? = null
    private var savePromptLaunched = false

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
        requestNotificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) notifyWeb("Export continues, but notifications are disabled. Keep the app open to monitor progress or enable notifications in Android Settings.")
        }
        createDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
            val bytes = pendingBytes
            val file = pendingNativeFile ?: getSharedPreferences("media_selection", MODE_PRIVATE)
                .getString("pending_native_output", null)?.let(::File)
            pendingBytes = null
            if (uri == null) {
                savePromptLaunched = false
                pendingNativeFile = file
                notifyWeb(if (file?.isFile == true) "Export ready to save. Tap Save completed export when ready." else "Export save cancelled.")
            } else {
                lifecycleScope.launch {
                    val error = withContext(Dispatchers.IO) {
                        try {
                            val output = contentResolver.openOutputStream(uri)
                                ?: throw IOException("The document provider did not open an output stream.")
                            output.use {
                                when {
                                    bytes != null -> it.write(bytes)
                                    file != null && file.isFile -> file.inputStream().use { input -> input.copyTo(it, 131072) }
                                    else -> throw IOException("The completed export is no longer available.")
                                }
                            }
                            null
                        } catch (failure: Exception) {
                            failure.message ?: "storage error"
                        }
                    }
                    savePromptLaunched = false
                    if (error == null) {
                        file?.delete()
                        pendingNativeFile = null
                        getSharedPreferences("media_selection", MODE_PRIVATE).edit().remove("pending_native_output").apply()
                        notifyWeb("Export saved.")
                    } else {
                        pendingNativeFile = file
                        notifyWeb("Could not save the export: " + error + ". The private copy is retained; tap Save completed export to retry.")
                    }
                }
            }
        }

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

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val url = request.url
                    val trustedAppAsset = url.scheme == "https" &&
                        url.host == "appassets.androidplatform.net" &&
                        (url.path?.startsWith("/assets/") == true)
                    if (trustedAppAsset) return false
                    if (request.isForMainFrame && (url.scheme == "https" || url.scheme == "http")) {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, url)) }
                    }
                    return true
                }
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
        observeNativeExport()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }


    private fun observeNativeExport() {
        WorkManager.getInstance(this).getWorkInfosForUniqueWorkLiveData(NativeExportWorker.UNIQUE)
            .observe(this) { infos ->
                val latestId = getSharedPreferences("media_selection", MODE_PRIVATE).getString("native_work_id", null)
                val info = infos.firstOrNull { it.id.toString() == latestId } ?: infos.lastOrNull() ?: return@observe
                when (info.state) {
                    WorkInfo.State.RUNNING -> notifyWeb("Android export · " + info.progress.getInt(NativeExportWorker.KEY_PROGRESS, 0) + "%")
                    WorkInfo.State.SUCCEEDED -> {
                        val path = info.outputData.getString(NativeExportWorker.KEY_OUTPUT)
                        if (path == null) {
                            getSharedPreferences("media_selection", MODE_PRIVATE).edit().remove("native_work_id").apply()
                            notifyWeb("Export finished but did not return an output path.")
                            return@observe
                        }
                        val file = File(path)
                        if (!file.isFile || file.length() <= 0L) {
                            getSharedPreferences("media_selection", MODE_PRIVATE).edit().remove("native_work_id").apply()
                            notifyWeb("Export finished but its output file is missing.")
                            return@observe
                        }
                        getSharedPreferences("media_selection", MODE_PRIVATE).edit().putString("pending_native_output", path).apply()
                        pendingNativeFile = file
                        notifyWeb("Export ready to save. Choose a location for your MP4.")
                        webView.post { promptSaveNativeFile(file) }
                    }
                    WorkInfo.State.FAILED -> notifyWeb("Native export failed: " + (info.outputData.getString(NativeExportWorker.KEY_ERROR) ?: "unknown error"))
                    WorkInfo.State.CANCELLED -> notifyWeb("Native export cancelled.")
                    else -> Unit
                }
            }
    }

    private fun promptSaveNativeFile(file: File) {
        if (savePromptLaunched || isFinishing || isDestroyed || !file.isFile) return
        savePromptLaunched = true
        pendingNativeFile = file
        createDocument.launch("open-media-studio.mp4")
    }

    private fun enqueueNativeExport(uri: Uri, start: Long, end: Long, width: Int, mute: Boolean, target: Double) {
        val data = Data.Builder().putString(NativeExportWorker.KEY_URI, uri.toString())
            .putLong(NativeExportWorker.KEY_START, start).putLong(NativeExportWorker.KEY_END, end)
            .putInt(NativeExportWorker.KEY_WIDTH, width).putBoolean(NativeExportWorker.KEY_MUTE, mute)
            .putDouble(NativeExportWorker.KEY_TARGET, target).build()
        val request = OneTimeWorkRequestBuilder<NativeExportWorker>().setInputData(data).build()
        getSharedPreferences("media_selection", MODE_PRIVATE).edit().putString("native_work_id", request.id.toString()).apply()
        WorkManager.getInstance(this).enqueueUniqueWork(NativeExportWorker.UNIQUE, ExistingWorkPolicy.KEEP, request)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        notifyWeb("Native Android export queued. Progress and cancellation are available in the notification.")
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
                enqueueNativeExport(uri, startMs, endMs, outputWidth, removeAudio, targetSizeMb)
            }
        }

        @JavascriptInterface
        fun saveCompletedNativeExport() {
            runOnUiThread {
                val file = pendingNativeFile ?: getSharedPreferences("media_selection", MODE_PRIVATE).getString("pending_native_output", null)?.let(::File)
                if (file?.isFile == true) promptSaveNativeFile(file) else notifyWeb("No completed export is waiting to be saved.")
            }
        }

        @JavascriptInterface
        fun cancelNativeExport() {
            runOnUiThread { WorkManager.getInstance(this@MainActivity).cancelUniqueWork(NativeExportWorker.UNIQUE) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        selectedMediaUri?.let { outState.putString("selectedMediaUri", it.toString()) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
