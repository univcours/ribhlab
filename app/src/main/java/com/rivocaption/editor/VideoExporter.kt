package com.rivocaption.editor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.util.WeakHashMap

/** Real Media3 Transformer export: captions are drawn into video frames, not player UI. */
@UnstableApi
object VideoExporter {
    // Transformer.cancel() alone does not necessarily remove the unfinished cache MP4.
    private val temporaryFiles = WeakHashMap<Transformer, File>()

    fun cancel(transformer: Transformer) {
        transformer.cancel()
        synchronized(temporaryFiles) {
            temporaryFiles.remove(transformer)
        }?.delete()
    }

    fun start(
        context: Context,
        sourceUri: Uri,
        captions: List<Caption>,
        style: CaptionStyle = CaptionStyle.CLASSIC,
        appearance: CaptionAppearance = CaptionAppearance(),
        resolution: VideoResolution = VideoResolution.ORIGINAL,
        onComplete: (File) -> Unit,
        onFailure: (Throwable) -> Unit
    ): Transformer {
        require(captions.isNotEmpty()) { "A caption is required for rendered MP4 export" }
        val output = File.createTempFile("rivocaption-render-", ".mp4", context.cacheDir)
        check(output.delete()) { "Cannot prepare temporary output file" }
        // Fit the complete source frame, preserve the original aspect ratio.
        // The presentation effect (if chosen) precedes the subtitle overlay,
        // so the caption is drawn at the actual encoded output dimensions.
        val videoEffects = buildList {
            resolution.shortSidePx?.let { side ->
                add(Presentation.createForShortSide(side))
            }
            add(OverlayEffect(listOf(
                TimedCaptionOverlay(captions, style, appearance.sanitized()))))
        }
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(sourceUri))
            .setEffects(Effects(emptyList(), videoEffects))
            .build()
        lateinit var transformer: Transformer
        transformer = Transformer.Builder(context.applicationContext)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, result: ExportResult) {
                    synchronized(temporaryFiles) { temporaryFiles.remove(transformer) }
                    onComplete(output)
                }
                override fun onError(
                    composition: Composition,
                    result: ExportResult,
                    exception: ExportException
                ) {
                    synchronized(temporaryFiles) { temporaryFiles.remove(transformer) }
                    output.delete()
                    onFailure(exception)
                }
            })
            .build()
        synchronized(temporaryFiles) { temporaryFiles[transformer] = output }
        try {
            transformer.start(edited, output.absolutePath)
        } catch (e: Exception) {
            synchronized(temporaryFiles) { temporaryFiles.remove(transformer) }
            output.delete()
            throw e
        }
        return transformer
    }
}

/** Media3 canvas gets the presentation timestamp for each encoded frame. */
@UnstableApi
internal class TimedCaptionOverlay(
    captions: List<Caption>, private val captionStyle: CaptionStyle,
    private val appearance: CaptionAppearance = CaptionAppearance()
) : CanvasOverlay(true) {
    private val ordered = captions.sortedBy { it.startMs }
    private val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = appearance.backgroundColor(captionStyle)
        style = Paint.Style.FILL
    }
    private var cachedId: Long? = null
    private var cachedWidth = -1
    private var cachedLayout: StaticLayout? = null

    override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        val millis = presentationTimeUs / 1000L
        val current = ordered.lastOrNull { millis >= it.startMs && millis < it.endMs } ?: return
        val width = canvas.width
        val height = canvas.height
        if (width <= 0 || height <= 0) return
        val desiredWidth = (width * 0.86f).toInt().coerceAtLeast(1)
        if (cachedId != current.id || cachedWidth != desiredWidth) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = appearance.textColor(captionStyle)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textSize = (width * appearance.fontFraction(captionStyle, current.text))
                    .coerceIn(14f, 144f)
                setShadowLayer(2f, 1f, 2f, Color.BLACK)
            }
            cachedLayout = StaticLayout.Builder.obtain(
                current.text, 0, current.text.length, paint, desiredWidth
            ).setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .build()
            cachedId = current.id
            cachedWidth = desiredWidth
        }
        val layout = cachedLayout ?: return
        val left = (width - desiredWidth) / 2f
        val top = (height * appearance.position(captionStyle) - layout.height)
            .coerceAtLeast(0f)
        val padding = (width * 0.02f).coerceAtLeast(10f)
        if (Color.alpha(appearance.backgroundColor(captionStyle)) > 0) {
            canvas.drawRoundRect(
                RectF(left - padding, top - padding,
                    left + desiredWidth + padding, top + layout.height + padding),
                padding, padding, background
            )
        }
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }
}
