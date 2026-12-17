package com.aivideostudio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

/**
 * Native MP4 fast path. Uses Android Media3/MediaCodec where supported;
 * it does not require CUDA or an external GPU service.
 */
class NativeMediaExporter(
    context: Context,
    private val onStatus: (String) -> Unit,
    private val onComplete: (File) -> Unit,
    private val onFailure: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private var transformer: Transformer? = null

    fun exportTrimmedMp4(uri: Uri, startMs: Long, endMs: Long) {
        if (transformer != null) {
            onFailure("An export is already running.")
            return
        }
        if (startMs < 0L || endMs <= startMs) {
            onFailure("The selected trim range is invalid.")
            return
        }
        val output = File(appContext.cacheDir, "native-export-${System.currentTimeMillis()}.mp4")
        val clipping = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build()
        val item = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(clipping)
            .build()
        val edited = EditedMediaItem.Builder(item).build()
        onStatus("Starting Android Media3 export…")
        val active = Transformer.Builder(appContext)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    transformer = null
                    if (output.exists() && output.length() > 0L) onComplete(output)
                    else onFailure("The Android encoder produced an empty output file.")
                }
                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    transformer = null
                    output.delete()
                    onFailure("Media3 export failed: ${exportException.message ?: "unsupported media format"}")
                }
            })
            .build()
        transformer = active
        try {
            active.start(edited, output.absolutePath)
        } catch (error: Exception) {
            transformer = null
            output.delete()
            onFailure("Could not start native export: ${error.message}")
        }
    }

    fun cancel() {
        transformer?.cancel()
        transformer = null
    }
}
