package br.com.aurora.obd2freemont

internal object DiagnosticGuide {
    data class Step(val title: String, val instruction: String, val expected: String)

    data class Plan(
        val code: String,
        val faultTitle: String,
        val possibleCauses: String,
        val applicability: String,
        val steps: List<Step>,
        val replacementRule: String,
        val sourceReference: String? = null
    )

    fun create(code: String, profile: VehicleProfile? = null): Plan {
        val normalized = code.uppercase()
        val manualEntry = if (profile != null &&
            profile.brand.equals("Fiat", true) &&
            profile.model.equals("Freemont", true) &&
            profile.engine.contains("2.4", true)) {
            FreemontWorkshopDatabase.search(normalized).firstOrNull()
        } else null
        val knowledge = VehicleFaultDatabase.find(normalized) ?: TransmissionFaultDatabase.find(normalized)
        val title = manualEntry?.description ?: knowledge?.title ?: "Código sem procedimento específico cadastrado"
        val causes = knowledge?.possibleCauses
            ?: "A causa não pode ser determinada apenas pelo código. Consulte a definição OEM correspondente ao VIN."
        val checks = knowledge?.checks
        val applicability = if (manualEntry != null) {
            "Título encontrado no manual técnico indexado para Freemont 2.4. Confirme ano, VIN, calibração e módulo emissor; consulte a referência antes dos testes."
        } else knowledge?.applicability
            ?: "Código não validado na base local. Confirmar definição, módulo emissor e aplicação pelo VIN."
        val steps = buildList {
            add(Step(
                "Segurança e contexto",
                "Confirme os sintomas e as condições de uso. Se houver luz de injeção piscando, superaquecimento, perda severa de freio/direção, cheiro forte de combustível ou ruído mecânico grave, interrompa o uso e faça avaliação segura antes de continuar.",
                "Registrar quando ocorre, intensidade, temperatura, velocidade e se o veículo pode ser movimentado com segurança."
            ))
            add(Step(
                "Confirmar o código",
                "Faça uma nova leitura antes de apagar qualquer memória. Registre se o código é confirmado, pendente ou permanente e anote todos os códigos relacionados.",
                "O mesmo código reaparece? Há outros códigos de alimentação, comunicação ou sensores que surgiram junto?"
            ))
            add(Step(
                "Conferir dados do evento",
                "Analise o freeze frame e os parâmetros ao vivo disponíveis: temperatura, RPM, tensão, carga e sinais relacionados ao sistema. Compare condições de ocorrência com a reclamação.",
                "Os valores são plausíveis e coerentes com a condição real do veículo? Não conclua que um sensor está ruim apenas por uma leitura isolada."
            ))
            add(Step(
                "Inspeção visual e básica",
                "Com o veículo desligado e em condição segura, inspecione conectores, chicote, aterramentos, fusíveis, mangueiras, vazamentos e sinais de dano ou intervenção recente relacionados ao sistema.",
                "Há mau contato, oxidação, fio rompido, entrada falsa de ar, vazamento ou alimentação comprometida? Corrija apenas o defeito efetivamente encontrado."
            ))
            if (!checks.isNullOrBlank()) {
                add(Step(
                    "Testes direcionados ao código",
                    "Referência da base técnica: $checks. Identifique os pontos de teste no diagrama e no manual aplicável ao VIN. Use multímetro, manômetro ou equipamento adequado somente conforme o procedimento de serviço.",
                    "Registre valores medidos, condições do teste e limites especificados pelo fabricante. Não aplique tensão diretamente em sensores, solenoides ou módulos."
                ))
            } else {
                add(Step(
                    "Obter procedimento do fabricante",
                    "Consulte a definição OEM do código, o módulo que o registrou, diagrama elétrico e procedimento de diagnóstico correspondente ao VIN. A descrição genérica não substitui o manual de serviço.",
                    "Confirme o circuito, as condições de habilitação do teste e os valores de referência antes de medir ou desmontar."
                ))
            }
            add(Step(
                "Isolar a causa",
                "Repita os testes que diferenciam circuito, alimentação, aterramento, conector, componente e condição mecânica. Quando aplicável, faça teste comparativo ou teste de continuidade com o circuito desenergizado.",
                "A falha foi reproduzida e localizada por medição? Se não, registre como inconclusivo e amplie o diagnóstico; não escolha uma peça por tentativa."
            ))
            add(Step(
                "Decisão de reparo",
                "Só recomende reparo ou substituição quando houver evidência mensurável, inspeção conclusiva ou procedimento OEM que confirme a falha. Verifique boletins técnicos, calibração e causas externas antes de condenar módulos.",
                "Documente a evidência que justifica a intervenção. Se não houver confirmação, não autorize troca preventiva baseada somente no DTC."
            ))
            add(Step(
                "Validar após a intervenção",
                "Depois do reparo confirmado, faça nova leitura, monitore os parâmetros e reproduza as condições de teste com segurança. Compare os resultados com o relatório anterior.",
                "O sintoma desapareceu? O código voltou como confirmado ou pendente? Registre o resultado e eventuais códigos novos."
            ))
        }
        return Plan(
            normalized,
            title,
            causes,
            applicability,
            steps,
            "O código aponta uma condição detectada, não condena automaticamente uma peça. Não substituir componentes sem teste conclusivo e confirmação da aplicação pelo VIN.",
            manualEntry?.let { it.sourceFile + " • PDF p. " + it.pdfPage }
        )
    }
}
