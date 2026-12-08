package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.bluetooth.BluetoothConnectionState
import com.example.ui.PrinterUiState
import com.example.ui.StatusLevel
import com.example.ui.components.LabelPreviewCard

@Composable
fun PrintScreen(
    uiState: PrinterUiState,
    onNavigateToConnection: () -> Unit,
    onUpdateEmpresa: (String) -> Unit,
    onUpdateModelo: (String) -> Unit,
    onUpdatePeca: (String) -> Unit,
    onUpdateData: (String) -> Unit,
    onUpdateEan: (String) -> Unit,
    onToggleLogo: (Boolean) -> Unit,
    onUpdateQtdFila: (String) -> Unit,
    onPrint: () -> Unit,
    onCancelQueue: () -> Unit,
    onCalibrate: () -> Unit,
    onApplyAdjustments: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val isConnected = uiState.connectionState is BluetoothConnectionState.Connected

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
            // Connection Banner
            ConnectionQuickBanner(
                connectionState = uiState.connectionState,
                onClick = onNavigateToConnection
            )

            // Status Feedback Pill
            StatusBanner(
                message = uiState.statusMessage,
                level = uiState.statusLevel
            )

            // Live Label Preview
            LabelPreviewCard(
                labelData = uiState.labelData,
                tsplConfig = uiState.tsplConfig,
                barcodeAnalysis = uiState.barcodeAnalysis,
                logoPreviewBitmap = uiState.activePreviewBitmap,
                isCustomLogoActive = uiState.activeBitmap.isCustom
            )

            // Label Data Form Card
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
                        text = "Dados da Etiqueta",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = uiState.labelData.empresa,
                        onValueChange = onUpdateEmpresa,
                        label = { Text("Empresa") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_empresa")
                    )

                    OutlinedTextField(
                        value = uiState.labelData.modelo,
                        onValueChange = onUpdateModelo,
                        label = { Text("Modelo / Fabricante") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_modelo")
                    )

                    OutlinedTextField(
                        value = uiState.labelData.peca,
                        onValueChange = onUpdatePeca,
                        label = { Text("Peça / Código") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_peca")
                    )

                    OutlinedTextField(
                        value = uiState.labelData.data,
                        onValueChange = onUpdateData,
                        label = { Text("Data") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_data")
                    )

                    val eanLen = uiState.labelData.ean.length
                    val eanColor = when {
                        eanLen == 12 || eanLen == 13 -> MaterialTheme.colorScheme.secondary
                        eanLen >= 10 -> MaterialTheme.colorScheme.tertiary
                        eanLen == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.error
                    }

                    OutlinedTextField(
                        value = uiState.labelData.ean,
                        onValueChange = onUpdateEan,
                        label = { Text("Código de Barras (12 ou 13 dígitos)") },
                        placeholder = { Text("Ex: 9767809879602") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        supportingText = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = uiState.barcodeAnalysis.message,
                                    color = eanColor
                                )
                                Text(
                                    text = "$eanLen / 13 dígitos",
                                    color = eanColor,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        },
                        isError = eanLen in 1..11,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_ean")
                    )

                    // Logo Switch Row
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Imprimir logotipo",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            Switch(
                                checked = uiState.labelData.comLogo,
                                onCheckedChange = onToggleLogo,
                                modifier = Modifier.testTag("switch_com_logo")
                            )
                        }
                    }

                    // Queue Box
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = uiState.labelData.qtdFila,
                                onValueChange = onUpdateQtdFila,
                                label = { Text("Quantidade na fila (1–500)") },
                                singleLine = true,
                                enabled = !uiState.queueState.isRunning,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_qtd_fila")
                            )
                            Text(
                                text = "Envia 1 etiqueta por ciclo com pausa de 200 ms e checagem de status da impressora antes da próxima.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            AnimatedVisibility(visible = uiState.queueState.message.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = uiState.queueState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (uiState.queueState.isRunning && uiState.queueState.totalCount > 0) {
                                        LinearProgressIndicator(
                                            progress = {
                                                uiState.queueState.currentIndex.toFloat() /
                                                    uiState.queueState.totalCount.toFloat()
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = uiState.queueState.isRunning) {
                                Button(
                                    onClick = onCancelQueue,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("cancel_queue_button")
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Cancelar Fila de Impressão")
                                }
                            }
                        }
                    }

                    // Print Primary Action
                    Button(
                        onClick = onPrint,
                        enabled = !uiState.queueState.isRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("print_button")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isConnected) "Imprimir Etiqueta" else "Imprimir (Conectar Impressora)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    // Calibrate & Adjust Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onCalibrate,
                            enabled = !uiState.queueState.isRunning,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("calibrate_button")
                        ) {
                            Icon(Icons.Filled.Straighten, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Calibrar Gap")
                        }

                        OutlinedButton(
                            onClick = onApplyAdjustments,
                            enabled = !uiState.queueState.isRunning,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("adjust_button")
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Ajustes")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun ConnectionQuickBanner(
    connectionState: BluetoothConnectionState,
    onClick: () -> Unit
) {
    val (container, content, title, subtitle, icon) = when (connectionState) {
        is BluetoothConnectionState.Connected -> {
            Tuple5(
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer,
                "Conectado: ${connectionState.name}",
                "MAC ${connectionState.address} · Toque para gerenciar",
                Icons.Filled.BluetoothConnected
            )
        }
        is BluetoothConnectionState.Connecting -> {
            Tuple5(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                "Conectando a ${connectionState.name}...",
                "Estabelecendo canal SPP RFCOMM",
                Icons.Filled.BluetoothConnected
            )
        }
        is BluetoothConnectionState.Disconnected -> {
            Tuple5(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.onSurfaceVariant,
                "Impressora desconectada",
                "Toque aqui para selecionar a Goldensky_BT",
                Icons.Filled.BluetoothDisabled
            )
        }
    }

    Surface(
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("connection_quick_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun StatusBanner(message: String, level: StatusLevel) {
    val (bg, fg, icon) = when (level) {
        StatusLevel.SUCCESS -> Triple(
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Filled.CheckCircle
        )
        StatusLevel.ERROR -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Filled.Error
        )
        StatusLevel.WARNING -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Filled.Warning
        )
        StatusLevel.INFO -> Triple(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Filled.Info
        )
    }

    Surface(
        color = bg,
        contentColor = fg,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("status_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private data class Tuple5<A, B, C, D, E>(
    val a: A,
    val b: B,
    val c: C,
    val d: D,
    val e: E
)
