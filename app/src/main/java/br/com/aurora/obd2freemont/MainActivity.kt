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
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.*
import java.util.concurrent.Executors
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val liveReadInProgress = AtomicBoolean(false)
    private var monitoringActive = false
    private val monitorTask = object : Runnable {
        override fun run() {
            if (!monitoringActive) return
            readLiveData(logResult = false)
            mainHandler.postDelayed(this, 2500)
        }
    }
    private var pendingInstallFile: File? = null
    private val obdClient = Elm327BluetoothClient()
    private lateinit var status: TextView
    private lateinit var logEntries: LinearLayout
    private lateinit var logScroll: ScrollView
    private lateinit var deviceSpinner: Spinner
    private lateinit var connectButton: Button
    private lateinit var compatibilityText: TextView
    private lateinit var readButton: Button
    private lateinit var liveButton: Button
    private lateinit var clearButton: Button
    private lateinit var faultResult: TextView
    private lateinit var faultStatus: TextView
    private lateinit var updateButton: Button
    private val devices = mutableListOf<BluetoothDevice>()
    private val metricViews = mutableMapOf<String, TextView>()
    private val telemetryCharts = mutableMapOf<String, AuroraTelemetryChartView>()
    @Volatile private var supportedPids: Set<Int> = emptySet()
    @Volatile private var activeElmProtocolNumber: String? = null
    @Volatile private var lastEcuIdentity: Elm327Protocol.EcuIdentity? = null
    private var lastSavedDiagnostic: File? = null
    private val codes = linkedMapOf<String, String>()
    private lateinit var brandSpinner: Spinner
    private lateinit var yearSpinner: Spinner
    private lateinit var modelSpinner: Spinner
    private lateinit var engineSpinner: Spinner
    private lateinit var vehicleSpecText: TextView
    private lateinit var vehicleNameText: TextView
    private var selectedVehicle: VehicleProfile? = null
    private var selectedVehicleYear: Int? = null
    private var demoCodes = mutableListOf("P0301" to "Falha de combustão detectada no cilindro 1", "P0118" to "Sinal alto no circuito do sensor de temperatura do motor")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.rgb(10, 16, 28)
        window.navigationBarColor = Color.rgb(10, 16, 28)
        buildUi()
        loadVehiclePhoto()
        if (BuildConfig.DEMO_MODE) {
            showStatus("MODO DEMONSTRAÇÃO • dados simulados", true)
            append("Modo demonstração ativo. Nenhum comando será enviado ao veículo ou adaptador.")
            checkForUpdates(silent = true)
        } else {
            if (hasBluetoothPermissions()) loadPairedDevices() else requestBluetoothPermissionIfNeeded()
            checkForUpdates(silent = true)
        }
    }

    private lateinit var navigationRoot: LinearLayout
    private lateinit var homeContent: LinearLayout
    private val pages = mutableMapOf<String, LinearLayout>()
    private var currentPage: String? = null

    private fun showHomePage(key: String?) {
        navigationRoot.removeAllViews()
        currentPage = key
        if (key == null) {
            navigationRoot.addView(homeContent, LinearLayout.LayoutParams(-1, -1))
            return
        }
        val page = pages[key] ?: run { showHomePage(null); return }
        val back = makeButton("‹   Voltar ao início", false).apply {
            setOnClickListener { showHomePage(null) }
        }
        navigationRoot.addView(back, LinearLayout.LayoutParams(-1, -2))
        (page.parent as? android.view.ViewGroup)?.removeView(page)
        val scroll = ScrollView(this).apply { addView(page) }
        navigationRoot.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    @Deprecated("Legacy back navigation")
    override fun onBackPressed() {
        if (currentPage != null) showHomePage(null) else super.onBackPressed()
    }

    private fun buildUi() {
        val bg = Color.rgb(7, 11, 24)
        val surface = Color.rgb(17, 25, 44)
        val cyan = Color.rgb(72, 220, 255)
        val muted = Color.rgb(145, 163, 190)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(7))
        }
        scroll.addView(content)
        val pageStarts = linkedMapOf<String, Int>()
        val shortcutTargets = mutableMapOf<String, View>()
        fun jumpToShortcut(key: String) {
            showHomePage(key)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        val logoMark = AuroraBrandMarkView(this)
        logoMark.contentDescription = "Símbolo oficial Aurora"
        header.addView(logoMark, LinearLayout.LayoutParams(dp(48), dp(48)))
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
        brand.addView(TextView(this).apply {
            text = "Aurora OBD2"; textSize = 21f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        brand.addView(TextView(this).apply { text = "DIAGNÓSTICO AUTOMOTIVO AVANÇADO"; textSize = 8f; letterSpacing = .10f; setTextColor(cyan) })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val settings = TextView(this).apply {
            text = "⚙"; textSize = 23f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(Color.rgb(8, 20, 45), 24, Color.rgb(0, 153, 255), 1)
            setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity)
                    .setTitle("Configurações Aurora")
                    .setMessage("Versão: ${BuildConfig.VERSION_NAME}\nEdição: ${if (BuildConfig.DEMO_MODE) "Demonstração" else "Diagnóstico real"}\n\nO adaptador ELM327 é gerenciado pela seção de conexão.")
                    .setNegativeButton("Fechar", null)
                    .setPositiveButton("Atualizações") { _, _ -> showHomePage("updates") }.show()
            }
        }
        header.addView(settings, LinearLayout.LayoutParams(dp(42), dp(48)))
        val info = TextView(this).apply {
            text = "ⓘ"; textSize = 23f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(Color.rgb(8, 20, 45), 24, Color.rgb(0, 153, 255), 1)
            setOnClickListener { showAuroraHelp() }
        }
        header.addView(info, LinearLayout.LayoutParams(dp(42), dp(48)))
        content.addView(header)
        val headerLine = View(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, cyan, Color.rgb(30, 105, 255), Color.TRANSPARENT)
            )
        }
        content.addView(headerLine, LinearLayout.LayoutParams(-1, dp(2)))

        val hero = FrameLayout(this).apply {
            background = rounded(Color.rgb(5, 15, 34), 20, Color.rgb(0, 153, 255), 1)
            clipToOutline = true
        }
        val vehiclePhoto = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            imageAlpha = 224
            colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply {
                setSaturation(0.52f)
                postConcat(android.graphics.ColorMatrix().apply { setScale(0.78f, 0.90f, 1.10f, 1f) })
            })
            contentDescription = "Fiat Freemont"
            setImageResource(R.drawable.hero_freemont)
        }
        hero.addView(vehiclePhoto, FrameLayout.LayoutParams(-1, -1))
        val heroShade = View(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.argb(32, 3, 10, 25), Color.argb(20, 4, 16, 37), Color.argb(188, 4, 12, 27))
            )
        }
        hero.addView(heroShade, FrameLayout.LayoutParams(-1, -1))
        val heroContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            setPadding(dp(12), dp(6), dp(12), dp(9))
        }
        heroContent.addView(TextView(this).apply {
            text = "AURORA  •  OBD2"
            textSize = 14f; gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE)
            setShadowLayer(dp(5).toFloat(), 0f, dp(1).toFloat(), Color.BLACK)
        })
        hero.addView(heroContent, FrameLayout.LayoutParams(-1, -1))
        content.addView(hero, LinearLayout.LayoutParams(-1, 0, 1.22f).apply {
            topMargin = dp(7); bottomMargin = dp(5)
        })

        content.addView(section("CENTRAL DE COMANDO", cyan).apply {
            setPadding(0, dp(7), 0, dp(3))
        })
        fun homeTile(key: String, title: String, action: () -> Unit): LinearLayout {
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(2), dp(3), dp(2))
                background = android.util.TypedValue().let { out ->
                    theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, out, true)
                    getDrawable(out.resourceId)
                }
                isClickable = true
                isFocusable = true
                contentDescription = "$title. Atalho"
            }
            val iconBubble = FrameLayout(this).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(Color.rgb(7, 27, 61))
                    setStroke(dp(1), Color.rgb(0, 157, 255))
                }
                elevation = dp(5).toFloat()
                addView(AuroraShortcutIcon(this@MainActivity, key), FrameLayout.LayoutParams(-1, -1))
            }
            tile.addView(iconBubble, LinearLayout.LayoutParams(dp(54), dp(54)))
            tile.addView(TextView(this).apply {
                text = title; textSize = 12f; gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                setTextColor(Color.WHITE)
                maxLines = 2
                setPadding(dp(2), dp(4), dp(2), 0)
            })
            tile.setOnClickListener {
                tile.animate().cancel()
                tile.animate().scaleX(.93f).scaleY(.93f).alpha(.78f)
                    .setDuration(85).setInterpolator(android.view.animation.DecelerateInterpolator())
                    .withEndAction {
                        tile.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(145)
                            .setInterpolator(android.view.animation.OvershootInterpolator(1.2f)).start()
                        action()
                    }.start()
            }
            return tile
        }
        fun homeRow(left: View, right: View) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            row.addView(left, LinearLayout.LayoutParams(0, -1, 1f))
            row.addView(right, LinearLayout.LayoutParams(0, -1, 1f))
            content.addView(row, LinearLayout.LayoutParams(-1, 0, 0.64f).apply {
                bottomMargin = dp(2)
            })
        }
        homeRow(
            homeTile("faults", "Ler Falhas") { jumpToShortcut("faults") },
            homeTile("clear", "Apagar Falhas") { jumpToShortcut("faults") }
        )
        homeRow(
            homeTile("live", "Dados em Tempo Real") { jumpToShortcut("live") },
            homeTile("vehicle", "Informações do Veículo") { jumpToShortcut("vehicle") }
        )
        homeRow(
            homeTile("history", "Histórico") { showDiagnosticHistory() },
            homeTile("connection", "Conexão OBD2") { jumpToShortcut("connection") }
        )

        homeRow(
            homeTile("fca", "Diagnóstico FCA") { showFcaDiagnosticCenter() },
            homeTile("maintenance", "Central de manutenção") { showMaintenanceCenter() }
        )

        pageStarts["vehicle"] = content.childCount
        content.addView(section("SELECIONE SEU VEÍCULO", cyan).apply { setPadding(0, dp(23), 0, dp(10)) })
        val selector = card(surface)
        fun selectorLabel(value: String) {
            selector.addView(TextView(this).apply {
                text = value.uppercase(); textSize = 9f; letterSpacing = .12f
                typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(cyan)
                setPadding(0, dp(8), 0, dp(3))
            })
        }
        fun selectorSpinner(): Spinner = Spinner(this).apply {
            background = rounded(Color.rgb(10, 17, 33), 12, Color.rgb(47, 65, 94), 1)
        }
        selectorLabel("Marca")
        brandSpinner = selectorSpinner()
        selector.addView(brandSpinner, LinearLayout.LayoutParams(-1, dp(48)))
        selectorLabel("Modelo")
        modelSpinner = selectorSpinner()
        selector.addView(modelSpinner, LinearLayout.LayoutParams(-1, dp(48)))
        selectorLabel("Ano-modelo")
        yearSpinner = selectorSpinner()
        selector.addView(yearSpinner, LinearLayout.LayoutParams(-1, dp(48)))
        selectorLabel("Motorização / versão")
        engineSpinner = selectorSpinner()
        selector.addView(engineSpinner, LinearLayout.LayoutParams(-1, dp(48)))
        vehicleSpecText = TextView(this).apply {
            textSize = 11f; setTextColor(Color.rgb(190, 207, 229))
            setPadding(0, dp(12), 0, dp(2)); setLineSpacing(dp(2).toFloat(), 1f)
        }
        selector.addView(vehicleSpecText)
        content.addView(selector)
        shortcutTargets["vehicle"] = selector

        content.addView(section("FICHA DO VEÍCULO SELECIONADO", cyan).apply { setPadding(0, dp(20), 0, dp(10)) })
        val vehicleInfo = card(surface)
        vehicleNameText = TextView(this).apply {
            textSize = 12f; letterSpacing = .10f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(cyan); setPadding(0, 0, 0, dp(8))
        }
        vehicleInfo.addView(vehicleNameText)
        vehicleInfo.addView(TextView(this).apply {
            text = "A seleção filtra a aplicação do catálogo. A compatibilidade de cada DTC depende do módulo, motor, ano e calibração; confirme pelo VIN."
            textSize = 11f; setTextColor(Color.rgb(194, 207, 226))
        })
        content.addView(vehicleInfo)

        content.addView(section("ARQUITETURA ELETRÔNICA • FREEMONT", cyan).apply {
            setPadding(0, dp(20), 0, dp(8))
        })
        val architecture = card(surface)
        architecture.addView(TextView(this).apply {
            text = "A Freemont/Journey utiliza vários módulos eletrônicos independentes. A lista abaixo é a cobertura de referência documentada para Freemont 2012; não significa que o ELM327 Bluetooth comum consiga acessar todos eles."
            textSize = 12f; setTextColor(Color.rgb(194, 207, 226)); setPadding(0, 0, 0, dp(10))
        })
        architecture.addView(TextView(this).apply {
            text = "REDE DE DIAGNÓSTICO"
            textSize = 10f; letterSpacing = .12f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(cyan); setPadding(0, dp(4), 0, dp(4))
        })
        architecture.addView(TextView(this).apply {
            text = "CAN-C / HS-CAN: pinos 6 e 14 do conector OBD.\nCAN-IHS / MS-CAN: pinos 3 e 11.\nAcesso à segunda rede exige interface compatível ou adaptador de cruzamento; o ELM327 padrão ligado apenas aos pinos 6/14 não faz uma varredura completa."
            textSize = 11f; setTextColor(Color.WHITE); setLineSpacing(dp(2).toFloat(), 1f)
        })
        architecture.addView(TextView(this).apply {
            text = "MÓDULOS IDENTIFICADOS NA DOCUMENTAÇÃO"
            textSize = 10f; letterSpacing = .12f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(cyan); setPadding(0, dp(12), 0, dp(4))
        })
        FreemontKnowledge.modules2012.forEach { module ->
            architecture.addView(TextView(this).apply {
                text = "•  ${module.code} — ${module.name}\n   ${module.description}"
                textSize = 11f; setTextColor(Color.rgb(213, 225, 241))
                setPadding(dp(2), dp(4), 0, dp(4)); setLineSpacing(dp(1).toFloat(), 1f)
            })
        }
        architecture.addView(TextView(this).apply {
            text = "LIMITE DESTA VERSÃO: leitura OBD-II genérica do trem de força/emissões. ABS, airbag, BCM, TCM e demais módulos ainda precisam de comunicação aprimorada específica Chrysler/FCA. Não enviar comandos de limpeza ou programação a módulos sem identificação e rotina confirmadas."
            textSize = 11f; setTextColor(Color.rgb(255, 196, 112))
            setPadding(0, dp(10), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
        })
        content.addView(architecture)

        setupVehicleSelector()

        pageStarts["connection"] = content.childCount
        val connection = card(surface)
        connection.addView(section(if (BuildConfig.DEMO_MODE) "AMBIENTE DE DEMONSTRAÇÃO" else "CONEXÃO OBD2", cyan))
        if (BuildConfig.DEMO_MODE) {
            connection.addView(TextView(this).apply {
                text = "SIMULAÇÃO ATIVA • Sem Bluetooth e sem comunicação com o carro. Explore leituras, falhas e comandos com dados fictícios."
                textSize = 12f; setTextColor(Color.rgb(255, 205, 115)); setPadding(0, dp(4), 0, dp(10))
            })
        }
        status = TextView(this).apply { text = "●  Desconectado"; textSize = 14f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(255, 190, 95)); setPadding(0, dp(5), 0, dp(12)) }
        connection.addView(status)
        deviceSpinner = Spinner(this).apply { background = rounded(Color.rgb(10, 17, 33), 12, Color.rgb(47, 65, 94), 1) }
        connection.addView(deviceSpinner, LinearLayout.LayoutParams(-1, dp(50)))
        val refresh = makeButton("↻   Atualizar dispositivos", false).apply { setOnClickListener { loadPairedDevices() } }
        connection.addView(refresh)
        connectButton = makeButton("Conectar ao adaptador", true).apply { setOnClickListener { connectSelected() } }
        connection.addView(connectButton)
        compatibilityText = TextView(this).apply {
            text = if (BuildConfig.DEMO_MODE) {
                "COMPATIBILIDADE • DEMONSTRAÇÃO\nNenhum adaptador foi testado. Os recursos exibidos nesta edição são simulados."
            } else {
                "COMPATIBILIDADE • aguardando conexão\nConecte o adaptador para testar identificação, protocolo e PIDs anunciados pela ECU."
            }
            textSize = 12f
            setTextColor(Color.rgb(194, 207, 226))
            setPadding(dp(10), dp(12), dp(10), dp(8))
            background = rounded(Color.rgb(10, 18, 34), 12, Color.rgb(47, 65, 94), 1)
        }
        connection.addView(compatibilityText, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
        if (BuildConfig.DEMO_MODE) {
            deviceSpinner.isEnabled = false
            refresh.isEnabled = false
            connectButton.text = "Modo demonstração — sem conexão"
            connectButton.isEnabled = false
        }
        content.addView(connection, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(17) })

        pageStarts["faults"] = content.childCount
        val diagnostics = card(surface)
        readButton = makeButton("⌕   Ler códigos de falha (DTC)", true).apply { isEnabled = BuildConfig.DEMO_MODE; setOnClickListener { readFaultCodes() } }
        liveButton = makeButton("◉   Iniciar monitoramento", false).apply { isEnabled = BuildConfig.DEMO_MODE; setOnClickListener { toggleLiveMonitoring() } }
        clearButton = makeButton("⌫   Apagar códigos de falha", false).apply {
            isEnabled = BuildConfig.DEMO_MODE
            setOnClickListener {
                if (!BuildConfig.DEMO_MODE && lastSavedDiagnostic?.exists() != true) {
                    append("Faça uma leitura e salve o relatório antes de solicitar a limpeza.")
                    return@setOnClickListener
                }
                android.app.AlertDialog.Builder(this@MainActivity)
                    .setTitle("Apagar códigos?")
                     .setMessage(if (BuildConfig.DEMO_MODE) "Na demonstração, isso apenas limpa a lista fictícia de falhas. Nenhum veículo será alterado." else "O comando OBD de limpeza (04) pode apagar dados de diagnóstico e readiness. Salve os códigos antes de prosseguir.")
                    .setNegativeButton("Cancelar", null)
                     .setPositiveButton("Apagar") { _, _ ->
                        if (BuildConfig.DEMO_MODE) {
                            demoCodes.clear()
                            faultStatus.text = "● Limpeza simulada"
                            faultResult.text = "Lista simulada limpa. Faça uma nova leitura."
                            append("SIMULAÇÃO: lista de falhas fictícias limpa. Nenhum veículo foi afetado.")
                         } else {
                            runCommand("04", "Solicitação de limpeza OBD-II genérica; o relatório anterior será preservado. Faça nova leitura para verificar o resultado.")
                        }
                    }
                    .show()
            }
        }
        diagnostics.addView(section("CENTRAL DE FALHAS", cyan))
        diagnostics.addView(TextView(this).apply {
            text = "Leia os códigos, confira o resultado e, se necessário, solicite a limpeza."
            textSize = 14f; setTextColor(muted); setPadding(0, dp(8), 0, dp(8))
        })
        faultStatus = TextView(this).apply {
            text = "● Aguardando leitura"; textSize = 14f; setTextColor(cyan)
            setPadding(0, dp(10), 0, dp(8))
        }
        diagnostics.addView(faultStatus)
        diagnostics.addView(readButton)
        faultResult = TextView(this).apply {
            text = "Nenhuma leitura realizada nesta sessão."
            textSize = 14f; setTextColor(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(10, 17, 33), 12, Color.rgb(47, 65, 94), 1)
            setTextIsSelectable(true)
        }
        diagnostics.addView(faultResult)
        diagnostics.addView(makeButton("◎   Iniciar diagnóstico guiado", true).apply {
            setOnClickListener { startGuidedDiagnosis() }
        })
        diagnostics.addView(clearButton)
        diagnostics.addView(TextView(this).apply {
            text = "Apagar não corrige a causa. Códigos permanentes podem permanecer até que o sistema valide o reparo."
            textSize = 12f; setTextColor(muted); setPadding(0, dp(8), 0, dp(8))
        })
        diagnostics.addView(makeButton("▤   Histórico de diagnósticos", false).apply {
            setOnClickListener { showDiagnosticHistory() }
        })
        diagnostics.addView(makeButton("▣   Modo oficina • preparar relatório", true).apply {
            setOnClickListener { showWorkshopMode() }
        })
        diagnostics.addView(makeButton("▤   Boletins técnicos compatíveis", false).apply {
            setOnClickListener { showTechnicalBulletins() }
        })
        diagnostics.addView(makeButton("▣   Biblioteca técnica Freemont 2.4 / 41TE", false).apply {
            setOnClickListener { showFreemontTechnicalLibrary() }
        })
        diagnostics.visibility = View.VISIBLE
        content.addView(diagnostics)
        shortcutTargets["faults"] = readButton
        shortcutTargets["clear"] = clearButton
        shortcutTargets["live"] = liveButton

        pageStarts["live"] = content.childCount
        content.addView(section("MONITORAMENTO", cyan).apply { setPadding(0, dp(25), 0, dp(10)) })
        val monitor = card(Color.rgb(13, 20, 37))
        monitor.addView(TextView(this).apply { text = if (BuildConfig.DEMO_MODE) "PARÂMETROS SIMULADOS • CENÁRIO DIDÁTICO" else "O QUE ESTA VERSÃO LÊ"; textSize = 10f; letterSpacing = .12f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(cyan) })
        listOf("RPM do motor", "Temperatura do líquido de arrefecimento", "Velocidade do veículo", "Tensão informada pelo adaptador").forEach { item ->
            monitor.addView(TextView(this).apply { text = "•  $item"; textSize = 12f; setTextColor(Color.rgb(194, 207, 226)); setPadding(0, dp(6), 0, dp(3)) })
        }
        content.addView(monitor)

        content.addView(section("PAINEL EM TEMPO REAL", cyan).apply { setPadding(0, dp(25), 0, dp(10)) })
        val telemetry = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun metricRow(first: Pair<String, String>, second: Pair<String, String>) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(metricTile(first.first, first.second), LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
            row.addView(metricTile(second.first, second.second), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
            telemetry.addView(row)
        }
        metricRow("RPM" to "Motor", "Temperatura" to "Arrefecimento")
        metricRow("Velocidade" to "km/h", "Tensão ECU" to "Volts")
        metricRow("Carga" to "Motor", "MAP" to "kPa")
        content.addView(telemetry)

        content.addView(section("GRÁFICOS AO VIVO", cyan).apply { setPadding(0, dp(25), 0, dp(8)) })
        content.addView(TextView(this).apply {
            text = "Amostras coletadas durante o monitoramento. A escala se ajusta às leituras; lacunas indicam parâmetros sem resposta da ECU."
            textSize = 11f; setTextColor(Color.rgb(145, 163, 190)); setPadding(0, 0, 0, dp(8))
        })
        val chartContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listOf(
            Triple("RPM", "Rotação do motor", "rpm"),
            Triple("Temperatura", "Temperatura do arrefecimento", "°C"),
            Triple("Tensão ECU", "Tensão do módulo", "V"),
            Triple("MAP", "Pressão absoluta do coletor", "kPa"),
            Triple("Pressão combustível", "Pressão de combustível (PID)", "kPa")
        ).forEach { (key, label, unit) ->
            val chart = AuroraTelemetryChartView(this).apply {
                configure(label, unit)
                setBackgroundColor(Color.rgb(10, 18, 34))
            }
            telemetryCharts[key] = chart
            chartContainer.addView(chart, LinearLayout.LayoutParams(-1, dp(158)).apply {
                bottomMargin = dp(9)
            })
        }
        content.addView(chartContainer)

        content.addView(section("RESULTADOS E LOG", cyan).apply { setPadding(0, dp(25), 0, dp(10)) })
        logEntries = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        logScroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = true
            scrollBarStyle = View.SCROLLBARS_INSIDE_INSET
            background = rounded(Color.rgb(12, 19, 35), 16, Color.rgb(39, 55, 82), 1)
            addView(logEntries)
        }
        content.addView(logScroll, LinearLayout.LayoutParams(-1, dp(260)))
        append("Tudo pronto para começar. Pareie seu adaptador ELM327 nas configurações Bluetooth do Android e conecte por aqui.")

        pageStarts["updates"] = content.childCount
        content.addView(section("APLICATIVO", cyan).apply { setPadding(0, dp(25), 0, dp(10)) })
        val updates = card(surface)
        updates.addView(TextView(this).apply { text = "Aurora sempre evoluindo."; textSize = 16f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE) })
        updates.addView(TextView(this).apply { text = "Versão instalada: ${BuildConfig.VERSION_NAME}. Consulte o GitHub para novas versões."; textSize = 12f; setTextColor(muted); setPadding(0, dp(5), 0, dp(10)) })
        updateButton = makeButton("↻   Verificar atualizações", false).apply { setOnClickListener { checkForUpdates(silent = false) } }
        updates.addView(updateButton)
        content.addView(updates)

        content.addView(TextView(this).apply {
            text = "AURORA  •  TECNOLOGIA QUE APROXIMA VOCÊ DO SEU CARRO\nUse somente com o veículo parado. Esta versão lê dados OBD-II genéricos do módulo do motor; não substitui diagnóstico profissional nem faz varredura completa de ABS, airbag ou câmbio."
            textSize = 10f; gravity = Gravity.CENTER; setTextColor(Color.rgb(111, 130, 158)); setPadding(dp(8), dp(24), dp(8), dp(8)); setLineSpacing(dp(3).toFloat(), 1f)
        })
        // Move each functional section to its own page. The home is a fixed layout.
        val starts = pageStarts.entries.toList()
        val homeEnd = starts.first().value
        val all = (0 until content.childCount).map { content.getChildAt(it) }
        content.removeAllViews()
        for (i in 0 until homeEnd) content.addView(all[i])
        for (i in starts.indices) {
            val start = starts[i].value
            val end = if (i + 1 < starts.size) starts[i + 1].value else all.size
            val page = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(12), dp(20), dp(24))
            }
            for (j in start until end) page.addView(all[j])
            pages[starts[i].key] = page
        }
        // Each shortcut owns its controls; no scrolling to another section.
        fun moveControl(view: View, destination: LinearLayout) {
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            destination.addView(view)
        }
        moveControl(liveButton, pages.getValue("live"))
        // The update screen remains accessible from the settings dialog.
        (scroll.parent as? android.view.ViewGroup)?.removeView(scroll)
        scroll.removeView(content)
        content.weightSum = 3.14f
        homeContent = content
        navigationRoot = root
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        showHomePage(null)
    }

    private fun showFcaDiagnosticCenter() {
        val profile = selectedVehicle
        if (profile == null) {
            android.app.AlertDialog.Builder(this).setTitle("Diagnóstico avançado FCA")
                .setMessage("Selecione primeiro Fiat Freemont ou Dodge Journey e o ano/motor correspondentes.")
                .setPositiveButton("Fechar", null).show()
            return
        }
        val results = FcaDiagnosticCatalog.evaluate(
            supportedPids, obdClient.isConnected && !BuildConfig.DEMO_MODE,
            profile.brand, profile.model
        )
        val text = buildString {
            append("MATRIZ DE MÓDULOS • " + profile.brand + " " + profile.model + " • " + (selectedVehicleYear ?: "ano não definido") + "\n")
            append("Motor: " + profile.engine + "\nCâmbio: " + profile.transmission + "\n\n")
            if (BuildConfig.DEMO_MODE) append("MODO DEMONSTRAÇÃO: nenhum módulo foi consultado no veículo real.\n\n")
            results.forEach { item ->
                val state = when (item.state) {
                    FcaDiagnosticCatalog.State.GENERIC_OBD_CONFIRMED -> "CONFIRMADO • OBD-II GENÉRICO"
                    FcaDiagnosticCatalog.State.NOT_SCANNED -> "NÃO VARRIDO"
                    FcaDiagnosticCatalog.State.NOT_IMPLEMENTED -> "FORA DA APLICAÇÃO SELECIONADA"
                }
                append(state + "\n" + item.module.name + " (" + item.module.id + ")\n")
                append(item.module.function + "\nAcesso: " + item.module.access + "\n")
                append(item.observation + "\nSegurança: " + item.module.safety + "\n\n")
            }
            append(FcaCommunication.report(activeElmProtocolNumber, obdClient.isConnected && !BuildConfig.DEMO_MODE, BuildConfig.DEMO_MODE).joinToString("\n"))
            append("\nMATRIZ DE ENDEREÇAMENTO\n")
            FcaCommunication.accessMatrix().forEach { access ->
                append(access.module.label + "\n")
                append(if (access.endpoint?.verified == true) "OBD-II genérico: 7E0 → 7E8\n" else "Endereço físico: NÃO VALIDADO\n")
                append(access.explanation + "\n\n")
            }
            append("IMPORTANTE\nNesta etapa foi implementada a fundação de protocolo, endereçamento seguro e parsing ISO-TP Single Frame. Não há varredura proprietária real dos módulos FCA. TCM, ABS, SRS, BCM e demais módulos continuam sem endereços validados e não recebem comandos. Um módulo não varrido não deve ser considerado ausente ou defeituoso.")
        }
        val view = TextView(this).apply {
            this.text = text; textSize = 12f; setTextColor(Color.WHITE)
            setPadding(dp(18), dp(12), dp(18), dp(12)); setLineSpacing(dp(3).toFloat(), 1f)
        }
        val scroll = ScrollView(this).apply { addView(view) }
        android.app.AlertDialog.Builder(this).setTitle("Diagnóstico avançado FCA")
            .setView(scroll).setPositiveButton("Entendi", null).show()
    }

    private fun showMaintenanceCenter() {
        val dir = File(filesDir, "diagnostics")
        val scans = dir.listFiles()?.filter { it.isFile && it.name.startsWith("scan-") && it.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
        val snapshots = scans.mapNotNull { file ->
            runCatching { HealthHistory.Snapshot(file.lastModified(), file.readText()) }.getOrNull()
        }
        val analysis = HealthHistory.analyze(snapshots)
        val recordsFile = File(filesDir, "maintenance/records.txt")
        val records = AuroraMaintenanceCenter.load(recordsFile)
        val odoFile = File(filesDir, "maintenance/current-odometer.txt")
        val currentKm = runCatching { odoFile.readText().trim().toLongOrNull() }.getOrNull()
        val reminders = AuroraMaintenanceCenter.reminders(records, currentKm, System.currentTimeMillis())
        val summary = buildString {
            append("SAÚDE DO VEÍCULO\n")
            append("Leituras salvas: " + analysis.totalScans + "\nFalhas recorrentes: " + analysis.recurringCodes.size + "\n")
            append("Última leitura: " + analysis.latestDate + "\n")
            if (analysis.recurringCodes.isNotEmpty()) {
                append("\nRECORRÊNCIAS\n")
                analysis.recurringCodes.forEach { append("• " + it.code + " — " + it.occurrences + " ocorrências (última: " + it.lastSeen + ")\n") }
            } else append("\nAinda não há falhas repetidas nas leituras salvas.\n")
            if (analysis.latestCodes.isNotEmpty() || analysis.previousCodes.isNotEmpty()) {
                append("\nCOMPARAÇÃO COM A LEITURA ANTERIOR\n")
                append("Novos: " + analysis.newCodes.joinToString().ifBlank { "nenhum" } + "\n")
                append("Não reapareceram: " + analysis.clearedSincePrevious.joinToString().ifBlank { "nenhum" } + "\n")
                append("Persistentes: " + analysis.persistentCodes.joinToString().ifBlank { "nenhum" } + "\n")
            }
            append("\nMANUTENÇÕES REGISTRADAS: " + records.size + "\n")
            if (records.isEmpty()) append("Nenhum serviço cadastrado ainda.\n")
            records.take(12).forEach { r ->
                val date = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("pt", "BR")).format(java.util.Date(r.timestamp))
                append("• " + date + " — " + r.service + (r.odometerKm?.let { " • " + it + " km" } ?: "") + "\n")
                if (r.details.isNotBlank()) append("  " + r.details + "\n")
            }
            append("\nALERTAS DE MANUTENÇÃO\n")
            if (reminders.isEmpty()) append("Nenhum alerta calculável no momento. Cadastre a próxima quilometragem ou data de cada serviço.\n")
            else reminders.forEach { append("• " + it + "\n") }
            append("\nOs intervalos são definidos pelo usuário conforme manual, peça e condição de uso. A Aurora não inventa prazos universais. O histórico é armazenado localmente neste aparelho.")
            append("\n\nObservação: o histórico de falhas analisa somente os DTCs presentes nos relatórios OBD salvos; não representa varredura de todos os módulos.")
        }
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(8)) }
        val odo = EditText(this).apply {
            hint = "Odômetro atual em km"; inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(currentKm?.toString().orEmpty()); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        }
        layout.addView(TextView(this).apply { text = "QUILOMETRAGEM ATUAL (INFORMADA MANUALMENTE)"; textSize = 10f; setTextColor(Color.rgb(72,220,255)) })
        layout.addView(odo)
        layout.addView(TextView(this).apply {
            text = summary; textSize = 12f; setTextColor(Color.WHITE); setPadding(0, dp(12), 0, dp(8)); setLineSpacing(dp(3).toFloat(), 1f)
        })
        val scroll = ScrollView(this).apply { addView(layout) }
        val dialog = android.app.AlertDialog.Builder(this).setTitle("Central inteligente Aurora")
            .setView(scroll).setPositiveButton("Salvar km e fechar", null)
            .setNeutralButton("Registrar manutenção", null).create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val km = odo.text.toString().trim().toLongOrNull()
                if (odo.text.isNotBlank() && km == null) {
                    odo.error = "Informe uma quilometragem válida"
                    return@setOnClickListener
                }
                odoFile.parentFile?.mkdirs()
                if (km == null) odoFile.delete() else odoFile.writeText(km.toString())
                dialog.dismiss()
            }
            dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                dialog.dismiss()
                showAddMaintenanceRecord(recordsFile, records)
            }
        }
        dialog.show()
    }

    private fun showAddMaintenanceRecord(file: File, existing: List<AuroraMaintenanceCenter.Record>) {
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        fun field(hint: String, type: Int = android.text.InputType.TYPE_CLASS_TEXT): EditText {
            return EditText(this).apply {
                this.hint = hint; inputType = type; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
                form.addView(this, LinearLayout.LayoutParams(-1, dp(48)))
            }
        }
        val service = field("Serviço realizado (ex.: óleo e filtro)")
        val km = field("Quilometragem no serviço", android.text.InputType.TYPE_CLASS_NUMBER)
        val details = field("Peças, marca, observações (opcional)")
        val nextKm = field("Próxima revisão em km (opcional)", android.text.InputType.TYPE_CLASS_NUMBER)
        val nextDate = field("Próxima revisão em data DD/MM/AAAA (opcional)")
        val dialog = android.app.AlertDialog.Builder(this).setTitle("Registrar manutenção")
            .setView(form).setNegativeButton("Cancelar", null).setPositiveButton("Salvar", null).create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = service.text.toString().trim()
                val odometer = km.text.toString().trim().toLongOrNull()
                val nextOdometer = nextKm.text.toString().trim().toLongOrNull()
                val dateText = nextDate.text.toString().trim()
                val dueDate = if (dateText.isBlank()) null else runCatching {
                    val fmt = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("pt", "BR")).apply { isLenient = false }
                    fmt.parse(dateText)?.time
                }.getOrNull()
                when {
                    name.isBlank() -> service.error = "Informe o serviço"
                    km.text.isNotBlank() && odometer == null -> km.error = "Quilometragem inválida"
                    nextKm.text.isNotBlank() && nextOdometer == null -> nextKm.error = "Quilometragem inválida"
                    dateText.isNotBlank() && dueDate == null -> nextDate.error = "Use DD/MM/AAAA"
                    else -> {
                        val record = AuroraMaintenanceCenter.Record(System.currentTimeMillis(), odometer, name, details.text.toString().trim(), nextOdometer, dueDate)
                        AuroraMaintenanceCenter.save(file, existing + record)
                        dialog.dismiss()
                        showMaintenanceCenter()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun showSelectedVehicle() {
        val profile = selectedVehicle
        val year = selectedVehicleYear
        val details = if (profile == null) "Nenhum veículo selecionado." else
            "${profile.brand} ${profile.model} • $year\nMotor: ${profile.engine}\nCâmbio: ${profile.transmission}\nMercado: ${profile.market}\n\n${profile.notes}\n\nPara alterar a seleção, acesse Informações do Veículo na tela inicial."
        android.app.AlertDialog.Builder(this)
            .setTitle("Informações do veículo")
            .setMessage(details)
            .setPositiveButton("Entendi", null)
            .show()
    }

    private fun showAuroraHelp() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Aurora OBD2 • Ajuda")
            .setMessage("1. Pareie o adaptador ELM327 nas configurações Bluetooth do Android.\n\n2. Selecione o adaptador na seção Conexão OBD2 e conecte.\n\n3. Use Ler Falhas para consultar os códigos genéricos disponíveis.\n\n4. Dados em tempo real inicia o monitoramento dos parâmetros suportados.\n\nA leitura genérica não representa uma varredura completa de ABS, airbag ou transmissão. Apagar falhas não corrige a causa do defeito.")
            .setPositiveButton("Fechar", null)
            .show()
    }

    private fun setupVehicleSelector() {
        fun setItems(spinner: Spinner, values: List<String>, selected: String? = null) {
            val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, values).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            spinner.adapter = adapter
            if (selected != null) {
                val index = values.indexOf(selected)
                if (index >= 0) spinner.setSelection(index)
            }
        }
        setItems(brandSpinner, VehicleCatalog.brands, "Fiat")
        setItems(modelSpinner, VehicleCatalog.modelsFor("Fiat"), "Freemont")
        setItems(yearSpinner, VehicleCatalog.yearsFor("Fiat", "Freemont").map(Int::toString), "2012")
        refreshEngineOptions()
        brandSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                val brand = brandSpinner.selectedItem?.toString() ?: return
                setItems(modelSpinner, VehicleCatalog.modelsFor(brand))
                refreshYearOptions()
            }
        }
        modelSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) = refreshYearOptions()
        }
        yearSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) = refreshEngineOptions()
        }
        engineSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) = updateSelectedVehicle()
        }
        updateSelectedVehicle()
    }

    private fun refreshYearOptions() {
        val brand = brandSpinner.selectedItem?.toString() ?: return
        val model = modelSpinner.selectedItem?.toString() ?: return
        val years = VehicleCatalog.yearsFor(brand, model).map(Int::toString)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, years).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        yearSpinner.adapter = adapter
        refreshEngineOptions()
    }

    private fun refreshEngineOptions() {
        if (!::brandSpinner.isInitialized || !::modelSpinner.isInitialized || !::yearSpinner.isInitialized) return
        val brand = brandSpinner.selectedItem?.toString() ?: return
        val model = modelSpinner.selectedItem?.toString() ?: return
        val year = yearSpinner.selectedItem?.toString()?.toIntOrNull() ?: return
        val profiles = VehicleCatalog.enginesFor(brand, model, year)
        val engines = profiles.map { it.engine }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, engines).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        engineSpinner.adapter = adapter
        updateSelectedVehicle()
    }

    private fun updateSelectedVehicle() {
        if (!::vehicleSpecText.isInitialized || !::engineSpinner.isInitialized) return
        val brand = brandSpinner.selectedItem?.toString() ?: return
        val model = modelSpinner.selectedItem?.toString() ?: return
        val year = yearSpinner.selectedItem?.toString()?.toIntOrNull() ?: return
        val engine = engineSpinner.selectedItem?.toString() ?: return
        val profile = VehicleCatalog.profile(brand, model, year, engine) ?: return
        selectedVehicle = profile
        selectedVehicleYear = year
        vehicleNameText.text = "$brand $model • $year"
        vehicleSpecText.text = "MERCADO: ${profile.market}\nCÂMBIO: ${profile.transmission}\n${profile.notes}"
    }

    private fun loadVehiclePhoto() {
        findPhotoView(window.decorView)?.setImageResource(R.drawable.hero_freemont)
    }

    private fun findPhotoView(view: View): ImageView? {
        if (view is ImageView && view.contentDescription == "Fiat Freemont") return view
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) findPhotoView(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int? = null, strokeWidth: Int = 1): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(strokeWidth), stroke)
        }

    private fun metricTile(key: String, unit: String): LinearLayout {
        val tile = card(Color.rgb(15, 27, 48)).apply {
            setPadding(dp(13), dp(12), dp(13), dp(12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
        }
        tile.addView(TextView(this).apply {
            text = key.uppercase(); textSize = 9f; letterSpacing = .12f
            typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(114, 202, 230))
        })
        val value = TextView(this).apply {
            text = "—"; textSize = 22f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); setPadding(0, dp(5), 0, 0)
        }
        tile.addView(value)
        tile.addView(TextView(this).apply { text = unit; textSize = 10f; setTextColor(Color.rgb(145, 163, 190)) })
        metricViews[key] = value
        return tile
    }

    private fun setMetric(key: String, value: String) {
        metricViews[key]?.text = value
    }

    private fun numericPayload(raw: String, marker: String, count: Int, decode: (List<Int>) -> Float): Float? =
        payload(raw, marker, count)?.let { runCatching { decode(it) }.getOrNull() }

    private fun updateTelemetryChart(key: String, value: Float?) {
        if (value == null || !value.isFinite()) return
        telemetryCharts[key]?.addSample(value)
    }

    private fun card(color: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = rounded(color, 18, Color.rgb(37, 52, 78), 1)
    }

    private fun section(label: String, tint: Int = Color.rgb(72, 220, 255)) = TextView(this).apply {
        text = label; textSize = 10f; letterSpacing = .14f
        typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(tint)
        setPadding(0, dp(2), 0, dp(8))
    }

    private fun makeButton(label: String, primary: Boolean) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 13f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(if (primary) Color.rgb(5, 18, 31) else Color.rgb(225, 239, 255))
        background = rounded(if (primary) Color.rgb(72, 220, 255) else Color.rgb(28, 42, 68), 13,
            if (primary) Color.rgb(112, 235, 255) else Color.rgb(58, 83, 119), 1)
        stateListAnimator = null; minHeight = dp(48)
        layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { setMargins(0, dp(5), 0, dp(5)) }
    }


    private fun checkForUpdates(silent: Boolean) {
        updateButton.isEnabled = false
        if (!silent) append("Consultando atualizações oficiais Aurora...")
        executor.execute {
            try {
                val releases = JSONObject(fetchUpdateText("https://api.github.com/repos/fabriciomatosqa/OBD2-FIAT-FREEMONT/releases/latest"))
                val tag = releases.optString("tag_name")
                if (!Regex("android-v\\d+\\.\\d+\\.\\d+").matches(tag) ||
                    releases.optBoolean("draft") || releases.optBoolean("prerelease")) {
                    throw IllegalStateException("Release Android inválida ou instável.")
                }
                val version = tag.removePrefix("android-v")
                val edition = if (BuildConfig.DEMO_MODE) "demo" else "real"
                val apkName = "aurora-obd2-$edition.apk"
                val manifestName = "aurora-obd2-$edition-update.json"
                val assets = releases.optJSONArray("assets") ?: throw IllegalStateException("Release sem arquivos.")
                fun assetUrl(name: String): String? {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        if (asset.optString("name") == name && asset.optString("state") == "uploaded")
                            return asset.optString("browser_download_url")
                    }
                    return null
                }
                val manifestUrl = assetUrl(manifestName)
                    ?: throw IllegalStateException("Manifesto da edição $edition não encontrado.")
                val expectedManifestUrl = "https://github.com/fabriciomatosqa/OBD2-FIAT-FREEMONT/releases/download/$tag/$manifestName"
                if (manifestUrl != expectedManifestUrl) throw IllegalStateException("Origem do manifesto inválida.")
                val manifest = JSONObject(fetchUpdateText(manifestUrl))
                val versionCode = manifest.optLong("versionCode", -1)
                val packageName = manifest.optString("packageName")
                val apkUrl = manifest.optString("apkUrl")
                val size = manifest.optLong("size", -1)
                val sha256 = manifest.optString("sha256").lowercase()
                val expectedApkUrl = "https://github.com/fabriciomatosqa/OBD2-FIAT-FREEMONT/releases/download/$tag/$apkName"
                if (manifest.optInt("schemaVersion") != 1 || manifest.optString("versionName") != version ||
                    versionCode <= BuildConfig.VERSION_CODE || packageName != BuildConfig.APPLICATION_ID ||
                    apkUrl != expectedApkUrl || size !in 1..(512L * 1024 * 1024) ||
                    !Regex("[0-9a-f]{64}").matches(sha256)) {
                    throw IllegalStateException("Manifesto de atualização inválido.")
                }
                if (versionCode <= BuildConfig.VERSION_CODE) {
                    runOnUiThread {
                        updateButton.isEnabled = true
                        if (!silent) append("Aurora OBD2 já está atualizado (versão ${BuildConfig.VERSION_NAME}).")
                    }
                    return@execute
                }
                if (manifest.optInt("minSdk", 99) > Build.VERSION.SDK_INT)
                    throw IllegalStateException("Esta atualização exige uma versão mais recente do Android.")
                runOnUiThread {
                    updateButton.isEnabled = true
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Aurora OBD2 $version disponível")
                        .setMessage("Versão instalada: ${BuildConfig.VERSION_NAME}\nNova versão: $version\n\nO pacote será verificado antes de abrir o instalador do Android.")
                        .setNegativeButton("Depois", null)
                        .setPositiveButton("Atualizar") { _, _ ->
                            downloadAndInstall(apkUrl, version, versionCode, size, sha256)
                        }
                        .show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    updateButton.isEnabled = true
                    if (!silent) append("Não foi possível verificar atualizações: ${e.message ?: "falha de conexão"}")
                }
            }
        }
    }

    private fun fetchUpdateText(url: String): String {
        if (!url.startsWith("https://api.github.com/") &&
            !url.startsWith("https://github.com/fabriciomatosqa/OBD2-FIAT-FREEMONT/releases/download/")) {
            throw IllegalStateException("Origem de atualização não autorizada.")
        }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 20000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Aurora-OBD2-Android")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK)
                throw IllegalStateException("GitHub respondeu HTTP ${connection.responseCode}.")
            val stream = connection.inputStream
            val bytes = stream.use { it.readBytes() }
            if (bytes.size > 2 * 1024 * 1024) throw IllegalStateException("Resposta de atualização excedeu o limite.")
            return bytes.toString(Charsets.UTF_8)
        } finally { connection.disconnect() }
    }

    private fun downloadAndInstall(apkUrl: String, version: String, versionCode: Long, expectedSize: Long, expectedSha256: String) {
        val expectedPrefix = "https://github.com/fabriciomatosqa/OBD2-FIAT-FREEMONT/releases/download/android-v$version/"
        if (!apkUrl.startsWith(expectedPrefix) || !apkUrl.endsWith(".apk")) {
            append("Origem do APK inválida. Download cancelado.")
            return
        }
        updateButton.isEnabled = false
        append("Baixando Aurora OBD2 $version e verificando integridade...")
        executor.execute {
            var temporary: File? = null
            try {
                val directory = getExternalFilesDir(null) ?: filesDir
                val apkTemp = File.createTempFile("aurora-obd2-", ".apk", directory)
                temporary = apkTemp
                val connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Aurora-OBD2-Android")
                }
                try {
                    if (connection.responseCode != HttpURLConnection.HTTP_OK)
                        throw IllegalStateException("Download respondeu HTTP ${connection.responseCode}.")
                    if (connection.contentLengthLong > 0 && connection.contentLengthLong != expectedSize)
                        throw IllegalStateException("Tamanho do APK não corresponde ao manifesto.")
                    val digest = MessageDigest.getInstance("SHA-256")
                    var received = 0L
                    connection.inputStream.use { input ->
                        apkTemp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                received += count
                                if (received > expectedSize) throw IllegalStateException("APK maior que o tamanho declarado.")
                                output.write(buffer, 0, count)
                                digest.update(buffer, 0, count)
                            }
                            output.fd.sync()
                        }
                    }
                    if (received != expectedSize) throw IllegalStateException("Download incompleto: $received de $expectedSize bytes.")
                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (actualSha != expectedSha256) throw IllegalStateException("Falha na verificação SHA-256. APK descartado.")
                } finally { connection.disconnect() }
                validateUpdatePackage(apkTemp, versionCode)
                runOnUiThread {
                    updateButton.isEnabled = true
                    pendingInstallFile = apkTemp
                    append("APK verificado: integridade, pacote e assinatura conferidos.")
                    installPendingUpdate()
                }
            } catch (e: Exception) {
                temporary?.delete()
                runOnUiThread {
                    updateButton.isEnabled = true
                    append("Falha na atualização: ${e.message ?: "erro de download ou validação"}")
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun validateUpdatePackage(file: File, expectedVersionCode: Long) {
        val flags = if (Build.VERSION.SDK_INT >= 28)
            PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw IllegalStateException("O arquivo baixado não é um APK válido.")
        val installed = packageManager.getPackageInfo(packageName, flags)
        val archiveCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
        if (archive.packageName != BuildConfig.APPLICATION_ID || archiveCode != expectedVersionCode ||
            archiveCode <= BuildConfig.VERSION_CODE) {
            throw IllegalStateException("O APK não corresponde a esta edição ou não é uma versão superior.")
        }
        fun signatures(info: android.content.pm.PackageInfo): Set<String> {
            val values = if (Build.VERSION.SDK_INT >= 28)
                info.signingInfo?.apkContentsSigners else info.signatures
            return values?.map {
                MessageDigest.getInstance("SHA-256").digest(it.toByteArray())
                    .joinToString("") { byte -> "%02x".format(byte) }
            }?.toSet().orEmpty()
        }
        val currentSignatures = signatures(installed)
        if (currentSignatures.isEmpty() || signatures(archive) != currentSignatures)
            throw IllegalStateException("Assinatura digital diferente da versão instalada. Atualização bloqueada para proteger o aplicativo.")
    }

    private fun installPendingUpdate() {
        val file = pendingInstallFile ?: return
        if (!file.exists()) {
            pendingInstallFile = null
            updateButton.text = "↻   Verificar atualizações"
            updateButton.setOnClickListener { checkForUpdates(silent = false) }
            append("O APK preparado não está mais disponível. Baixe novamente.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            updateButton.text = "Instalar atualização baixada"
            updateButton.setOnClickListener { installPendingUpdate() }
            android.app.AlertDialog.Builder(this)
                .setTitle("Permitir instalação do Aurora")
                .setMessage("Ative a permissão para instalar aplicativos desconhecidos. Ao retornar, o Aurora continuará a instalação.")
                .setPositiveButton("Abrir configurações") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("Agora não", null)
                .show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val installIntent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .apply { clipData = android.content.ClipData.newRawUri("Aurora OBD2 update", uri) }
            pendingInstallFile = null
            updateButton.text = "↻   Verificar atualizações"
            updateButton.setOnClickListener { checkForUpdates(silent = false) }
            startActivity(installIntent)
        } catch (e: Exception) {
            pendingInstallFile = file
            updateButton.text = "Instalar atualização baixada"
            updateButton.setOnClickListener { installPendingUpdate() }
            append("Não foi possível abrir o instalador: ${e.message}")
        }
    }

    private val requestImportManual = 813
    private val requestRepairAttachment = 814
    private val requestImportManualZip = 815
    private var pendingRepairAttachments = mutableListOf<String>()

    private fun importWorkshopManual() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/pdf"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, requestImportManual)
    }

    private fun importWorkshopManualZip() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/x-zip-compressed"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivityForResult(intent, requestImportManualZip)
    }

    private fun extractWorkshopManualZip(uri: Uri) {
        Toast.makeText(this, "Importando PDFs do pacote técnico…", Toast.LENGTH_LONG).show()
        executor.execute {
            var imported = 0
            var totalBytes = 0L
            val maxTotalBytes = FreemontManualCatalog.MAX_UNCOMPRESSED_BYTES
            val root = File(filesDir, "technical-manuals").apply { mkdirs() }
            val rootCanonical = root.canonicalPath + File.separator
            try {
                val input = contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Não foi possível ler o ZIP selecionado.")
                java.util.zip.ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.lowercase().endsWith(".pdf")) {
                            val relative = FreemontManualCatalog.safeRelativePath(entry.name)
                                ?: throw SecurityException("Entrada PDF inválida no ZIP.")
                            val output = File(root, relative)
                            output.parentFile?.mkdirs()
                            if (!output.canonicalPath.startsWith(rootCanonical)) throw SecurityException("Caminho inválido no ZIP.")
                            var written = 0L
                            java.io.FileOutputStream(output).use { stream ->
                                val buffer = ByteArray(16 * 1024)
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    written += count
                                    totalBytes += count
                                    if (totalBytes > maxTotalBytes) throw IllegalStateException("O pacote excede o limite de 180 MB.")
                                    stream.write(buffer, 0, count)
                                }
                            }
                            if (written > 0L) {
                                val docUri = Uri.fromFile(output)
                                val pageCount = runCatching {
                                    android.os.ParcelFileDescriptor.open(output, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                                        android.graphics.pdf.PdfRenderer(pfd).use { renderer -> renderer.pageCount }
                                    }
                                }.getOrNull()
                                val category = FreemontManualCatalog.category(relative).label
                                runOnUiThread { WorkshopLibraryV2.addDocument(this, output.name, docUri, pageCount, category) }
                                imported++
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
                runOnUiThread {
                    Toast.makeText(this, "$imported PDFs importados para o armazenamento privado do Aurora.", Toast.LENGTH_LONG).show()
                    showImportedManuals()
                }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "Falha na importação do pacote: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    @Deprecated("Legacy result API retained for minSdk 23 compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        val uri = data.data
        if (requestCode == requestImportManualZip && uri != null) {
            extractWorkshopManualZip(uri)
        } else if (requestCode == requestImportManual && uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val name = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                } ?: "Manual técnico.pdf"
                WorkshopLibraryV2.addDocument(this, name, uri)
                android.widget.Toast.makeText(this, "Manual importado para a biblioteca local.", android.widget.Toast.LENGTH_LONG).show()
                showImportedManuals()
            }.onFailure {
                android.widget.Toast.makeText(this, "Não foi possível importar o manual: ${it.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        } else if (requestCode == requestRepairAttachment) {
            val picked = mutableListOf<Uri>()
            data.clipData?.let { clip -> for (i in 0 until clip.itemCount) picked.add(clip.getItemAt(i).uri) }
                ?: uri?.let { picked.add(it) }
            picked.forEach { pickedUri ->
                runCatching { contentResolver.takePersistableUriPermission(pickedUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                pendingRepairAttachments.add(pickedUri.toString())
            }
            android.widget.Toast.makeText(this, "${pendingRepairAttachments.size} anexo(s) selecionado(s).", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun showImportedManuals() {
        val docs = WorkshopLibraryV2.documents(this)
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
        panel.addView(TextView(this).apply {
            text = "Os PDFs importados pelo pacote ZIP ficam no armazenamento privado do Aurora. PDFs escolhidos individualmente permanecem na origem e dependem da permissão concedida. Cada documento mantém nome, categoria e quantidade de páginas quando reconhecida."
            textSize = 11f; setTextColor(Color.rgb(190, 207, 229))
        })
        val documentSearch = EditText(this).apply {
            hint = "Filtrar por documento, sistema ou categoria"
            setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            background = rounded(Color.rgb(10, 17, 33), 10, Color.rgb(47, 65, 94), 1)
            setPadding(dp(10), dp(7), dp(10), dp(7))
        }
        val documentRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(documentSearch)
        panel.addView(documentRows)
        fun renderDocuments(query: String) {
            documentRows.removeAllViews()
            val filteredDocs = docs.filter { doc ->
                query.isBlank() || doc.name.contains(query, true) || doc.note.contains(query, true)
            }
            filteredDocs.forEach { doc ->
                documentRows.addView(TextView(this).apply {
                    text = doc.note.ifBlank { "Documento técnico" } + " • " + (doc.pageCount?.let { "$it páginas" } ?: "páginas não identificadas")
                    textSize = 10f; setTextColor(Color.rgb(72, 220, 255)); setPadding(dp(8), dp(6), dp(8), 0)
                })
                documentRows.addView(makeButton("▤  ${doc.name}", false).apply {
                setOnClickListener {
                    val open = Intent(this@MainActivity, ManualPdfActivity::class.java).apply {
                        data = Uri.parse(doc.uri)
                        putExtra("title", doc.name)
                        putExtra("page", 1)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(open)
                }
                })
            }
            if (filteredDocs.isEmpty()) documentRows.addView(TextView(this).apply {
                text = "Nenhum documento corresponde à pesquisa."; setTextColor(Color.WHITE); textSize = 12f
            })
        }
        documentSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderDocuments(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        renderDocuments("")
        if (docs.isEmpty()) panel.addView(TextView(this).apply {
            text = "Nenhum manual PDF importado ainda."; setTextColor(Color.WHITE); textSize = 12f
        })
        android.app.AlertDialog.Builder(this).setTitle("Manuais importados").setView(ScrollView(this).apply { addView(panel) })
            .setPositiveButton("Fechar", null).show()
    }

    private fun showAddTechnicalRecord() {
        val docs = WorkshopLibraryV2.documents(this)
        if (docs.isEmpty()) {
            android.app.AlertDialog.Builder(this).setTitle("Importe primeiro um manual")
                .setMessage("Cada procedimento, diagrama, especificação ou localização precisa apontar para um PDF e uma página de origem.")
                .setPositiveButton("Importar PDF") { _, _ -> importWorkshopManual() }
                .setNegativeButton("Fechar", null).show()
            return
        }
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
        fun field(hintText: String): EditText = EditText(this).apply {
            hint = hintText; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            background = rounded(Color.rgb(10, 17, 33), 10, Color.rgb(47, 65, 94), 1)
            setPadding(dp(10), dp(7), dp(10), dp(7))
        }
        val kind = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("PROCEDURE • Procedimento", "DIAGRAM • Diagrama / pinagem", "SPECIFICATION • Valor técnico", "COMPONENT_LOCATION • Localização", "NOTE • Observação"))
        }
        val title = field("Título / componente")
        val content = field("Conteúdo técnico transcrito do manual (sem resumir fora de contexto)")
        content.minLines = 3
        val system = field("Sistema / módulo")
        val dtc = field("DTC relacionado (opcional)")
        val keywords = field("Palavras-chave separadas por vírgula")
        val page = field("Página PDF (obrigatória)")
        val revision = field("Revisão/data do manual (se informada)")
        val fitment = field("Aplicação: marca, modelo, motor, câmbio, mercado (confirmar)")
        val docSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, docs.map { it.name })
        }
        listOf(kind, title, content, system, dtc, keywords, page, revision, fitment, docSpinner).forEach { view ->
            panel.addView(view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        }
        panel.addView(TextView(this).apply {
            text = "O cadastro começa como NÃO VERIFICADO. Só marque como revisado depois de conferir aplicação e página no PDF original. Valores técnicos não verificados não serão tratados como especificação válida."
            textSize = 10f; setTextColor(Color.rgb(255, 196, 112))
        })
        android.app.AlertDialog.Builder(this).setTitle("Novo registro técnico").setView(ScrollView(this).apply { addView(panel) })
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar") { _, _ ->
                val selectedDoc = docs.getOrNull(docSpinner.selectedItemPosition) ?: return@setPositiveButton
                val pageNumber = page.text.toString().toIntOrNull()
                if (title.text.isNullOrBlank() || content.text.isNullOrBlank() || pageNumber == null || pageNumber < 1) {
                    android.widget.Toast.makeText(this, "Informe título, conteúdo e página PDF válida.", android.widget.Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                if (selectedDoc.pageCount != null && pageNumber > selectedDoc.pageCount) {
                    android.widget.Toast.makeText(this, "A página informada excede as ${selectedDoc.pageCount} páginas do PDF.", android.widget.Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val chosenKind = when (kind.selectedItemPosition) {
                    1 -> WorkshopLibraryV2.RecordKind.DIAGRAM
                    2 -> WorkshopLibraryV2.RecordKind.SPECIFICATION
                    3 -> WorkshopLibraryV2.RecordKind.COMPONENT_LOCATION
                    4 -> WorkshopLibraryV2.RecordKind.NOTE
                    else -> WorkshopLibraryV2.RecordKind.PROCEDURE
                }
                val p = selectedVehicle
                val fit = WorkshopLibraryV2.Fitment(
                    brand = p?.brand.orEmpty(), model = p?.model.orEmpty(),
                    yearFrom = selectedVehicleYear, yearTo = selectedVehicleYear,
                    engine = p?.engine.orEmpty(), transmission = p?.transmission.orEmpty(), market = p?.market.orEmpty()
                )
                WorkshopLibraryV2.saveRecord(this, WorkshopLibraryV2.TechnicalRecord(
                    java.util.UUID.randomUUID().toString(), chosenKind, title.text.toString().trim(),
                    content.text.toString().trim(), title.text.toString().trim(), system.text.toString().trim(),
                    dtc.text.toString().trim(), keywords.text.toString().split(",").map { it.trim() }.filter { it.isNotBlank() },
                    fit, WorkshopLibraryV2.SourceRef(selectedDoc.id, selectedDoc.name, pageNumber, revision.text.toString().trim()),
                    verified = false, applicationNote = fitment.text.toString().trim()
                ))
                android.widget.Toast.makeText(this, "Registro salvo como pendente de verificação.", android.widget.Toast.LENGTH_LONG).show()
            }.show()
    }

    private fun showTechnicalRecord(record: WorkshopLibraryV2.TechnicalRecord) {
        val sourceText = "Fonte: ${record.source.fileName} • PDF p. ${record.source.page}" +
            if (record.source.revision.isNotBlank()) "\nRevisão: ${record.source.revision}" else ""
        android.app.AlertDialog.Builder(this)
            .setTitle(record.title)
            .setMessage("${record.content}\\n\\nSistema: ${record.system}\\nComponente: ${record.component}\\nDTC: ${record.dtc.ifBlank { "—" }}\n\n$sourceText\n\n${WorkshopLibraryV2.sourceQuality(record)}\\n\\nAplicação: ${record.fitment.brand} ${record.fitment.model} ${record.fitment.engine} ${record.fitment.transmission}\\n${record.applicationNote}")
            .setPositiveButton(if (record.verified) "Já revisado" else "Marcar como conferido") { _, _ ->
                if (!record.verified) {
                    val errors = WorkshopLibraryV2.verificationErrors(record, WorkshopLibraryV2.documents(this))
                    if (errors.isNotEmpty()) {
                        android.widget.Toast.makeText(this, errors.joinToString("\n"), android.widget.Toast.LENGTH_LONG).show()
                    } else {
                        WorkshopLibraryV2.saveRecord(this, record.copy(verified = true))
                        android.widget.Toast.makeText(this, "Registro conferido e vinculado à página válida do PDF.", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNeutralButton("Abrir página PDF") { _, _ ->
                val manual = WorkshopLibraryV2.documents(this).firstOrNull { it.id == record.source.documentId }
                if (manual != null) startActivity(Intent(this, ManualPdfActivity::class.java).apply {
                    data = Uri.parse(manual.uri); putExtra("title", manual.name); putExtra("page", record.source.page)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
            }
            .setNegativeButton("Fechar", null).show()
    }

    private fun showRepairCaseHistory() {
        val cases = WorkshopLibraryV2.cases(this).sortedByDescending { it.updatedAt }
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
        panel.addView(makeButton("＋  Nova ficha com medições e anexos", true).apply {
            setOnClickListener { showNewRepairCase() }
        })
        cases.forEach { item ->
            panel.addView(makeButton("${item.dtc.ifBlank { "Sem DTC" }} • ${item.vehicle} • ${item.measurements.size} medições • ${item.attachmentUris.size} anexos", false).apply {
                setOnClickListener { showRepairCaseDetail(item) }
            })
        }
        android.app.AlertDialog.Builder(this).setTitle("Histórico de reparações").setView(ScrollView(this).apply { addView(panel) })
            .setPositiveButton("Fechar", null).show()
    }

    private fun showRepairCaseDetail(item: WorkshopLibraryV2.RepairCase) {
        val measurements = if (item.measurements.isEmpty()) "Nenhuma medição registrada." else item.measurements.joinToString("\n") {
            "${it.name}: ${it.value} ${it.unit} • ${it.condition}" +
                (it.sourcePage?.let { page -> " • PDF p. $page" } ?: "") +
                (it.expectedRange.takeIf { value -> value.isNotBlank() }?.let { value -> " • Referência: $value" } ?: "")
        }
        val message = "Veículo: ${item.vehicle}\nDTC: ${item.dtc.ifBlank { "—" }}\n\nReclamação: ${item.complaint}\n\nCausa confirmada: ${item.causeConfirmed}\n\nReparo executado: ${item.repairPerformed}\n\nMedições:\n$measurements\n\nAnexos: ${item.attachmentUris.size}"
        android.app.AlertDialog.Builder(this).setTitle("Ficha de reparação").setMessage(message)
            .setNeutralButton(if (item.attachmentUris.isNotEmpty()) "Ver anexos" else "Sem anexos") { _, _ ->
                if (item.attachmentUris.isNotEmpty()) {
                    val labels = item.attachmentUris.mapIndexed { index, raw ->
                        val uri = Uri.parse(raw)
                        "${index + 1}. ${uri.lastPathSegment ?: "Evidência"}"
                    }.toTypedArray()
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Evidências anexadas")
                        .setItems(labels) { _, which ->
                            val uri = Uri.parse(item.attachmentUris[which])
                            runCatching {
                                val view = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, contentResolver.getType(uri) ?: "*/*")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                startActivity(view)
                            }.onFailure {
                                Toast.makeText(this, "Não foi possível abrir o anexo: ${it.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                        .setNegativeButton("Fechar", null)
                        .show()
                }
            }.setPositiveButton("Fechar", null).show()
    }

    private fun showNewRepairCase() {
        pendingRepairAttachments.clear()
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
        fun input(hintText: String, lines: Int = 1) = EditText(this).apply {
            hint = hintText; minLines = lines; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            background = rounded(Color.rgb(10, 17, 33), 10, Color.rgb(47, 65, 94), 1); setPadding(dp(10), dp(7), dp(10), dp(7))
        }
        val dtc = input("DTC")
        val complaint = input("Reclamação / condições de ocorrência", 2)
        val cause = input("Causa confirmada por evidência", 2)
        val repair = input("Reparo executado / responsável", 2)
        val measure = input("Uma medição por linha: nome = valor unidade; condição; página PDF", 4)
        val expected = input("Faixa esperada copiada da fonte (opcional)", 2)
        val attachmentButton = makeButton("＋  Anexar fotos, PDF ou evidências", false).apply {
            setOnClickListener {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                startActivityForResult(pick, requestRepairAttachment)
            }
        }
        listOf(dtc, complaint, cause, repair, measure, expected, attachmentButton).forEach { panel.addView(it) }
        android.app.AlertDialog.Builder(this).setTitle("Nova ficha de reparação").setView(ScrollView(this).apply { addView(panel) })
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar ficha") { _, _ ->
                val now = System.currentTimeMillis()
                val parsed = WorkshopLibraryV2.parseMeasurements(
                    measure.text.toString(), expected.text.toString()
                )
                val vehicle = selectedVehicle?.let { "${it.brand} ${it.model} ${selectedVehicleYear ?: ""} • ${it.engine} • ${it.transmission}" } ?: "Não identificado"
                WorkshopLibraryV2.saveCase(this, WorkshopLibraryV2.RepairCase(
                    java.util.UUID.randomUUID().toString(), dtc.text.toString().trim(), vehicle,
                    complaint.text.toString().trim(), cause.text.toString().trim(), repair.text.toString().trim(),
                    parsed, pendingRepairAttachments.toList(), now, now
                ))
                pendingRepairAttachments.clear()
                android.widget.Toast.makeText(this, "Ficha e evidências salvas localmente.", android.widget.Toast.LENGTH_LONG).show()
            }.show()
    }

    override fun onResume() {
        super.onResume()
        if (pendingInstallFile != null) {
            val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls()
            if (canInstall) {
                updateButton.text = "↻   Verificar atualizações"
                updateButton.setOnClickListener { checkForUpdates(silent = false) }
                installPendingUpdate()
            } else {
                updateButton.text = "Instalar atualização baixada"
                updateButton.setOnClickListener { installPendingUpdate() }
            }
        }
    }

    private fun hasBluetoothPermissions(): Boolean = Build.VERSION.SDK_INT < 31 ||
        checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 31 && !hasBluetoothPermissions()) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 701)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 701) {
            if (hasBluetoothPermissions()) loadPairedDevices()
            else showStatus("Permissão Bluetooth negada. Autorize para localizar o ELM327.", false)
        }
    }

    @Suppress("MissingPermission")
    private fun loadPairedDevices() {
        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissionIfNeeded()
            return
        }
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
                obdClient.connect(device)
                val init = listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0", "ATAT1", "ATST64")
                init.forEach { command(it) }
                // Descobre somente os blocos anunciados pela ECU e repete o primeiro mapa
                // uma vez, pois alguns ELM clonados precisam de uma segunda consulta após ATSP0.
                val discovered = linkedSetOf<Int>()
                var basePid = 0x00
                for (blockIndex in 0 until 3) {
                    var block = runCatching {
                        Elm327Protocol.supportedPids(command("01%02X".format(basePid)), basePid)
                    }.getOrDefault(emptySet())
                    if (basePid == 0x00 && block.isEmpty()) {
                        Thread.sleep(450)
                        block = runCatching {
                            Elm327Protocol.supportedPids(command("0100"), 0x00)
                        }.getOrDefault(emptySet())
                    }
                    discovered.addAll(block)
                    val nextBlockPid = basePid + 0x20
                    if (block.isEmpty() || nextBlockPid !in block || basePid >= 0x40) break
                    basePid = nextBlockPid
                }
                supportedPids = discovered
                val adapterId = runCatching { command("ATI") }.getOrNull()
                val protocolDescription = runCatching { command("ATDP") }.getOrNull()
                val protocolNumber = runCatching { command("ATDPN") }.getOrNull()
                activeElmProtocolNumber = protocolNumber
                val adapterVoltage = runCatching { command("ATRV") }.getOrNull()
                val compatibility = AdapterCompatibility.from(
                    adapterId, protocolDescription, protocolNumber, adapterVoltage, supportedPids
                )
                val ecuIdentity = readEcuIdentity()
                lastEcuIdentity = ecuIdentity
                runOnUiThread {
                    showStatus("Conectado • ${device.name ?: "OBD2"}", true)
                    connectButton.text = "Desconectar"
                    connectButton.isEnabled = true
                    connectButton.setOnClickListener { disconnect() }
                    readButton.isEnabled = true
                    liveButton.isEnabled = true
                    liveButton.text = "◉   Iniciar monitoramento"
                    clearButton.isEnabled = true
                    append("Conexão estabelecida. Protocolo automático iniciado. " +
                        if (supportedPids.isEmpty()) "A ECU não informou os PIDs suportados; as leituras serão tentadas individualmente."
                        else "${supportedPids.size} PIDs suportados identificados.")
                    compatibilityText.text = compatibility.reportLines().joinToString("\n")
                    append("\nIDENTIFICAÇÃO AUTOMÁTICA DA ECU\n" + ecuIdentity.reportLines().joinToString("\n"))
                    append("\n" + compatibility.reportLines().joinToString("\n"))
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
        stopLiveMonitoring()
        executor.execute {
            closeConnection()
            runOnUiThread {
                stopLiveMonitoring()
                showStatus("Desconectado", false)
                connectButton.text = "Conectar ao OBD2"
                connectButton.isEnabled = true
                connectButton.setOnClickListener { connectSelected() }
                readButton.isEnabled = false
                liveButton.isEnabled = false
                clearButton.isEnabled = false
                compatibilityText.text = "COMPATIBILIDADE • desconectado\nConecte o adaptador para executar uma nova avaliação."
            }
        }
    }

    private fun closeConnection() {
        obdClient.disconnect()
    }

    private fun command(cmd: String): String = obdClient.command(cmd)

    /** Consulta identificação padrão OBD-II. Só registra valores efetivamente devolvidos pela ECU. */
    private fun readEcuIdentity(): Elm327Protocol.EcuIdentity {
        fun query(commandText: String): String = runCatching { command(commandText) }.getOrDefault("")
        val vin = Elm327Protocol.mode09AsciiRecords(query("0902"), 0x02).firstOrNull()
        val calibrationIds = Elm327Protocol.mode09AsciiRecords(query("0904"), 0x04)
        val cvns = Elm327Protocol.mode09HexRecords(query("0906"), 0x06)
        val ecuNames = Elm327Protocol.mode09AsciiRecords(query("090A"), 0x0A)
        return Elm327Protocol.EcuIdentity(
            vin = vin,
            calibrationIds = calibrationIds,
            calibrationVerificationNumbers = cvns,
            ecuNames = ecuNames
        )
    }

    private fun runCommand(cmd: String, label: String) {
        executor.execute {
            try {
                val result = command(cmd)
                runOnUiThread {
                    append("$label\n$result")
                    if (cmd == "04") {
                        faultStatus.text = if (DiagnosticReport.isClearAcknowledged(result)) "● ECU confirmou a solicitação de limpeza" else "● Limpeza não confirmada / rejeitada"
                        faultResult.text = "Resposta do adaptador: $result\n" + if (DiagnosticReport.isClearAcknowledged(result)) "Confirmação positiva recebida. Faça nova leitura: DTC permanentes podem continuar presentes." else "Não houve confirmação positiva; os códigos podem continuar presentes."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { append("Erro: ${e.message}"); if (cmd == "04") { faultStatus.text = "● Erro na limpeza"; faultResult.text = "Não foi possível confirmar a limpeza: ${e.message}" } }
            }
        }
    }

    private fun startGuidedDiagnosis() {
        val codesFound = Regex("\\b[PCBU][0-9A-F]{4}\\b")
            .findAll(faultResult.text.toString().uppercase())
            .map { it.value }
            .distinct()
            .toList()
        if (codesFound.isEmpty()) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Diagnóstico guiado")
                .setMessage("Faça uma leitura de falhas primeiro. O guia precisa de um código DTC para montar uma sequência de verificações.")
                .setPositiveButton("Fechar", null).show()
            return
        }
        fun openGuide(code: String) {
            val plan = DiagnosticGuide.create(code, selectedVehicle)
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(8), dp(20), dp(8))
            }
            val progress = TextView(this).apply {
                textSize = 11f
                setTextColor(Color.rgb(72, 220, 255))
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            val heading = TextView(this).apply {
                textSize = 17f
                setTextColor(Color.WHITE)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setPadding(0, dp(10), 0, dp(8))
            }
            val instruction = TextView(this).apply {
                textSize = 14f
                setTextColor(Color.rgb(220, 230, 244))
                setLineSpacing(dp(3).toFloat(), 1f)
                setPadding(0, dp(4), 0, dp(12))
            }
            val expected = TextView(this).apply {
                textSize = 13f
                setTextColor(Color.rgb(145, 210, 255))
                setLineSpacing(dp(2).toFloat(), 1f)
                setPadding(0, dp(8), 0, dp(12))
            }
            val context = TextView(this).apply {
                textSize = 11f
                setTextColor(Color.rgb(255, 196, 112))
                setLineSpacing(dp(2).toFloat(), 1f)
                setPadding(0, dp(8), 0, dp(4))
            }
            panel.addView(progress)
            panel.addView(heading)
            panel.addView(instruction)
            panel.addView(expected)
            panel.addView(context)
            val scroll = ScrollView(this).apply { addView(panel) }
            var index = 0
            val dialog = android.app.AlertDialog.Builder(this)
                .setTitle("Aurora • Diagnóstico guiado")
                .setView(scroll)
                .setNegativeButton("Fechar", null)
                .setNeutralButton("Anterior", null)
                .setPositiveButton("Próxima etapa", null)
                .create()
            fun renderStep() {
                val step = plan.steps[index]
                progress.text = "ETAPA ${index + 1} DE ${plan.steps.size}  •  ${plan.code}"
                heading.text = step.title
                instruction.text = step.instruction
                expected.text = "O QUE CONFERIR\n${step.expected}"
                context.text = "DTC: ${plan.code} — ${plan.faultTitle}\nCausas possíveis (não confirmadas): ${plan.possibleCauses}\nAplicação: ${plan.applicability}" + (plan.sourceReference?.let { "\nReferência do manual: $it" } ?: "") + "\n\n${plan.replacementRule}"
                dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).isEnabled = index > 0
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).text =
                    if (index == plan.steps.lastIndex) "Concluir" else "Próxima etapa"
                scroll.scrollTo(0, 0)
            }
            dialog.setOnShowListener {
                dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                    if (index > 0) { index--; renderStep() }
                }
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    if (index < plan.steps.lastIndex) {
                        index++
                        renderStep()
                    } else {
                        append("Diagnóstico guiado concluído para ${plan.code}. Registre as medições e evidências no Modo oficina; nenhuma peça foi indicada para troca sem confirmação.")
                        dialog.dismiss()
                    }
                }
                renderStep()
            }
            dialog.show()
        }
        if (codesFound.size == 1) {
            openGuide(codesFound.first())
        } else {
            android.app.AlertDialog.Builder(this)
                .setTitle("Escolha o código para investigar")
                .setItems(codesFound.toTypedArray()) { _, which -> openGuide(codesFound[which]) }
                .setNegativeButton("Cancelar", null).show()
        }
    }

    private fun readFaultCodes() {
        if (BuildConfig.DEMO_MODE) {
            val list = demoCodes.toList()
            faultStatus.text = "● Leitura simulada concluída"
            faultResult.text = if (list.isEmpty()) "Nenhum código simulado." else list.joinToString("\n") { "${it.first} — ${it.second}" }
            append(if (list.isEmpty()) "SIMULAÇÃO: nenhum código de falha ativo." else "SIMULAÇÃO • CÓDIGOS DE FALHA:\n" + list.joinToString("\n") { "${it.first} — ${it.second}" } + "\n\nEstes códigos são fictícios e servem apenas para testar a interface.")
            return
        }
        faultStatus.text = "● Lendo códigos..."
        faultResult.text = "Aguardando resposta do adaptador."
        readButton.isEnabled = false
        executor.execute {
            try {
                val readings = listOf(
                    Triple("Confirmadas (03)", 3, "43"),
                    Triple("Pendentes (07)", 7, "47"),
                    Triple("Permanentes (0A)", 10, "4A")
                ).map { (label, mode, marker) ->
                    val raw = runCatching { command("%02X".format(mode)) }.getOrElse { "NO DATA" }
                    DiagnosticReport.parse(label, mode, marker, raw)
                }

                val vehicleLabel = selectedVehicle?.let { "${it.brand} ${it.model} ${selectedVehicleYear ?: "ano não informado"} • ${it.engine} • ${it.transmission}" } ?: "Veículo não selecionado"
                val obdStatus = runCatching {
                    DiagnosticReport.parseObdStatus(command("0101"))
                }.getOrNull()
                val genericReport = DiagnosticReport.format(readings, vehicleLabel, obdStatus)
                val freezeFrame = buildString {
                    fun frame(pid: Int, count: Int = 1): List<Int>? =
                        runCatching { Elm327Protocol.mode02Payload(command("02%02X00".format(pid)), pid, count) }.getOrNull()
                    frame(0x02, 2)?.let {
                        append("DTC associado ao freeze frame: ${Elm327Protocol.decodeDtcPair(it[0], it[1]) ?: "não informado"}\n")
                    }
                    frame(0x04)?.firstOrNull()?.let { append("Carga calculada no freeze frame: %.1f%%\n".format(it * 100.0 / 255.0)) }
                    frame(0x05)?.firstOrNull()?.let { append("Temperatura do arrefecimento no freeze frame: ${it - 40} °C\n") }
                    frame(0x0C, 2)?.let { append("RPM no freeze frame: %.0f rpm\n".format((it[0] * 256 + it[1]) / 4.0)) }
                    frame(0x0D)?.firstOrNull()?.let { append("Velocidade no freeze frame: $it km/h\n") }
                    frame(0x0F)?.firstOrNull()?.let { append("Temperatura do ar admitido no freeze frame: ${it - 40} °C\n") }
                }
                val ecuIdentity = lastEcuIdentity ?: readEcuIdentity().also { lastEcuIdentity = it }
                val identity = ecuIdentity.reportLines()
                val vehicleNotes = selectedVehicle?.let { FreemontKnowledge.report(it, selectedVehicleYear) }.orEmpty()
                val report = buildString {
                    append(genericReport)
                    if (freezeFrame.isNotBlank()) {
                        append("\nDADOS CONGELADOS (FREEZE FRAME)\n")
                        append(freezeFrame)
                    } else {
                        append("\nFreeze frame: a ECU não forneceu dados para os parâmetros consultados.\n")
                    }
                    append("\nIDENTIFICAÇÃO AUTOMÁTICA DA ECU (OBD-II / MODE 09)\n")
                    identity.forEach { append("$it\n") }
                    if (ecuIdentity.vin == null && ecuIdentity.calibrationIds.isEmpty() &&
                        ecuIdentity.calibrationVerificationNumbers.isEmpty() && ecuIdentity.ecuNames.isEmpty()) {
                        append("A ECU/adaptador não disponibilizou VIN, CAL ID, CVN ou nome do módulo.\n")
                    }
                    if (vehicleNotes.isNotBlank()) append("\n$vehicleNotes")
                }
                val saved = runCatching {
                    val dir = File(filesDir, "diagnostics").apply { mkdirs() }
                    val file = File(dir, "scan-${System.currentTimeMillis()}.txt")
                    file.writeText(report)
                    file
                }.getOrNull()
                runOnUiThread {
                    lastSavedDiagnostic = saved
                    faultStatus.text = "● Leitura concluída"
                    faultResult.text = report
                    readButton.isEnabled = true
                    append(report)
                    append(if (saved != null) "Relatório salvo no histórico local: ${saved.name}" else "Não foi possível salvar o relatório local.")
                }
            } catch (e: Exception) {
                runOnUiThread { faultStatus.text = "● Erro na leitura"; faultResult.text = "Falha ao ler DTC: ${e.message}"; readButton.isEnabled = true; append("Falha ao ler DTC: ${e.message}") }
            }
        }
    }

    private fun showWorkshopMode() {
        val dir = File(filesDir, "diagnostics")
        val scans = dir.listFiles()?.filter { it.isFile && it.name.startsWith("scan-") && it.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
        val sourceReport = scans.firstOrNull()?.let { file ->
            runCatching { file.readText() }.getOrNull()
        } ?: if (BuildConfig.DEMO_MODE && faultResult.text.isNotBlank() &&
            !faultResult.text.startsWith("Nenhuma leitura")) faultResult.text else null
        if (sourceReport == null) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Modo oficina")
                .setMessage("Ainda não existe uma leitura para anexar. Faça primeiro uma leitura de falhas; depois volte aqui para montar o relatório.")
                .setPositiveButton("Fechar", null).show()
            return
        }
        val sourceFile = scans.firstOrNull()
        val dateFormat = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale("pt", "BR"))
        val sourceDate = sourceFile?.lastModified()?.let { dateFormat.format(java.util.Date(it)) } ?: "Demonstração"
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        fun field(label: String, hint: String, inputType: Int = android.text.InputType.TYPE_CLASS_TEXT): EditText {
            form.addView(TextView(this).apply {
                text = label
                textSize = 11f
                setTextColor(Color.rgb(72, 220, 255))
                setPadding(0, dp(9), 0, dp(4))
            })
            return EditText(this).apply {
                this.hint = hint
                this.inputType = inputType
                textSize = 14f
                setTextColor(Color.WHITE)
                setHintTextColor(Color.rgb(145, 163, 190))
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = rounded(Color.rgb(10, 17, 33), 10, Color.rgb(47, 65, 94), 1)
                form.addView(this, LinearLayout.LayoutParams(-1, dp(46)))
            }
        }
        val mileage = field("QUILOMETRAGEM (KM)", "Ex.: 145000", android.text.InputType.TYPE_CLASS_NUMBER)
        val complaint = field("RECLAMAÇÃO DO CLIENTE", "Descreva o sintoma informado")
        val service = field("SERVIÇO / INSPEÇÃO REALIZADA", "O que foi verificado ou executado?")
        val notes = field("OBSERVAÇÕES DO MECÂNICO", "Medições, peças, recomendações...")
        val technician = field("RESPONSÁVEL / OFICINA", "Nome do técnico ou oficina")
        val scroll = ScrollView(this).apply { addView(form) }
        android.app.AlertDialog.Builder(this)
            .setTitle("Modo oficina • dados complementares")
            .setMessage("Leitura selecionada: $sourceDate\nPreencha o que souber. Os campos podem ficar em branco.")
            .setView(scroll)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Gerar e compartilhar", null)
            .create().apply {
                setOnShowListener {
                    getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
                        val vehicle = "Conforme veículo registrado no cabeçalho da leitura original"
                        val workshopReport = buildString {
                            append("AURORA OBD2 | RELATÓRIO TÉCNICO PARA OFICINA\n")
                            append("==================================================\n")
                            append("Gerado em: ${dateFormat.format(java.util.Date())}\n")
                            append("Leitura de origem: $sourceDate\n")
                            append("Veículo selecionado no app: $vehicle\n")
                            append("Quilometragem: ${mileage.text.toString().trim().ifBlank { "Não informada" }} km\n")
                            append("Responsável / oficina: ${technician.text.toString().trim().ifBlank { "Não informado" }}\n")
                            append("Tipo de relatório: ${if (BuildConfig.DEMO_MODE) "DEMONSTRAÇÃO — DADOS FICTÍCIOS" else "DIAGNÓSTICO OBD-II"}\n\n")
                            append("1. RECLAMAÇÃO DO CLIENTE\n")
                            append(complaint.text.toString().trim().ifBlank { "Não informada" })
                            append("\n\n2. SERVIÇO / INSPEÇÃO REALIZADA\n")
                            append(service.text.toString().trim().ifBlank { "Não informado" })
                            append("\n\n3. OBSERVAÇÕES DO MECÂNICO\n")
                            append(notes.text.toString().trim().ifBlank { "Nenhuma observação registrada" })
                            append("\n\n4. RESULTADO TÉCNICO DA LEITURA\n")
                            append("--------------------------------------------------\n")
                            append(sourceReport.trim())
                            append("\n\n==================================================\n")
                            append("IMPORTANTE: este documento registra respostas recebidas pelo diagnóstico OBD-II. A ausência de um código não garante ausência de defeito; a cobertura depende do módulo, protocolo e adaptador. Códigos indicam condições detectadas e não substituem testes, medições e avaliação técnica. Apagar códigos não corrige a causa da falha.\n")
                            if (BuildConfig.DEMO_MODE) append("\nATENÇÃO: esta cópia foi gerada em MODO DEMONSTRAÇÃO. Os dados de falhas são simulados e não devem ser usados para diagnóstico ou reparo de um veículo real.\n")
                        }
                        val output = runCatching {
                            dir.mkdirs()
                            File(dir, "oficina-$stamp.txt").apply { writeText(workshopReport) }
                        }.getOrNull()
                        if (output == null) {
                            Toast.makeText(this@MainActivity, "Não foi possível criar o relatório.", Toast.LENGTH_LONG).show()
                            return@setOnClickListener
                        }
                        dismiss()
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                this@MainActivity,
                                "${BuildConfig.APPLICATION_ID}.fileprovider",
                                output
                            )
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Aurora OBD2 • Relatório técnico de oficina")
                                putExtra(Intent.EXTRA_TEXT, "Segue o relatório técnico gerado pelo Aurora OBD2.\nArquivo: ${output.name}")
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(Intent.createChooser(send, "Compartilhar relatório da oficina"))
                        }.onFailure {
                            Toast.makeText(this@MainActivity, "Relatório salvo, mas não foi possível abrir o compartilhamento: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }.show()
    }

    private fun showFreemontTechnicalLibrary() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        val scope = TextView(this).apply {
            text = "BASE EXTRAÍDA DOS MANUAIS TÉCNICOS DA FREEMONT 2.4 16V DUAL VVT E DO CONJUNTO PCM / 41TE-GPEC. O índice contém 257 registros e 253 códigos distintos, com referência ao arquivo e à página PDF."
            textSize = 11f
            setTextColor(Color.rgb(190, 207, 229))
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(0, 0, 0, dp(8))
        }
        val search = EditText(this).apply {
            hint = "Pesquisar código ou descrição (ex.: P0706)"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(145, 163, 190))
            background = rounded(Color.rgb(10, 17, 33), 12, Color.rgb(47, 65, 94), 1)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val count = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.rgb(72, 220, 255))
            setPadding(0, dp(8), 0, dp(6))
        }
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(scope)
        panel.addView(makeButton("📦  Importar pacote completo (ZIP • 80 PDFs)", true).apply { setOnClickListener { importWorkshopManualZip() } })
        panel.addView(makeButton("＋  Importar manual PDF individual", false).apply { setOnClickListener { importWorkshopManual() } })
        panel.addView(makeButton("▤  Ver manuais importados", false).apply { setOnClickListener { showImportedManuals() } })
        panel.addView(makeButton("⌕  Diagramas elétricos por sistema / componente", true).apply { setOnClickListener { showWiringDiagramLibrary() } })
        panel.addView(makeButton("＋  Cadastrar procedimento / diagrama / valor / localização", false).apply { setOnClickListener { showAddTechnicalRecord() } })
        panel.addView(makeButton("▣  Histórico de reparações e evidências", false).apply { setOnClickListener { showRepairCaseHistory() } })
        panel.addView(search)
        panel.addView(count)
        panel.addView(results)
        val scroll = ScrollView(this).apply { addView(panel) }
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Aurora • Biblioteca técnica")
            .setView(scroll)
            .setPositiveButton("Fechar", null)
            .create()

        fun render(query: String) {
            results.removeAllViews()
            val filtered = FreemontWorkshopDatabase.search(query)
            val extraRecords = WorkshopLibraryV2.search(this, query, profile = selectedVehicle, year = selectedVehicleYear)
            count.text = (filtered.size + extraRecords.size).toString() + " registro(s) encontrado(s) • DTC + biblioteca ampliada"
            if (filtered.isEmpty() && extraRecords.isEmpty()) {
                results.addView(TextView(this).apply {
                    text = "Nenhum registro encontrado. Preserve o código bruto e confirme o manual correto para o veículo."
                    textSize = 12f
                    setTextColor(Color.WHITE)
                    setPadding(0, dp(12), 0, dp(12))
                })
            }
            extraRecords.take(60).forEach { record ->
                results.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(11), dp(9), dp(11), dp(9))
                    background = rounded(Color.rgb(17, 25, 44), 12, Color.rgb(47, 65, 94), 1)
                    isClickable = true; isFocusable = true
                    setOnClickListener { showTechnicalRecord(record) }
                    addView(TextView(this@MainActivity).apply {
                        text = "${record.kind.name} • ${record.system} • ${if (record.verified) "REVISADO" else "PENDENTE"}"
                        textSize = 10f; setTextColor(if (record.verified) Color.rgb(72, 220, 255) else Color.rgb(255, 196, 112))
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = record.title; textSize = 12f; setTextColor(Color.WHITE); setPadding(0, dp(4), 0, dp(2))
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = "${record.source.fileName} • PDF p. ${record.source.page}"
                        textSize = 10f; setTextColor(Color.rgb(145, 163, 190))
                    })
                }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
            }
            filtered.take(60).forEach { item ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(11), dp(9), dp(11), dp(9))
                    background = rounded(Color.rgb(17, 25, 44), 12, Color.rgb(47, 65, 94), 1)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        android.app.AlertDialog.Builder(this@MainActivity)
                            .setTitle(item.code)
                            .setMessage(
                                item.description + "\n\n" +
                                "REFERÊNCIA: " + item.sourceFile + "\nPágina PDF: " + item.pdfPage + "\n" +
                                "ESCOPO DOCUMENTAL: " + item.system + "\n\n" +
                                "Esta tela mostra o título DTC indexado no manual. Consulte a página indicada para teoria de operação, condições de monitoramento, causas possíveis, testes e diagramas. A descrição isolada não confirma componente defeituoso e não autoriza substituição."
                            )
                            .setPositiveButton("Abrir ficha de reparação") { _, _ -> showRepairWorksheet(item) }
                            .setNeutralButton("Abrir página no PDF") { _, _ ->
                                val manual = WorkshopLibraryV2.documents(this@MainActivity)
                                    .firstOrNull { it.name.equals(item.sourceFile, true) || it.name.contains(item.sourceFile, true) || item.sourceFile.contains(it.name, true) }
                                if (manual == null) {
                                    android.widget.Toast.makeText(this@MainActivity, "Importe o PDF de origem para abrir a página indicada.", android.widget.Toast.LENGTH_LONG).show()
                                } else {
                                    startActivity(Intent(this@MainActivity, ManualPdfActivity::class.java).apply {
                                        data = Uri.parse(manual.uri); putExtra("title", manual.name)
                                        putExtra("page", item.pdfPage); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    })
                                }
                            }
                            .setNegativeButton("Fechar", null)
                            .show()
                    }
                }
                row.addView(TextView(this).apply {
                    text = item.code + "  •  " + item.system
                    textSize = 10f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setTextColor(Color.rgb(72, 220, 255))
                })
                row.addView(TextView(this).apply {
                    text = item.description
                    textSize = 12f
                    setTextColor(Color.WHITE)
                    setPadding(0, dp(4), 0, dp(2))
                })
                row.addView(TextView(this).apply {
                    text = item.sourceFile + " • PDF p. " + item.pdfPage + "  ›"
                    textSize = 10f
                    setTextColor(Color.rgb(145, 163, 190))
                })
                results.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
            }
            if (filtered.size > 60 || extraRecords.size > 60) {
                results.addView(TextView(this).apply {
                    text = "Refine a busca para visualizar os demais registros."
                    textSize = 11f
                    setTextColor(Color.rgb(255, 196, 112))
                    setPadding(0, dp(8), 0, dp(8))
                })
            }
            if (filtered.isNotEmpty()) {
                results.addView(TextView(this).apply {
                    text = "ATENÇÃO: a documentação indexada é específica para a configuração indicada nos próprios manuais. Confirme VIN, ano, mercado, motor, transmissão e calibração. O índice não significa que o adaptador atual consiga acessar o módulo nem que todos os códigos sejam suportados pela ECU do seu veículo."
                    textSize = 10f
                    setTextColor(Color.rgb(255, 196, 112))
                    setPadding(0, dp(10), 0, dp(12))
                    setLineSpacing(dp(2).toFloat(), 1f)
                })
            }
        }
        render("")
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render(s?.toString().orEmpty())
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        dialog.show()
    }

    private fun showWiringDiagramLibrary() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        val intro = TextView(this).apply {
            text = "ÍNDICE DE DIAGRAMAS ELÉTRICOS • FREEMONT 2.4 16V DUAL VVT. Pesquise por sistema, módulo, componente ou função. Os diagramas são desenhos de circuito; confirme a aplicação pelo VIN e pela configuração do veículo."
            textSize = 11f
            setTextColor(Color.rgb(190, 207, 229))
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(0, 0, 0, dp(8))
        }
        val search = EditText(this).apply {
            hint = "Ex.: ABS, CAN, bomba, partida, retrovisor..."
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(145, 163, 190))
            background = rounded(Color.rgb(10, 17, 33), 12, Color.rgb(47, 65, 94), 1)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val count = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.rgb(72, 220, 255))
            setPadding(0, dp(8), 0, dp(6))
        }
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(intro)
        panel.addView(search)
        panel.addView(count)
        panel.addView(rows)
        val scroll = ScrollView(this).apply { addView(panel) }
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Aurora • Diagramas elétricos")
            .setView(scroll)
            .setPositiveButton("Fechar", null)
            .create()

        fun render(query: String) {
            rows.removeAllViews()
            val found = FreemontWiringDiagramCatalog.search(query)
            count.text = "${found.size} diagrama(s) encontrado(s) • ${FreemontWiringDiagramCatalog.diagrams.size} indexados"
            if (found.isEmpty()) {
                rows.addView(TextView(this).apply {
                    text = "Nenhum diagrama corresponde à pesquisa."
                    textSize = 12f; setTextColor(Color.WHITE); setPadding(0, dp(12), 0, dp(12))
                })
            }
            found.forEach { diagram ->
                val imported = WorkshopLibraryV2.documents(this).firstOrNull {
                    it.name.equals(diagram.fileName, true) ||
                        it.name.substringAfterLast('/').equals(diagram.fileName, true) ||
                        it.name.contains(diagram.fileName, true)
                }
                rows.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(11), dp(9), dp(11), dp(9))
                    background = rounded(Color.rgb(17, 25, 44), 12, Color.rgb(47, 65, 94), 1)
                    addView(TextView(this@MainActivity).apply {
                        text = diagram.system + " • PDF • ${diagram.pages} pág."
                        textSize = 10f; setTextColor(Color.rgb(72, 220, 255))
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = diagram.title
                        textSize = 13f; typeface = android.graphics.Typeface.DEFAULT_BOLD
                        setTextColor(Color.WHITE); setPadding(0, dp(4), 0, dp(3))
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = "Componentes: " + diagram.components.joinToString(" • ")
                        textSize = 10f; setTextColor(Color.rgb(190, 207, 229))
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = if (imported != null) "PDF importado • toque para abrir" else "PDF não importado • importe o ZIP/manual para abrir"
                        textSize = 10f
                        setTextColor(if (imported != null) Color.rgb(72, 220, 255) else Color.rgb(255, 196, 112))
                        setPadding(0, dp(5), 0, 0)
                    })
                    isClickable = imported != null
                    isFocusable = imported != null
                    if (imported != null) setOnClickListener {
                        startActivity(Intent(this@MainActivity, ManualPdfActivity::class.java).apply {
                            data = Uri.parse(imported.uri)
                            putExtra("title", imported.name)
                            putExtra("page", 1)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        })
                    }
                }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
            }
        }
        render("")
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render(s?.toString().orEmpty())
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        dialog.show()
    }

    private fun showRepairWorksheet(entry: FreemontWorkshopDatabase.Entry) {
        val vehicleDescription = selectedVehicle?.let {
            "${it.brand} ${it.model} ${selectedVehicleYear ?: "ano não informado"} • ${it.engine} • ${it.transmission}"
        } ?: "Veículo não identificado"
        val procedure = RepairProcedureLibrary.forEntry(entry, vehicleDescription)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        val intro = TextView(this).apply {
            text = procedure.title + "\n" + procedure.system + "\n\nFONTE: " +
                procedure.sourceFile + " • página PDF " + procedure.pdfPage +
                "\n\n" + procedure.applicabilityWarning +
                "\n\nA ficha organiza a investigação e coleta evidências. Ela não substitui o procedimento OEM completo; use a página indicada para obter pinagem, condições e valores de teste."
            textSize = 11f
            setTextColor(Color.rgb(190, 207, 229))
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(0, 0, 0, dp(12))
        }
        panel.addView(intro)
        val evidenceFields = linkedMapOf<String, EditText>()
        procedure.steps.forEachIndexed { index, step ->
            panel.addView(TextView(this).apply {
                text = "${index + 1}. ${step.title}"
                textSize = 13f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(Color.rgb(72, 220, 255))
                setPadding(0, dp(10), 0, dp(5))
            })
            panel.addView(TextView(this).apply {
                text = step.instruction + "\n\nRegistrar: " + step.evidencePrompt
                textSize = 11f
                setTextColor(Color.rgb(205, 215, 231))
                setLineSpacing(dp(2).toFloat(), 1f)
            })
            val field = EditText(this).apply {
                hint = "Resultado / medição / evidência desta etapa"
                setTextColor(Color.WHITE)
                setHintTextColor(Color.rgb(145, 163, 190))
                minLines = 2
                gravity = android.view.Gravity.TOP
                background = rounded(Color.rgb(10, 17, 33), 10, Color.rgb(47, 65, 94), 1)
                setPadding(dp(10), dp(8), dp(10), dp(8))
            }
            evidenceFields[step.id] = field
            panel.addView(field, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(5)
                bottomMargin = dp(8)
            })
        }
        val scroll = ScrollView(this).apply { addView(panel) }
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Aurora • Ficha de reparação ${entry.code}")
            .setView(scroll)
            .setNegativeButton("Fechar", null)
            .setPositiveButton("Salvar ficha", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val report = buildString {
                    append("AURORA • FICHA DE REPARAÇÃO\n")
                    append("DTC: ${procedure.code} — ${procedure.title}\n")
                    append("Sistema: ${procedure.system}\n")
                    append("Veículo: ${vehicleDescription}\n")
                    append("Fonte: ${procedure.sourceFile} • PDF p. ${procedure.pdfPage}\n")
                    append("Data: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())}\n\n")
                    append(procedure.applicabilityWarning + "\n\n")
                    procedure.steps.forEachIndexed { index, step ->
                        append("${index + 1}. ${step.title}\n")
                        append(step.instruction + "\n")
                        append("Evidência: " + (evidenceFields[step.id]?.text?.toString()?.trim().orEmpty().ifBlank { "Não registrada" }) + "\n\n")
                    }
                    append("NOTA: ficha de apoio; não contém valores/pinagem OEM inventados. Consultar o manual original e confirmar aplicação pelo VIN.\n")
                }
                runCatching {
                    val dir = File(filesDir, "repair-worksheets").apply { mkdirs() }
                    val file = File(dir, "reparo-${entry.code}-${System.currentTimeMillis()}.txt")
                    file.writeText(report)
                    file
                }.onSuccess { file ->
                    append("Ficha de reparação salva localmente: ${file.name}")
                    android.widget.Toast.makeText(this, "Ficha salva no histórico local", android.widget.Toast.LENGTH_LONG).show()
                    dialog.dismiss()
                }.onFailure { error ->
                    android.widget.Toast.makeText(this, "Falha ao salvar ficha: ${error.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
        dialog.show()
    }

    private fun showTechnicalBulletins() {
        val profile = selectedVehicle
        val year = selectedVehicleYear
        val bulletins = TechnicalBulletinDatabase.matches(profile, year)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val search = EditText(this).apply {
            hint = "Buscar por sintoma, DTC ou número do boletim"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(145, 163, 190))
            background = rounded(Color.rgb(10, 17, 33), 12, Color.rgb(47, 65, 94), 1)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val resultCount = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.rgb(72, 220, 255))
            setPadding(0, dp(8), 0, dp(6))
        }
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(search)
        panel.addView(resultCount)
        panel.addView(results)
        val scroll = ScrollView(this).apply { addView(panel) }
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Aurora • Banco de boletins técnicos")
            .setView(scroll)
            .setPositiveButton("Fechar", null)
            .create()

        fun render(query: String) {
            results.removeAllViews()
            val filtered = TechnicalBulletinDatabase.search(profile, year, query)
            resultCount.text = if (profile == null || year == null) {
                "Selecione marca, modelo e ano para filtrar a aplicação."
            } else {
                "${profile.brand} ${profile.model} • ${year} • ${filtered.size} boletim(ns) compatível(is)"
            }
            if (filtered.isEmpty()) {
                results.addView(TextView(this).apply {
                    text = if (bulletins.isEmpty()) {
                        "Nenhum boletim desta base foi confirmado para a seleção atual. Isso não significa que não existam comunicados para o veículo. A base inicial contém documentos Dodge Journey e não transfere automaticamente aplicações para Fiat Freemont."
                    } else "Nenhum resultado para essa busca."
                    textSize = 13f
                    setTextColor(Color.rgb(220, 230, 244))
                    setPadding(0, dp(12), 0, dp(12))
                })
            }
            filtered.forEach { item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = rounded(Color.rgb(17, 25, 44), 14, Color.rgb(47, 65, 94), 1)
                }
                card.addView(TextView(this).apply {
                    text = "${item.id} • ${item.date}  |  ${item.system}"
                    textSize = 10f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setTextColor(Color.rgb(72, 220, 255))
                })
                card.addView(TextView(this).apply {
                    text = item.title
                    textSize = 15f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    setPadding(0, dp(5), 0, dp(5))
                })
                card.addView(TextView(this).apply {
                    text = "SINTOMA: ${item.symptom}\n\nAPLICAÇÃO: ${item.applicability}\n\nDTCs relacionados: ${item.dtcs.joinToString().ifBlank { "Não especificados no boletim" }}\n\nORIENTAÇÃO: ${item.action}"
                    textSize = 12f
                    setTextColor(Color.rgb(210, 222, 239))
                    setLineSpacing(dp(2).toFloat(), 1f)
                })
                val source = TextView(this).apply {
                    text = "↗  Abrir fonte: ${item.sourceLabel}"
                    textSize = 12f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setTextColor(Color.rgb(100, 205, 255))
                    setPadding(0, dp(10), 0, dp(2))
                    setOnClickListener {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.sourceUrl))) }
                            .onFailure { Toast.makeText(this@MainActivity, "Não foi possível abrir a fonte.", Toast.LENGTH_SHORT).show() }
                    }
                }
                card.addView(source)
                results.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(9)
                })
            }
            if (filtered.isNotEmpty()) {
                results.addView(TextView(this).apply {
                    text = "IMPORTANTE: o boletim é uma referência do fabricante, não uma confirmação de defeito nem autorização automática de reparo. Confirme VIN, data de fabricação, motor, transmissão, mercado, opcionais e revisões/substituições do documento. Boletins dos EUA podem não representar cobertura de garantia no Brasil."
                    textSize = 11f
                    setTextColor(Color.rgb(255, 196, 112))
                    setPadding(0, dp(8), 0, dp(12))
                })
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render(s?.toString().orEmpty())
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        render("")
        dialog.show()
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    }

    private fun showDiagnosticHistory() {
        val dir = File(filesDir, "diagnostics")
        val files = dir.listFiles()?.filter { it.isFile && it.name.startsWith("scan-") && it.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
        if (files.isEmpty()) {
            android.app.AlertDialog.Builder(this).setTitle("Saúde histórica do veículo")
                .setMessage("Ainda não há histórico suficiente. Faça leituras reais em momentos diferentes para comparar falhas e identificar recorrências. Leituras de demonstração não entram no histórico.")
                .setPositiveButton("Fechar", null).show()
            return
        }
        val snapshots = files.mapNotNull { file ->
            runCatching { file.readText() }.getOrNull()?.let { HealthHistory.Snapshot(file.lastModified(), it) }
        }
        val analysis = HealthHistory.analyze(snapshots)
        val summary = buildString {
            append("LEITURAS REGISTRADAS: ${analysis.totalScans}\n")
            append("FALHAS RECORRENTES: ${analysis.recurringCodes.size}\n\n")
            if (analysis.recurringCodes.isEmpty()) append("Nenhum código apareceu em mais de uma leitura salva. Isso não significa, por si só, que todos os módulos estejam sem falhas.\n")
            else {
                append("RECORRÊNCIAS\n")
                analysis.recurringCodes.forEach { item ->
                    append("• ${item.code}: ${item.occurrences} de ${analysis.totalScans} leituras")
                    append(" (primeira: ${item.firstSeen}; mais recente: ${item.lastSeen})\n")
                }
            }
            if (analysis.latestCodes.isNotEmpty() || analysis.previousCodes.isNotEmpty()) {
                append("\nCOMPARAÇÃO COM A LEITURA ANTERIOR\n")
                append("Novos códigos: ${analysis.newCodes.joinToString().ifBlank { "nenhum" }}\n")
                append("Não reapareceram: ${analysis.clearedSincePrevious.joinToString().ifBlank { "nenhum" }}\n")
                append("Continuam presentes: ${analysis.persistentCodes.joinToString().ifBlank { "nenhum" }}\n")
            }
            append("\nÚltima leitura: ${analysis.latestDate}")
            append("\n\nA comparação considera apenas códigos OBD registrados nos relatórios salvos. Não confirma reparo nem cobre módulos que o adaptador não conseguiu acessar.")
        }
        val labels = files.map { file ->
            val date = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale("pt", "BR")).format(java.util.Date(file.lastModified()))
            "$date • ${file.name}"
        }.toTypedArray()
        android.app.AlertDialog.Builder(this).setTitle("Saúde histórica do veículo")
            .setMessage(summary)
            .setPositiveButton("Ver leituras") { _, _ ->
                android.app.AlertDialog.Builder(this).setTitle("Leituras salvas")
                    .setItems(labels) { _, index ->
                        val report = runCatching { files[index].readText() }.getOrElse { "Não foi possível ler o relatório." }
                        android.app.AlertDialog.Builder(this).setTitle(labels[index])
                            .setMessage(report).setPositiveButton("Fechar", null).show()
                    }.setNegativeButton("Voltar", null).show()
            }.setNegativeButton("Fechar", null)
            .setNeutralButton("Pré/pós-reparo", null)
            .create().apply {
                setOnShowListener {
                    getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                        dismiss()
                        showRepairComparison(files)
                    }
                }
            }.show()
    }

    private fun showRepairComparison(files: List<File>) {
        if (files.size < 2) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Relatório pré e pós-reparo")
                .setMessage("É necessário ter pelo menos duas leituras reais salvas: uma antes e outra depois do reparo.")
                .setPositiveButton("Fechar", null).show()
            return
        }
        val labels = files.map { file ->
            val date = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale("pt", "BR"))
                .format(java.util.Date(file.lastModified()))
            "$date • ${file.name}"
        }.toTypedArray()
        android.app.AlertDialog.Builder(this)
            .setTitle("Selecione o diagnóstico ANTES do reparo")
            .setItems(labels) { _, beforeIndex ->
                val beforeFile = files[beforeIndex]
                val afterCandidates = files.filter { it.lastModified() > beforeFile.lastModified() }
                if (afterCandidates.isEmpty()) {
                    android.app.AlertDialog.Builder(this)
                        .setMessage("Não há uma leitura posterior à selecionada. Faça um novo diagnóstico depois do reparo.")
                        .setPositiveButton("Fechar", null).show()
                    return@setItems
                }
                val afterLabels = afterCandidates.map { file ->
                    val date = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale("pt", "BR"))
                        .format(java.util.Date(file.lastModified()))
                    "$date • ${file.name}"
                }.toTypedArray()
                android.app.AlertDialog.Builder(this)
                    .setTitle("Selecione o diagnóstico DEPOIS do reparo")
                    .setItems(afterLabels) { _, afterIndex ->
                        val afterFile = afterCandidates[afterIndex]
                        val beforeText = runCatching { beforeFile.readText() }.getOrElse { "" }
                        val afterText = runCatching { afterFile.readText() }.getOrElse { "" }
                        val comparison = HealthHistory.compareRepair(
                            HealthHistory.Snapshot(beforeFile.lastModified(), beforeText),
                            HealthHistory.Snapshot(afterFile.lastModified(), afterText)
                        )
                        val report = buildString {
                            append("AURORA OBD2 • RELATÓRIO PRÉ E PÓS-REPARO\n")
                            append("ANTES: ${comparison.beforeDate} • ${beforeFile.name}\n")
                            append("DEPOIS: ${comparison.afterDate} • ${afterFile.name}\n\n")
                            append("FALHAS QUE NÃO REAPARECERAM: ${comparison.resolvedCodes.joinToString().ifBlank { "nenhuma" }}\n")
                            append("FALHAS QUE CONTINUAM: ${comparison.persistentCodes.joinToString().ifBlank { "nenhuma" }}\n")
                            append("FALHAS NOVAS: ${comparison.newCodes.joinToString().ifBlank { "nenhuma" }}\n\n")
                            append("CÓDIGOS ANTES: ${comparison.beforeCodes.joinToString().ifBlank { "nenhum" }}\n")
                            append("CÓDIGOS DEPOIS: ${comparison.afterCodes.joinToString().ifBlank { "nenhum" }}\n\n")
                            append("Observação: um código ausente na leitura posterior não comprova, sozinho, que a causa foi corrigida. Confirme com teste de rodagem, condições equivalentes e nova leitura. A comparação cobre apenas códigos presentes nos relatórios selecionados.")
                        }
                        val saved = runCatching {
                            val dir = File(filesDir, "diagnostics").apply { mkdirs() }
                            File(dir, "repair-comparison-${System.currentTimeMillis()}.txt").apply { writeText(report) }
                        }.getOrNull()
                        val finalReport = report + if (saved != null) "\n\nRelatório comparativo salvo: ${saved.name}" else "\n\nNão foi possível salvar uma cópia do comparativo."
                        android.app.AlertDialog.Builder(this)
                            .setTitle("Resultado pré e pós-reparo")
                            .setMessage(finalReport)
                            .setPositiveButton("Fechar", null).show()
                    }.setNegativeButton("Cancelar", null).show()
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun decodeDtc(raw: String): List<String> =
        Elm327Protocol.decodeDtcs(raw, 3).map { "${it.code} — ${it.description}" }

    private fun toggleLiveMonitoring() {
        if (monitoringActive) {
            stopLiveMonitoring()
            append("Monitoramento ao vivo pausado.")
        } else {
            monitoringActive = true
            liveButton.text = "Ⅱ   Parar monitoramento"
            append("Monitoramento iniciado. Os parâmetros serão atualizados automaticamente.")
            mainHandler.removeCallbacks(monitorTask)
            readLiveData(logResult = true)
            mainHandler.postDelayed(monitorTask, 2500)
        }
    }

    private fun stopLiveMonitoring() {
        monitoringActive = false
        mainHandler.removeCallbacks(monitorTask)
        if (::liveButton.isInitialized) liveButton.text = "◉   Iniciar monitoramento"
    }

    private fun readLiveData(logResult: Boolean = true) {
        if (BuildConfig.DEMO_MODE) {
            val rpm = listOf(760, 785, 820, 910, 1450, 2200).random()
            val coolant = listOf(88, 91, 94, 96).random()
            val speed = listOf(0, 0, 12, 35, 58).random()
            val load = listOf(18, 24, 31, 42, 55).random()
            val map = listOf(29, 34, 41, 52).random()
            val throttle = listOf(12, 16, 21, 28).random()
            val shortTrim = listOf(-2.3, 0.8, 3.1, 5.4).random()
            val longTrim = listOf(-1.6, 1.2, 2.7).random()
            val intake = listOf(28, 31, 35, 39).random()
            val voltage = listOf("13.8 V", "14.1 V", "14.3 V", "14.5 V").random()
            setMetric("RPM", "$rpm")
            setMetric("Temperatura", "$coolant °C")
            setMetric("Velocidade", "$speed")
            setMetric("Tensão ECU", voltage)
            setMetric("Carga", "$load%")
            setMetric("MAP", "$map")
            val fuelPressure = listOf(330, 345, 352, 360, 370).random()
            setMetric("Pressão combustível", "$fuelPressure kPa")
            updateTelemetryChart("RPM", rpm.toFloat())
            updateTelemetryChart("Temperatura", coolant.toFloat())
            updateTelemetryChart("Tensão ECU", voltage.removeSuffix(" V").toFloatOrNull() ?: 14.1f)
            updateTelemetryChart("MAP", map.toFloat())
            updateTelemetryChart("Pressão combustível", fuelPressure.toFloat())
            if (logResult) append("""SIMULAÇÃO • DADOS DO MOTOR
RPM: $rpm rpm
Temperatura do arrefecimento: $coolant °C
Temperatura do ar admitido: $intake °C
Velocidade: $speed km/h
Carga calculada: $load%
Pressão do coletor (MAP): $map kPa
Abertura da borboleta: $throttle%
Correção combustível curta B1: $shortTrim%
Correção combustível longa B1: $longTrim%
Avanço de ignição: 12.5°
Tensão do módulo: $voltage
Tensão do adaptador: $voltage

DADOS FICTÍCIOS PARA TESTE — NÃO REPRESENTAM A CONDIÇÃO REAL DO VEÍCULO.""")
            return
        }
        if (!liveReadInProgress.compareAndSet(false, true)) return
        executor.execute {
            try {
                fun readPid(pid: Int): String =
                    if (supportedPids.isNotEmpty() && pid !in supportedPids) "PID não suportado pela ECU"
                    else runCatching { command("01%02X".format(pid)) }.getOrElse { "Sem resposta: ${it.message}" }
                val rpm = readPid(0x0C)
                val coolant = readPid(0x05)
                val speed = readPid(0x0D)
                val voltage = if (logResult) runCatching { command("ATRV") }.getOrDefault("sem resposta") else ""
                val load = readPid(0x04)
                val map = readPid(0x0B)
                val moduleVoltage = readPid(0x42)
                val fuelPressure = readPid(0x0A)
                val intake = if (logResult) readPid(0x0F) else ""
                val throttle = if (logResult) readPid(0x11) else ""
                val shortTrim = if (logResult) readPid(0x06) else ""
                val longTrim = if (logResult) readPid(0x07) else ""
                val timing = if (logResult) readPid(0x0E) else ""
                val readiness = if (logResult) readPid(0x01) else ""
                val oilTemp = if (logResult) readPid(0x5C) else ""
                val ambientTemp = if (logResult) readPid(0x46) else ""
                val fuelRate = if (logResult) readPid(0x5E) else ""
                runOnUiThread {
                    setMetric("RPM", decodeRpm(rpm))
                    setMetric("Temperatura", decodeCoolant(coolant))
                    setMetric("Velocidade", decodeSpeed(speed))
                    setMetric("Tensão ECU", decodeModuleVoltage(moduleVoltage))
                    setMetric("Carga", decodePercent(load, "4104"))
                    setMetric("MAP", decodeMap(map))
                    setMetric("Pressão combustível", decodeFuelPressure(fuelPressure))
                    updateTelemetryChart("RPM", numericPayload(rpm, "410C", 2) { (it[0] * 256 + it[1]) / 4f })
                    updateTelemetryChart("Temperatura", numericPayload(coolant, "4105", 1) { (it[0] - 40).toFloat() })
                    updateTelemetryChart("Tensão ECU", numericPayload(moduleVoltage, "4142", 2) { (it[0] * 256 + it[1]) / 1000f })
                    updateTelemetryChart("MAP", numericPayload(map, "410B", 1) { it[0].toFloat() })
                    updateTelemetryChart("Pressão combustível", numericPayload(fuelPressure, "410A", 1) { (it[0] * 3).toFloat() })
                }
                val validLiveCount = listOf(
                    numericPayload(rpm, "410C", 2) { (it[0] * 256 + it[1]) / 4f },
                    numericPayload(coolant, "4105", 1) { (it[0] - 40).toFloat() },
                    numericPayload(speed, "410D", 1) { it[0].toFloat() },
                    numericPayload(load, "4104", 1) { it[0] * 100f / 255f },
                    numericPayload(map, "410B", 1) { it[0].toFloat() }
                ).count { it != null }
                runOnUiThread {
                    if (validLiveCount > 0) {
                        showStatus("Monitoramento ativo • $validLiveCount parâmetros válidos", true)
                    } else {
                        showStatus("Conectado ao adaptador • ECU sem resposta aos PIDs consultados", false)
                        if (logResult) append(
                            "DIAGNÓSTICO DA COMUNICAÇÃO AO VIVO\\n" +
                            "RPM: $rpm\\nTemperatura: $coolant\\nVelocidade: $speed\\n" +
                            "Carga: $load\\nMAP: $map\\n" +
                            "Verifique ignição ligada, motor em funcionamento quando aplicável, " +
                            "protocolo detectado e compatibilidade do adaptador."
                        )
                    }
                }
                val report = if (logResult) buildString {
                    append("DADOS DO MOTOR • OBD-II\\n")
                    append("RPM: ${decodeRpm(rpm)}\n")
                    append("Temperatura do arrefecimento: ${decodeCoolant(coolant)}\n")
                    append("Temperatura do ar admitido: ${decodeTemperature(intake, "410F")}\n")
                    append("Velocidade: ${decodeSpeed(speed)}\n")
                    append("Carga calculada: ${decodePercent(load, "4104")}\n")
                    append("Pressão do coletor (MAP): ${decodeMap(map)}\n")
                    append("Abertura da borboleta: ${decodePercent(throttle, "4111")}\n")
                    append("Correção combustível curta B1: ${decodeFuelTrim(shortTrim, "4106")}\n")
                    append("Correção combustível longa B1: ${decodeFuelTrim(longTrim, "4107")}\n")
                    append("Avanço de ignição: ${decodeTiming(timing)}\n")
                    append("Tensão do módulo: ${decodeModuleVoltage(moduleVoltage)}\n")
                    append("Tensão do adaptador: $voltage\n")
                    append("Temperatura do óleo do motor: ${decodeTemperature(oilTemp, "415C")}\n")
                    append("Temperatura ambiente: ${decodeTemperature(ambientTemp, "4146")}\n")
                    append("Pressão absoluta de combustível: ${decodeFuelPressure(fuelPressure)}\n")
                    append("Consumo instantâneo de combustível (PID): ${decodeFuelRate(fuelRate)}\n")
                    append("Readiness / monitores de emissões: ${decodeReadiness(readiness)}\n\n")
                    append("PIDs dependem do suporte da ECU; ausência de resposta não confirma defeito.")
                } else null
                if (report != null) runOnUiThread { append(report) }
            } catch (e: Exception) {
                if (logResult) runOnUiThread { append("Falha na leitura de parâmetros: ${e.message}") }
            } finally {
                liveReadInProgress.set(false)
            }
        }
    }

    private fun payload(raw: String, marker: String, count: Int): List<Int>? =
        Elm327Protocol.payload(raw, marker, count)

    private fun unavailable(raw: String): String =
        if (raw.contains("PID não suportado", true)) "não suportado pela ECU" else "sem resposta"

    private fun decodeRpm(raw: String): String {
        val b = payload(raw, "410C", 2) ?: return unavailable(raw)
        return "%.0f rpm".format((b[0] * 256 + b[1]) / 4.0)
    }
    private fun decodeCoolant(raw: String): String {
        val b = payload(raw, "4105", 1) ?: return unavailable(raw)
        return "${b[0] - 40} °C"
    }
    private fun decodeSpeed(raw: String): String {
        val b = payload(raw, "410D", 1) ?: return unavailable(raw)
        return "${b[0]} km/h"
    }

    private fun decodeTemperature(raw: String, marker: String): String {
        val b = payload(raw, marker, 1) ?: return unavailable(raw)
        return "${b[0] - 40} °C"
    }

    private fun decodePercent(raw: String, marker: String): String {
        val b = payload(raw, marker, 1) ?: return unavailable(raw)
        return "%.1f%%".format(b[0] * 100.0 / 255.0)
    }

    private fun decodeMap(raw: String): String {
        val b = payload(raw, "410B", 1) ?: return unavailable(raw)
        return "${b[0]} kPa"
    }

    private fun decodeFuelTrim(raw: String, marker: String): String {
        val b = payload(raw, marker, 1) ?: return unavailable(raw)
        return "%.1f%%".format((b[0] - 128) * 100.0 / 128.0)
    }

    private fun decodeTiming(raw: String): String {
        val b = payload(raw, "410E", 1) ?: return unavailable(raw)
        return "%.1f°".format(b[0] / 2.0 - 64.0)
    }

    private fun decodeFuelPressure(raw: String): String {
        val b = payload(raw, "410A", 1) ?: return unavailable(raw)
        return "${b[0] * 3} kPa"
    }

    private fun decodeFuelRate(raw: String): String {
        val b = payload(raw, "415E", 2) ?: return unavailable(raw)
        return "%.2f L/h".format((b[0] * 256 + b[1]) / 20.0)
    }

    private fun decodeModuleVoltage(raw: String): String {
        val b = payload(raw, "4142", 2) ?: return unavailable(raw)
        return "%.2f V".format((b[0] * 256 + b[1]) / 1000.0)
    }

    private fun decodeReadiness(raw: String): String {
        val b = payload(raw, "4101", 4) ?: return if (raw.contains("não suportado", true)) raw else "sem resposta"
        val mil = (b[0] and 0x80) != 0
        val ignition = if (mil) "MIL acesa" else "MIL apagada"
        val dtcs = b[0] and 0x7F
        val monitorBytes = b.drop(1).joinToString(" ") { "%02X".format(it) }
        return "$ignition • $dtcs DTC(s) informados • Bitmap bruto dos monitores (B-D): $monitorBytes"
    }

    private fun showStatus(message: String, connected: Boolean) {
        status.text = (if (connected) "● " else "● ") + message
        status.setTextColor(if (connected) Color.rgb(100, 220, 150) else Color.rgb(255, 190, 90))
    }

    private fun append(message: String) {
        if (!::logEntries.isInitialized) return
        val entry = TextView(this).apply {
            text = message
            textSize = 12f
            setTextColor(Color.rgb(211, 222, 239))
            setPadding(dp(8), dp(5), dp(8), dp(5))
            setLineSpacing(dp(1).toFloat(), 1f)
            setTextIsSelectable(true)
        }
        logEntries.addView(entry, 0, LinearLayout.LayoutParams(-1, -2))
        if (logEntries.childCount > 1) {
            logEntries.addView(View(this).apply { setBackgroundColor(Color.rgb(39, 55, 82)) },
                1, LinearLayout.LayoutParams(-1, dp(1)))
        }
        logScroll.post { logScroll.scrollTo(0, 0) }
    }

    override fun onDestroy() {
        stopLiveMonitoring()
        closeConnection()
        executor.shutdownNow()
        super.onDestroy()
    }
}

