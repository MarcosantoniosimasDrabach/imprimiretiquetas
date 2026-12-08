package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.barcode.BarcodeAnalysis
import com.example.barcode.Ean13Encoder
import com.example.bitmap.BitmapConversionOptions
import com.example.bitmap.BitmapConversionResult
import com.example.bitmap.BitmapTsplConverter
import com.example.bluetooth.BluetoothConnectionState
import com.example.bluetooth.BluetoothSppManager
import com.example.bluetooth.PairedBluetoothDevice
import com.example.data.PrinterPreferencesRepository
import com.example.tspl.LabelData
import com.example.tspl.MonochromeBitmap
import com.example.tspl.TsplCommandBuilder
import com.example.tspl.TsplConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StatusLevel {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class QueueProgressState(
    val isRunning: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val message: String = ""
)

data class PrinterUiState(
    val connectionState: BluetoothConnectionState = BluetoothConnectionState.Disconnected,
    val pairedDevices: List<PairedBluetoothDevice> = emptyList(),
    val deviceAliases: Map<String, String> = emptyMap(),
    val hasBluetoothPermission: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val isBluetoothSupported: Boolean = true,
    val statusMessage: String = "Toque em \"Buscar Pareados\" para listar impressoras Bluetooth.",
    val statusLevel: StatusLevel = StatusLevel.INFO,
    val labelData: LabelData = LabelData(),
    val barcodeAnalysis: BarcodeAnalysis = Ean13Encoder.analyze(LabelData().ean),
    val tsplConfig: TsplConfig = TsplConfig.DEFAULT,
    val activeBitmap: MonochromeBitmap = TsplCommandBuilder.createDefaultLogoBitmap(),
    val activePreviewBitmap: Bitmap? = null,
    val hasBackupBitmap: Boolean = false,
    val queueState: QueueProgressState = QueueProgressState(),
    val bitmapOptions: BitmapConversionOptions = BitmapConversionOptions(),
    val sourceImageBitmap: Bitmap? = null,
    val conversionResult: BitmapConversionResult? = null,
    val isConvertingBitmap: Boolean = false
)

class PrinterViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val DELAY_FILA_MS = 200L
    }

    private val sppManager = BluetoothSppManager(application)
    private val prefsRepo = PrinterPreferencesRepository(application)
    private val defaultLogo = TsplCommandBuilder.createDefaultLogoBitmap()

    private val _uiState = MutableStateFlow(
        PrinterUiState(
            hasBluetoothPermission = sppManager.hasConnectPermission(),
            isBluetoothEnabled = sppManager.isBluetoothEnabled(),
            isBluetoothSupported = sppManager.isBluetoothSupported(),
            activePreviewBitmap = BitmapTsplConverter.packedBytesToBitmap(
                defaultLogo.bytes,
                defaultLogo.widthBytes,
                defaultLogo.heightDots
            )
        )
    )
    val uiState: StateFlow<PrinterUiState> = _uiState.asStateFlow()

    private var printQueueJob: Job? = null
    private var bitmapConvertJob: Job? = null

    init {
        viewModelScope.launch {
            val savedLabel = prefsRepo.loadInitialLabelData(_uiState.value.labelData)
            _uiState.update {
                it.copy(
                    labelData = savedLabel,
                    barcodeAnalysis = Ean13Encoder.analyze(savedLabel.ean)
                )
            }
        }

        viewModelScope.launch {
            sppManager.connectionState.collect { conn ->
                _uiState.update { it.copy(connectionState = conn) }
            }
        }

        viewModelScope.launch {
            prefsRepo.tsplConfigFlow.collect { cfg ->
                _uiState.update { it.copy(tsplConfig = cfg) }
            }
        }

        viewModelScope.launch {
            prefsRepo.deviceAliasesFlow.collect { aliases ->
                _uiState.update { it.copy(deviceAliases = aliases) }
            }
        }

        viewModelScope.launch {
            prefsRepo.activeCustomBitmapFlow.collect { customBmp ->
                val bmp = customBmp ?: defaultLogo
                val preview = BitmapTsplConverter.packedBytesToBitmap(
                    bmp.bytes,
                    bmp.widthBytes,
                    bmp.heightDots
                )
                _uiState.update {
                    it.copy(
                        activeBitmap = bmp,
                        activePreviewBitmap = preview
                    )
                }
            }
        }

        viewModelScope.launch {
            prefsRepo.hasBackupBitmapFlow.collect { hasBak ->
                _uiState.update { it.copy(hasBackupBitmap = hasBak) }
            }
        }

        if (sppManager.hasConnectPermission() && sppManager.isBluetoothEnabled()) {
            refreshPairedDevices(silent = true)
        }
    }

    fun requiredBluetoothPermissions(): Array<String> = sppManager.requiredPermissions()

    fun onBluetoothPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasBluetoothPermission = granted,
                isBluetoothEnabled = sppManager.isBluetoothEnabled()
            )
        }
        if (granted) {
            refreshPairedDevices(silent = false)
        } else {
            setStatus(
                "Permissão Bluetooth negada. Conceda a permissão para listar e conectar à impressora.",
                StatusLevel.ERROR
            )
        }
    }

    fun refreshPairedDevices(silent: Boolean = false) {
        val hasPerm = sppManager.hasConnectPermission()
        val btOn = sppManager.isBluetoothEnabled()
        _uiState.update {
            it.copy(
                hasBluetoothPermission = hasPerm,
                isBluetoothEnabled = btOn,
                isBluetoothSupported = sppManager.isBluetoothSupported()
            )
        }

        val res = sppManager.getPairedDevices()
        res.onSuccess { devices ->
            _uiState.update { it.copy(pairedDevices = devices) }
            if (!silent) {
                if (devices.isEmpty()) {
                    setStatus(
                        "Nenhum dispositivo pareado encontrado. Pareie a Goldensky_BT nas configurações do Android.",
                        StatusLevel.WARNING
                    )
                } else {
                    setStatus(
                        "${devices.size} dispositivo(s) pareado(s). Toque para conectar.",
                        StatusLevel.INFO
                    )
                }
            }
        }.onFailure { err ->
            if (!silent) {
                setStatus(err.message ?: "Erro ao buscar dispositivos.", StatusLevel.ERROR)
            }
        }
    }

    fun connectToDevice(device: PairedBluetoothDevice) {
        val displayName = _uiState.value.deviceAliases[device.address]
            ?.takeIf { it.isNotBlank() } ?: device.systemName
        viewModelScope.launch {
            setStatus("Conectando a $displayName...", StatusLevel.INFO)
            val result = sppManager.connect(device.address, displayName)
            result.onSuccess {
                setStatus("Conectado com sucesso à impressora ($displayName)!", StatusLevel.SUCCESS)
            }.onFailure { err ->
                setStatus(err.message ?: "Falha ao conectar.", StatusLevel.ERROR)
            }
        }
    }

    fun disconnect() {
        cancelPrintQueue()
        viewModelScope.launch {
            sppManager.disconnect()
            setStatus("Desconectado da impressora.", StatusLevel.INFO)
        }
    }

    fun renameDevice(address: String, newAlias: String) {
        val trimmed = newAlias.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            prefsRepo.saveDeviceAlias(address, trimmed)
            setStatus("Nome do dispositivo atualizado para \"$trimmed\".", StatusLevel.SUCCESS)
        }
    }

    fun clearSavedAliases() {
        viewModelScope.launch {
            prefsRepo.clearAllDeviceAliases()
            setStatus("Nomes personalizados removidos.", StatusLevel.INFO)
        }
    }

    fun updateLabelData(transform: (LabelData) -> LabelData) {
        val updated = transform(_uiState.value.labelData)
        val cleanEan = updated.ean.filter { it.isDigit() }.take(13)
        val cleanQtd = updated.qtdFila.filter { it.isDigit() }.take(3)
        val finalLabel = updated.copy(ean = cleanEan, qtdFila = cleanQtd)
        _uiState.update {
            it.copy(
                labelData = finalLabel,
                barcodeAnalysis = Ean13Encoder.analyze(finalLabel.ean)
            )
        }
        viewModelScope.launch {
            prefsRepo.saveLabelData(finalLabel)
        }
    }

    fun updateTsplConfig(transform: (TsplConfig) -> TsplConfig) {
        val updated = transform(_uiState.value.tsplConfig)
        _uiState.update { it.copy(tsplConfig = updated) }
        viewModelScope.launch {
            prefsRepo.saveTsplConfig(updated)
        }
    }

    fun restoreDefaultConfig() {
        _uiState.update {
            val active = it.activeBitmap
            val cfg = if (active.isCustom) {
                TsplConfig.DEFAULT.copy(
                    bmpW = active.widthBytes.toString(),
                    bmpH = active.heightDots.toString()
                )
            } else {
                TsplConfig.DEFAULT
            }
            viewModelScope.launch { prefsRepo.saveTsplConfig(cfg) }
            it.copy(tsplConfig = cfg)
        }
        setStatus("Configurações restauradas ao padrão original.", StatusLevel.SUCCESS)
    }

    fun calibrateGap() {
        if (_uiState.value.connectionState !is BluetoothConnectionState.Connected) {
            setStatus("Conecte a impressora primeiro!", StatusLevel.ERROR)
            return
        }
        viewModelScope.launch {
            setStatus("Enviando calibração de GAP...", StatusLevel.INFO)
            val payload = TsplCommandBuilder.buildCalibrateCommand(_uiState.value.tsplConfig)
            sppManager.writeChunked(payload)
                .onSuccess {
                    setStatus("Calibração enviada (${payload.size} bytes)!", StatusLevel.SUCCESS)
                }
                .onFailure { err ->
                    setStatus("Erro no envio: ${err.message}", StatusLevel.ERROR)
                }
        }
    }

    fun applyAdjustments() {
        if (_uiState.value.connectionState !is BluetoothConnectionState.Connected) {
            setStatus("Conecte a impressora primeiro!", StatusLevel.ERROR)
            return
        }
        viewModelScope.launch {
            setStatus("Enviando ajustes TSPL...", StatusLevel.INFO)
            val payload = TsplCommandBuilder.buildAdjustCommand(_uiState.value.tsplConfig)
            sppManager.writeChunked(payload)
                .onSuccess {
                    setStatus("Ajustes enviados (${payload.size} bytes)!", StatusLevel.SUCCESS)
                }
                .onFailure { err ->
                    setStatus("Erro no envio: ${err.message}", StatusLevel.ERROR)
                }
        }
    }

    fun startPrintQueue() {
        val state = _uiState.value
        if (state.connectionState !is BluetoothConnectionState.Connected) {
            setStatus("Conecte a impressora primeiro!", StatusLevel.ERROR)
            return
        }
        if (state.queueState.isRunning) {
            setStatus("Já existe uma fila de impressão em andamento.", StatusLevel.WARNING)
            return
        }

        val total = (state.labelData.qtdFila.toIntOrNull() ?: 1).coerceIn(1, 500)
        if (state.labelData.qtdFila != total.toString()) {
            updateLabelData { it.copy(qtdFila = total.toString()) }
        }

        // Validate payload before starting loop
        val checkPayload = TsplCommandBuilder.buildPrintCommand(
            label = state.labelData,
            config = state.tsplConfig,
            bitmap = state.activeBitmap,
            copiesOverride = 1
        )
        if (checkPayload.isFailure) {
            setStatus(checkPayload.exceptionOrNull()?.message ?: "Erro nos dados da etiqueta.", StatusLevel.ERROR)
            return
        }

        printQueueJob = viewModelScope.launch {
            try {
                for (idx in 1..total) {
                    val curState = _uiState.value
                    _uiState.update {
                        it.copy(
                            queueState = QueueProgressState(
                                isRunning = true,
                                currentIndex = idx,
                                totalCount = total,
                                message = "Enviando etiqueta $idx de $total (pausa 200ms + status)..."
                            )
                        )
                    }
                    setStatus("Enviando etiqueta $idx/$total...", StatusLevel.INFO)

                    val payloadResult = TsplCommandBuilder.buildPrintCommand(
                        label = curState.labelData,
                        config = curState.tsplConfig,
                        bitmap = curState.activeBitmap,
                        copiesOverride = 1
                    )
                    val payload = payloadResult.getOrElse { err ->
                        setStatus(err.message ?: "Erro nos dados.", StatusLevel.ERROR)
                        return@launch
                    }

                    val writeRes = sppManager.writeChunked(payload)
                    if (writeRes.isFailure) {
                        val msg = writeRes.exceptionOrNull()?.message ?: "Erro ao enviar."
                        _uiState.update {
                            it.copy(queueState = QueueProgressState(isRunning = false, message = "Erro na fila de impressão."))
                        }
                        setStatus("Erro no envio: $msg", StatusLevel.ERROR)
                        return@launch
                    }

                    if (idx < total) {
                        delay(DELAY_FILA_MS)
                        val printerSt = sppManager.queryPrinterStatus(150L)
                        if (!printerSt.ok) {
                            _uiState.update {
                                it.copy(
                                    queueState = QueueProgressState(
                                        isRunning = false,
                                        currentIndex = idx,
                                        totalCount = total,
                                        message = "Pausado em $idx/$total: ${printerSt.statusText}"
                                    )
                                )
                            }
                            setStatus("Impressora alertou: ${printerSt.statusText}. Fila pausada.", StatusLevel.ERROR)
                            return@launch
                        }
                    }
                }

                _uiState.update {
                    it.copy(
                        queueState = QueueProgressState(
                            isRunning = false,
                            currentIndex = total,
                            totalCount = total,
                            message = "Concluído: $total/$total etiquetas enviadas."
                        )
                    )
                }
                setStatus(
                    "Fila finalizada com sucesso ($total etiqueta(s), intervalo ${DELAY_FILA_MS}ms)!",
                    StatusLevel.SUCCESS
                )
            } finally {
                _uiState.update {
                    if (it.queueState.isRunning) {
                        it.copy(queueState = it.queueState.copy(isRunning = false))
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun cancelPrintQueue() {
        val job = printQueueJob ?: return
        if (job.isActive) {
            val cur = _uiState.value.queueState
            job.cancel()
            _uiState.update {
                it.copy(
                    queueState = QueueProgressState(
                        isRunning = false,
                        currentIndex = cur.currentIndex,
                        totalCount = cur.totalCount,
                        message = "Fila cancelada em ${cur.currentIndex}/${cur.totalCount}."
                    )
                )
            }
            setStatus("Fila de impressão interrompida pelo usuário.", StatusLevel.WARNING)
        }
        printQueueJob = null
    }

    fun onImageSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isConvertingBitmap = true) }
            val decoded = BitmapTsplConverter.decodeUriSafely(getApplication(), uri)
            decoded.onSuccess { bmp ->
                _uiState.update { it.copy(sourceImageBitmap = bmp) }
                runBitmapConversion()
            }.onFailure { err ->
                _uiState.update { it.copy(isConvertingBitmap = false) }
                setStatus(err.message ?: "Falha ao carregar imagem.", StatusLevel.ERROR)
            }
        }
    }

    fun updateBitmapOptions(transform: (BitmapConversionOptions) -> BitmapConversionOptions) {
        val updated = transform(_uiState.value.bitmapOptions)
        _uiState.update { it.copy(bitmapOptions = updated) }
        if (_uiState.value.sourceImageBitmap != null) {
            runBitmapConversion()
        }
    }

    fun runBitmapConversion() {
        val src = _uiState.value.sourceImageBitmap ?: return
        val opts = _uiState.value.bitmapOptions
        bitmapConvertJob?.cancel()
        bitmapConvertJob = viewModelScope.launch {
            _uiState.update { it.copy(isConvertingBitmap = true) }
            val res = BitmapTsplConverter.convert(src, opts)
            _uiState.update {
                it.copy(
                    conversionResult = res,
                    isConvertingBitmap = false
                )
            }
        }
    }

    fun applyConvertedBitmapToLabel() {
        val res = _uiState.value.conversionResult ?: run {
            setStatus("Converta uma imagem primeiro.", StatusLevel.WARNING)
            return
        }
        val newBmp = MonochromeBitmap(
            bytes = res.packedBytes,
            widthBytes = res.widthBytes,
            heightDots = res.heightDots,
            isCustom = true
        )
        viewModelScope.launch {
            prefsRepo.saveCustomBitmapWithBackup(newBmp)
            updateTsplConfig {
                it.copy(
                    bmpW = res.widthBytes.toString(),
                    bmpH = res.heightDots.toString()
                )
            }
            setStatus(
                "Bitmap aplicado à etiqueta (${res.packedBytes.size} bytes · ${res.widthBytes * 8}×${res.heightDots} dots). Backup salvo.",
                StatusLevel.SUCCESS
            )
        }
    }

    fun restoreBackupBitmap() {
        viewModelScope.launch {
            prefsRepo.restoreBackupBitmap()
                .onSuccess {
                    setStatus("Backup anterior do logotipo restaurado!", StatusLevel.SUCCESS)
                }
                .onFailure { err ->
                    setStatus(err.message ?: "Nenhum backup encontrado.", StatusLevel.WARNING)
                }
        }
    }

    fun setStatus(message: String, level: StatusLevel) {
        _uiState.update {
            it.copy(statusMessage = message, statusLevel = level)
        }
    }

    override fun onCleared() {
        super.onCleared()
        printQueueJob?.cancel()
        bitmapConvertJob?.cancel()
        viewModelScope.launch {
            sppManager.disconnect()
        }
    }
}
