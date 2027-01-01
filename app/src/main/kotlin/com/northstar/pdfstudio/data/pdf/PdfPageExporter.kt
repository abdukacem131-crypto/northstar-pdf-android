package com.northstar.pdfstudio.data.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.northstar.pdfstudio.core.annotation.StrokeProcessing
import com.northstar.pdfstudio.core.model.Annotation
import com.northstar.pdfstudio.core.model.ImageAnnotation
import com.northstar.pdfstudio.core.model.PenKind
import com.northstar.pdfstudio.core.model.StrokeAnnotation
import com.northstar.pdfstudio.domain.pdf.ExportException
import com.northstar.pdfstudio.domain.pdf.ExportMode
import com.northstar.pdfstudio.domain.pdf.ExportRequest
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.rendering.PDFRenderer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Writes an exported PDF from an open PdfBox document.
 *
 * - FLATTENED renders each page (rotation applied) to a bitmap, draws annotations on top and
 *   embeds the result as a JPEG page. Text is no longer selectable.
 * - PRESERVE_TEXT copies the original pages and appends one transparent PNG overlay per annotated
 *   page, so text stays selectable and searchable.
 * - GIF annotations always export as their first frame. Playback state is an in-app concern only.
 * - Anonymous export leaves an empty document information dictionary, removes XMP metadata and
 *   strips page-level metadata and annotations copied from the source.
 * - Password protection encrypts the output with AES-256; it is independent of anonymization.
 */
internal object PdfPageExporter {

    private const val MAX_PAGE_SIDE_PX = 2200f
    private const val MIN_FLATTEN_SCALE = 0.5f
    private const val MAX_FLATTEN_SCALE = 2.2f
    private const val MAX_OVERLAY_SIDE_PX = 1700f
    private const val MAX_DECODE_SIDE_PX = 1600

    suspend fun export(source: PDDocument, request: ExportRequest, onProgress: (done: Int, total: Int) -> Unit) {
        val pages = request.pages.filter { it in 0 until source.numberOfPages }.distinct().sorted()
        if (pages.isEmpty()) throw ExportException("Choose at least one page to export.")
        val total = pages.size
        onProgress(0, total)
        val output = PDDocument()
        try {
            when (request.mode) {
                ExportMode.FLATTENED -> exportFlattened(source, output, request, pages, onProgress)
                ExportMode.PRESERVE_TEXT -> exportPreservingText(source, output, request, pages, onProgress)
            }
            output.documentInformation = buildInformation(source, request.anonymous)
            output.documentCatalog.metadata = null
            if (!request.outputPassword.isNullOrEmpty()) protect(output, request.outputPassword)
            currentCoroutineContext().ensureActive()
            output.save(request.outputFile)
        } finally {
            runCatching { output.close() }
        }
    }

    private suspend fun exportFlattened(
        source: PDDocument,
        output: PDDocument,
        request: ExportRequest,
        pages: List<Int>,
        onProgress: (Int, Int) -> Unit,
    ) {
        val renderer = PDFRenderer(source)
        var done = 0
        for (index in pages) {
            currentCoroutineContext().ensureActive()
            val sourcePage = source.getPage(index)
            val (displayW, displayH) = displaySize(sourcePage)
            val scale = (MAX_PAGE_SIDE_PX / max(displayW, displayH)).coerceIn(MIN_FLATTEN_SCALE, MAX_FLATTEN_SCALE)
            val rendered = renderer.renderImage(index, scale)
            val width = rendered.width
            val height = rendered.height
            val pageBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(pageBitmap)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(rendered, 0f, 0f, null)
            rendered.recycle()
            drawAnnotations(
                canvas = canvas,
                annotations = request.annotations[index].orEmpty(),
                scale = width / displayW,
                mediaFiles = request.mediaFiles,
            )
            val bytes = ByteArrayOutputStream().use { stream ->
                pageBitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
                stream.toByteArray()
            }
            pageBitmap.recycle()
            val image = PDImageXObject.createFromByteArray(output, bytes, "page-${index + 1}")
            val newPage = PDPage(PDRectangle(displayW, displayH))
            output.addPage(newPage)
            PDPageContentStream(output, newPage).use { content ->
                content.drawImage(image, 0f, 0f, displayW, displayH)
            }
            done++
            onProgress(done, pages.size)
        }
    }

