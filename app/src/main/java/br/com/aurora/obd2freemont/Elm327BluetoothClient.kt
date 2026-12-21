package br.com.aurora.obd2freemont

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/** Bluetooth Classic SPP transport for ELM327 adapters. All commands are serialized. */
internal class Elm327BluetoothClient {
    private val sppUuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    @Synchronized
    fun connect(device: BluetoothDevice) {
        disconnect()
        val candidate = device.createRfcommSocketToServiceRecord(sppUuid)
        try {
            candidate.connect()
            socket = candidate
            input = candidate.inputStream
            output = candidate.outputStream
        } catch (error: Exception) {
            runCatching { candidate.close() }
            throw error
        }
    }

    @Synchronized
    fun command(command: String): String {
        val out = output ?: throw IllegalStateException("Sem conexão Bluetooth com o ELM327")
        val ins = input ?: throw IllegalStateException("Canal de leitura OBD2 indisponível")
        while (ins.available() > 0) if (ins.read() < 0) break
        out.write((command.trim() + "\r").toByteArray(Charsets.US_ASCII))
        out.flush()
        val response = StringBuilder()
        val deadline = System.currentTimeMillis() + 8000
        var lastByteAt = System.currentTimeMillis()
        while (System.currentTimeMillis() < deadline) {
            if (ins.available() > 0) {
                val value = ins.read()
                if (value < 0) break
                if (value.toChar() == '>') break
                response.append(value.toChar())
                lastByteAt = System.currentTimeMillis()
                if (response.length > 4096) throw IllegalStateException("Resposta ELM327 excedeu o limite esperado")
            } else {
                if (response.isNotEmpty() && System.currentTimeMillis() - lastByteAt > 450) break
                Thread.sleep(20)
            }
        }
        if (response.isEmpty()) throw IllegalStateException("Sem resposta do ELM327 para $command")
        return response.toString().replace("\r", " ").replace("\n", " ").trim()
    }

    @Synchronized
    fun disconnect() {
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
    }

    val isConnected: Boolean
        @Synchronized get() = socket?.isConnected == true
}