private class AuroraBrandMarkView(context:android.content.Context):View(context){
    private val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:android.graphics.Canvas){
        super.onDraw(c);val z=minOf(width,height).toFloat();val k=c.save()
        c.translate((width-z)/2f,(height-z)/2f);c.scale(z/100f,z/100f)
        p.shader=android.graphics.LinearGradient(0f,0f,100f,100f,intArrayOf(Color.rgb(30,8,67),Color.rgb(3,22,54),Color.rgb(0,65,88)),null,android.graphics.Shader.TileMode.CLAMP)
        c.drawRoundRect(2f,2f,98f,98f,18f,18f,p);p.shader=null
        p.style=android.graphics.Paint.Style.STROKE;p.strokeWidth=2.2f;p.color=Color.rgb(0,185,255);p.setShadowLayer(7f,0f,0f,Color.rgb(0,155,255))
        c.drawRoundRect(2f,2f,98f,98f,18f,18f,p);p.clearShadowLayer();p.style=android.graphics.Paint.Style.FILL
        val car=android.graphics.Path().apply{moveTo(13f,70f);lineTo(20f,54f);lineTo(34f,45f);lineTo(66f,45f);lineTo(80f,54f);lineTo(87f,70f);lineTo(84f,81f);lineTo(16f,81f);close()}
        p.color=Color.rgb(5,15,39);c.drawPath(car,p)
        p.style=android.graphics.Paint.Style.STROKE;p.strokeWidth=2.5f;p.color=Color.rgb(0,191,255);c.drawPath(car,p)
        c.drawLine(28f,55f,72f,55f,p);c.drawLine(17f,67f,31f,67f,p);c.drawLine(69f,67f,83f,67f,p)
        val tri=android.graphics.Path().apply{moveTo(50f,7f);lineTo(26f,54f);lineTo(74f,54f);close()}
        p.style=android.graphics.Paint.Style.FILL;p.shader=android.graphics.LinearGradient(26f,7f,74f,54f,intArrayOf(Color.rgb(179,80,255),Color.rgb(42,130,255),Color.rgb(32,232,222)),null,android.graphics.Shader.TileMode.CLAMP)
        p.setShadowLayer(7f,0f,0f,Color.rgb(0,151,255));c.drawPath(tri,p);p.clearShadowLayer();p.shader=null
        p.color=Color.rgb(5,15,39);c.drawPath(android.graphics.Path().apply{moveTo(50f,30f);lineTo(39f,51f);lineTo(50f,47f);lineTo(61f,51f);close()},p)
        p.typeface=android.graphics.Typeface.create("sans-serif-black",android.graphics.Typeface.BOLD);p.textAlign=android.graphics.Paint.Align.CENTER;p.textSize=12f;p.color=Color.WHITE;c.drawText("OBD2",50f,94f,p)
        c.restoreToCount(k)
    }
}
private class AuroraHeroView(context:android.content.Context):View(context){
    private val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private fun neon(c:android.graphics.Canvas,color:Int,sw:Float,draw:(android.graphics.Canvas)->Unit){
        p.color=color;p.strokeWidth=sw;p.style=android.graphics.Paint.Style.STROKE;p.strokeCap=android.graphics.Paint.Cap.ROUND;p.strokeJoin=android.graphics.Paint.Join.ROUND;p.setShadowLayer(7f,0f,0f,color);draw(c);p.clearShadowLayer()
    }
    override fun onDraw(c:android.graphics.Canvas){
        super.onDraw(c);val k=c.save();c.scale(width/360f,height/190f)
        p.shader=android.graphics.LinearGradient(0f,0f,360f,190f,intArrayOf(Color.rgb(8,5,30),Color.rgb(2,10,29),Color.rgb(2,31,55)),null,android.graphics.Shader.TileMode.CLAMP)
        c.drawRoundRect(0f,0f,360f,190f,16f,16f,p);p.shader=null
        neon(c,Color.rgb(132,34,255),3f){it.drawArc(24f,5f,335f,250f,190f,100f,false,p)}
        neon(c,Color.rgb(0,187,255),3f){it.drawArc(24f,5f,335f,250f,250f,100f,false,p)}
        p.style=android.graphics.Paint.Style.FILL;p.shader=android.graphics.LinearGradient(0f,62f,0f,151f,Color.rgb(18,34,64),Color.rgb(1,5,18),android.graphics.Shader.TileMode.CLAMP)
        val car=android.graphics.Path().apply{moveTo(56f,132f);lineTo(66f,91f);lineTo(98f,65f);lineTo(143f,57f);lineTo(217f,57f);lineTo(262f,65f);lineTo(294f,91f);lineTo(304f,132f);lineTo(296f,151f);lineTo(64f,151f);close()}
        c.drawPath(car,p);p.shader=null
        neon(c,Color.rgb(0,170,255),2.5f){it.drawPath(android.graphics.Path().apply{moveTo(94f,91f);lineTo(112f,70f);lineTo(145f,63f);lineTo(215f,63f);lineTo(248f,70f);lineTo(266f,91f)},p)}
        neon(c,Color.rgb(0,203,255),3f){it.drawLine(72f,111f,111f,118f,p);it.drawLine(249f,118f,288f,111f,p)}
        p.color=Color.rgb(3,14,31);p.style=android.graphics.Paint.Style.FILL;c.drawRoundRect(78f,122f,282f,151f,10f,10f,p)
        val mark=android.graphics.Path().apply{moveTo(180f,9f);lineTo(128f,111f);lineTo(232f,111f);close()}
        p.shader=android.graphics.LinearGradient(128f,9f,232f,111f,intArrayOf(Color.rgb(190,92,255),Color.rgb(43,127,255),Color.rgb(34,235,220)),null,android.graphics.Shader.TileMode.CLAMP)
        p.setShadowLayer(10f,0f,0f,Color.rgb(0,155,255));c.drawPath(mark,p);p.clearShadowLayer();p.shader=null
        p.color=Color.rgb(4,13,34);c.drawPath(android.graphics.Path().apply{moveTo(180f,54f);lineTo(153f,104f);lineTo(180f,96f);lineTo(207f,104f);close()},p)
        p.style=android.graphics.Paint.Style.FILL;p.typeface=android.graphics.Typeface.create("sans-serif-black",android.graphics.Typeface.BOLD);p.textAlign=android.graphics.Paint.Align.CENTER;p.textSize=28f;p.color=Color.WHITE;p.setShadowLayer(5f,0f,0f,Color.BLACK);c.drawText("AURORA",180f,137f,p)
        p.textSize=39f;p.color=Color.rgb(225,240,255);c.drawText("OBD2",180f,171f,p);p.color=Color.rgb(34,207,255);p.textSize=8f;c.drawText("CENTRAL DE COMANDO",180f,185f,p);p.clearShadowLayer()
        c.restoreToCount(k)
    }
}
private class AuroraShortcutIcon(context:android.content.Context,private val kind:String):View(context){
    private val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=Color.rgb(37,205,255);style=android.graphics.Paint.Style.STROKE;strokeWidth=5f;strokeCap=android.graphics.Paint.Cap.ROUND;strokeJoin=android.graphics.Paint.Join.ROUND;setShadowLayer(5f,0f,0f,Color.rgb(0,135,255))}
    override fun onDraw(c:android.graphics.Canvas){
        super.onDraw(c);val z=minOf(width,height).toFloat();val k=c.save();c.translate((width-z)/2f,(height-z)/2f);c.scale(z/100f,z/100f)
        when(kind){
            "faults"->{c.drawCircle(42f,42f,22f,p);c.drawLine(59f,59f,81f,81f,p)}
            "clear"->{c.drawLine(25f,29f,75f,29f,p);c.drawLine(39f,20f,61f,20f,p);c.drawLine(34f,35f,38f,79f,p);c.drawLine(66f,35f,62f,79f,p);c.drawLine(38f,79f,62f,79f,p);c.drawLine(46f,39f,46f,70f,p);c.drawLine(54f,39f,54f,70f,p)}
            "live"->{c.drawLine(22f,80f,80f,80f,p);c.drawRect(27f,58f,38f,80f,p);c.drawRect(46f,42f,57f,80f,p);c.drawRect(65f,24f,76f,80f,p);c.drawLine(23f,47f,48f,29f,p);c.drawLine(48f,29f,65f,14f,p)}
            "vehicle"->{val a=android.graphics.Path().apply{moveTo(16f,64f);lineTo(22f,47f);lineTo(34f,34f);lineTo(66f,34f);lineTo(78f,47f);lineTo(84f,64f);lineTo(82f,76f);lineTo(18f,76f);close()};c.drawPath(a,p);c.drawLine(31f,47f,69f,47f,p);c.drawLine(25f,58f,75f,58f,p);c.drawCircle(29f,74f,7f,p);c.drawCircle(71f,74f,7f,p)}
            "history"->{c.drawArc(20f,18f,82f,82f,35f,295f,false,p);c.drawLine(20f,18f,20f,38f,p);c.drawLine(20f,18f,39f,18f,p);c.drawLine(51f,31f,51f,53f,p);c.drawLine(51f,53f,69f,63f,p)}
            "connection"->{val a=android.graphics.Path().apply{moveTo(42f,16f);lineTo(68f,38f);lineTo(34f,67f);lineTo(58f,86f);lineTo(58f,14f);lineTo(34f,33f);lineTo(68f,62f);lineTo(42f,84f)};c.drawPath(a,p)}
        }
        c.restoreToCount(k)
    }
}