    private suspend fun exportPreservingText(
        source: PDDocument,
        output: PDDocument,
        request: ExportRequest,
        pages: List<Int>,
        onProgress: (Int, Int) -> Unit,
    ) {
        var done = 0
        for (index in pages) {
            currentCoroutineContext().ensureActive()
            val imported = output.importPage(source.getPage(index))
            if (request.anonymous) stripPageMetadata(imported)
            val annotations = request.annotations[index].orEmpty()
            if (annotations.isNotEmpty()) overlayAnnotations(output, imported, annotations, request.mediaFiles)
            done++
            onProgress(done, pages.size)
        }
    }

    private fun stripPageMetadata(page: PDPage) {
        val dictionary = page.cosObject
        dictionary.removeItem(COSName.ANNOTS)
        dictionary.removeItem(COSName.METADATA)
        dictionary.removeItem(COSName.PIECE_INFO)
        dictionary.removeItem(COSName.LAST_MODIFIED)
    }

    private fun overlayAnnotations(
        output: PDDocument,
        page: PDPage,
        annotations: List<Annotation>,
        mediaFiles: Map<String, File>,
    ) {
        val (displayW, displayH) = displaySize(page)
        val scale = (MAX_OVERLAY_SIDE_PX / max(displayW, displayH)).coerceIn(0.3f, 2f)
        val overlay = Bitmap.createBitmap(
            (displayW * scale).roundToInt().coerceAtLeast(1),
            (displayH * scale).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        drawAnnotations(Canvas(overlay), annotations, scale, mediaFiles)
        val rotation = normalizeRotation(page.rotation)
        val unrotated = if (rotation == 0) {
            overlay
        } else {
            Bitmap.createBitmap(
                overlay,
                0,
                0,
                overlay.width,
                overlay.height,
                Matrix().apply { postRotate(-rotation.toFloat()) },
                true,
            ).also { overlay.recycle() }
        }
        val bytes = ByteArrayOutputStream().use { stream ->
            unrotated.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.toByteArray()
        }
        unrotated.recycle()
        val image = PDImageXObject.createFromByteArray(output, bytes, "overlay")
        val box = page.cropBox
        PDPageContentStream(output, page, PDPageContentStream.AppendMode.APPEND, true, true).use { content ->
            content.drawImage(image, box.lowerLeftX, box.lowerLeftY, box.width, box.height)
        }
    }

    /** Display width/height in points after the page rotation is applied. */
    private fun displaySize(page: PDPage): Pair<Float, Float> {
        val box = page.cropBox
        val rotation = normalizeRotation(page.rotation)
        return if (rotation == 90 || rotation == 270) box.height to box.width else box.width to box.height
    }

    private fun normalizeRotation(rotation: Int): Int = ((rotation % 360) + 360) % 360

    private fun drawAnnotations(
        canvas: Canvas,
        annotations: List<Annotation>,
        scale: Float,
        mediaFiles: Map<String, File>,
    ) {
        for (annotation in annotations) {
            when (annotation) {
                is ImageAnnotation -> drawImageAnnotation(canvas, annotation, scale, mediaFiles)
                is StrokeAnnotation -> drawStrokeAnnotation(canvas, annotation, scale)
            }
        }
    }

    private fun drawImageAnnotation(canvas: Canvas, annotation: ImageAnnotation, scale: Float, mediaFiles: Map<String, File>) {
        val file = mediaFiles[annotation.fileName] ?: return
        val bitmap = decodeScaled(file) ?: return
        val target = RectF(
            annotation.x * scale,
            annotation.y * scale,
            (annotation.x + annotation.width) * scale,
            (annotation.y + annotation.height) * scale,
        )
        canvas.drawBitmap(bitmap, null, target, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        bitmap.recycle()
    }

    /** Static first frame for images and GIFs; size is capped to avoid large allocations. */
    private fun decodeScaled(file: File): Bitmap? {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.absolutePath, bounds) }
        val largest = max(bounds.outWidth, bounds.outHeight)
        if (largest <= 0) return null
        var sample = 1
        while (largest / sample > MAX_DECODE_SIDE_PX) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
    }

