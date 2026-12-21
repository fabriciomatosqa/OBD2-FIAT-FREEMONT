package br.com.aurora.obd2freemont

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    private lateinit var status: TextView
    private lateinit var outputText: TextView
    private lateinit var deviceSpinner: Spinner
    private lateinit var connectButton: Button
    private lateinit var readButton: Button
    private lateinit var liveButton: Button
    private lateinit var clearButton: Button
    private lateinit var updateButton: Button
    private val devices = mutableListOf<BluetoothDevice>()
    private val codes = linkedMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 16, 28)
        window.navigationBarColor = Color.rgb(10, 16, 28)
        buildUi()
        requestBluetoothPermissionIfNeeded()
        loadPairedDevices()
        checkForUpdates(silent = true)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 24)
            setBackgroundColor(Color.rgb(10, 16, 28))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)

        content.addView(TextView(this).apply {
            text = "AURORA OBD2"
            textSize = 26f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        content.addView(TextView(this).apply {
            text = "FIAT FREEMONT • PRIMEIRA VERSÃO"
            textSize = 12f
            setTextColor(Color.rgb(105, 190, 255))
            setPadding(0, 4, 0, 22)
        })

        status = TextView(this).apply {
            text = "● Desconectado"
            textSize = 15f
            setTextColor(Color.rgb(255, 190, 90))
            setPadding(0, 8, 0, 16)
        }
        content.addView(status)
        content.addView(section("ADAPTADOR BLUETOOTH"))
        deviceSpinner = Spinner(this)
        content.addView(deviceSpinner)
        val refresh = makeButton("Atualizar dispositivos pareados")
        refresh.setOnClickListener { loadPairedDevices() }
        content.addView(refresh)
        connectButton = makeButton("Conectar ao OBD2")
        connectButton.setOnClickListener { connectSelected() }
        content.addView(connectButton)

        content.addView(section("DIAGNÓSTICO"))
        readButton = makeButton("Ler códigos de falha (DTC)")
        readButton.isEnabled = false
        readButton.setOnClickListener { readFaultCodes() }
        content.addView(readButton)
        liveButton = makeButton("Ler parâmetros do motor")
        liveButton.isEnabled = false
        liveButton.setOnClickListener { readLiveData() }
        content.addView(liveButton)
        clearButton = makeButton("Apagar códigos de falha")
        clearButton.isEnabled = false
        clearButton.setOnClickListener {
            android.app.AlertDialog.Builder(this)
                .setTitle("Apagar códigos?")
                .setMessage("O comando OBD de limpeza (04) pode apagar dados de diagnóstico e readiness. Só prossiga depois de salvar os códigos e corrigir a causa.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Apagar") { _, _ -> runCommand("04", "Solicitando limpeza de DTC...") }
                .show()
        }
        content.addView(clearButton)

        content.addView(section("ATUALIZAÇÃO DO APLICATIVO"))
        content.addView(TextView(this).apply {
            text = "Versão instalada: ${BuildConfig.VERSION_NAME}. O Aurora consulta as versões publicadas no GitHub."
            textSize = 13f
            setTextColor(Color.rgb(190, 205, 225))
            setPadding(0, 0, 0, 8)
        })
        updateButton = makeButton("Verificar atualizações")
        updateButton.setOnClickListener { checkForUpdates(silent = false) }
        content.addView(updateButton)

        content.addView(section("RESULTADOS"))
        outputText = TextView(this).apply {
            text = "Conecte um adaptador OBD2 Bluetooth pareado para começar.\n\nEsta versão inicial lê o módulo de motor via OBD-II genérico. Não representa diagnóstico completo de ABS, câmbio ou carroceria."
            textSize = 14f
            setTextColor(Color.rgb(220, 228, 240))
            setPadding(14, 16, 14, 16)
            setBackgroundColor(Color.rgb(22, 31, 48))
        }
        content.addView(outputText)
        content.addView(TextView(this).apply {
            text = "\nSegurança: use com o veículo parado. Não opere o celular dirigindo. Os resultados são informativos e precisam de confirmação técnica."
            textSize = 12f
            setTextColor(Color.rgb(155, 170, 190))
        })

        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }


    private fun checkForUpdates(silent: Boolean) {
        updateButton.isEnabled = false
        if (!silent) append("Consultando atualizações no GitHub...")
        executor.execute {
            try {
                val connection = (URL("https://api.github.com/repos/fabriciomatosqa/OBD2-FIAT-FREEMONT/releases/latest").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 15000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Aurora-OBD2-Android")
                }
                val json = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val release = JSONObject(json)
                val tag = release.optString("tag_name").removePrefix("v")
                val assets = release.optJSONArray("assets")
                var apkUrl: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        if (asset.optString("name") == "app-release.apk") apkUrl = asset.optString("browser_download_url")
                    }
                }
                val latest = tag.split(".").mapNotNull { it.toIntOrNull() }
                val current = BuildConfig.VERSION_NAME.split(".").mapNotNull { it.toIntOrNull() }
                val newer = compareVersions(latest, current) > 0
                runOnUiThread {
                    updateButton.isEnabled = true
                    if (newer && !apkUrl.isNullOrBlank()) {
                        android.app.AlertDialog.Builder(this)
                            .setTitle("Atualização disponível")
                            .setMessage("Aurora OBD2 $tag está disponível. Versão instalada: ${BuildConfig.VERSION_NAME}. Deseja baixar e instalar?")
                            .setNegativeButton("Depois", null)
                            .setPositiveButton("Atualizar") { _, _ -> downloadAndInstall(apkUrl!!, tag) }
                            .show()
                    } else if (!silent) {
                        append(if (newer) "Versão $tag encontrada, mas o APK não está anexado à Release." else "Você já está usando a versão mais recente (${BuildConfig.VERSION_NAME}).")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    updateButton.isEnabled = true
                    if (!silent) append("Não foi possível verificar atualizações: ${e.message ?: "falha de conexão"}")
                }
            }
        }
    }

    private fun compareVersions(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until maxOf(a.size, b.size)) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    private fun downloadAndInstall(apkUrl: String, version: String) {
        updateButton.isEnabled = false
        append("Baixando Aurora OBD2 $version...")
        executor.execute {
            try {
                val connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                }
                val apkFile = File(getExternalFilesDir(null), "aurora-obd2-$version.apk")
                connection.inputStream.use { input ->
                    apkFile.outputStream().use { output -> input.copyTo(output) }
                }
                connection.disconnect()
                runOnUiThread {
                    updateButton.isEnabled = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
                        android.app.AlertDialog.Builder(this)
                            .setTitle("Permitir instalação")
                            .setMessage("O Android precisa permitir que o Aurora instale atualizações baixadas por ele. Ative a permissão na próxima tela e depois toque novamente em Verificar atualizações.")
                            .setPositiveButton("Abrir configuração") { _, _ ->
                                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                            }
                            .setNegativeButton("Cancelar", null)
                            .show()
                        return@runOnUiThread
                    }
                    try {
                        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apkFile)
                        val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                            data = uri
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(installIntent)
                    } catch (e: Exception) {
                        append("APK baixado, mas não foi possível abrir o instalador: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    updateButton.isEnabled = true
                    append("Falha ao baixar atualização: ${e.message ?: "erro de download"}")
                }
            }
        }
    }

    private fun section(label: String) = TextView(this).apply {
        text = label
        textSize = 12f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(Color.rgb(105, 190, 255))
        setPadding(0, 22, 0, 8)
    }

    private fun makeButton(label: String) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(34, 94, 150))
        val p = LinearLayout.LayoutParams(-1, -2)
        p.setMargins(0, 5, 0, 5)
        layoutParams = p
    }

    private fun requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN), 701)
        }
    }

    @Suppress("MissingPermission")
    private fun loadPairedDevices() {
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
            if (adapter == null) {
                showStatus("Bluetooth não disponível neste aparelho", false)
                return
            }
            if (!adapter.isEnabled) {
                showStatus("Ative o Bluetooth do Android", false)
                return
            }
            devices.clear()
            devices.addAll(adapter.bondedDevices.sortedBy { it.name ?: it.address })
            val labels = devices.map { "${it.name ?: "Dispositivo OBD"}  •  ${it.address}" }
            deviceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels.ifEmpty { listOf("Nenhum dispositivo pareado") })
            if (devices.isEmpty()) append("Nenhum adaptador pareado. Pareie o ELM327 nas configurações Bluetooth do Android (PIN comum: 1234 ou 0000).")
        } catch (e: SecurityException) {
            showStatus("Permissão Bluetooth necessária", false)
        }
    }

    @Suppress("MissingPermission")
    private fun connectSelected() {
        if (devices.isEmpty()) {
            append("Pareie primeiro o adaptador OBD2 nas configurações Bluetooth.")
            return
        }
        val device = devices.getOrNull(deviceSpinner.selectedItemPosition) ?: return
        connectButton.isEnabled = false
        showStatus("Conectando a ${device.name ?: device.address}...", false)
        executor.execute {
            try {
                socket?.close()
                val s = device.createRfcommSocketToServiceRecord(sppUuid)
                s.connect()
                socket = s
                input = s.inputStream
                output = s.outputStream
                val init = listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")
                init.forEach { command(it) }
                runOnUiThread {
                    showStatus("Conectado • ${device.name ?: "OBD2"}", true)
                    connectButton.text = "Desconectar"
                    connectButton.isEnabled = true
                    connectButton.setOnClickListener { disconnect() }
                    readButton.isEnabled = true
                    liveButton.isEnabled = true
                    clearButton.isEnabled = true
                    append("Conexão estabelecida. Interface inicializada com protocolo automático. Se não houver resposta, confira ignição ligada e compatibilidade do adaptador.")
                }
            } catch (e: Exception) {
                closeConnection()
                runOnUiThread {
                    showStatus("Falha na conexão: ${e.message ?: "verifique adaptador"}", false)
                    connectButton.isEnabled = true
                }
            }
        }
    }

    private fun disconnect() {
        executor.execute {
            closeConnection()
            runOnUiThread {
                showStatus("Desconectado", false)
                connectButton.text = "Conectar ao OBD2"
                connectButton.isEnabled = true
                connectButton.setOnClickListener { connectSelected() }
                readButton.isEnabled = false
                liveButton.isEnabled = false
                clearButton.isEnabled = false
            }
        }
    }

    private fun closeConnection() {
        try { socket?.close() } catch (_: Exception) {}
        socket = null
        input = null
        output = null
    }

    private fun command(cmd: String): String {
        val out = output ?: throw IllegalStateException("Sem conexão OBD2")
        val ins = input ?: throw IllegalStateException("Sem conexão OBD2")
        out.write((cmd + "\r").toByteArray(Charsets.US_ASCII))
        out.flush()
        val response = StringBuilder()
        val deadline = System.currentTimeMillis() + 3500
        while (System.currentTimeMillis() < deadline) {
            if (ins.available() > 0) {
                val b = ins.read()
                if (b < 0) break
                if (b.toChar() == '>') break
                response.append(b.toChar())
            } else {
                Thread.sleep(25)
            }
        }
        return response.toString().replace("\r", " ").replace("\n", " ").trim()
    }

    private fun runCommand(cmd: String, label: String) {
        executor.execute {
            try {
                val result = command(cmd)
                runOnUiThread { append("$label\n$result") }
            } catch (e: Exception) {
                runOnUiThread { append("Erro: ${e.message}") }
            }
        }
    }

    private fun readFaultCodes() {
        executor.execute {
            try {
                val response = command("03")
                val found = decodeDtc(response)
                runOnUiThread {
                    if (found.isEmpty()) append("Leitura de DTC concluída. Nenhum código confirmado foi decodificado. Resposta bruta: $response")
                    else append("CÓDIGOS ENCONTRADOS:\n" + found.joinToString("\n") + "\n\nSalve os códigos antes de qualquer limpeza.")
                }
            } catch (e: Exception) {
                runOnUiThread { append("Falha ao ler DTC: ${e.message}") }
            }
        }
    }

    private fun decodeDtc(raw: String): List<String> {
        val hex = raw.uppercase().replace(Regex("[^0-9A-F]"), "")
        val marker = hex.indexOf("43")
        if (marker < 0 || marker + 2 >= hex.length) return emptyList()
        val bytes = hex.substring(marker + 2).chunked(2).filter { it.length == 2 }
        val result = mutableListOf<String>()
        val prefixes = listOf("P", "C", "B", "U")
        for (pair in bytes) {
            val value = pair.toIntOrNull(16) ?: continue
            if (value == 0) continue
            val first = value shr 6
            val second = value shr 4 and 0x3
            val third = value and 0xF
            val b = bytes.getOrNull(bytes.indexOf(pair) + 1)?.toIntOrNull(16) ?: continue
            result.add("${prefixes[first]}${second}${third.toString(16).uppercase()}${(b shr 4).toString(16).uppercase()}${(b and 0xF).toString(16).uppercase()}")
        }
        return result.distinct()
    }

    private fun readLiveData() {
        executor.execute {
            try {
                val rpm = command("010C")
                val coolant = command("0105")
                val speed = command("010D")
                val voltage = command("ATRV")
                val report = buildString {
                    append("DADOS DO MOTOR\n")
                    append("RPM: ${decodeRpm(rpm)}\n")
                    append("Temperatura do líquido: ${decodeCoolant(coolant)}\n")
                    append("Velocidade: ${decodeSpeed(speed)}\n")
                    append("Tensão informada pelo adaptador: $voltage\n\n")
                    append("Respostas brutas:\n010C $rpm\n0105 $coolant\n010D $speed")
                }
                runOnUiThread { append(report) }
            } catch (e: Exception) {
                runOnUiThread { append("Falha na leitura de parâmetros: ${e.message}") }
            }
        }
    }

    private fun payload(raw: String, marker: String, count: Int): List<Int>? {
        val hex = raw.uppercase().replace(Regex("[^0-9A-F]"), "")
        val i = hex.indexOf(marker)
        if (i < 0 || hex.length < i + marker.length + count * 2) return null
        return (0 until count).mapNotNull { hex.substring(i + marker.length + it * 2, i + marker.length + it * 2 + 2).toIntOrNull(16) }
    }

    private fun decodeRpm(raw: String): String {
        val b = payload(raw, "410C", 2) ?: return "sem resposta"
        return "%.0f rpm".format((b[0] * 256 + b[1]) / 4.0)
    }
    private fun decodeCoolant(raw: String): String {
        val b = payload(raw, "4105", 1) ?: return "sem resposta"
        return "${b[0] - 40} °C"
    }
    private fun decodeSpeed(raw: String): String {
        val b = payload(raw, "410D", 1) ?: return "sem resposta"
        return "${b[0]} km/h"
    }

    private fun showStatus(message: String, connected: Boolean) {
        status.text = (if (connected) "● " else "● ") + message
        status.setTextColor(if (connected) Color.rgb(100, 220, 150) else Color.rgb(255, 190, 90))
    }

    private fun append(message: String) {
        outputText.text = message + "\n\n────────────────────\n" + outputText.text
    }

    override fun onDestroy() {
        closeConnection()
        executor.shutdownNow()
        super.onDestroy()
    }
}
