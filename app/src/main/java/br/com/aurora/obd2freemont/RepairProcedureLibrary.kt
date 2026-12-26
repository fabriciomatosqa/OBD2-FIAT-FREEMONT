package br.com.aurora.obd2freemont

/** Repair workbench built from source-indexed manual entries plus a safe, non-OEM workflow.
 * It deliberately does not invent OEM test values or claim that indexed headings are full procedures.
 */
internal object RepairProcedureLibrary {
    data class CheckStep(
        val id: String,
        val title: String,
        val instruction: String,
        val evidencePrompt: String
    )
    data class Procedure(
        val code: String,
        val title: String,
        val system: String,
        val sourceFile: String,
        val pdfPage: Int,
        val applicabilityWarning: String,
        val steps: List<CheckStep>
    )

    private val standardSteps = listOf(
        CheckStep("context", "Registrar reclamação e condições",
            "Descrever o sintoma, quando ocorre, temperatura, velocidade, carga, condições ambientais e intervenções recentes. Confirmar se o veículo pode ser testado com segurança.",
            "Sintoma reproduzido? Condições exatas e relato do condutor."),
        CheckStep("scan", "Preservar diagnóstico antes de apagar",
            "Salvar relatório completo, status do DTC (armazenado, pendente ou permanente), demais códigos relacionados e dados congelados disponíveis. Não limpar memória nesta fase.",
            "Relatório/arquivo, DTC relacionados, MIL e freeze frame disponível."),
        CheckStep("applicability", "Confirmar aplicação e módulo emissor",
            "Conferir VIN, ano/modelo, mercado, motor, transmissão, tração, calibração e módulo que registrou o código. A descrição do índice é uma referência de busca, não confirmação automática de aplicação.",
            "VIN/configuração, módulo emissor, identificação/calibração e compatibilidade documental."),
        CheckStep("visual", "Inspeção visual e alimentação",
            "Com veículo desligado e em condição segura, inspecionar conectores, chicote, aterramentos, fusíveis, vazamentos e danos aparentes relacionados ao sistema. Não desconectar módulos energizados nem aplicar tensão diretamente.",
            "Conector/chicote/aterramento inspecionado; achados e fotos."),
        CheckStep("oem", "Executar teste do manual aplicável",
            "Abrir o documento indicado e seguir a sequência, condições de habilitação, pontos de medição e valores especificados pelo fabricante. Se o procedimento/diagrama não estiver disponível, marcar como pendente; não improvisar valores ou pinagem.",
            "Página/seção OEM consultada, instrumento, condição do teste, valor medido e faixa especificada."),
        CheckStep("isolate", "Isolar a causa com evidência",
            "Comparar os resultados com a especificação e repetir o teste quando necessário. Distinguir falha de circuito, alimentação, aterramento, conector, componente, condição mecânica ou comunicação.",
            "Medição que confirma ou descarta cada hipótese; causa confirmada ou inconclusiva."),
        CheckStep("repair", "Registrar reparo autorizado",
            "Registrar o reparo efetivamente executado e a evidência que o justificou. Não substituir peça nem condenar módulo apenas pelo DTC.",
            "Peça/serviço, motivo técnico, responsável e evidência."),
        CheckStep("verify", "Validar o resultado",
            "Após o reparo, repetir as condições de teste com segurança, reler códigos e comparar os relatórios. DTC permanente pode permanecer até a própria ECU confirmar o reparo.",
            "Sintoma após reparo, DTC remanescentes/novos, readiness e relatório final.")
    )

    fun forEntry(entry: FreemontWorkshopDatabase.Entry, vehicleDescription: String): Procedure {
        val config = vehicleDescription.ifBlank { "Veículo não identificado" }
        return Procedure(
            code = entry.code,
            title = entry.description,
            system = entry.system,
            sourceFile = entry.sourceFile,
            pdfPage = entry.pdfPage,
            applicabilityWarning = "Referência indexada para Freemont 2.4 / conjunto PCM-41TE. Veículo selecionado: $config. Confirme VIN, ano, mercado, motor, câmbio, tração, calibração e módulo emissor antes de aplicar o procedimento.",
            steps = standardSteps
        )
    }

    fun search(query: String): List<FreemontWorkshopDatabase.Entry> =
        FreemontWorkshopDatabase.search(query)

    fun stepIds(): List<String> = standardSteps.map { it.id }
}