private class AuroraTelemetryChartView(context: android.content.Context) : View(context) {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val samples = ArrayDeque<Float>()
    private var chartTitle = "Parâmetro"
    private var chartUnit = ""
    private var latest: Float? = null
    private val gridColor = Color.rgb(38, 56, 83)
    private val lineColor = Color.rgb(42, 205, 255)

    fun configure(title: String, unit: String) {
        chartTitle = title
        chartUnit = unit
        contentDescription = "Gráfico de $title"
    }

    fun addSample(value: Float) {
        samples.addLast(value)
        while (samples.size > 36) samples.removeFirst()
        latest = value
        postInvalidate()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val left = dp(13).toFloat()
        val right = width - dp(12).toFloat()
        val top = dp(43).toFloat()
        val bottom = height - dp(18).toFloat()
        paint.style = android.graphics.Paint.Style.FILL
        paint.color = Color.rgb(205, 222, 244)
        paint.textSize = dp(11).toFloat()
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        canvas.drawText(chartTitle.uppercase(), left, dp(20).toFloat(), paint)
        paint.color = Color.rgb(72, 220, 255)
        paint.textSize = dp(16).toFloat()
        val valueText = latest?.let { String.format(java.util.Locale.US, "%.1f %s", it, chartUnit) } ?: "Aguardando dados"
        canvas.drawText(valueText, left, dp(38).toFloat(), paint)

        paint.color = gridColor
        paint.strokeWidth = dp(1).toFloat()
        for (i in 0..3) {
            val y = top + (bottom - top) * i / 3f
            canvas.drawLine(left, y, right, y, paint)
        }
        if (samples.size < 2) {
            paint.color = Color.rgb(120, 143, 174)
            paint.textSize = dp(10).toFloat()
            canvas.drawText(if (samples.isEmpty()) "Inicie o monitoramento para coletar amostras" else "Coletando amostras…", left, (top + bottom) / 2f, paint)
            return
        }
        val values = samples.toList()
        var minValue = values.minOrNull() ?: 0f
        var maxValue = values.maxOrNull() ?: 1f
        if (maxValue - minValue < 0.01f) {
            minValue -= 1f
            maxValue += 1f
        } else {
            val padding = (maxValue - minValue) * 0.15f
            minValue -= padding
            maxValue += padding
        }
        val path = android.graphics.Path()
        values.forEachIndexed { index, value ->
            val x = left + (right - left) * index / (values.size - 1).toFloat()
            val y = bottom - ((value - minValue) / (maxValue - minValue)) * (bottom - top)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        paint.color = lineColor
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = dp(2).toFloat()
        paint.strokeCap = android.graphics.Paint.Cap.ROUND
        paint.strokeJoin = android.graphics.Paint.Join.ROUND
        canvas.drawPath(path, paint)
        paint.style = android.graphics.Paint.Style.FILL
        val lastX = right
        val lastY = bottom - ((values.last() - minValue) / (maxValue - minValue)) * (bottom - top)
        paint.color = Color.WHITE
        canvas.drawCircle(lastX, lastY, dp(3).toFloat(), paint)
        paint.color = Color.rgb(120, 143, 174)
        paint.textSize = dp(9).toFloat()
        paint.typeface = android.graphics.Typeface.DEFAULT
        canvas.drawText(String.format(java.util.Locale.US, "%.1f", minValue), right - dp(40), bottom + dp(13).toFloat(), paint)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
