package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

data class PairedBluetoothDevice(
    val address: String,
    val systemName: String
)

sealed class BluetoothConnectionState {
    data object Disconnected : BluetoothConnectionState()
    data class Connecting(val address: String, val name: String) : BluetoothConnectionState()
    data class Connected(val address: String, val name: String) : BluetoothConnectionState()
}

data class PrinterStatusResult(
    val ok: Boolean,
    val statusText: String
)

class BluetoothSppManager(private val context: Context) {

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)

    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val ioMutex = Mutex()
    private var socket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var inputStream: InputStream? = null

    private val _connectionState =
        MutableStateFlow<BluetoothConnectionState>(BluetoothConnectionState.Disconnected)
    val connectionState: StateFlow<BluetoothConnectionState> = _connectionState.asStateFlow()

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): Result<List<PairedBluetoothDevice>> {
        val adapter = bluetoothAdapter
            ?: return Result.failure(IllegalStateException("Este dispositivo não possui Bluetooth."))
        if (!hasConnectPermission()) {
            return Result.failure(SecurityException("Permissão Bluetooth não concedida."))
        }
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth está desligado. Ligue o Bluetooth no Android."))
        }
        return try {
            val bonded = adapter.bondedDevices.orEmpty()
                .map { dev: BluetoothDevice ->
                    PairedBluetoothDevice(
                        address = dev.address,
                        systemName = dev.name?.takeIf { it.isNotBlank() } ?: dev.address
                    )
                }
                .sortedWith(
                    compareByDescending<PairedBluetoothDevice> {
                        it.systemName.contains("goldensky", ignoreCase = true) ||
                            it.systemName.contains("mtp", ignoreCase = true) ||
                            it.systemName.contains("printer", ignoreCase = true)
                    }.thenBy { it.systemName.lowercase() }
                )
            Result.success(bonded)
        } catch (e: SecurityException) {
            Result.failure(e)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String, displayName: String): Result<Unit> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val adapter = bluetoothAdapter
                ?: return@withContext Result.failure(IllegalStateException("Bluetooth indisponível."))
            if (!hasConnectPermission()) {
                return@withContext Result.failure(SecurityException("Permissão Bluetooth não concedida."))
            }
            if (!adapter.isEnabled) {
                return@withContext Result.failure(IllegalStateException("Ligue o Bluetooth do dispositivo."))
            }

            closeInternal()
            _connectionState.value = BluetoothConnectionState.Connecting(address, displayName)

            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    runCatching { adapter.cancelDiscovery() }
                }

                val device = adapter.getRemoteDevice(address)
                val btSocket = try {
                    val primary = device.createRfcommSocketToServiceRecord(SPP_UUID)
                    primary.connect()
                    primary
                } catch (primaryErr: IOException) {
                    val fallback = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
                    fallback.connect()
                    fallback
                }

                socket = btSocket
                outputStream = btSocket.outputStream
                inputStream = btSocket.inputStream
                _connectionState.value = BluetoothConnectionState.Connected(address, displayName)
                Result.success(Unit)
            } catch (e: Exception) {
                closeInternal()
                _connectionState.value = BluetoothConnectionState.Disconnected
                Result.failure(
                    IllegalStateException(
                        "Falha ao conectar em $displayName: ${e.message ?: "verifique se a impressora está ligada."}",
                        e
                    )
                )
            }
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            closeInternal()
            _connectionState.value = BluetoothConnectionState.Disconnected
        }
    }

    suspend fun writeChunked(
        payload: ByteArray,
        chunkSize: Int = 256,
        delayMs: Long = 10L
    ): Result<Unit> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val out = outputStream
            val activeSocket = socket
            if (out == null || activeSocket == null || !activeSocket.isConnected) {
                _connectionState.value = BluetoothConnectionState.Disconnected
                return@withContext Result.failure(IllegalStateException("Impressora não conectada."))
            }

            try {
                var offset = 0
                while (offset < payload.size) {
                    val len = minOf(chunkSize, payload.size - offset)
                    out.write(payload, offset, len)
                    out.flush()
                    offset += len
                    if (offset < payload.size && delayMs > 0) {
                        delay(delayMs)
                    }
                }
                Result.success(Unit)
            } catch (e: IOException) {
                closeInternal()
                _connectionState.value = BluetoothConnectionState.Disconnected
                Result.failure(
                    IllegalStateException("Conexão perdida durante o envio: ${e.message}", e)
                )
            }
        }
    }

    suspend fun queryPrinterStatus(timeoutMs: Long = 150L): PrinterStatusResult =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val out = outputStream
                val inp = inputStream
                val activeSocket = socket
                if (out == null || inp == null || activeSocket == null || !activeSocket.isConnected) {
                    return@withContext PrinterStatusResult(false, "impressora desconectada")
                }

                try {
                    out.write("!\r\n".toByteArray(Charsets.US_ASCII))
                    out.flush()

                    val start = System.currentTimeMillis()
                    val buffer = ByteArray(128)
                    val textAccum = StringBuilder()

                    while (System.currentTimeMillis() - start < timeoutMs) {
                        val avail = inp.available()
                        if (avail > 0) {
                            val read = inp.read(buffer, 0, minOf(avail, buffer.size))
                            if (read > 0) {
                                for (i in 0 until read) {
                                    val b = buffer[i].toInt() and 0xFF
                                    if (b == 0x04 || b == 0x02) {
                                        return@withContext PrinterStatusResult(
                                            ok = false,
                                            statusText = "falta de papel/tampa aberta (0x%02X)".format(b)
                                        )
                                    }
                                }
                                textAccum.append(String(buffer, 0, read, Charsets.US_ASCII))
                                val text = textAccum.toString()
                                if (Regex("out of paper|paper empty|head open|jam|error", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                                    return@withContext PrinterStatusResult(false, text.trim())
                                }
                                val lastByte = buffer[read - 1].toInt() and 0xFF
                                if (lastByte == 0x00 || lastByte == 0x01 || lastByte == 0x10) {
                                    return@withContext PrinterStatusResult(true, "pronta")
                                }
                            }
                        } else {
                            delay(15L)
                        }
                    }
                    PrinterStatusResult(true, "ok (sem erro)")
                } catch (_: Exception) {
                    PrinterStatusResult(true, "ok")
                }
            }
        }

    private fun closeInternal() {
        runCatching { outputStream?.close() }
        runCatching { inputStream?.close() }
        runCatching { socket?.close() }
        outputStream = null
        inputStream = null
        socket = null
    }
}
