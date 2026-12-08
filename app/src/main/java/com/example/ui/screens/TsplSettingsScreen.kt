package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.tspl.TsplConfig

@Composable
fun TsplSettingsScreen(
    config: TsplConfig,
    onUpdateConfig: ((TsplConfig) -> TsplConfig) -> Unit,
    onRestoreDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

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
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Configurações Avançadas TSPL",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Valores padrão originais: 50×40mm, GAP 3mm, coordenadas em dots (8 dots/mm). Alterações salvas automaticamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SectionLabel("Tamanho & GAP")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Largura (mm)", config.sizeW, true, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(sizeW = v) }
                        }
                        NumberField("Altura (mm)", config.sizeH, true, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(sizeH = v) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("GAP (mm)", config.gapMm, true, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(gapMm = v) }
                        }
                        NumberField("GAP Offset (mm)", config.gapOffset, true, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(gapOffset = v) }
                        }
                    }
                    NumberField("Direction (0=normal, 1=180°)", config.direction, false, Modifier.fillMaxWidth()) { v ->
                        onUpdateConfig { it.copy(direction = v) }
                    }

                    SectionLabel("Textos — X, Y, Fonte")
                    TextCoordRow(
                        title = "Empresa",
                        x = config.empX,
                        y = config.empY,
                        font = config.fontEmp,
                        onX = { v -> onUpdateConfig { it.copy(empX = v) } },
                        onY = { v -> onUpdateConfig { it.copy(empY = v) } },
                        onFont = { v -> onUpdateConfig { it.copy(fontEmp = v) } }
                    )
                    TextCoordRow(
                        title = "Modelo",
                        x = config.modX,
                        y = config.modY,
                        font = config.fontMod,
                        onX = { v -> onUpdateConfig { it.copy(modX = v) } },
                        onY = { v -> onUpdateConfig { it.copy(modY = v) } },
                        onFont = { v -> onUpdateConfig { it.copy(fontMod = v) } }
                    )
                    TextCoordRow(
                        title = "Peça",
                        x = config.pecaX,
                        y = config.pecaY,
                        font = config.fontPeca,
                        onX = { v -> onUpdateConfig { it.copy(pecaX = v) } },
                        onY = { v -> onUpdateConfig { it.copy(pecaY = v) } },
                        onFont = { v -> onUpdateConfig { it.copy(fontPeca = v) } }
                    )
                    TextCoordRow(
                        title = "Data",
                        x = config.dataX,
                        y = config.dataY,
                        font = config.fontData,
                        onX = { v -> onUpdateConfig { it.copy(dataX = v) } },
                        onY = { v -> onUpdateConfig { it.copy(dataY = v) } },
                        onFont = { v -> onUpdateConfig { it.copy(fontData = v) } }
                    )

                    SectionLabel("Bitmap (Logo)")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("X", config.bmpX, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(bmpX = v) }
                        }
                        NumberField("Y", config.bmpY, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(bmpY = v) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Largura (bytes)", config.bmpW, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(bmpW = v) }
                        }
                        NumberField("Altura (dots)", config.bmpH, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(bmpH = v) }
                        }
                    }
                    NumberField("Modo (0=OVERWRITE, 1=OR, 2=XOR)", config.bmpMode, false, Modifier.fillMaxWidth()) { v ->
                        onUpdateConfig { it.copy(bmpMode = v) }
                    }

                    SectionLabel("Código de Barras")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("X", config.barX, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(barX = v) }
                        }
                        NumberField("Y", config.barY, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(barY = v) }
                        }
                    }
                    OutlinedTextField(
                        value = config.barType,
                        onValueChange = { v -> onUpdateConfig { it.copy(barType = v) } },
                        label = { Text("Tipo (ex: EAN13, 128)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Altura", config.barH, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(barH = v) }
                        }
                        NumberField("Legível (0/1)", config.barRead, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(barRead = v) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Rotação", config.barNarrow, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(barNarrow = v) }
                        }
                        NumberField("Narrow", config.barWide, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(barWide = v) }
                        }
                        NumberField("Wide2", config.barWide2, false, Modifier.weight(1f)) { v ->
                            onUpdateConfig { it.copy(barWide2 = v) }
                        }
                    }
                    Text(
                        text = "Mapeamento TSPL: Rotação = barNarrow, Narrow = barWide, Wide = barWide2 (para EAN13, narrow=wide).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SectionLabel("Impressão")
                    NumberField("Cópias por etiqueta (TSPL)", config.copies, false, Modifier.fillMaxWidth()) { v ->
                        onUpdateConfig { it.copy(copies = v) }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    FilledTonalButton(
                        onClick = onRestoreDefaults,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("restore_defaults_button")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Restaurar Padrões Originais")
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    decimal: Boolean,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        modifier = modifier
    )
}

@Composable
private fun TextCoordRow(
    title: String,
    x: String,
    y: String,
    font: String,
    onX: (String) -> Unit,
    onY: (String) -> Unit,
    onFont: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("X", x, false, Modifier.weight(1f), onX)
            NumberField("Y", y, false, Modifier.weight(1f), onY)
            NumberField("Fonte", font, false, Modifier.weight(1f), onFont)
        }
    }
}
