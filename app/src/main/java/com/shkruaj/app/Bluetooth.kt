package com.shkruaj.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Direkte Übertragung zwischen gekoppelten Handys (Beta). Es werden dieselben verschlüsselten
 * Pakete wie über das Internet gesendet. Antwort 1 heißt: Empfänger hat sie entschlüsselt.
 */
@SuppressLint("MissingPermission") // wird über hasPermission() geprüft
object Bluetooth {
    private val SERVICE_ID: UUID = UUID.fromString("7b0e4c2a-5d31-4f6a-9c8e-2a1f6b3d9e57")
    private const val MAX_BYTES = 2_000_000
    private val sending = Mutex()

    fun hasPermission(context: Context) = Build.VERSION.SDK_INT < 31 ||
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    fun adapter(context: Context): BluetoothAdapter? =
        context.getSystemService(BluetoothManager::class.java)?.adapter

    private fun ready(context: Context): BluetoothAdapter? =
        if (hasPermission(context)) adapter(context)?.takeIf { it.isEnabled } else null

    private fun close(socket: BluetoothSocket) {
        try { socket.close() } catch (e: Exception) { }
    }

    /** Gibt die Adresse des Handys zurück, das die Nachricht angenommen hat, sonst null. */
    suspend fun send(context: Context, payload: String, preferred: String?): String? = withContext(Dispatchers.IO) {
        sending.withLock {
            val bytes = payload.toByteArray(Charsets.UTF_8)
            val devices = try {
                ready(context)?.bondedDevices.orEmpty()
                    .filter {
                        it.address == preferred ||
                            it.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.PHONE
                    }
                    .sortedBy { it.address != preferred }
            } catch (e: SecurityException) {
                emptyList()
            }
            var accepted: String? = null
            for (device in devices) {
                var socket: BluetoothSocket? = null
                var watchdog: Job? = null
                try {
                    val s = device.createRfcommSocketToServiceRecord(SERVICE_ID)
                    socket = s
                    // Bricht hängende Verbindungen ab; große Pakete bekommen mehr Zeit
                    watchdog = launch { delay(10_000L + bytes.size / 20); close(s) }
                    s.connect()
                    val out = DataOutputStream(s.outputStream)
                    out.writeInt(bytes.size)
                    out.write(bytes)
                    out.flush()
                    if (s.inputStream.read() == 1) accepted = device.address
                } catch (e: Exception) {
                    // Nicht in Reichweite oder App dort nicht bereit
                } finally {
                    watchdog?.cancel()
                    socket?.let { close(it) }
                }
                if (accepted != null) break
            }
            accepted
        }
    }

    /** Wartet auf eingehende Verbindungen, bis die Coroutine beendet wird. */
    suspend fun listen(context: Context, onPacket: suspend (String) -> Boolean) = withContext(Dispatchers.IO) {
        while (isActive) {
            try {
                val server = ready(context)?.listenUsingRfcommWithServiceRecord("shkruajApp", SERVICE_ID)
                if (server != null) {
                    val closer = launch {
                        try { awaitCancellation() } finally {
                            try { server.close() } catch (e: Exception) { }
                        }
                    }
                    try {
                        while (isActive) {
                            val socket = server.accept()
                            launch { handle(socket, onPacket) }
                        }
                    } finally {
                        closer.cancel()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Bluetooth aus oder unterbrochen: später erneut versuchen
            }
            delay(5_000)
        }
    }

    private suspend fun handle(socket: BluetoothSocket, onPacket: suspend (String) -> Boolean) = coroutineScope {
        val watchdog = launch { delay(120_000); close(socket) }
        try {
            val input = DataInputStream(socket.inputStream)
            val size = input.readInt()
            if (size in 1..MAX_BYTES) {
                val bytes = ByteArray(size)
                input.readFully(bytes)
                val ok = withContext(Dispatchers.Main) { onPacket(String(bytes, Charsets.UTF_8)) }
                socket.outputStream.write(if (ok) 1 else 0)
                socket.outputStream.flush()
                // Warten, bis der Sender auflegt, damit die Antwort sicher ankommt
                input.read()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Verbindung abgebrochen
        } finally {
            watchdog.cancel()
            close(socket)
        }
    }
}
