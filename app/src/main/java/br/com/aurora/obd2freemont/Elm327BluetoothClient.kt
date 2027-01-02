package br.com.aurora.obd2freemont

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.InputStream
import java.io.OutputStream
import java.io.IOException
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
        var candidate: BluetoothSocket? = null
        try {
            // Alguns adaptadores ELM327 clonados aceitam somente SPP sem pareamento seguro.
            candidate = try {
                device.createRfcommSocketToServiceRecord(sppUuid)
            } catch (_: Exception) {
                device.createInsecureRfcommSocketToServiceRecord(sppUuid)
            }
            try {
                candidate.connect()
            } catch (secureError: IOException) {
                runCatching { candidate?.close() }
                candidate = device.createInsecureRfcommSocketToServiceRecord(sppUuid)
                candidate.connect()
            }
            val connectedSocket = candidate ?: throw IllegalStateException("Socket Bluetooth não criado")
            socket = connectedSocket
            input = connectedSocket.inputStream
            output = connectedSocket.outputStream
        } catch (error: Exception) {
            runCatching { candidate?.close() }
            disconnect()
            throw error
        }
    }

    @Synchronized
    fun command(command: String): String {
        val out = output ?: throw IllegalStateException("Sem conexão Bluetooth com o ELM327")
        val ins = input ?: throw IllegalStateException("Canal de leitura OBD2 indisponível")
        if (socket?.isConnected != true) throw IllegalStateException("Conexão Bluetooth com o ELM327 foi encerrada")

        // Descarta somente bytes antigos já disponíveis antes de enviar o novo comando.
        var discarded = 0
        while (ins.available() > 0 && discarded < 4096) {
            if (ins.read() < 0) break
            discarded++
        }

        out.write((command.trim().replace(" ", "") + "\r").toByteArray(Charsets.US_ASCII))
        out.flush()

        val response = StringBuilder()
        val deadline = System.currentTimeMillis() + 8000
        var lastByteAt = 0L
        while (System.currentTimeMillis() < deadline) {
            val available = ins.available()
            if (available > 0) {
                repeat(minOf(available, 4096 - response.length)) {
                    val value = ins.read()
                    if (value < 0) return@repeat
                    if (value.toChar() == '>') {
                        return response.toString().replace("\r", " ").replace("\n", " ").trim()
                    }
                    response.append(value.toChar())
                    lastByteAt = System.currentTimeMillis()
                }
                if (response.length >= 4096) {
                    throw IllegalStateException("Resposta ELM327 excedeu o limite esperado")
                }
            } else {
                // Aguarda fragmentos mais lentos; sem prompt, encerra após silêncio estável.
                if (lastByteAt > 0 && System.currentTimeMillis() - lastByteAt > 1000) break
                Thread.sleep(15)
            }
        }
        if (response.isEmpty()) throw IllegalStateException("Sem resposta do ELM327 para $command (tempo esgotado)")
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
