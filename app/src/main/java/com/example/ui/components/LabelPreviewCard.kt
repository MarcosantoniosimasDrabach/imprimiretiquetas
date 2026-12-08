package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.barcode.BarcodeAnalysis
import com.example.barcode.BarcodeStatus
import com.example.barcode.Ean13Encoder
import com.example.tspl.LabelData
import com.example.tspl.TsplConfig
import com.example.ui.theme.LegendBarcodeColor
import com.example.ui.theme.LegendDataColor
import com.example.ui.theme.LegendEmpresaColor
import com.example.ui.theme.LegendModeloColor
import com.example.ui.theme.LegendPecaColor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val DOTS_PER_MM = 8f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabelPreviewCard(
    labelData: LabelData,
    tsplConfig: TsplConfig,
    barcodeAnalysis: BarcodeAnalysis,
    logoPreviewBitmap: Bitmap?,
    isCustomLogoActive: Boolean,
    modifier: Modifier = Modifier
) {
    val sizeW = tsplConfig.sizeW.toFloatOrNull()?.coerceAtLeast(10f) ?: 50f
    val sizeH = tsplConfig.sizeH.toFloatOrNull()?.coerceAtLeast(10f) ?: 40f
    val gapMm = tsplConfig.gapMm.toFloatOrNull()?.coerceAtLeast(0f) ?: 3f

    val labelWdots = sizeW * DOTS_PER_MM
    val labelHdots = sizeH * DOTS_PER_MM
    val gapDots = gapMm * DOTS_PER_MM

    val logoImageBitmap = remember(logoPreviewBitmap) {
        logoPreviewBitmap?.asImageBitmap()
    }

    val infoColor = when (barcodeAnalysis.status) {
        BarcodeStatus.VALID -> MaterialTheme.colorScheme.secondary
        BarcodeStatus.INVALID -> MaterialTheme.colorScheme.tertiary
        BarcodeStatus.GENERIC -> MaterialTheme.colorScheme.error
        BarcodeStatus.EMPTY -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("label_preview_card"),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Pré-visualização da Etiqueta",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE7ECF2))
                    .padding(10.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.2f)
                ) {
                    val margin = 24f
                    val availW = (size.width - margin * 2).coerceAtLeast(1f)
                    val availH = (size.height - margin * 2).coerceAtLeast(1f)
                    val scale = min(availW / labelWdots, availH / (labelHdots + gapDots))

                    val labelPxW = labelWdots * scale
                    val labelPxH = labelHdots * scale
                    val gapPxH = gapDots * scale

                    val offsetX = (size.width - labelPxW) / 2f
                    val offsetY = (size.height - (labelPxH + gapPxH)) / 2f

                    fun toX(dots: Float) = offsetX + dots * scale
                    fun toY(dots: Float) = offsetY + dots * scale

                    // GAP region below label
                    if (gapPxH > 0f) {
                        drawRect(
                            color = Color(0xFFD0D6DE),
                            topLeft = Offset(offsetX, offsetY + labelPxH),
                            size = Size(labelPxW, gapPxH)
                        )
                        drawRect(
                            color = Color(0xFF8C97A4),
                            topLeft = Offset(offsetX, offsetY + labelPxH),
                            size = Size(labelPxW, gapPxH),
                            style = Stroke(
                                width = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                            )
                        )
                    }

                    // Label thermal white paper
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(offsetX, offsetY),
                        size = Size(labelPxW, labelPxH)
                    )
                    drawRect(
                        color = Color(0xFF556270),
                        topLeft = Offset(offsetX, offsetY),
                        size = Size(labelPxW, labelPxH),
                        style = Stroke(width = 2.5f)
                    )

                    // Text layers
                    val fontSizes = mapOf("1" to 12f, "2" to 20f, "3" to 24f, "4" to 32f, "5" to 48f)
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.MONOSPACE
                        isFakeBoldText = true
                    }

                    fun drawLabelText(text: String, xDots: Float, yDots: Float, fontId: String, color: Color) {
                        if (text.isEmpty()) return
                        val fs = (fontSizes[fontId] ?: 20f) * scale
                        textPaint.color = color.toArgb()
                        textPaint.textSize = fs
                        val fm = textPaint.fontMetrics
                        val baselineY = toY(yDots) - fm.ascent
                        drawContext.canvas.nativeCanvas.drawText(
                            text,
                            toX(xDots),
                            baselineY,
                            textPaint
                        )
                    }

                    drawLabelText(
                        labelData.empresa,
                        tsplConfig.empX.toFloatOrNull() ?: 14f,
                        tsplConfig.empY.toFloatOrNull() ?: 12f,
                        tsplConfig.fontEmp,
                        LegendEmpresaColor
                    )
                    drawLabelText(
                        labelData.modelo,
                        tsplConfig.modX.toFloatOrNull() ?: 14f,
                        tsplConfig.modY.toFloatOrNull() ?: 40f,
                        tsplConfig.fontMod,
                        LegendModeloColor
                    )
                    drawLabelText(
                        labelData.peca,
                        tsplConfig.pecaX.toFloatOrNull() ?: 14f,
                        tsplConfig.pecaY.toFloatOrNull() ?: 66f,
                        tsplConfig.fontPeca,
                        LegendPecaColor
                    )
                    drawLabelText(
                        labelData.data,
                        tsplConfig.dataX.toFloatOrNull() ?: 14f,
                        tsplConfig.dataY.toFloatOrNull() ?: 92f,
                        tsplConfig.fontData,
                        LegendDataColor
                    )

                    // Logo bitmap
                    if (labelData.comLogo) {
                        val bmpX = tsplConfig.bmpX.toFloatOrNull() ?: 280f
                        val bmpY = tsplConfig.bmpY.toFloatOrNull() ?: 24f
                        val bmpW = tsplConfig.bmpW.toFloatOrNull() ?: 16f
                        val bmpH = tsplConfig.bmpH.toFloatOrNull() ?: 128f
                        val bw = bmpW * 8f * scale
                        val bh = bmpH * scale
                        val dstX = toX(bmpX)
                        val dstY = toY(bmpY)

                        drawRect(
                            color = Color(0x55000000),
                            topLeft = Offset(dstX, dstY),
                            size = Size(bw, bh),
                            style = Stroke(
                                width = 1.5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f))
                            )
                        )
                        if (logoImageBitmap != null) {
                            drawImage(
                                image = logoImageBitmap,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(logoImageBitmap.width, logoImageBitmap.height),
                                dstOffset = IntOffset(dstX.roundToInt(), dstY.roundToInt()),
                                dstSize = IntSize(max(1, bw.roundToInt()), max(1, bh.roundToInt())),
                                filterQuality = FilterQuality.None
                            )
                        }
                    }

                    // Barcode
                    val barX = tsplConfig.barX.toFloatOrNull() ?: 14f
                    val barY = tsplConfig.barY.toFloatOrNull() ?: 126f
                    val barH = tsplConfig.barH.toFloatOrNull() ?: 60f
                    val barRead = tsplConfig.barRead == "1"
                    val barModule = (tsplConfig.barWide.toFloatOrNull() ?: 2f).coerceAtLeast(1f)

                    val bits = barcodeAnalysis.bits
                    if (bits != null) {
                        val totalModules = bits.length
                        val maxW = (labelWdots - barX - 4f).coerceAtLeast(10f)
                        val barDotsW = totalModules * barModule
                        val moduleScale = if (barDotsW > maxW) maxW / totalModules else barModule

                        val destX = toX(barX)
                        val destY = toY(barY)
                        val modPxW = moduleScale * scale
                        val destH = barH * scale
                        val destW = totalModules * modPxW

                        for (i in bits.indices) {
                            if (bits[i] == '1') {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(destX + i * modPxW, destY),
                                    size = Size(modPxW + 0.35f, destH)
                                )
                            }
                        }

                        if (barRead) {
                            val digitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.BLACK
                                typeface = Typeface.MONOSPACE
                                isFakeBoldText = true
                                textSize = max(14f, 8f * scale)
                            }
                            val digitBaseY = destY + destH - digitPaint.fontMetrics.ascent + 2f
                            if (barcodeAnalysis.status == BarcodeStatus.VALID) {
                                val full = barcodeAnalysis.digits + Ean13Encoder.calculateCheckDigit(barcodeAnalysis.digits)
                                digitPaint.textAlign = Paint.Align.LEFT
                                drawContext.canvas.nativeCanvas.drawText(
                                    full.substring(0, 1),
                                    destX - modPxW * 4f,
                                    digitBaseY,
                                    digitPaint
                                )
                                digitPaint.textAlign = Paint.Align.CENTER
                                val leftStart = destX + modPxW * 3f
                                drawContext.canvas.nativeCanvas.drawText(
                                    full.substring(1, 7),
                                    leftStart + modPxW * 21f,
                                    digitBaseY,
                                    digitPaint
                                )
                                val rightStart = destX + modPxW * (3 + 42 + 5)
                                drawContext.canvas.nativeCanvas.drawText(
                                    full.substring(7, 13),
                                    rightStart + modPxW * 21f,
                                    digitBaseY,
                                    digitPaint
                                )
                            } else {
                                digitPaint.textAlign = Paint.Align.CENTER
                                drawContext.canvas.nativeCanvas.drawText(
                                    barcodeAnalysis.digits,
                                    destX + destW / 2f,
                                    digitBaseY,
                                    digitPaint
                                )
                            }
                        }
                    } else if (labelData.ean.isNotEmpty()) {
                        val destX = toX(barX)
                        val destY = toY(barY)
                        val boxW = labelWdots * 0.55f * scale
                        val boxH = barH * scale
                        drawRect(
                            color = Color(0x25EF5350),
                            topLeft = Offset(destX, destY),
                            size = Size(boxW, boxH)
                        )
                        val errPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.rgb(211, 47, 47)
                            textAlign = Paint.Align.CENTER
                            textSize = max(18f, 10f * scale)
                            isFakeBoldText = true
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            if (barcodeAnalysis.status == BarcodeStatus.INVALID) "EAN inválido" else "sem código",
                            destX + boxW / 2f,
                            destY + boxH / 2f,
                            errPaint
                        )
                    }

                    // Corner dimensions
                    val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(120, 0, 0, 0)
                        textSize = 18f
                    }
                    cornerPaint.textAlign = Paint.Align.LEFT
                    drawContext.canvas.nativeCanvas.drawText(
                        "0,0",
                        offsetX + 6f,
                        offsetY + 20f,
                        cornerPaint
                    )
                    cornerPaint.textAlign = Paint.Align.RIGHT
                    drawContext.canvas.nativeCanvas.drawText(
                        "${labelWdots.toInt()}×${labelHdots.toInt()} dots",
                        offsetX + labelPxW - 6f,
                        offsetY + labelPxH - 6f,
                        cornerPaint
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val eanSuffix = if (barcodeAnalysis.status == BarcodeStatus.EMPTY) "" else " · ${barcodeAnalysis.message}"
            Text(
                text = "${sizeW.toInt()}×${sizeH.toInt()}mm = ${labelWdots.toInt()}×${labelHdots.toInt()} dots · GAP ${gapMm}mm$eanSuffix",
                style = MaterialTheme.typography.bodySmall,
                color = infoColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            if (isCustomLogoActive) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Bitmap personalizado ativo na etiqueta",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LegendChip("Empresa", LegendEmpresaColor)
                LegendChip("Modelo", LegendModeloColor)
                LegendChip("Peça", LegendPecaColor)
                LegendChip("Data", LegendDataColor)
                LegendChip("Logo", Color.Black)
                LegendChip("Barcode", LegendBarcodeColor)
            }
        }
    }
}

@Composable
private fun LegendChip(label: String, dotColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
