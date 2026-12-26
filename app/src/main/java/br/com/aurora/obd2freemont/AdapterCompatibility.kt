package br.com.aurora.obd2freemont

/** Avalia somente capacidades observadas na conexão atual; não certifica o hardware. */
internal data class AdapterCompatibility(
    val adapterIdentification: String?,
    val protocolDescription: String?,
    val protocolNumber: String?,
    val voltage: String?,
    val supportedPids: Set<Int>
) {
    data class Capability(val name: String, val status: Status, val detail: String)
    enum class Status { CONFIRMED, PARTIAL, NOT_DETECTED, NOT_SUPPORTED }

    fun capabilities(): List<Capability> {
        val engineConfirmed = supportedPids.isNotEmpty()
        val liveDataConfirmed = supportedPids.any { it in LIVE_DATA_PIDS }
        val engineDetail = if (engineConfirmed) {
            "A ECU respondeu ao mapa de PIDs. ${supportedPids.size} parâmetros foram anunciados; isso confirma OBD-II genérico, não diagnóstico de todos os módulos."
        } else {
            "A ECU não anunciou PIDs no teste. Isso não confirma defeito nem ausência da ECU."
        }
        return listOf(
            Capability("Motor e emissões (OBD-II genérico)", if (engineConfirmed) Status.CONFIRMED else Status.NOT_DETECTED, engineDetail),
            Capability("Dados ao vivo", if (liveDataConfirmed) Status.CONFIRMED else Status.NOT_DETECTED,
                if (liveDataConfirmed) "Há PIDs de dados ao vivo anunciados pela ECU." else "Nenhum PID de dados ao vivo foi confirmado pelo mapa recebido."),
            Capability("ABS / freios", Status.NOT_SUPPORTED, "O ELM327 simples e a implementação atual não oferecem varredura FCA específica do ABS."),
            Capability("Airbag / SRS", Status.NOT_SUPPORTED, "A leitura SRS exige endereçamento, protocolo e interface FCA compatíveis; não é oferecida nesta versão."),
            Capability("Câmbio / TCM 41TE", Status.NOT_SUPPORTED, "O diagnóstico OBD-II genérico atual não acessa DTCs, parâmetros ou funções específicas do TCM 41TE."),
            Capability("Carroceria / BCM e conforto", Status.NOT_SUPPORTED, "Módulos de carroceria exigem comunicação específica do fabricante."),
            Capability("Atuadores, codificação e resets", Status.NOT_SUPPORTED, "Comandos bidirecionais, codificação e funções de serviço não estão habilitados.")
        )
    }

    fun reportLines(): List<String> = buildList {
        add("AVALIAÇÃO DE COMPATIBILIDADE DO ADAPTADOR")
        add("Classe de uso: ELM327 Bluetooth simples / OBD-II genérico")
        add("Identificação informada pelo adaptador: ${adapterIdentification ?: "não informada"}")
        if (adapterIdentification?.contains("ELM327", true) == true) {
            add("A identificação ELM327 é autodeclarada pelo dispositivo e não comprova autenticidade, versão real ou qualidade do clone.")
        } else {
            add("Não foi possível confirmar a identificação ELM327 pela resposta ATI.")
        }
        add("Protocolo efetivamente selecionado nesta conexão: ${protocolDescription ?: protocolName(protocolNumber) ?: "não identificado"}")
        protocolNumber?.let { add("Código informado pelo ATDPN: $it") }
        add("A lista de nove protocolos do anúncio representa padrões anunciados; não significa que todos estejam ativos ou que todos os módulos do veículo sejam acessíveis.")
        add("Tensão informada pelo adaptador: ${voltage ?: "indisponível"}")
        add("PIDs anunciados pela ECU: ${supportedPids.size}")
        capabilities().forEach { capability ->
            val label = when (capability.status) {
                Status.CONFIRMED -> "CONFIRMADO"
                Status.PARTIAL -> "PARCIAL"
                Status.NOT_DETECTED -> "NÃO DETECTADO"
                Status.NOT_SUPPORTED -> "NÃO SUPORTADO NESTA VERSÃO"
            }
            add("$label • ${capability.name}: ${capability.detail}")
        }
        add("A avaliação descreve respostas observadas nesta conexão; não certifica o hardware nem garante cobertura de todos os módulos do veículo.")
    }

    companion object {
        private val LIVE_DATA_PIDS = setOf(0x05, 0x0A, 0x0B, 0x0C, 0x0D, 0x0F, 0x11, 0x42)

        /** Mapeamento dos protocolos ELM ATDPN 1–9. O prefixo A indica seleção automática. */
        internal fun protocolName(raw: String?): String? {
            val value = raw?.trim()?.uppercase()?.removePrefix("A") ?: return null
            val number = value.toIntOrNull(16) ?: return null
            return when (number) {
                1 -> "SAE J1850 PWM • 41,6 kbaud"
                2 -> "SAE J1850 VPW • 10,4 kbaud"
                3 -> "ISO 9141-2"
                4 -> "ISO 14230-4 KWP • inicialização 5 baud"
                5 -> "ISO 14230-4 KWP • fast init"
                6 -> "ISO 15765-4 CAN • 11 bits / 500 kbaud"
                7 -> "ISO 15765-4 CAN • 29 bits / 500 kbaud"
                8 -> "ISO 15765-4 CAN • 11 bits / 250 kbaud"
                9 -> "ISO 15765-4 CAN • 29 bits / 250 kbaud"
                else -> null
            }
        }

        fun from(adapterIdentification: String?, protocolDescription: String?, protocolNumber: String?, voltage: String?, supportedPids: Set<Int>) =
            AdapterCompatibility(adapterIdentification.cleanResponse(), protocolDescription.cleanResponse(),
                protocolNumber.cleanResponse(), voltage.cleanResponse(), supportedPids.toSet())

        private fun String?.cleanResponse(): String? = this
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "?" && !it.contains("NO DATA", true) && !it.contains("UNABLE TO CONNECT", true) }
    }
}