    private fun drawStrokeAnnotation(canvas: Canvas, stroke: StrokeAnnotation, scale: Float) {
        val points = stroke.points
        if (points.isEmpty()) return
        val alpha = StrokeProcessing.strokeAlpha(stroke.pen, stroke.opacity).coerceIn(0f, 1f)
        val color = Color.argb(
            (alpha * 255f).roundToInt(),
            ((stroke.colorArgb shr 16) and 0xFF).toInt(),
            ((stroke.colorArgb shr 8) and 0xFF).toInt(),
            (stroke.colorArgb and 0xFF).toInt(),
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val baseWidth = stroke.width * scale
        if (points.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(points[0].x * scale, points[0].y * scale, max(0.8f, baseWidth / 2f), paint)
            return
        }
        val constantWidth = stroke.pen == PenKind.HIGHLIGHTER || stroke.pen == PenKind.MARKER || stroke.widths.isEmpty()
        if (constantWidth) {
            val path = Path()
            path.moveTo(points[0].x * scale, points[0].y * scale)
            for (i in 1 until points.size) path.lineTo(points[i].x * scale, points[i].y * scale)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(0.8f, baseWidth)
            canvas.drawPath(path, paint)
        } else {
            paint.style = Paint.Style.STROKE
            var previous = points[0]
            var previousWidth = baseWidth * (stroke.widths.getOrNull(0) ?: 1f)
            for (i in 1 until points.size) {
                val current = points[i]
                val currentWidth = baseWidth * (stroke.widths.getOrNull(i) ?: 1f)
                paint.strokeWidth = max(0.8f, (previousWidth + currentWidth) / 2f)
                canvas.drawLine(previous.x * scale, previous.y * scale, current.x * scale, current.y * scale, paint)
                previous = current
                previousWidth = currentWidth
            }
        }
    }

    private fun buildInformation(source: PDDocument, anonymous: Boolean): PDDocumentInformation {
        val info = PDDocumentInformation()
        if (anonymous) return info
        val original = runCatching { source.documentInformation }.getOrNull()
        original?.title?.takeIf { it.isNotBlank() }?.let { info.title = it.take(500) }
        original?.author?.takeIf { it.isNotBlank() }?.let { info.author = it.take(500) }
        original?.subject?.takeIf { it.isNotBlank() }?.let { info.subject = it.take(500) }
        original?.keywords?.takeIf { it.isNotBlank() }?.let { info.keywords = it.take(500) }
        original?.creator?.takeIf { it.isNotBlank() }?.let { info.creator = it.take(500) }
        info.creationDate = original?.creationDate?.clone() as? Calendar
        info.modificationDate = Calendar.getInstance()
        return info
    }

    private fun protect(document: PDDocument, password: String) {
        val permission = AccessPermission()
        permission.setCanPrint(true)
        permission.setCanPrintDegraded(true)
        permission.setCanExtractContent(true)
        permission.setCanFillInForm(false)
        permission.setCanModify(false)
        permission.setCanModifyAnnotations(false)
        permission.setCanAssembleDocument(false)
        val policy = StandardProtectionPolicy(password, password, permission)
        policy.encryptionKeyLength = 256
        policy.setPreferAES(true)
        document.protect(policy)
    }
}
