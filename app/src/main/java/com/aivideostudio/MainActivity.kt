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
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

@UnstableApi
class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private lateinit var pickMedia: ActivityResultLauncher<Array<String>>
    private lateinit var createDocument: ActivityResultLauncher<String>
    private lateinit var requestNotificationPermission: ActivityResultLauncher<String>
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var pendingBytes: ByteArray? = null
    @Volatile private var pendingNativeFile: File? = null
    @Volatile private var pendingNativeFileName: String? = null
    @Volatile private var selectedMediaUri: Uri? = null
    @Volatile private var savePromptLaunched = false
    @Volatile private var nativeExportBusy = false
    private val chunkSaveLock = Any()
    private var chunkSaveId: String? = null
    private var chunkSaveFile: File? = null
    private var chunkSaveStream: FileOutputStream? = null
    private var chunkSaveExpectedBytes = 0L
    private var chunkSaveReceivedBytes = 0L
    private var chunkSaveName = ""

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
            val file = if (bytes == null) pendingNativeFile ?: getSharedPreferences("media_selection", MODE_PRIVATE)
                .getString("pending_native_output", null)?.let(::File) else null
            val fileName = pendingNativeFileName ?: getSharedPreferences("media_selection", MODE_PRIVATE)
                .getString("pending_native_output_name", "open-media-studio.mp4") ?: "open-media-studio.mp4"
            pendingBytes = null
            if (uri == null) {
                savePromptLaunched = false
                if (file?.isFile == true) {
                    pendingNativeFile = file
                    pendingNativeFileName = fileName
                    notifyWeb("Export ready to save. Tap Save completed export when ready.")
                } else {
                    notifyWeb(if (bytes != null) "File save cancelled." else "Export save cancelled.")
                }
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
                        if (file != null) {
                            file.delete()
                            pendingNativeFile = null
                            pendingNativeFileName = null
                            getSharedPreferences("media_selection", MODE_PRIVATE).edit()
                                .remove("pending_native_output").remove("pending_native_output_name").apply()
                            notifyWeb("Export saved.")
                        } else {
                            notifyWeb("File saved.")
                        }
                    } else {
                        if (file != null) {
                            pendingNativeFile = file
                            pendingNativeFileName = fileName
                        }
                        notifyWeb("Could not save the file: " + error + ". The private copy is retained where available.")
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
        cleanupStalePartialExports()
        observeNativeExport()
        restorePendingExport()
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
                    ?: return@observe
                val info = infos.firstOrNull { it.id.toString() == latestId } ?: return@observe
                when (info.state) {
                    WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING -> {
                        nativeExportBusy = true
                        if (info.state == WorkInfo.State.RUNNING) notifyWeb("Android export · " + info.progress.getInt(NativeExportWorker.KEY_PROGRESS, 0) + "%")
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        nativeExportBusy = false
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
                        val name = "open-media-studio.mp4"
                        getSharedPreferences("media_selection", MODE_PRIVATE).edit()
                            .putString("pending_native_output", path).putString("pending_native_output_name", name)
                            .remove("native_work_id").apply()
                        pendingNativeFile = file
                        pendingNativeFileName = name
                        notifyWeb("Export ready to save. Choose a location for your MP4.")
                        webView.post { promptSaveNativeFile(file, name) }
                    }
                    WorkInfo.State.FAILED -> {
                        nativeExportBusy = false
                        getSharedPreferences("media_selection", MODE_PRIVATE).edit().remove("native_work_id").apply()
                        notifyWeb("Native export failed: " + (info.outputData.getString(NativeExportWorker.KEY_ERROR) ?: "unknown error"))
                    }
                    WorkInfo.State.CANCELLED -> {
                        nativeExportBusy = false
                        getSharedPreferences("media_selection", MODE_PRIVATE).edit().remove("native_work_id").apply()
                        notifyWeb("Native export cancelled.")
                    }
                    else -> Unit
                }
            }
    }

    private fun promptSaveNativeFile(file: File, name: String = pendingNativeFileName ?: "open-media-studio.mp4") {
        if (!file.isFile) return
        pendingNativeFile = file
        pendingNativeFileName = name
        getSharedPreferences("media_selection", MODE_PRIVATE).edit()
            .putString("pending_native_output", file.absolutePath).putString("pending_native_output_name", name).apply()
        if (savePromptLaunched || isFinishing || isDestroyed) return
        savePromptLaunched = true
        createDocument.launch(name)
    }

    private fun restorePendingExport() {
        val prefs = getSharedPreferences("media_selection", MODE_PRIVATE)
        val path = prefs.getString("pending_native_output", null) ?: return
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) {
            prefs.edit().remove("pending_native_output").remove("pending_native_output_name").apply()
            return
        }
        val name = prefs.getString("pending_native_output_name", "open-media-studio.mp4") ?: "open-media-studio.mp4"
        pendingNativeFile = file
        pendingNativeFileName = name
        webView.post { promptSaveNativeFile(file, name) }
    }

    private fun cleanupStalePartialExports() {
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        File(filesDir, "exports").listFiles()?.filter { it.name.endsWith(".part") && it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private fun safeExportName(name: String): String =
        name.replace(92.toChar(), '/').substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "open-media-export" }

    private fun abortChunkSaveLocked() {
        runCatching { chunkSaveStream?.close() }
        chunkSaveFile?.delete()
        chunkSaveId = null
        chunkSaveFile = null
        chunkSaveStream = null
        chunkSaveExpectedBytes = 0L
        chunkSaveReceivedBytes = 0L
        chunkSaveName = ""
    }
    private fun enqueueNativeExport(uri: Uri, start: Long, end: Long, width: Int, mute: Boolean, target: Double) {
        val data = Data.Builder().putString(NativeExportWorker.KEY_URI, uri.toString())
            .putLong(NativeExportWorker.KEY_START, start).putLong(NativeExportWorker.KEY_END, end)
            .putInt(NativeExportWorker.KEY_WIDTH, width).putBoolean(NativeExportWorker.KEY_MUTE, mute)
            .putDouble(NativeExportWorker.KEY_TARGET, target).build()
        if (nativeExportBusy || savePromptLaunched || pendingNativeFile?.isFile == true ||
            synchronized(chunkSaveLock) { chunkSaveId != null }) {
            notifyWeb("Save the current export and finish the active save before starting another export.")
            return
        }
        nativeExportBusy = true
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
                notifyWeb("This file is too large for the small-file bridge. The chunked save path should be used.")
                return
            }
            try {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                if (bytes.size > 20 * 1024 * 1024) {
                    notifyWeb("This file is too large for the small-file bridge. The chunked save path should be used.")
                    return
                }
                val safeName = safeExportName(name)
                runOnUiThread {
                    if (savePromptLaunched) { notifyWeb("Finish the current save first."); return@runOnUiThread }
                    pendingBytes = bytes
                    savePromptLaunched = true
                    createDocument.launch(safeName)
                }
            } catch (error: Exception) {
                notifyWeb("Could not prepare the file for saving: ${error.message ?: "invalid file data"}.")
            }
        }

        @JavascriptInterface
        fun beginFileSave(name: String, mime: String, totalBytes: Long): String {
            if (totalBytes <= 0L || totalBytes > 600L * 1024L * 1024L || nativeExportBusy ||
                savePromptLaunched || pendingNativeFile?.isFile == true) return ""
            val directory = File(filesDir, "exports")
            if (!directory.exists() && !directory.mkdirs()) return ""
            synchronized(chunkSaveLock) {
                if (chunkSaveId != null) return ""
                val id = UUID.randomUUID().toString()
                val file = File(directory, "web-export-$id.part")
                return try {
                    chunkSaveStream = FileOutputStream(file)
                    chunkSaveId = id
                    chunkSaveFile = file
                    chunkSaveExpectedBytes = totalBytes
                    chunkSaveReceivedBytes = 0L
                    chunkSaveName = safeExportName(name)
                    id
                } catch (_: Exception) {
                    file.delete()
                    abortChunkSaveLocked()
                    ""
                }
            }
        }

        @JavascriptInterface
        fun writeFileChunk(id: String, base64: String): Boolean {
            synchronized(chunkSaveLock) {
                if (id != chunkSaveId) return false
                return try {
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    if (bytes.isEmpty() || chunkSaveReceivedBytes + bytes.size > chunkSaveExpectedBytes) {
                        abortChunkSaveLocked()
                        false
                    } else {
                        chunkSaveStream?.write(bytes) ?: throw IOException("The temporary file is closed.")
                        chunkSaveReceivedBytes += bytes.size
                        true
                    }
                } catch (_: Exception) {
                    abortChunkSaveLocked()
                    false
                }
            }
        }

        @JavascriptInterface
        fun finishFileSave(id: String): Boolean {
            val ready = synchronized(chunkSaveLock) {
                if (id != chunkSaveId || chunkSaveReceivedBytes != chunkSaveExpectedBytes) {
                    abortChunkSaveLocked()
                    return false
                }
                try {
                    chunkSaveStream?.flush()
                    chunkSaveStream?.fd?.sync()
                    chunkSaveStream?.close()
                    chunkSaveStream = null
                    val partial = chunkSaveFile ?: throw IOException("Temporary export is missing.")
                    val name = chunkSaveName
                    val completed = File(partial.parentFile, "web-export-$id-$name")
                    if (!partial.renameTo(completed)) throw IOException("Could not finalize the temporary export.")
                    chunkSaveId = null
                    chunkSaveFile = null
                    chunkSaveExpectedBytes = 0L
                    chunkSaveReceivedBytes = 0L
                    chunkSaveName = ""
                    completed to name
                } catch (_: Exception) {
                    abortChunkSaveLocked()
                    return false
                }
            }
            val file = ready.first
            val name = ready.second
            getSharedPreferences("media_selection", MODE_PRIVATE).edit()
                .putString("pending_native_output", file.absolutePath)
                .putString("pending_native_output_name", name).apply()
            runOnUiThread {
                pendingNativeFile = file
                pendingNativeFileName = name
                notifyWeb("Export ready to save. Choose a location for your file.")
                promptSaveNativeFile(file, name)
            }
            return true
        }

        @JavascriptInterface
        fun abortFileSave(id: String) {
            synchronized(chunkSaveLock) {
                if (id == chunkSaveId) abortChunkSaveLocked()
            }
        }

        @JavascriptInterface
        fun exportNativeMp4(startMs: Long, endMs: Long, outputWidth: Int, removeAudio: Boolean, targetSizeMb: Double) {
            val uri = selectedMediaUri
            if (uri == null) {
                notifyWeb("Re-select the source video using the Android picker, then try native export.")
                return
            }
            runOnUiThread { enqueueNativeExport(uri, startMs, endMs, outputWidth, removeAudio, targetSizeMb) }
        }

        @JavascriptInterface
        fun saveCompletedNativeExport() {
            runOnUiThread {
                val file = pendingNativeFile ?: getSharedPreferences("media_selection", MODE_PRIVATE)
                    .getString("pending_native_output", null)?.let(::File)
                val name = pendingNativeFileName ?: getSharedPreferences("media_selection", MODE_PRIVATE)
                    .getString("pending_native_output_name", "open-media-studio.mp4") ?: "open-media-studio.mp4"
                if (file?.isFile == true) promptSaveNativeFile(file, name)
                else notifyWeb("No completed export is waiting to be saved.")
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
        synchronized(chunkSaveLock) { abortChunkSaveLocked() }
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
