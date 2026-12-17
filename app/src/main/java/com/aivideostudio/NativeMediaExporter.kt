package com.aivideostudio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.transformer.ProgressHolder
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import kotlin.math.roundToInt

/**
 * Native MP4 export path. Uses Media3/MediaCodec and does not require a CUDA-capable GPU.
 * Supports trim, proportional resize and optional audio removal.
 */
@OptIn(UnstableApi::class)
class NativeMediaExporter(
    context: Context,
    private val onStatus: (String) -> Unit,
    private val onComplete: (File) -> Unit,
    private val onFailure: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var transformer: Transformer? = null
    private var outputFile: File? = null
    private val progressHolder = ProgressHolder()
    private val progressPoll = object : Runnable {
        override fun run() {
            val active = transformer ?: return
            try {
                if (active.getProgress(progressHolder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onStatus("Android export · ${progressHolder.progress}%")
                }
            } catch (_: IllegalStateException) {
                // A completion callback may race the next progress tick.
            }
            if (transformer != null) handler.postDelayed(this, 500L)
        }
    }

    fun exportMp4(uri: Uri, startMs: Long, endMs: Long, outputWidth: Int, removeAudio: Boolean, targetSizeMb: Double) {
        if (transformer != null) {
            onFailure("An export is already running.")
            return
        }
        if (startMs < 0L || endMs <= startMs || endMs - startMs > 40_050L) {
            onFailure("Choose a valid trim range of 40 seconds or less.")
            return
        }
        if (outputWidth != 0 && outputWidth !in 256..1920) {
            onFailure("Output width must be between 256 and 1920 pixels.")
            return
        }
        if (!targetSizeMb.isFinite() || (targetSizeMb != 0.0 && targetSizeMb !in 1.0..500.0)) {
            onFailure("Target size must be 1–500 MB, or blank for no target.")
            return
        }
        val sourceDurationMs = readVideoDuration(uri)
        if (sourceDurationMs != null && endMs > sourceDurationMs + 250L) {
            onFailure("Trim end exceeds the source video duration.")
            return
        }

        val videoEffects = mutableListOf<androidx.media3.common.Effect>()
        if (outputWidth > 0) {
            val dimensions = readVideoDimensions(uri)
            if (dimensions == null) {
                onFailure("Could not read video dimensions. Retry without a resize width.")
                return
            }
            val (sourceWidth, sourceHeight) = dimensions
            val safeWidth = outputWidth.coerceIn(256, 1920).let { if (it % 2 == 0) it else it - 1 }
            val safeHeight = ((safeWidth.toDouble() * sourceHeight / sourceWidth).roundToInt())
                .coerceAtLeast(2).let { if (it % 2 == 0) it else it - 1 }
            videoEffects.add(
                Presentation.createForWidthAndHeight(
                    safeWidth,
                    safeHeight,
                    Presentation.LAYOUT_SCALE_TO_FIT
                )
            )
        }

        val targetBytes = if (targetSizeMb > 0.0) (targetSizeMb.coerceIn(1.0, 500.0) * 1_000_000.0).toLong() else 0L
        val durationSeconds = (endMs - startMs) / 1000.0
        val requestedVideoBitrate = if (targetBytes > 0L) {
            val audioBudget = if (removeAudio) 0.0 else 128_000.0
            (((targetBytes * 8.0 * 0.90) / durationSeconds) - audioBudget).toLong().coerceIn(150_000L, 20_000_000L).toInt()
        } else null

        val output = File(appContext.cacheDir, "native-export-${System.currentTimeMillis()}.mp4")
        outputFile = output
        val clipping = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build()
        val item = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(clipping)
            .build()
        val edited = EditedMediaItem.Builder(item)
            .setRemoveAudio(removeAudio)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        onStatus("Preparing Android Media3 export…")
        val transformerBuilder = Transformer.Builder(appContext)
        if (requestedVideoBitrate != null) {
            val encoderFactory = DefaultEncoderFactory.Builder(appContext)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(requestedVideoBitrate).build())
                .build()
            transformerBuilder.setEncoderFactory(encoderFactory)
            onStatus("Target " + targetSizeMb + " MB · requesting about " + (requestedVideoBitrate / 1000) + " kbps video. Actual size depends on device encoder.")
        }
        val active = transformerBuilder
            .addListener(object : Transformer.Listener {
                override fun onCompleted(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult
                ) {
                    handler.removeCallbacks(progressPoll)
                    transformer = null
                    outputFile = null
                    if (output.exists() && output.length() > 0L) {
                        val actualBytes = output.length()
                        val actualMb = actualBytes / 1_000_000.0
                        val sizeNote = if (targetBytes > 0L && actualBytes > targetBytes) " · target exceeded (hardware encoder may ignore bitrate)" else if (targetBytes > 0L) " · within requested target" else ""
                        onStatus("Export complete · " + String.format("%.2f", actualMb) + " MB" + sizeNote)
                        onComplete(output)
                    } else {
                        output.delete()
                        onFailure("The Android encoder produced an empty output file.")
                    }
                }

                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    handler.removeCallbacks(progressPoll)
                    transformer = null
                    outputFile = null
                    output.delete()
                    onFailure("Media3 export failed: ${exportException.message ?: "unsupported media format"}")
                }
            })
            .build()

        transformer = active
        try {
            active.start(edited, output.absolutePath)
            handler.post(progressPoll)
        } catch (error: Exception) {
            handler.removeCallbacks(progressPoll)
            transformer = null
            outputFile = null
            output.delete()
            onFailure("Could not start native export: ${error.message}")
        }
    }

    private fun readVideoDuration(uri: Uri): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun readVideoDimensions(uri: Uri): Pair<Int, Int>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
            var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                val swap = width
                width = height
                height = swap
            }
            if (width <= 0 || height <= 0) null else width to height
        } catch (_: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    fun cancel() {
        handler.removeCallbacks(progressPoll)
        transformer?.cancel()
        transformer = null
        outputFile?.delete()
        outputFile = null
        onStatus("Native export cancelled.")
    }
}
