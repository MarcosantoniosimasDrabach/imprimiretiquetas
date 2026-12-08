package com.example.tspl

import java.io.ByteArrayOutputStream
import java.text.Normalizer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object TsplCommandBuilder {

    fun cleanText(raw: String): String {
        val trimmed = raw.trim()
        val normalized = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val replaced = normalized
            .replace("\"", "'")
            .replace("\\", "/")
        return replaced.replace(Regex("[^\\x20-\\x7E]"), " ")
    }

    fun buildCalibrateCommand(config: TsplConfig): ByteArray {
        val sizeW = max(10, config.sizeW.toDoubleOrNull()?.toInt() ?: 50)
        val sizeH = max(10, config.sizeH.toDoubleOrNull()?.toInt() ?: 40)
        val gapMm = config.gapMm.toDoubleOrNull() ?: 3.0
        val dotsH = (sizeH * 8.0).roundToInt()
        val dotsGap = (gapMm * 8.0).roundToInt()
        val gapStr = formatNumber(gapMm)

        val sb = StringBuilder()
        sb.append("SIZE $sizeW mm, $sizeH mm\r\n")
        sb.append("GAP $gapStr mm, 0 mm\r\n")
        sb.append("GAPDETECT $dotsH,$dotsGap\r\n")
        sb.append("CLS\r\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    fun buildAdjustCommand(config: TsplConfig): ByteArray {
        val sizeW = max(10, config.sizeW.toDoubleOrNull()?.toInt() ?: 50)
        val sizeH = max(10, config.sizeH.toDoubleOrNull()?.toInt() ?: 40)
        val alturaReal = if (sizeH > 5) sizeH - 2 else sizeH
        val gapMm = formatNumber(config.gapMm.toDoubleOrNull() ?: 3.0)
        val gapOffset = formatNumber(config.gapOffset.toDoubleOrNull() ?: 0.0)
        val direction = config.direction.toIntOrNull() ?: 0

        val sb = StringBuilder()
        sb.append("SIZE $sizeW mm, $alturaReal mm\r\n")
        sb.append("GAP $gapMm mm, $gapOffset mm\r\n")
        sb.append("SPEED 2\r\n")
        sb.append("DENSITY 10\r\n")
        sb.append("DIRECTION $direction\r\n")
        sb.append("CLS\r\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    fun buildPrintCommand(
        label: LabelData,
        config: TsplConfig,
        bitmap: MonochromeBitmap?,
        copiesOverride: Int? = null
    ): Result<ByteArray> {
        val emp = cleanText(label.empresa.ifBlank { "Drabatec Service" })
        val mod = cleanText(label.modelo.ifBlank { "Fab:LG" })
        val peca = cleanText(label.peca.ifBlank { "Mod:WD5245RA" })
        val data = cleanText(label.data)

        var eanBruto = label.ean.filter { it.isDigit() }
        if (eanBruto.length > 13) eanBruto = eanBruto.substring(0, 13)
        if (eanBruto.length == 13) eanBruto = eanBruto.substring(0, 12)
        if (eanBruto.length != 12) {
            return Result.failure(
                IllegalArgumentException(
                    "EAN deve ter 12 ou 13 dígitos (recebido: ${eanBruto.length})."
                )
            )
        }
        val ean = eanBruto

        val sizeW = max(10, config.sizeW.toDoubleOrNull()?.toInt() ?: 50)
        val sizeH = max(10, config.sizeH.toDoubleOrNull()?.toInt() ?: 40)
        val alturaReal = if (sizeH > 5) sizeH - 2 else sizeH
        val maxDotsW = sizeW * 8
        val maxDotsH = alturaReal * 8

        val gapMm = formatNumber(config.gapMm.toDoubleOrNull() ?: 3.0)
        val gapOffset = formatNumber(config.gapOffset.toDoubleOrNull() ?: 0.0)
        val direction = config.direction.toIntOrNull() ?: 0

        val empX = config.empX.toIntOrNull() ?: 14
        val empY = config.empY.toIntOrNull() ?: 12
        val fontEmp = cleanText(config.fontEmp.ifBlank { "2" })

        val modX = config.modX.toIntOrNull() ?: 14
        val modY = config.modY.toIntOrNull() ?: 40
        val fontMod = cleanText(config.fontMod.ifBlank { "2" })

        val pecaX = config.pecaX.toIntOrNull() ?: 14
        val pecaY = config.pecaY.toIntOrNull() ?: 66
        val fontPeca = cleanText(config.fontPeca.ifBlank { "2" })

        val dataX = config.dataX.toIntOrNull() ?: 14
        val dataY = config.dataY.toIntOrNull() ?: 92
        val fontData = cleanText(config.fontData.ifBlank { "2" })

        val bmpX = config.bmpX.toIntOrNull() ?: 280
        val bmpY = config.bmpY.toIntOrNull() ?: 24
        val bmpW = config.bmpW.toIntOrNull() ?: 16
        val bmpH = config.bmpH.toIntOrNull() ?: 128
        val bmpMode = config.bmpMode.toIntOrNull() ?: 0

        val barX = config.barX.toIntOrNull() ?: 14
        val barY = config.barY.toIntOrNull() ?: 126
        val barType = cleanText(config.barType.ifBlank { "EAN13" })
        val barH = (config.barH.toIntOrNull() ?: 60).coerceIn(20, 200)
        val barRead = config.barRead.toIntOrNull() ?: 1
        val barRot = config.barNarrow.toIntOrNull() ?: 0
        val barNarrow = max(1, config.barWide.toIntOrNull() ?: 2)
        val barWide = if (barType == "EAN13") barNarrow else max(1, config.barWide2.toIntOrNull() ?: 2)

        val rawCopies = copiesOverride ?: (config.copies.toIntOrNull() ?: 1)
        val copies = rawCopies.coerceIn(1, 50)

        val header = StringBuilder()
        header.append("SIZE $sizeW mm, $alturaReal mm\r\n")
        header.append("GAP $gapMm mm, $gapOffset mm\r\n")
        header.append("DIRECTION $direction\r\n")
        header.append("SPEED 2\r\n")
        header.append("DENSITY 10\r\n")
        header.append("CLS\r\n")
        header.append("TEXT $empX,$empY,\"$fontEmp\",0,1,1,\"$emp\"\r\n")
        header.append("TEXT $modX,$modY,\"$fontMod\",0,1,1,\"$mod\"\r\n")
        header.append("TEXT $pecaX,$pecaY,\"$fontPeca\",0,1,1,\"$peca\"\r\n")
        header.append("TEXT $dataX,$dataY,\"$fontData\",0,1,1,\"$data\"\r\n")

        val out = ByteArrayOutputStream()
        out.write(header.toString().toByteArray(Charsets.US_ASCII))

        if (label.comLogo && bitmap != null && bitmap.bytes.isNotEmpty()) {
            var useW = max(1, if (bitmap.isCustom) bitmap.widthBytes else bmpW)
            var useH = max(1, if (bitmap.isCustom) bitmap.heightDots else bmpH)

            val maxBytesW = max(1, (maxDotsW - bmpX) / 8)
            if (useW > maxBytesW) useW = maxBytesW
            if (bmpY + useH > maxDotsH) {
                useH = max(1, maxDotsH - bmpY)
            }
            val totalBytes = useW * useH
            val clamped = ByteArray(totalBytes)
            val copyCount = min(totalBytes, bitmap.bytes.size)
            System.arraycopy(bitmap.bytes, 0, clamped, 0, copyCount)

            out.write("BITMAP $bmpX,$bmpY,$useW,$useH,$bmpMode,".toByteArray(Charsets.US_ASCII))
            out.write(clamped)
            out.write("\r\n".toByteArray(Charsets.US_ASCII))
        }

        val footer = StringBuilder()
        footer.append("BARCODE $barX,$barY,\"$barType\",$barH,$barRead,$barRot,$barNarrow,$barWide,\"$ean\"\r\n")
        footer.append("PRINT $copies,1\r\n")
        out.write(footer.toString().toByteArray(Charsets.US_ASCII))

        return Result.success(out.toByteArray())
    }

    private fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            value.toString()
        }
    }

    /**
     * Generates a crisp built-in 128x128 (16 bytes x 128 lines) industrial service emblem bitmap
     * so out-of-the-box label previews and prints always have a sharp default logo.
     */
    fun createDefaultLogoBitmap(): MonochromeBitmap {
        val w = 128
        val h = 128
        val bytesPerRow = 16
        val bytes = ByteArray(bytesPerRow * h)
        val cx = 63.5
        val cy = 63.5

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val r = sqrt(dx * dx + dy * dy)
                val angle = kotlin.math.atan2(dy, dx)

                // Outer precision ring + gear teeth + inner service monogram "DS"
                val gearTooth = ((angle + Math.PI) / (2.0 * Math.PI) * 12.0) % 1.0
                val outerRadius = if (gearTooth < 0.45) 56.0 else 49.0
                val inGearRing = r <= outerRadius && r >= 38.0
                val inInnerRing = r <= 32.0 && r >= 28.0

                // Stylized diagonal wrench/bolt core
                val rotX = dx * cos(Math.PI / 4) + dy * sin(Math.PI / 4)
                val rotY = -dx * sin(Math.PI / 4) + dy * cos(Math.PI / 4)
                val inBar = kotlin.math.abs(rotY) <= 5.5 && kotlin.math.abs(rotX) <= 21.0
                val inHub = r <= 12.5 && r >= 5.5

                val black = inGearRing || inInnerRing || inBar || inHub
                if (black) {
                    val idx = y * bytesPerRow + (x / 8)
                    val bit = 7 - (x % 8)
                    bytes[idx] = (bytes[idx].toInt() or (1 shl bit)).toByte()
                }
            }
        }
        return MonochromeBitmap(
            bytes = bytes,
            widthBytes = bytesPerRow,
            heightDots = h,
            isCustom = false
        )
    }
}
