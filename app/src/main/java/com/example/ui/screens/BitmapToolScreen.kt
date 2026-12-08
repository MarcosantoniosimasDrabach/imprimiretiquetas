package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.bitmap.BgRemovalMode
import com.example.bitmap.BitmapConversionOptions
import com.example.bitmap.DitherMode
import com.example.bitmap.QualityMode
import com.example.ui.PrinterUiState
import com.example.ui.StatusLevel
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@Composable
fun BitmapToolScreen(
    uiState: PrinterUiState,
    onImageSelected: (Uri) -> Unit,
    onUpdateOptions: ((BitmapConversionOptions) -> BitmapConversionOptions) -> Unit,
    onApplyBitmapToLabel: () -> Unit,
    onRestoreBackupBitmap: () -> Unit,
    onFeedback: (String, StatusLevel) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val scrollState = rememberScrollState()
    val opts = uiState.bitmapOptions

    var widthText by remember(opts.targetWidthDots) { mutableStateOf(opts.targetWidthDots.toString()) }
    var heightText by remember(opts.targetHeightDots) { mutableStateOf(opts.targetHeightDots.toString()) }
    var thresholdText by remember(opts.threshold) { mutableStateOf(opts.threshold.toString()) }
    var selectedCodeTab by remember { mutableIntStateOf(0) } // 0=HEX, 1=TSPL, 2=PHP
    var pendingSaveContent by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImageSelected(uri)
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && pendingSaveContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingSaveContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onFeedback("Arquivo salvo com sucesso!", StatusLevel.SUCCESS)
            }.onFailure { err ->
                onFeedback("Erro ao salvar arquivo: ${err.message}", StatusLevel.ERROR)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusBanner(message = uiState.statusMessage, level = uiState.statusLevel)

            // Image Picker + Dimensions Card
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ferramenta de Bitmap TSPL",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Converta imagens (PNG/JPG/WEBP) para BITMAP 1-bit da impressora com remoção de fundo e dithering. Padrão: 128×128 dots (16B × 128L).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("pick_image_button")
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Selecionar Imagem da Galeria")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() }.take(3)
                                widthText = clean
                                clean.toIntOrNull()?.let { v ->
                                    onUpdateOptions { it.copy(targetWidthDots = v.coerceIn(8, 800)) }
                                }
                            },
                            label = { Text("Largura (dots)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() }.take(4)
                                heightText = clean
                                clean.toIntOrNull()?.let { v ->
                                    onUpdateOptions { it.copy(targetHeightDots = v.coerceIn(1, 1200)) }
                                }
                            },
                            label = { Text("Altura (dots)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OptionSwitchRow("Cortar bordas vazias antes de reduzir", opts.cropEmptyMargins) { checked ->
                        onUpdateOptions { it.copy(cropEmptyMargins = checked) }
                    }
                    OptionSwitchRow("Redução gradual (melhor em alta resolução)", opts.gradualDownsample) { checked ->
                        onUpdateOptions { it.copy(gradualDownsample = checked) }
                    }

                    EnumDropdown(
                        label = "Modo de qualidade",
                        selected = opts.qualityMode,
                        values = QualityMode.entries,
                        labelOf = { it.label },
                        onSelected = { mode -> onUpdateOptions { it.copy(qualityMode = mode) } }
                    )

                    // Background Removal
                    Text(
                        text = "REMOÇÃO DE FUNDO",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    EnumDropdown(
                        label = "Modo de remoção",
                        selected = opts.bgRemovalMode,
                        values = BgRemovalMode.entries,
                        labelOf = { it.label },
                        onSelected = { mode -> onUpdateOptions { it.copy(bgRemovalMode = mode) } }
                    )

                    if (opts.bgRemovalMode == BgRemovalMode.COLOR) {
                        BgColorPickerRow(
                            selectedColorRgb = opts.bgColorRgb,
                            onColorChanged = { rgb -> onUpdateOptions { it.copy(bgColorRgb = rgb) } }
                        )
                    }

                    if (opts.bgRemovalMode != BgRemovalMode.NONE) {
                        Column {
                            Text(
                                text = "Tolerância: ${opts.bgTolerance}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Slider(
                                value = opts.bgTolerance.toFloat(),
                                onValueChange = { v ->
                                    onUpdateOptions { it.copy(bgTolerance = v.roundToInt()) }
                                },
                                valueRange = 0f..255f
                            )
                        }
                        OptionSwitchRow("Suavizar borda (anti-serrilhado)", opts.smoothEdges) { checked ->
                            onUpdateOptions { it.copy(smoothEdges = checked) }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = thresholdText,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() }.take(3)
                                thresholdText = clean
                                clean.toIntOrNull()?.let { v ->
                                    onUpdateOptions { it.copy(threshold = v.coerceIn(0, 255)) }
                                }
                            },
                            label = { Text("Limiar (0–255)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        Box(modifier = Modifier.weight(1.4f)) {
                            EnumDropdown(
                                label = "Dithering",
                                selected = opts.ditherMode,
                                values = DitherMode.entries,
                                labelOf = { it.label },
                                onSelected = { d -> onUpdateOptions { it.copy(ditherMode = d) } }
                            )
                        }
                    }

                    OptionSwitchRow("Auto-contraste (recomendado)", opts.autoContrast) { checked ->
                        onUpdateOptions { it.copy(autoContrast = checked) }
                    }
                    OptionSwitchRow("Realce de bordas (unsharp leve)", opts.sharpen) { checked ->
                        onUpdateOptions { it.copy(sharpen = checked) }
                    }
                    OptionSwitchRow("Inverter cores (preto ↔ branco)", opts.invert) { checked ->
                        onUpdateOptions { it.copy(invert = checked) }
                    }
                }
            }

            // 3-Stage Preview Card
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Resultado da Conversão",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (uiState.isConvertingBitmap) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    val res = uiState.conversionResult
                    if (res == null) {
                        Text(
                            text = "Nenhuma imagem selecionada. Escolha uma imagem na galeria para gerar o bitmap TSPL.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PreviewStageBox(
                                title = "Original",
                                modifier = Modifier.weight(1f),
                                checkerboard = false
                            ) {
                                Image(
                                    bitmap = res.originalPreview.asImageBitmap(),
                                    contentDescription = "Imagem original",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            PreviewStageBox(
                                title = "Sem fundo",
                                modifier = Modifier.weight(1f),
                                checkerboard = true
                            ) {
                                Image(
                                    bitmap = res.bgRemovedPreview.asImageBitmap(),
                                    contentDescription = "Imagem sem fundo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            PreviewStageBox(
                                title = "1-bit TSPL",
                                modifier = Modifier.weight(1f),
                                checkerboard = false
                            ) {
                                Image(
                                    bitmap = res.result1BitPreview.asImageBitmap(),
                                    contentDescription = "Bitmap 1-bit TSPL",
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Text(
                            text = res.statusSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = onApplyBitmapToLabel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("apply_bitmap_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Aplicar Bitmap na Etiqueta")
                        }
                    }

                    OutlinedButton(
                        onClick = onRestoreBackupBitmap,
                        enabled = uiState.hasBackupBitmap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("restore_backup_bitmap_button")
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Restaurar Logotipo Anterior (Backup)")
                    }
                }
            }

            // Exportable Code Card
            uiState.conversionResult?.let { res ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Exportar Código / Bytes",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedCodeTab == 0,
                                onClick = { selectedCodeTab = 0 },
                                label = { Text("HEX") }
                            )
                            FilterChip(
                                selected = selectedCodeTab == 1,
                                onClick = { selectedCodeTab = 1 },
                                label = { Text("TSPL") }
                            )
                            FilterChip(
                                selected = selectedCodeTab == 2,
                                onClick = { selectedCodeTab = 2 },
                                label = { Text("PHP") }
                            )
                        }

                        val activeText = when (selectedCodeTab) {
                            0 -> res.hexOutput
                            1 -> res.tsplOutput
                            else -> res.phpOutput
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = activeText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(activeText))
                                    onFeedback("Código copiado para a área de transferência!", StatusLevel.SUCCESS)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Copiar")
                            }

                            OutlinedButton(
                                onClick = {
                                    val fileName = if (selectedCodeTab == 2) "bitmap_logo.php" else "bitmap_hex.txt"
                                    pendingSaveContent = activeText
                                    createDocumentLauncher.launch(fileName)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Salvar")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun OptionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> EnumDropdown(
    label: String,
    selected: T,
    values: List<T>,
    labelOf: (T) -> String,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = labelOf(selected),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            values.forEach { item ->
                DropdownMenuItem(
                    text = { Text(labelOf(item)) },
                    onClick = {
                        onSelected(item)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun BgColorPickerRow(
    selectedColorRgb: Int,
    onColorChanged: (Int) -> Unit
) {
    val presets = listOf(
        0xFFFFFF to "Branco",
        0x000000 to "Preto",
        0xE0E0E0 to "Cinza",
        0x00FF00 to "Verde",
        0x0000FF to "Azul"
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Cor a remover",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { (rgb, name) ->
                val color = Color(0xFF000000.toInt() or rgb)
                val isSelected = (selectedColorRgb and 0xFFFFFF) == rgb
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onColorChanged(color.toArgb()) }
                )
            }
        }
    }
}

@Composable
private fun PreviewStageBox(
    title: String,
    checkerboard: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                .background(Color.White)
        ) {
            if (checkerboard) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = 12f
                    val cols = (size.width / cell).toInt() + 1
                    val rows = (size.height / cell).toInt() + 1
                    for (r in 0..rows) {
                        for (c in 0..cols) {
                            if ((r + c) % 2 == 0) {
                                drawRect(
                                    color = Color(0xFFCCCCCC),
                                    topLeft = Offset(c * cell, r * cell),
                                    size = Size(cell, cell)
                                )
                            }
                        }
                    }
                }
            }
            Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                content()
            }
        }
    }
}
