package br.com.aurora.obd2freemont

/** Resultado conservador da capacidade observada na conexão atual. */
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
            "A ECU respondeu ao mapa de PIDs. ${supportedPids.size} parâmetros foram anunciados."
        } else {
            "A ECU não anunciou PIDs no teste. Isso não confirma defeito nem ausência da ECU."
        }
        return listOf(
            Capability("Motor e emissões (OBD-II genérico)", if (engineConfirmed) Status.CONFIRMED else Status.NOT_DETECTED, engineDetail),
            Capability("Dados ao vivo", if (liveDataConfirmed) Status.CONFIRMED else Status.NOT_DETECTED,
                if (liveDataConfirmed) "Há PIDs de dados ao vivo anunciados pela ECU." else "Nenhum PID de dados ao vivo foi confirmado pelo mapa recebido."),
            Capability("ABS / freios", Status.NOT_SUPPORTED, "A varredura específica do módulo ABS não está implementada nesta conexão OBD-II genérica."),
            Capability("Airbag / SRS", Status.NOT_SUPPORTED, "A leitura específica do módulo SRS exige protocolo e comandos do fabricante."),
            Capability("Câmbio / TCM", Status.NOT_SUPPORTED, "O acesso dedicado ao módulo do câmbio não é oferecido pelo diagnóstico OBD-II genérico atual."),
            Capability("Carroceria / BCM e conforto", Status.NOT_SUPPORTED, "Módulos de carroceria exigem cobertura de rede e comandos específicos do fabricante."),
            Capability("Atuadores, codificação e resets", Status.NOT_SUPPORTED, "Comandos bidirecionais, codificação e funções de serviço não são habilitados por esta avaliação.")
        )
    }

    fun reportLines(): List<String> = buildList {
        add("AVALIAÇÃO DE COMPATIBILIDADE DO ADAPTADOR")
        add("Identificação informada: ${adapterIdentification ?: "não informada"}")
        add("Protocolo: ${protocolDescription ?: "não identificado"}")
        protocolNumber?.let { add("Código do protocolo: $it") }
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
        add("A avaliação descreve respostas observadas nesta conexão; não certifica a qualidade do hardware nem garante cobertura de todos os módulos do veículo.")
    }

    companion object {
        private val LIVE_DATA_PIDS = setOf(0x05, 0x0A, 0x0B, 0x0C, 0x0D, 0x0F, 0x11, 0x42)

        fun from(adapterIdentification: String?, protocolDescription: String?, protocolNumber: String?, voltage: String?, supportedPids: Set<Int>) =
            AdapterCompatibility(adapterIdentification.cleanResponse(), protocolDescription.cleanResponse(),
                protocolNumber.cleanResponse(), voltage.cleanResponse(), supportedPids.toSet())

        private fun String?.cleanResponse(): String? = this
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "?" && !it.contains("NO DATA", true) }
    }
}
