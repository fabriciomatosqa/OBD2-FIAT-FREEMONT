package br.com.aurora.obd2freemont

/** Search index for the wiring diagrams supplied in the Freemont 2.4 manual archive.
 * Page counts were checked against the PDFs. This catalog does not infer pinouts or wiring values.
 */
internal object FreemontWiringDiagramCatalog {
    data class Diagram(
        val title: String,
        val fileName: String,
        val system: String,
        val components: List<String>,
        val keywords: List<String>,
        val pages: Int
    )

    val diagrams = listOf(
        Diagram("Alimentação PDC / BCM", "Diagram FREEMONT_ALIMENTACAO_PDC_BCM.pdf", "Distribuição elétrica",
            listOf("PDC", "BCM", "fusíveis", "alimentação"), listOf("energia", "linha 30", "linha 15", "fusível", "relé"), 1),
        Diagram("Buzina", "Diagrama - FREEMONT_BUZINA.pdf", "Sinalização e comandos",
            listOf("buzina", "SCM", "comandos do piloto automático"), listOf("horn", "volante", "LIN BUS"), 1),
        Diagram("Iluminação externa", "Diagrama - FREEMONT_ILUMINACAO_EXTERNA.pdf", "Iluminação",
            listOf("faróis", "lanternas", "iluminação externa"), listOf("lâmpadas", "luzes", "farol", "lanterna"), 3),
        Diagram("Limpadores e lavadores", "Diagrama - FREEMONT_LIMPADORES_LAVADORES_VIDROS.pdf", "Visibilidade",
            listOf("limpador dianteiro", "limpador traseiro", "lavador"), listOf("palheta", "motor limpador", "água", "para-brisa"), 1),
        Diagram("Sistema ABS", "Diagrama ABS FREEMONT 2.4 16V DUAL VVT 4-SPEED AUTOMATIC.pdf", "Freios",
            listOf("módulo ABS", "sensores de roda"), listOf("freio", "antibloqueio", "velocidade roda", "CAN-C"), 1),
        Diagram("Alarme e entrada passiva", "Diagrama Alarme e Entrada Passiva (Passive Entry) -.pdf", "Acesso e segurança",
            listOf("BCM", "RFH", "antenas de acesso"), listOf("alarme", "chave", "keyless", "passive entry", "travamento"), 1),
        Diagram("Bancos elétricos", "FREEMONT_PRECISION_BANCOS_ELETRICOS.pdf", "Conforto",
            listOf("motores de regulagem dos bancos"), listOf("assento", "banco", "regulagem", "motor elétrico"), 1),
        Diagram("Climatizador", "FREEMONT_PRECISION_CLIMATIZADOR.pdf", "Climatização",
            listOf("módulo HVAC", "atuadores", "sensores"), listOf("ar condicionado", "ventilação", "temperatura", "HVAC"), 3),
        Diagram("Espelhos retrovisores", "FREEMONT_PRECISION_ESPELHOS_RETROVISORES.pdf", "Carroceria",
            listOf("retrovisores externos", "retrovisor interno eletrocrômico", "PDC"), listOf("espelho", "rebatimento", "ajuste"), 1),
        Diagram("Gerenciamento do motor", "FREEMONT_PRECISION_GERENCIAMENTO_MOTOR.pdf", "Motor",
            listOf("PCM", "bomba de combustível", "relés de atuadores"), listOf("injeção", "ignição", "combustível", "sensores", "atuadores"), 3),
        Diagram("Iluminação interna", "FREEMONT_PRECISION_ILUMINACAO_INTERNA.pdf", "Iluminação",
            listOf("luzes internas", "BCM"), listOf("cortesia", "teto", "painel", "lâmpadas"), 1),
        Diagram("Rede CAN-C / CAN-IHS", "FREEMONT_PRECISION_REDE_CAN_C_IHS.pdf", "Redes de comunicação",
            listOf("BCM", "conector estrela", "módulos na rede"), listOf("CAN", "CAN-C", "IHS", "comunicação", "rede"), 1),
        Diagram("Rede LIN BUS", "FREEMONT_PRECISION_REDE_LIN_BUS.pdf", "Redes de comunicação",
            listOf("RFH", "DSM", "ESCL", "módulos LIN"), listOf("LIN", "comunicação", "rede", "coluna direção"), 1),
        Diagram("Sistema de estacionamento", "FREEMONT_PRECISION_SISTEMA_ESTACIONAMENTO.pdf", "Assistência ao estacionamento",
            listOf("PDC interno", "câmera de ré", "módulo de assistência"), listOf("sensor estacionamento", "ré", "câmera", "proximidade"), 1),
        Diagram("Travas das portas", "FREEMONT_PRECISION_TRAVAS_PORTAS.pdf", "Carroceria",
            listOf("BCM", "atuadores das travas"), listOf("fechadura", "travamento", "destravamento", "porta"), 1),
        Diagram("Vidros elétricos", "FREEMONT_PRECISION_VIDROS_ELETRICOS.pdf", "Carroceria",
            listOf("módulos e motores dos vidros"), listOf("janela", "levantador", "interruptor", "porta"), 1),
        Diagram("Quadro de instrumentos", "FREEMONT_QUADRO_INSTRUMENTOS.pdf", "Painel e instrumentos",
            listOf("painel de instrumentos", "BCM"), listOf("cluster", "velocímetro", "indicadores", "luzes espia"), 1),
        Diagram("Alimentação principal e partida", "FREEMONT_SISTEMA_ALIMENTACAO_PRINCIPALePARTIDA.pdf", "Partida e carga",
            listOf("bateria", "motor de partida", "PDC", "alternador"), listOf("partida", "arranque", "carga", "alimentação", "ignição"), 1),
        Diagram("Sistema Uconnect", "FREEMONT_SISTEMA_UCONNECT.pdf", "Multimídia",
            listOf("rádio", "Uconnect", "módulos de áudio"), listOf("som", "rádio", "alto-falante", "multimídia"), 2),
        Diagram("Tomada 12 V", "FREEMONT_TOMADA_12V.pdf", "Alimentação de acessórios",
            listOf("tomadas auxiliares", "fusíveis"), listOf("acendedor", "12v", "energia", "acessórios"), 1),
        Diagram("Transmissão automática", "FREEMONT_TRANSMISSAO_AUTOMATICA.pdf", "Transmissão 41TE",
            listOf("sensor de posição da alavanca", "temperatura do óleo", "corpo de eletroválvulas"), listOf("câmbio", "41TE", "seletor", "solenoides", "transmissão"), 1),
        Diagram("Piloto automático", "PILOTO_AUTOMATICO.pdf", "Comandos de condução",
            listOf("SCM", "SAS", "alavanca multifuncional"), listOf("cruise control", "volante", "comando", "LIN BUS"), 1)
    )

    fun search(query: String): List<Diagram> {
        val terms = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (terms.isEmpty()) return diagrams
        return diagrams.filter { d ->
            val fields = listOf(d.title, d.fileName, d.system) + d.components + d.keywords
            terms.all { term -> fields.any { it.contains(term, ignoreCase = true) } }
        }.sortedWith(compareBy<Diagram> { !it.title.equals(query.trim(), true) }.thenBy { it.system }.thenBy { it.title })
    }
}
