package com.aivideostudio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@UnstableApi
class NativeExportWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    @Volatile private var active: Transformer? = null

    override suspend fun doWork(): Result {
        val uri = inputData.getString(KEY_URI)?.let(Uri::parse) ?: return fail("Select the source video again.")
        val start = inputData.getLong(KEY_START, -1L)
        val end = inputData.getLong(KEY_END, -1L)
        val width = inputData.getInt(KEY_WIDTH, 0)
        val mute = inputData.getBoolean(KEY_MUTE, false)
        val targetMb = inputData.getDouble(KEY_TARGET, 0.0)
        if (start < 0 || end <= start || end - start > 40_050) return fail("Choose a valid trim range of 40 seconds or less.")
        if (width != 0 && width !in 256..1920) return fail("Output width must be 256–1920 pixels.")
        if (!targetMb.isFinite() || (targetMb != 0.0 && targetMb !in 1.0..500.0)) return fail("Target size must be 1–500 MB, or blank.")
        val dir = File(applicationContext.filesDir, "exports")
        val output = File(dir, "native-export-$id.mp4")
        try {
            if (!dir.exists() && !dir.mkdirs()) return fail("Could not create the private export folder.")
            output.delete()
            setForeground(foregroundInfo(0, "Preparing video export"))
            val metadata = withContext(Dispatchers.IO) { readMetadata(uri) } ?: return fail("Could not read this video. Re-select it and retry.")
            if (end > metadata.first + 250) return fail("Trim end exceeds source duration.")
            val effects = mutableListOf<Effect>()
            if (width > 0) {
                val dimensions = NativeExportSizing.outputDimensions(width, metadata.second, metadata.third)
                effects.add(Presentation.createForWidthAndHeight(dimensions.first, dimensions.second, Presentation.LAYOUT_SCALE_TO_FIT))
            }
            val bitrate = NativeExportSizing.requestedVideoBitrate(targetMb, end - start, mute)
            val bytes = if (targetMb > 0) (targetMb * 1_000_000).toLong() else 0L
            val clipping = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(start).setEndPositionMs(end).build()
            val edited = EditedMediaItem.Builder(MediaItem.Builder().setUri(uri).setClippingConfiguration(clipping).build())
                .setRemoveAudio(mute).setEffects(Effects(emptyList(), effects)).build()
            val builder = Transformer.Builder(applicationContext)
            if (bitrate != null) builder.setEncoderFactory(DefaultEncoderFactory.Builder(applicationContext)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build()).build())
            awaitExport(builder, edited, output)
            if (!output.isFile || output.length() <= 0) { output.delete(); return fail("The encoder produced an empty output.") }
            val actual = output.length()/1_000_000.0
            val note = if (bytes > 0 && output.length() > bytes) " Target exceeded; the hardware encoder may ignore bitrate." else ""
            setProgress(androidx.work.Data.Builder().putInt(KEY_PROGRESS,100).build())
            postCompletionNotification(actual, note)
            return Result.success(androidx.work.Data.Builder().putString(KEY_OUTPUT,output.absolutePath)
                .putString(KEY_STATUS,"Export complete · "+String.format(Locale.US,"%.2f",actual)+" MB."+note).build())
        } catch (e: CancellationException) {
            withContext(NonCancellable+Dispatchers.Main.immediate) { runCatching { active?.cancel() }; active=null }
            output.delete(); throw e
        } catch (e: Exception) {
            withContext(NonCancellable+Dispatchers.Main.immediate) { runCatching { active?.cancel() }; active=null }
            output.delete(); return fail("Media3 export failed: "+(e.message ?: "unsupported media format"))
        }
    }

    private suspend fun awaitExport(builder: Transformer.Builder, item: EditedMediaItem, output: File) {
        val done = CompletableDeferred<Unit>()
        val transformer = withContext(Dispatchers.Main.immediate) {
            val t = builder.addListener(object: Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) { done.complete(Unit) }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { done.completeExceptionally(exportException) }
            }).build()
            active=t; t.start(item,output.absolutePath); t
        }
        try {
            while (!done.isCompleted) {
                delay(1000)
                val holder=ProgressHolder()
                val p=withContext(Dispatchers.Main.immediate) { runCatching { if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE) holder.progress else -1 }.getOrDefault(-1) }
                if(p>=0) {
                    setProgress(androidx.work.Data.Builder().putInt(KEY_PROGRESS,p).build())
                    setForeground(foregroundInfo(p,"Exporting video · "+p+"%"))
                }
            }
            done.await()
        } catch(e: CancellationException) {
            withContext(NonCancellable+Dispatchers.Main.immediate) { runCatching { transformer.cancel() } }
            throw e
        } finally { active=null }
    }

    private fun readMetadata(uri: Uri): Triple<Long,Int,Int>? {
        val r=MediaMetadataRetriever()
        return try {
            r.setDataSource(applicationContext,uri)
            val d=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: return null
            var w=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
            var h=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
            val rotation=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if(rotation==90||rotation==270){val t=w;w=h;h=t}
            if(d<=0||w<=0||h<=0)null else Triple(d,w,h)
        } catch(_:Exception){null} finally {r.release()}
    }

    private fun postCompletionNotification(actualMb: Double, sizeNote: String) {
        val context = applicationContext
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val open = PendingIntent.getActivity(
            context, 4104, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("Export ready to save")
            .setContentText("MP4 complete · " + String.format(Locale.US,"%.2f", actualMb) + " MB." + sizeNote + " Open the app to save it.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOngoing(false)
            .build()
        manager.notify(COMPLETION_NOTIFICATION_ID, notification)
    }

    private fun foregroundInfo(progress:Int,message:String):ForegroundInfo {
        val ctx=applicationContext
        val nm=ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(NotificationChannel(CHANNEL,"Media exports",NotificationManager.IMPORTANCE_LOW))
        val cancel=PendingIntent.getBroadcast(ctx,4102,Intent(ctx,CancelNativeExportReceiver::class.java).setAction(ACTION_CANCEL),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open=PendingIntent.getActivity(ctx,4103,Intent(ctx,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n=NotificationCompat.Builder(ctx,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("Open Media Studio")
            .setContentText(message).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(progress<100)
            .setProgress(100,progress.coerceIn(0,100),false).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Cancel",cancel).build()
        val type=when { Build.VERSION.SDK_INT>=35 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING; Build.VERSION.SDK_INT>=29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC; else -> 0 }
        return ForegroundInfo(NOTIFICATION_ID,n,type)
    }
    private fun fail(message:String)=Result.failure(androidx.work.Data.Builder().putString(KEY_ERROR,message).build())
    companion object {
        const val UNIQUE="native-mp4-export"
        const val KEY_URI="source_uri"; const val KEY_START="start_ms"; const val KEY_END="end_ms"
        const val KEY_WIDTH="output_width"; const val KEY_MUTE="remove_audio"; const val KEY_TARGET="target_size_mb"
        const val KEY_PROGRESS="progress"; const val KEY_OUTPUT="output_path"; const val KEY_STATUS="status"; const val KEY_ERROR="error"
        private const val CHANNEL="media_exports"; private const val NOTIFICATION_ID=4101
        const val COMPLETION_NOTIFICATION_ID=4104
        private const val ACTION_CANCEL="com.aivideostudio.CANCEL_NATIVE_EXPORT"
    }
}
