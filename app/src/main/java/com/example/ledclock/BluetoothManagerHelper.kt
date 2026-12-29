package com.example.ledclock

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.UUID
import java.util.concurrent.Executors

class BluetoothManagerHelper(
    private val context: Context,
    private val onConnectionStatus: (Boolean, String) -> Unit,
    private val onLineReceived: (String) -> Unit
) {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var socket: BluetoothSocket? = null

    @Volatile
    private var running = false

    private fun getAdapter(): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice>? {
        val adapter = getAdapter() ?: return null
        if (!adapter.isEnabled) return null
        return try {
            adapter.bondedDevices?.toList()?.sortedBy { it.name ?: it.address } ?: emptyList()
        } catch (_: SecurityException) {
            null
        }
    }

    fun isConnected(): Boolean {
        return socket?.isConnected == true && running
    }

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        disconnect()
        executor.execute {
            try {
                val adapter = getAdapter()
                adapter?.cancelDiscovery()

                val tmpSocket = device.createRfcommSocketToServiceRecord(sppUuid)
                tmpSocket.connect()
                socket = tmpSocket
                running = true

                val name = device.name ?: device.address
                mainHandler.post { onConnectionStatus(true, "Подключено: $name") }

                readLoop(tmpSocket)
            } catch (_: SecurityException) {
                mainHandler.post { onConnectionStatus(false, "Нет разрешения Bluetooth") }
            } catch (e: IOException) {
                closeSocketQuietly()
                mainHandler.post { onConnectionStatus(false, "Ошибка подключения") }
            }
        }
    }

    private fun readLoop(activeSocket: BluetoothSocket) {
        try {
            val reader = BufferedReader(InputStreamReader(activeSocket.inputStream, Charsets.UTF_8))
            while (running) {
                val line = reader.readLine() ?: break
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) {
                    mainHandler.post { onLineReceived(trimmed) }
                }
            }
        } catch (_: IOException) {
            if (running) {
                mainHandler.post { onConnectionStatus(false, "Связь потеряна") }
            }
        } finally {
            running = false
            closeSocketQuietly()
        }
    }

    fun sendCommand(command: String) {
        val activeSocket = socket ?: return
        if (!activeSocket.isConnected) return
        Thread {
            try {
                val payload = (command.trim() + "\n").toByteArray(Charsets.UTF_8)
                activeSocket.outputStream.write(payload)
                activeSocket.outputStream.flush()
            } catch (_: IOException) {
                mainHandler.post { onConnectionStatus(false, "Ошибка отправки") }
            }
        }.start()
    }

    fun disconnect() {
        running = false
        closeSocketQuietly()
    }

    private fun closeSocketQuietly() {
        try {
            socket?.close()
        } catch (_: IOException) {
            // Игнорируем ошибку закрытия
        } finally {
            socket = null
        }
    }
}
