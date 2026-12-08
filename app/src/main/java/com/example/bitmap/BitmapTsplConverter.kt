package com.example.bitmap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class QualityMode(val label: String) {
    AUTO("Auto (detecta o tipo)"),
    LOGO("Logo / ícone (mais nítido)"),
    TEXT("Texto pequeno (melhor legibilidade)"),
    PHOTO("Foto / gradiente")
}

enum class BgRemovalMode(val label: String) {
    NONE("Nenhum (manter fundo)"),
    CORNERS("Cantos (flood-fill das bordas)"),
    COLOR("Cor específica"),
    LIGHT("Fundo claro (remove branco)"),
    DARK("Fundo escuro (remove preto)")
}

enum class DitherMode(val label: String) {
    NONE("Nenhum (mais nítido)"),
    FLOYD_STEINBERG("Floyd-Steinberg (fotos)"),
    BAYER_4X4("Bayer 4×4 (textos)")
}

data class BitmapConversionOptions(
    val targetWidthDots: Int = 128,
    val targetHeightDots: Int = 128,
    val cropEmptyMargins: Boolean = false,
    val gradualDownsample: Boolean = true,
    val qualityMode: QualityMode = QualityMode.AUTO,
    val bgRemovalMode: BgRemovalMode = BgRemovalMode.NONE,
    val bgColorRgb: Int = 0xFFFFFF,
    val bgTolerance: Int = 45,
    val smoothEdges: Boolean = true,
    val threshold: Int = 128,
    val ditherMode: DitherMode = DitherMode.FLOYD_STEINBERG,
    val autoContrast: Boolean = true,
    val sharpen: Boolean = true,
    val invert: Boolean = false
)

data class BitmapConversionResult(
    val originalPreview: Bitmap,
    val bgRemovedPreview: Bitmap,
    val result1BitPreview: Bitmap,
    val packedBytes: ByteArray,
    val widthBytes: Int,
    val heightDots: Int,
    val detectedTypeLabel: String,
    val hexOutput: String,
    val tsplOutput: String,
    val phpOutput: String,
    val statusSummary: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BitmapConversionResult) return false
        return widthBytes == other.widthBytes &&
            heightDots == other.heightDots &&
            statusSummary == other.statusSummary &&
            packedBytes.contentEquals(other.packedBytes)
    }

    override fun hashCode(): Int {
        var result = packedBytes.contentHashCode()
        result = 31 * result + widthBytes
        result = 31 * result + heightDots
        result = 31 * result + statusSummary.hashCode()
        return result
    }
}

object BitmapTsplConverter {
    private const val MAX_SAFE_DIM = 1600

