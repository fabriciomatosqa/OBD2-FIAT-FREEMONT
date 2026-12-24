package br.com.aurora.obd2freemont

/** Catálogo conservador de módulos FCA; presença varia por VIN e equipamentos. */
internal object FcaDiagnosticCatalog {
    enum class State { GENERIC_OBD_CONFIRMED, NOT_SCANNED, NOT_IMPLEMENTED }
    data class Module(val id: String, val name: String, val function: String, val access: String, val safety: String)
    data class Result(val module: Module, val state: State, val observation: String)

    val modules = listOf(
        Module("PCM", "Motor / PCM", "Injeção, ignição, emissões e parâmetros do motor.", "OBD-II genérico; funções FCA adicionais exigem protocolo validado.", "Leitura genérica não substitui identificação completa da ECU."),
        Module("TCM", "Transmissão / TCM", "Falhas internas, temperatura, pressão e estratégia de troca.", "Endereçamento e protocolo FCA; interface compatível com a rede.", "Não executar adaptações ou resets sem procedimento OEM."),
        Module("ABS", "ABS / ESC", "Freios, estabilidade e sensores de roda.", "Diagnóstico FCA específico e interface compatível.", "Sistema de segurança: leitura primeiro; testes ativos somente com procedimento oficial."),
        Module("ORC/SRS", "Airbags / SRS", "Retenção suplementar e sensores de impacto.", "Diagnóstico FCA específico; cobertura depende da interface.", "Não medir circuitos pirotécnicos nem executar testes ativos sem procedimento OEM."),
        Module("BCM", "Carroceria / BCM", "Iluminação, travas, vidros e funções elétricas.", "Rede e comandos FCA específicos.", "Codificação pode alterar funções; não automatizar sem validação."),
        Module("EPS", "Direção assistida", "Assistência e sensores da direção, quando equipada.", "Diagnóstico específico e módulo presente no veículo.", "Calibração exige procedimento e condições oficiais."),
        Module("DTCM", "Tração integral / AWD", "Acoplamento e controle de tração, quando equipado.", "Diagnóstico específico; aplicável somente às versões AWD.", "Não presumir que o veículo tenha AWD."),
        Module("IPC", "Painel de instrumentos", "Indicadores, avisos e comunicação de rede.", "Diagnóstico FCA específico.", "Não alterar configuração sem backup."),
        Module("HVAC", "Climatização", "Comandos e atuadores de climatização.", "Diagnóstico FCA específico.", "Testes de atuadores dependem de condições de segurança."),
        Module("TPM", "Pressão dos pneus", "Sensores e monitoramento de pressão.", "Diagnóstico específico; sensores e mercado variam.", "Reaprendizado depende da configuração.")
    )

    fun evaluate(supportedPids: Set<Int>, adapterConnected: Boolean, brand: String, model: String): List<Result> {
        val platform = (brand == "Fiat" && model == "Freemont") || (brand == "Dodge" && model == "Journey")
        return modules.map { m ->
            when {
                !platform -> Result(m, State.NOT_IMPLEMENTED, "Selecione Fiat Freemont ou Dodge Journey.")
                m.id == "PCM" && adapterConnected && supportedPids.isNotEmpty() ->
                    Result(m, State.GENERIC_OBD_CONFIRMED, "ECU respondeu ao mapa OBD-II genérico (" + supportedPids.size + " PIDs). Não confirma cobertura FCA completa.")
                m.id == "PCM" && adapterConnected ->
                    Result(m, State.NOT_SCANNED, "Conectado, mas nenhum PID genérico foi confirmado.")
                else -> Result(m, State.NOT_SCANNED, "Este módulo não foi varrido por diagnóstico FCA. Ausência de resposta não significa módulo ausente ou defeituoso.")
            }
        }
    }
}
