package br.com.aurora.obd2freemont

/**
 * Fundação de transporte FCA. Endereços proprietários só podem ser habilitados
 * após confirmação por documentação específica da plataforma/VIN.
 */
internal object FcaCommunication {
    enum class BusProtocol { CAN_11_500, CAN_29_500, CAN_11_250, CAN_29_250, KWP, ISO9141, J1850, UNKNOWN }
    enum class Module(val label: String) {
        PCM("Motor / PCM"), TCM("Transmissão / TCM 41TE"), ABS("ABS / ESC"),
        SRS("Airbag / ORC"), BCM("Carroceria / BCM"), EPS("Direção / EPS"),
        DTCM("Tração integral / DTCM"), IPC("Painel / IPC"), HVAC("Climatização / HVAC"),
        TPM("Pressão dos pneus / TPM")
    }
    data class Endpoint(val requestId: Int?, val responseId: Int?, val source: String, val verified: Boolean)
    data class ModuleAccess(val module: Module, val endpoint: Endpoint?, val state: AccessState, val explanation: String)
    enum class AccessState { GENERIC_OBD_ONLY, ADDRESS_UNVERIFIED, NOT_APPLICABLE }
    data class IsoTpMessage(val canId: Int?, val payload: List<Int>, val complete: Boolean, val explanation: String)

    fun protocolFromElm(raw: String?): BusProtocol {
        val value = raw?.trim()?.uppercase()?.removePrefix("A")?.toIntOrNull(16) ?: return BusProtocol.UNKNOWN
        return when (value) {
            3 -> BusProtocol.ISO9141
            4, 5 -> BusProtocol.KWP
            6 -> BusProtocol.CAN_11_500
            7 -> BusProtocol.CAN_29_500
            8 -> BusProtocol.CAN_11_250
            9 -> BusProtocol.CAN_29_250
            1 -> BusProtocol.J1850
            2 -> BusProtocol.J1850
            else -> BusProtocol.UNKNOWN
        }
    }

    /**
     * O único par de IDs listado aqui é o endereçamento OBD-II legislado do motor.
     * Não é uma tabela de endereços FCA e não deve ser reutilizado para outros módulos.
     */
    fun accessMatrix(): List<ModuleAccess> = Module.values().map { module ->
        if (module == Module.PCM) {
            ModuleAccess(module, Endpoint(0x7E0, 0x7E8, "OBD-II genérico CAN 11-bit; não é endereço FCA proprietário", true),
                AccessState.GENERIC_OBD_ONLY, "Acesso genérico ao motor/emissões. Não representa diagnóstico ampliado PCM.")
        } else {
            ModuleAccess(module, null, AccessState.ADDRESS_UNVERIFIED,
                "Endereço físico FCA não confirmado para Freemont/Journey por ano, VIN e rede. Nenhuma solicitação será enviada.")
        }
    }

    /** Retorna comando ELM somente para endpoint explicitamente validado. */
    fun headerCommand(endpoint: Endpoint?): String? {
        if (endpoint == null || !endpoint.verified) return null
        val requestId = endpoint.requestId ?: return null
        if (requestId !in 0..0x7FF) return null
        return "ATSH" + requestId.toString(16).uppercase().padStart(3, '0')
    }

    /** Parser conservador de respostas CAN com cabeçalho ELM habilitado. */
    fun parseIsoTpFrames(raw: String): IsoTpMessage {
        val normalized = raw.replace(Regex("(?i)(SEARCHING\\.\\.\\.|BUS INIT:.*?|\\bOK\\b|\\bNO DATA\\b|\\bSTOPPED\\b|\\bCAN ERROR\\b)"), " ")
        val tokens = Regex("(?i)(?:18DA[0-9A-F]{4}|[0-9A-F]{3})|[0-9A-F]{2}")
            .findAll(normalized).map { it.value.uppercase() }.toList()
        if (tokens.isEmpty()) return IsoTpMessage(null, emptyList(), false, "Nenhum quadro CAN hexadecimal reconhecível.")
        val headerIndex = tokens.indexOfFirst { it.length == 3 || it.length == 8 }
        val canId = if (headerIndex >= 0) tokens[headerIndex].toLongOrNull(16)?.toInt() else null
        val data = tokens.drop(if (headerIndex >= 0) headerIndex + 1 else 0)
            .mapNotNull { if (it.length == 2) it.toIntOrNull(16) else null }
        if (data.isEmpty()) return IsoTpMessage(canId, emptyList(), false, "Quadro sem payload.")
        val pci = data[0]
        return when (pci ushr 4) {
            0x0 -> {
                val length = pci and 0x0F
                if (length == 0 || data.size < length + 1)
                    IsoTpMessage(canId, data.drop(1), false, "Single Frame incompleto ou comprimento inválido.")
                else IsoTpMessage(canId, data.drop(1).take(length), true, "ISO-TP Single Frame.")
            }
            0x1 -> IsoTpMessage(canId, data.drop(2), false, "First Frame recebido; reassemblagem multi-frame ainda não executada.")
            0x2 -> IsoTpMessage(canId, data.drop(1), false, "Consecutive Frame isolado; requer sequência e controle de fluxo.")
            0x3 -> IsoTpMessage(canId, data.drop(1), false, "Flow Control recebido; não é uma mensagem de diagnóstico.")
            else -> IsoTpMessage(canId, data, false, "Tipo PCI ISO-TP desconhecido.")
        }
    }

    fun report(protocolNumber: String?, adapterConnected: Boolean, isDemo: Boolean): List<String> = buildList {
        add("CAMADA DE COMUNICAÇÃO FCA")
        add("Conexão física: " + when { isDemo -> "DEMONSTRAÇÃO — sem comunicação real"; adapterConnected -> "Bluetooth ELM conectado"; else -> "desconectado" })
        add("Protocolo ELM selecionado: ${protocolFromElm(protocolNumber)} (ATDPN: ${protocolNumber ?: "não disponível"})")
        add("A identificação do protocolo CAN não revela automaticamente os endereços dos módulos.")
        add("PCM: somente OBD-II genérico; diagnóstico FCA ampliado não confirmado.")
        add("Módulos proprietários: endereços não habilitados até validação por documentação e veículo.")
        add("Nenhum comando proprietário especulativo é transmitido nesta etapa.")
    }
}