    suspend fun decodeUriSafely(context: Context, uri: Uri): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: return@withContext Result.failure(IllegalStateException("Não foi possível abrir a imagem."))

            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Formato de imagem inválido."))
            }

            var inSampleSize = 1
            while (srcW / inSampleSize > MAX_SAFE_DIM || srcH / inSampleSize > MAX_SAFE_DIM) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream: InputStream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalStateException("Falha ao decodificar imagem."))

            val argb = if (decoded.config != Bitmap.Config.ARGB_8888) {
                decoded.copy(Bitmap.Config.ARGB_8888, false).also { decoded.recycle() }
            } else {
                decoded
            }
            Result.success(argb)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun convert(source: Bitmap, options: BitmapConversionOptions): BitmapConversionResult =
        withContext(Dispatchers.Default) {
            val targetW = options.targetWidthDots.coerceIn(8, 800)
            val targetH = options.targetHeightDots.coerceIn(1, 1200)
            val threshold = options.threshold.coerceIn(0, 255)

            // 1. Background removal on working copy
            var bgRemoved = removeBackground(source, options)
            if (options.cropEmptyMargins) {
                bgRemoved = cropEmptyBorders(bgRemoved)
            }

            // 2. Gradual high-quality downsampling to target dots
            val downsampled = downsampleHighQuality(bgRemoved, targetW, targetH, options.gradualDownsample)

            // 3. Extract grayscale luminance composited over white
            val pixels = IntArray(targetW * targetH)
            downsampled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
            val gray = FloatArray(targetW * targetH)
            for (i in pixels.indices) {
                val c = pixels[i]
                val a = Color.alpha(c) / 255f
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                gray[i] = lum * a + 255f * (1f - a)
            }

            val effectiveType = if (options.qualityMode == QualityMode.AUTO) {
                detectImageType(gray, targetW, targetH)
            } else {
                options.qualityMode
            }

            // 4. Contrast, sharpening, thresholding / dithering
            when (effectiveType) {
                QualityMode.LOGO, QualityMode.TEXT -> {
                    if (options.autoContrast) applyAutoContrast(gray)
                    if (options.sharpen) applyUnsharp(gray, targetW, targetH, 0.8f)
                    if (effectiveType == QualityMode.TEXT) {
                        applyAdaptiveThreshold(gray, targetW, targetH, 12f)
                    } else {
                        when (options.ditherMode) {
                            DitherMode.FLOYD_STEINBERG -> applyFloydSteinberg(gray, targetW, targetH, threshold)
                            DitherMode.BAYER_4X4 -> applyBayer(gray, targetW, targetH, threshold)
                            DitherMode.NONE -> Unit
                        }
                    }
                }
                else -> {
                    if (options.autoContrast) applyAutoContrast(gray)
                    when (options.ditherMode) {
                        DitherMode.FLOYD_STEINBERG -> applyFloydSteinberg(gray, targetW, targetH, threshold)
                        DitherMode.BAYER_4X4 -> applyBayer(gray, targetW, targetH, threshold)
                        DitherMode.NONE -> Unit
                    }
                }
            }

            // 5. Pack 1-bit MSB-first TSPL bytes + generate 1-bit preview bitmap
            val bytesPerRow = ceil(targetW / 8.0).toInt()
            val totalBytes = bytesPerRow * targetH
            val packed = ByteArray(totalBytes)
            val preview1BitPixels = IntArray(targetW * targetH)

            for (y in 0 until targetH) {
                for (x in 0 until targetW) {
                    val lum = gray[y * targetW + x]
                    var isBlack = when {
                        effectiveType == QualityMode.TEXT -> lum < 128f
                        (effectiveType == QualityMode.LOGO || effectiveType == QualityMode.PHOTO) &&
                            (options.ditherMode == DitherMode.FLOYD_STEINBERG || options.ditherMode == DitherMode.BAYER_4X4) -> lum < 128f
                        else -> lum < threshold
                    }
                    if (options.invert) isBlack = !isBlack

                    preview1BitPixels[y * targetW + x] = if (isBlack) Color.BLACK else Color.WHITE
                    if (isBlack) {
                        val byteIdx = y * bytesPerRow + (x / 8)
                        val bit = 7 - (x % 8)
                        packed[byteIdx] = (packed[byteIdx].toInt() or (1 shl bit)).toByte()
                    }
                }
            }

            val result1Bit = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).apply {
                setPixels(preview1BitPixels, 0, targetW, 0, 0, targetW, targetH)
            }

            // 6. Generate HEX / TSPL / PHP strings
            val hexArr = Array(packed.size) { i ->
                "0x%02X".format(packed[i].toInt() and 0xFF)
            }
            val hexSb = StringBuilder()
            for (i in hexArr.indices) {
                hexSb.append(hexArr[i])
                if (i < hexArr.lastIndex) hexSb.append(", ")
                if ((i + 1) % 12 == 0 && i < hexArr.lastIndex) hexSb.append('\n')
            }
            val hexStr = hexSb.toString()
            val tsplStr = "BITMAP 0,0,$bytesPerRow,$targetH,0,\n$hexStr"

            val phpLines = mutableListOf<String>()
            var idx = 0
            while (idx < hexArr.size) {
                val end = min(idx + 12, hexArr.size)
                val line = "  " + hexArr.slice(idx until end).joinToString(", ") + if (end < hexArr.size) "," else ""
                phpLines.add(line)
                idx = end
            }
            val phpStr = buildString {
                appendLine("<?php")
                appendLine("// Array gerado pela Ferramenta de Bitmap TSPL")
                appendLine("// Tamanho: $bytesPerRow bytes/linha × $targetH linhas = ${packed.size} bytes")
                appendLine("// Modo: ${options.qualityMode.name} · Fundo: ${options.bgRemovalMode.name} · Inversão: ${if (options.invert) "SIM" else "não"}")
                appendLine("\$logo_w = $bytesPerRow;")
                appendLine("\$logo_h = $targetH;")
                appendLine("\$logo_empresa = [")
                appendLine(phpLines.joinToString("\n"))
                append("];")
            }

            val typeLabel = when (effectiveType) {
                QualityMode.LOGO -> "Logo/ícone"
                QualityMode.TEXT -> "Texto"
                QualityMode.PHOTO, QualityMode.AUTO -> "Foto"
            }
            val summary = buildString {
                append("Origem: ${source.width}×${source.height}px → $targetW×$targetH dots ")
                append("(${bytesPerRow}B × ${targetH}L = ${packed.size} bytes) · tipo: $typeLabel")
                if (options.bgRemovalMode != BgRemovalMode.NONE) {
                    append(" · fundo: ${options.bgRemovalMode.name.lowercase()}")
                }
                if (options.invert) append(" · inversão ativa")
            }

            BitmapConversionResult(
                originalPreview = scaleForThumbnail(source, 240),
                bgRemovedPreview = scaleForThumbnail(bgRemoved, 240),
                result1BitPreview = result1Bit,
                packedBytes = packed,
                widthBytes = bytesPerRow,
                heightDots = targetH,
                detectedTypeLabel = typeLabel,
                hexOutput = hexStr,
                tsplOutput = tsplStr,
                phpOutput = phpStr,
                statusSummary = summary
            )
        }

    private fun scaleForThumbnail(src: Bitmap, maxDim: Int): Bitmap {
        val ratio = min(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height)
        if (ratio >= 1f) return src
        val w = max(1, (src.width * ratio).roundToInt())
        val h = max(1, (src.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun removeBackground(src: Bitmap, options: BitmapConversionOptions): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val tol = max(1, options.bgTolerance)

        when (options.bgRemovalMode) {
            BgRemovalMode.NONE -> Unit
            BgRemovalMode.CORNERS -> {
                val refs = listOf(
                    pixels[0],
                    pixels[w - 1],
                    pixels[(h - 1) * w],
                    pixels[(h - 1) * w + (w - 1)]
                )
                val visited = BooleanArray(w * h)
                val queueX = IntArray(w * h)
                val queueY = IntArray(w * h)
                var head = 0
                var tail = 0

                fun enqueue(x: Int, y: Int) {
                    val idx = y * w + x
                    if (!visited[idx]) {
                        visited[idx] = true
                        queueX[tail] = x
                        queueY[tail] = y
                        tail++
                    }
                }

                for (x in 0 until w) {
                    enqueue(x, 0)
                    enqueue(x, h - 1)
                }
                for (y in 0 until h) {
                    enqueue(0, y)
                    enqueue(w - 1, y)
                }

                val tol2 = tol * tol * 3
                var removed = 0
                while (head < tail) {
                    val px = queueX[head]
                    val py = queueY[head]
                    head++
                    val idx = py * w + px
                    val c = pixels[idx]
                    val a = Color.alpha(c)
                    if (a <= 10) {
                        if (a != 0) {
                            pixels[idx] = Color.argb(0, Color.red(c), Color.green(c), Color.blue(c))
                            removed++
                        }
                    } else {
                        val r = Color.red(c)
                        val g = Color.green(c)
                        val b = Color.blue(c)
                        var matched = false
                        for (ref in refs) {
                            if (Color.alpha(ref) <= 10) continue
                            val dr = r - Color.red(ref)
                            val dg = g - Color.green(ref)
                            val db = b - Color.blue(ref)
                            if (dr * dr + dg * dg + db * db <= tol2) {
                                matched = true
                                break
                            }
                        }
                        if (!matched) continue
                        pixels[idx] = Color.argb(0, r, g, b)
                        removed++
                    }

                    if (px + 1 < w) enqueue(px + 1, py)
                    if (px - 1 >= 0) enqueue(px - 1, py)
                    if (py + 1 < h) enqueue(px, py + 1)
                    if (py - 1 >= 0) enqueue(px, py - 1)
                }

                if (options.smoothEdges && removed > 0) {
                    val alphaCopy = IntArray(w * h) { Color.alpha(pixels[it]) }
                    for (y in 1 until h - 1) {
                        for (x in 1 until w - 1) {
                            val idx = y * w + x
                            if (alphaCopy[idx] == 0) continue
                            var transNeighbors = 0
                            for (dy in -1..1) {
                                for (dx in -1..1) {
                                    if (alphaCopy[(y + dy) * w + (x + dx)] == 0) transNeighbors++
                                }
                            }
                            if (transNeighbors >= 3) {
                                val c = pixels[idx]
                                val r = Color.red(c)
                                val g = Color.green(c)
                                val b = Color.blue(c)
                                val lum = 0.299 * r + 0.587 * g + 0.114 * b
                                if (lum > 180.0) {
                                    pixels[idx] = Color.argb((alphaCopy[idx] * 0.35).roundToInt(), r, g, b)
                                }
                            }
                        }
                    }
                }
            }
            BgRemovalMode.COLOR -> {
                val cr = Color.red(options.bgColorRgb)
                val cg = Color.green(options.bgColorRgb)
                val cb = Color.blue(options.bgColorRgb)
                val tol2 = tol * tol * 3
                val maxDist = sqrt(tol2.toDouble())
                for (i in pixels.indices) {
                    val c = pixels[i]
                    val a = Color.alpha(c)
                    if (a == 0) continue
                    val r = Color.red(c)
                    val g = Color.green(c)
                    val b = Color.blue(c)
                    val dr = r - cr
                    val dg = g - cg
                    val db = b - cb
                    val dist2 = dr * dr + dg * dg + db * db
                    if (dist2 <= tol2) {
                        if (options.smoothEdges) {
                            val dist = sqrt(dist2.toDouble())
                            if (dist > maxDist * 0.75) {
                                val factor = (dist - maxDist * 0.75) / (maxDist * 0.25)
                                val newA = (a * factor).roundToInt().coerceIn(0, 255)
                                pixels[i] = Color.argb(if (newA < 24) 0 else newA, r, g, b)
                            } else {
                                pixels[i] = Color.argb(0, r, g, b)
                            }
                        } else {
                            pixels[i] = Color.argb(0, r, g, b)
                        }
                    }
                }
            }
            BgRemovalMode.LIGHT -> {
                val limit = 255 - tol
                for (i in pixels.indices) {
                    val c = pixels[i]
                    val a = Color.alpha(c)
                    if (a == 0) continue
                    val r = Color.red(c)
                    val g = Color.green(c)
                    val b = Color.blue(c)
                    val lum = 0.299 * r + 0.587 * g + 0.114 * b
                    if (lum >= limit) {
                        if (options.smoothEdges && lum < 255.0) {
                            val factor = ((255.0 - lum) / tol).coerceIn(0.0, 1.0)
                            val newA = (a * factor).roundToInt()
                            pixels[i] = Color.argb(if (newA < 24) 0 else newA, r, g, b)
                        } else {
                            pixels[i] = Color.argb(0, r, g, b)
                        }
                    }
                }
            }
            BgRemovalMode.DARK -> {
                for (i in pixels.indices) {
                    val c = pixels[i]
                    val a = Color.alpha(c)
                    if (a == 0) continue
                    val r = Color.red(c)
                    val g = Color.green(c)
                    val b = Color.blue(c)
                    val lum = 0.299 * r + 0.587 * g + 0.114 * b
                    if (lum <= tol) {
                        if (options.smoothEdges && lum > 0.0) {
                            val factor = (lum / tol).coerceIn(0.0, 1.0)
                            val newA = (a * factor).roundToInt()
                            pixels[i] = Color.argb(if (newA < 24) 0 else newA, r, g, b)
                        } else {
                            pixels[i] = Color.argb(0, r, g, b)
                        }
                    }
                }
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun cropEmptyBorders(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var top = h
        var bottom = -1
        var left = w
        var right = -1

        for (y in 0 until h) {
            for (x in 0 until w) {
                val c = pixels[y * w + x]
                val a = Color.alpha(c)
                val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
                if (a > 24 && lum < 248.0) {
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                    if (x < left) left = x
                    if (x > right) right = x
                }
            }
        }

        if (bottom < top || right < left) return src
        val pad = 2
        top = max(0, top - pad)
        left = max(0, left - pad)
        bottom = min(h - 1, bottom + pad)
        right = min(w - 1, right + pad)

        val cw = right - left + 1
        val ch = bottom - top + 1
        if (cw >= w && ch >= h) return src
        return Bitmap.createBitmap(src, left, top, cw, ch)
    }

    private fun downsampleHighQuality(src: Bitmap, dstW: Int, dstH: Int, gradual: Boolean): Bitmap {
        var cur = src
        if (gradual) {
            while (cur.width > dstW * 2 || cur.height > dstH * 2) {
                val nextW = if (cur.width > dstW * 2) max(dstW, cur.width / 2) else cur.width
                val nextH = if (cur.height > dstH * 2) max(dstH, cur.height / 2) else cur.height
                val next = Bitmap.createScaledBitmap(cur, nextW, nextH, true)
                if (cur != src) cur.recycle()
                cur = next
            }
        }
        val result = Bitmap.createScaledBitmap(cur, dstW, dstH, true)
        if (cur != src && cur != result) cur.recycle()
        return result
    }

    private fun detectImageType(gray: FloatArray, w: Int, h: Int): QualityMode {
        val hist = IntArray(256)
        var sum = 0.0
        for (v in gray) {
            val idx = v.roundToInt().coerceIn(0, 255)
            hist[idx]++
            sum += v
        }
        val total = w * h
        var peaks = 0
        var b = 0
        while (b < 256) {
            var bucket = 0
            for (k in 0 until 8) bucket += hist[b + k]
            if (bucket > total * 0.15) peaks++
            b += 8
        }
        if (peaks <= 3) {
            val mean = sum / gray.size
            return if (mean > 200.0 || mean < 55.0) QualityMode.TEXT else QualityMode.LOGO
        }
        return QualityMode.PHOTO
    }

    private fun applyAutoContrast(gray: FloatArray) {
        val hist = IntArray(256)
        for (v in gray) {
            hist[v.roundToInt().coerceIn(0, 255)]++
        }
        val total = gray.size
        var p1 = 0
        var p99 = 255
        var acc = 0
        for (i in 0 until 256) {
            acc += hist[i]
            if (acc >= total * 0.01) {
                p1 = i
                break
            }
        }
        acc = 0
        for (i in 255 downTo 0) {
            acc += hist[i]
            if (acc >= total * 0.01) {
                p99 = i
                break
            }
        }
        if (p99 <= p1) return
        val range = (p99 - p1).toFloat()
        for (i in gray.indices) {
            gray[i] = ((gray[i] - p1) * 255f / range).coerceIn(0f, 255f)
        }
    }

    private fun applyUnsharp(gray: FloatArray, w: Int, h: Int, strength: Float) {
        val orig = gray.copyOf()
        val blur = FloatArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0f
                var count = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val ny = y + dy
                        val nx = x + dx
                        if (ny in 0 until h && nx in 0 until w) {
                            sum += orig[ny * w + nx]
                            count++
                        }
                    }
                }
                blur[y * w + x] = sum / count
            }
        }
        for (i in gray.indices) {
            gray[i] = (orig[i] + strength * (orig[i] - blur[i])).coerceIn(0f, 255f)
        }
    }

    private fun applyAdaptiveThreshold(gray: FloatArray, w: Int, h: Int, offset: Float) {
        val window = max(8, floor(min(w, h) / 6.0).toInt())
        val stride = w + 1
        val integral = DoubleArray(stride * (h + 1))
        for (y in 1..h) {
            var rowSum = 0.0
            for (x in 1..w) {
                rowSum += gray[(y - 1) * w + (x - 1)]
                integral[y * stride + x] = integral[(y - 1) * stride + x] + rowSum
            }
        }
        val half = window / 2
        for (y in 0 until h) {
            for (x in 0 until w) {
                val x0 = max(0, x - half)
                val y0 = max(0, y - half)
                val x1 = min(w, x + half + 1)
                val y1 = min(h, y + half + 1)
                val area = (x1 - x0) * (y1 - y0)
                val localSum = integral[y1 * stride + x1] -
                    integral[y0 * stride + x1] -
                    integral[y1 * stride + x0] +
                    integral[y0 * stride + x0]
                val mean = localSum / area
                val limit = mean - offset
                gray[y * w + x] = if (gray[y * w + x] < limit) 0f else 255f
            }
        }
    }

    private fun applyFloydSteinberg(gray: FloatArray, w: Int, h: Int, threshold: Int) {
        val err = gray.copyOf()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val old = err[i]
                val newVal = if (old < threshold) 0f else 255f
                val error = old - newVal
                err[i] = newVal
                if (x + 1 < w) err[i + 1] += error * 7f / 16f
                if (x - 1 >= 0 && y + 1 < h) err[i + w - 1] += error * 3f / 16f
                if (y + 1 < h) err[i + w] += error * 5f / 16f
                if (x + 1 < w && y + 1 < h) err[i + w + 1] += error * 1f / 16f
            }
        }
        err.copyInto(gray)
    }

    private fun applyBayer(gray: FloatArray, w: Int, h: Int, threshold: Int) {
        val bayer = arrayOf(
            intArrayOf(0, 8, 2, 10),
            intArrayOf(12, 4, 14, 6),
            intArrayOf(3, 11, 1, 9),
            intArrayOf(15, 7, 13, 5)
        )
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val t = (bayer[y % 4][x % 4] + 0.5f) * (255f / 16f)
                gray[i] = if ((gray[i] + t - 128f) < threshold) 0f else 255f
            }
        }
    }

    /**
     * Converts a 1-bit monochrome byte array back into an ARGB Bitmap for Canvas preview rendering.
     */
    fun packedBytesToBitmap(bytes: ByteArray, widthBytes: Int, heightDots: Int): Bitmap {
        val wPx = max(1, widthBytes * 8)
        val hPx = max(1, heightDots)
        val pixels = IntArray(wPx * hPx) { Color.TRANSPARENT }
        for (row in 0 until hPx) {
            for (col in 0 until wPx) {
                val byteIdx = row * widthBytes + (col / 8)
                if (byteIdx >= bytes.size) break
                val bit = 7 - (col % 8)
                if (((bytes[byteIdx].toInt() shr bit) and 1) == 1) {
                    pixels[row * wPx + col] = Color.BLACK
                }
            }
        }
        return Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, wPx, 0, 0, wPx, hPx)
        }
    }
}
