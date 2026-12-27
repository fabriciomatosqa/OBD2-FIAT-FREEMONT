package br.com.aurora.obd2freemont

/**
 * Source-linked repair procedures.
 * Only procedures transcribed and checked against the supplied PDF are marked OEM-specific.
 * Generic worksheets are not substitutes for manufacturer instructions.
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
            "Salvar relatório completo, status do DTC, demais códigos relacionados e dados congelados disponíveis. Não limpar memória nesta fase.",
            "Relatório, DTC relacionados, MIL e freeze frame disponível."),
        CheckStep("applicability", "Confirmar aplicação e módulo emissor",
            "Conferir VIN, ano/modelo, mercado, motor, transmissão, tração, calibração e módulo que registrou o código. A descrição do índice não confirma aplicação automaticamente.",
            "VIN/configuração, módulo emissor, identificação/calibração e compatibilidade documental."),
        CheckStep("visual", "Inspeção visual e alimentação",
            "Com o veículo desligado e em condição segura, inspecionar conectores, chicote, aterramentos, fusíveis e danos aparentes. Não desconectar módulos energizados nem aplicar tensão diretamente.",
            "Conector/chicote/aterramento inspecionado; achados e fotos."),
        CheckStep("oem", "Consultar procedimento OEM aplicável",
            "Abrir o documento indicado e seguir sequência, condições de habilitação, pontos de medição e valores especificados pelo fabricante. Se o procedimento não estiver disponível, marcar como pendente; não improvisar.",
            "Página OEM, instrumento, condição, valor medido e faixa especificada."),
        CheckStep("isolate", "Isolar a causa com evidência",
            "Comparar resultados com a especificação. Distinguir falha de circuito, alimentação, aterramento, conector, componente, condição mecânica ou comunicação.",
            "Medições que confirmam ou descartam hipóteses; causa confirmada ou inconclusiva."),
        CheckStep("repair", "Registrar reparo autorizado",
            "Registrar o reparo efetivamente executado e a evidência que o justificou. Não substituir peça nem condenar módulo apenas pelo DTC.",
            "Peça/serviço, motivo técnico, responsável e evidência."),
        CheckStep("verify", "Validar o resultado",
            "Após o reparo, repetir as condições de teste com segurança, reler códigos e comparar relatórios. DTC permanente pode permanecer até a ECU confirmar o reparo.",
            "Sintoma após reparo, DTC remanescentes/novos e relatório final.")
    )

    // Transcrição técnica conferida no PDF fornecido: DIAGNOSTICO MOTOR E CAMBIO.pdf, páginas PDF 14–16.
    // Ferramenta especial 8333A e procedimento 41TE são requisitos do manual; não presumir disponibilidade.
    private val p0706Steps = listOf(
        CheckStep("p0706-current", "1. Confirmar se P0706 está atualizado",
            "Com ferramenta de varredura compatível com a transmissão, executar o Teste de Posição da Alavanca de Câmbio. Se aprovado, seguir para a etapa 6 do procedimento original (página PDF 16). Se falhar com código de erro, seguir para a etapa 2. Se falhar sem código, realizar o ajuste do cabo/alavanca conforme Informações de Serviço e executar o Teste de Verificação 40/41TE.",
            "Resultado exato do teste; código de erro apresentado; ajuste realizado, se aplicável."),
        CheckStep("p0706-trs-simulator", "2. Verificar conjunto Solenoide/TRS",
            "Procedimento OEM exige ignição em LOCK, remoção do relé do motor de partida no PDC, simulador de transmissão 8333A e kit adaptador eletrônico. Com ignição ligada e motor parado, executar o teste de posição e selecionar as posições no simulador; o LED da posição deve acender antes de confirmar na ferramenta. Se aprovado, o manual direciona à inspeção de detritos no conjunto TRS/placa da válvula manual e possível substituição conforme Informações de Serviço. Se reprovado, anotar o circuito de sinal TRS e seguir à etapa 3. Não improvisar simulador com jumpers.",
            "Ferramentas especiais utilizadas; relé removido do PDC; resultados por posição; circuito TRS indicado."),
        CheckStep("p0706-open", "3. Verificar circuito TRS aberto",
            "Com ignição em LOCK, desconectar simulador/adaptador e conectores do chicote C1 do PCM. Medir resistência do circuito de sinal TRS identificado entre chicote PCM e conector do conjunto Solenoide/TRS. O manual identifica C1-T41, C2-T42, C3-T3 e C4-T1. Acima de 5,0 ohms: reparar circuito aberto. Abaixo ou igual a 5,0 ohms: seguir à etapa 4. Confirmar identificação física do circuito no diagrama aplicável antes de medir.",
            "Circuito identificado; resistência em ohms; pontos de medição; condição e instrumento."),
        CheckStep("p0706-ground-short", "4. Verificar curto do sinal TRS com terra",
            "Medir resistência entre terra e o circuito de sinal TRS identificado. Abaixo de 5,0 ohms: reparar curto com terra. Caso contrário, seguir à etapa 5. Não usar esta referência sem confirmar o circuito e a condição de isolamento exigida pelo manual.",
            "Resistência em ohms, circuito e pontos de medição; resultado comparado ao limite OEM."),
        CheckStep("p0706-cross-short", "5. Verificar curto entre circuitos",
            "Medir entre o sinal TRS identificado e os demais circuitos no conector do chicote do conjunto Solenoide/TRS. Abaixo de 100 kOhms entre circuitos: reparar o curto. Se não houver curto, o manual orienta inspecionar terminais PCM quanto a corrosão, dano ou terminal recuado, com atenção especial às alimentações e terras; verificar boletins aplicáveis. Substituição/programação do PCM só deve ocorrer após essa sequência e conforme Informações de Serviço.",
            "Matriz de resistências entre circuitos; terminais inspecionados; evidência de corrosão/dano; boletins consultados."),
        CheckStep("p0706-intermittent", "6. Investigar falha intermitente",
            "Se as condições de ativação não estiverem presentes, inspecionar chicote e conectores relacionados conforme o esquema, movimentando-os enquanto monitora circuito aberto/curto. Consultar Dados de Eventos para identificar as condições de ativação e verificar boletins técnicos aplicáveis. Se encontrar problema, reparar e executar a verificação 40/41TE; se não, o procedimento OEM considera o teste concluído.",
            "Condições de reprodução; Dados de Eventos; pontos inspecionados; boletins e resultado."),
        CheckStep("p0706-verify", "Verificação final 40/41TE",
            "Executar o procedimento de verificação da transmissão 40/41TE do manual aplicável após o reparo. A sequência completa inclui condições específicas de temperatura do fluido, verificações e ciclo de condução; não executar com ferramenta genérica nem reproduzir o ciclo sem confirmar segurança, ambiente e instruções integrais do manual.",
            "Procedimento OEM completo consultado; ferramenta; temperatura/condições; DTC antes e depois; resultado.")
    )

    fun forEntry(entry: FreemontWorkshopDatabase.Entry, vehicleDescription: String): Procedure {
        val config = vehicleDescription.ifBlank { "Veículo não identificado" }
        val sourceIsP0706 = entry.code.equals("P0706", ignoreCase = true) &&
            entry.sourceFile.contains("DIAGNOSTICO MOTOR E CAMBIO", ignoreCase = true)
        return Procedure(
            code = entry.code,
            title = entry.description,
            system = entry.system,
            sourceFile = if (sourceIsP0706) "DIAGNOSTICO MOTOR E CAMBIO.pdf" else entry.sourceFile,
            pdfPage = if (sourceIsP0706) 14 else entry.pdfPage,
            applicabilityWarning = "Veículo selecionado: $config. P0706: procedimento transcrito das páginas PDF 14–16 de DIAGNOSTICO MOTOR E CAMBIO.pdf, para conjunto 41TE descrito no documento. Confirme VIN, ano, mercado, motor, câmbio, tração, calibração e módulo emissor. Requer ferramentas e diagramas OEM; não é procedimento executável com ELM327 genérico.",
            steps = if (sourceIsP0706) p0706Steps else standardSteps
        )
    }

    fun search(query: String): List<FreemontWorkshopDatabase.Entry> =
        FreemontWorkshopDatabase.search(query)

    fun stepIds(): List<String> = standardSteps.map { it.id }
}
