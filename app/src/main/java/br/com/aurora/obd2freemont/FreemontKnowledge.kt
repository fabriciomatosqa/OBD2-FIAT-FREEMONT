package br.com.aurora.obd2freemont

internal object FreemontKnowledge {
    data class Module(val code: String, val name: String, val description: String)

    // Reference coverage for the 2012 Fiat Freemont/Journey platform.
    // Presence and addressing vary by VIN, trim and installed equipment.
    val modules2012 = listOf(
        Module("PCM", "Gerenciamento do motor", "Injeção, ignição, emissões e dados do motor."),
        Module("TCM", "Controle da transmissão", "Estratégia de troca, sensores de rotação/temperatura e pressão."),
        Module("ABS", "Freios ABS/estabilidade", "Antibloqueio, estabilidade e sinais de velocidade das rodas."),
        Module("ORC / SRS", "Airbags e retenção", "Módulo de airbags e sensores de impacto."),
        Module("BCM", "Body Computer", "Iluminação, travas, vidros e funções elétricas da carroceria."),
        Module("IPC", "Painel de instrumentos", "Indicadores, avisos e informações do painel."),
        Module("DTCM", "Controle da tração integral", "Gerenciamento de tração quando equipado; confirmar versão."),
        Module("HVAC", "Climatização", "Controle do ar-condicionado e atuadores."),
        Module("TPM", "Monitoramento dos pneus", "Sensores e pressão dos pneus."),
        Module("PTS", "Assistência de estacionamento", "Sensores de estacionamento, se equipado."),
        Module("RFH", "Radio Frequency Hub", "Chaves, controle remoto e funções de imobilizador."),
        Module("SCCM", "Comandos da coluna de direção", "Comandos do volante e alavancas."),
        Module("DDM / PDM", "Módulos das portas", "Comandos elétricos das portas do motorista e passageiro."),
        Module("HFM", "Hands Free", "Telefonia e viva-voz, se equipado."),
        Module("ICS", "Central integrada do painel", "Interface/central multimídia e comandos integrados."),
        Module("AMP", "Amplificador de áudio", "Amplificação do sistema de som, se equipado."),
        Module("VES3", "Entretenimento traseiro", "Tela/entretenimento da última fileira, se equipado."),
        Module("ITM", "Intrusion Module", "Monitoramento de intrusão/alarme, conforme versão."),
        Module("HSM", "Aquecimento dos bancos", "Controle de bancos aquecidos, se equipado."),
        Module("EPPM", "Proteção de pedestres", "Módulo listado em algumas configurações/mercados."),
        Module("TGW", "Gateway telemático", "Comunicação/telemática, conforme versão.")
    )

    fun report(profile: VehicleProfile, year: Int?): String {
        if (profile.brand != "Fiat" || profile.model != "Freemont") return ""
        return buildString {
            append("REFERÊNCIA TÉCNICA FREEMONT\n")
            if (year == 2012 && profile.engine.contains("2.4")) {
                append("Configuração selecionada: 2.4 16V gasolina, 2.360 cm³, 172 cv, câmbio automático 4 marchas 41TE/VLP. Confirme a configuração exata pelo VIN.\n")
                append("O câmbio 41TE possui controle e memória de falhas próprios; P0700 no PCM é apenas indicação de solicitação de falha da transmissão, não o diagnóstico completo do TCM.\n")
            }
            append("A lista de módulos é referência de cobertura de ferramentas para o ano/modelo; equipamentos opcionais e disponibilidade variam por acabamento, mercado e VIN.\n")
            append("A leitura OBD-II genérica desta versão não equivale a um auto-scan de todos os módulos FCA/Chrysler.")
        }
    }
}
