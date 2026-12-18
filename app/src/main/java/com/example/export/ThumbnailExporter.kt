package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.ExportFormat
import com.example.model.ExportSettings
import com.example.model.GraphicKind
import com.example.model.GraphicOverlayItem
import com.example.model.TextFontStyle
import com.example.model.TextOverlayItem
import com.example.render3d.MinecraftGLRenderer
import com.example.render3d.RenderSceneSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ExportResult(
    val bitmap: Bitmap,
    val shareUri: Uri,
    val savedGalleryUri: Uri?,
    val filePath: String
)

object ThumbnailExporter {

    suspend fun renderFinalThumbnail(
        context: Context,
        snapshot: RenderSceneSnapshot,
        textOverlays: List<TextOverlayItem>,
        graphicOverlays: List<GraphicOverlayItem>,
        exportSettings: ExportSettings
    ): Bitmap = withContext(Dispatchers.Default) {
        val base = MinecraftGLRenderer.renderOffscreenBitmap(
            context = context,
            width = exportSettings.width,
            height = exportSettings.height,
            snapshot = snapshot
        )
        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        base.recycle()
        val canvas = Canvas(out)
        drawOverlaysOnCanvas(context, canvas, out.width, out.height, textOverlays, graphicOverlays)
        out
    }

    fun drawOverlaysOnCanvas(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        textOverlays: List<TextOverlayItem>,
        graphicOverlays: List<GraphicOverlayItem>
    ) {
        val scaleFactor = width / 1280f
        val pixelTf = ResourcesCompat.getFont(context, R.font.pixelify_sans) ?: Typeface.DEFAULT_BOLD
        val jakartaTf = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.DEFAULT_BOLD
        val monoTf = ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE

        // 1. Graphic overlays
        for (g in graphicOverlays) {
            val cx = g.xNorm * width
            val cy = g.yNorm * height
            val size = 120f * g.scale * scaleFactor
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(g.rotationDeg)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = g.colorArgb
                strokeWidth = 10f * scaleFactor
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            when (g.kind) {
                GraphicKind.ARROW -> {
                    paint.style = Paint.Style.FILL_AND_STROKE
                    val path = Path().apply {
                        moveTo(-size * 0.6f, -size * 0.14f)
                        lineTo(size * 0.2f, -size * 0.14f)
                        lineTo(size * 0.2f, -size * 0.36f)
                        lineTo(size * 0.65f, 0f)
                        lineTo(size * 0.2f, size * 0.36f)
                        lineTo(size * 0.2f, size * 0.14f)
                        lineTo(-size * 0.6f, size * 0.14f)
                        close()
                    }
                    canvas.drawPath(path, paint)
                }
                GraphicKind.CIRCLE -> {
                    paint.style = Paint.Style.STROKE
                    canvas.drawCircle(0f, 0f, size * 0.55f, paint)
                }
                GraphicKind.HIGHLIGHT -> {
                    paint.style = Paint.Style.FILL
                    paint.alpha = 85
                    canvas.drawCircle(0f, 0f, size * 0.7f, paint)
                    paint.style = Paint.Style.STROKE
                    paint.alpha = 255
                    canvas.drawCircle(0f, 0f, size * 0.7f, paint)
                }
                GraphicKind.BORDER -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 18f * scaleFactor
                    canvas.restore()
                    canvas.drawRect(
                        12f * scaleFactor, 12f * scaleFactor,
                        width - 12f * scaleFactor, height - 12f * scaleFactor,
                        paint
                    )
                    continue
                }
                GraphicKind.STICKER -> {
                    paint.style = Paint.Style.FILL
                    val star = Path()
                    val spikes = 8
                    for (i in 0 until spikes * 2) {
                        val r = if (i % 2 == 0) size * 0.6f else size * 0.28f
                        val ang = Math.PI * i / spikes
                        val px = (kotlin.math.cos(ang) * r).toFloat()
                        val py = (kotlin.math.sin(ang) * r).toFloat()
                        if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
                    }
                    star.close()
                    canvas.drawPath(star, paint)
                }
            }
            canvas.restore()
        }

        // 2. Text overlays
        for (t in textOverlays) {
            if (t.text.isBlank()) continue
            val cx = t.xNorm * width
            val cy = t.yNorm * height
            val textSizePx = t.fontSizeSp * 2.2f * scaleFactor

            val tf = when (t.fontStyle) {
                TextFontStyle.BOLD_DISPLAY -> Typeface.create(jakartaTf, Typeface.BOLD)
                TextFontStyle.BLOCK_IMPACT -> Typeface.create(pixelTf, Typeface.BOLD)
                TextFontStyle.MONO_TECH -> Typeface.create(monoTf, Typeface.BOLD)
            }

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(t.rotationDeg)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = textSizePx
                typeface = tf
                color = t.colorArgb
                if (t.shadowEnabled) {
                    setShadowLayer(14f * scaleFactor, 0f, 6f * scaleFactor, Color.argb(190, 0, 0, 0))
                }
            }

            // Optional 3D extrusion depth layers
            if (t.extruded3D) {
                val extPaint = Paint(fillPaint).apply {
                    clearShadowLayer()
                    color = t.outlineArgb
                }
                for (step in 6 downTo 1) {
                    canvas.drawText(t.text, step * 1.4f * scaleFactor, step * 1.9f * scaleFactor, extPaint)
                }
            }

            val strokePaint = Paint(fillPaint).apply {
                clearShadowLayer()
                style = Paint.Style.STROKE
                strokeWidth = 10f * scaleFactor
                strokeJoin = Paint.Join.ROUND
                color = t.outlineArgb
            }
            canvas.drawText(t.text, 0f, 0f, strokePaint)
            canvas.drawText(t.text, 0f, 0f, fillPaint)
            canvas.restore()
        }
    }

    suspend fun saveAndPrepareShare(
        context: Context,
        bitmap: Bitmap,
        projectName: String,
        settings: ExportSettings,
        saveToGallery: Boolean
    ): ExportResult = withContext(Dispatchers.IO) {
        val safeBase = projectName.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "thumbnail" }
        val fileName = "${safeBase}_${System.currentTimeMillis()}.${settings.format.ext}"
        val compressFmt = if (settings.format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val mime = if (settings.format == ExportFormat.PNG) "image/png" else "image/jpeg"

        // Always save a shareable copy in cache/exports/
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cacheFile = File(exportDir, fileName)
        FileOutputStream(cacheFile).use { out ->
            bitmap.compress(compressFmt, settings.quality.coerceIn(50, 100), out)
        }
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)

        var galleryUri: Uri? = null
        if (saveToGallery) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ThumbnailMaker")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(compressFmt, settings.quality.coerceIn(50, 100), out)
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    galleryUri = uri
                }
            } else {
                val appPics = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "ThumbnailMaker").apply { mkdirs() }
                val dest = File(appPics, fileName)
                FileOutputStream(dest).use { out ->
                    bitmap.compress(compressFmt, settings.quality.coerceIn(50, 100), out)
                }
                galleryUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
            }
        }

        ExportResult(
            bitmap = bitmap,
            shareUri = shareUri,
            savedGalleryUri = galleryUri,
            filePath = cacheFile.absolutePath
        )
    }

    fun saveProjectPreviewBitmap(context: Context, projectId: String, bitmap: Bitmap): String {
        val dir = File(context.filesDir, "project_previews").apply { mkdirs() }
        val file = File(dir, "$projectId.jpg")
        val scaled = Bitmap.createScaledBitmap(bitmap, 480, 270, true)
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        scaled.recycle()
        return file.absolutePath
    }
}
