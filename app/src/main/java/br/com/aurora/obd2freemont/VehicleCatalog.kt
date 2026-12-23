package br.com.aurora.obd2freemont

data class VehicleProfile(
    val brand: String,
    val model: String,
    val years: IntRange,
    val engine: String,
    val transmission: String,
    val market: String,
    val notes: String
) {
    val label: String get() = "$brand $model • $engine"
}

/**
 * Initial verified application matrix. Options are intentionally explicit:
 * the selector does not infer a powertrain from a model name alone.
 */
object VehicleCatalog {
    val profiles = listOf(
        VehicleProfile("Fiat", "Freemont", 2011..2016, "2.4 16V gasolina (EDG, 2.360 cm³, 172 cv)", "Automático 4 marchas (41TE/VLP)", "Brasil / América Latina", "Configuração brasileira 2.4 automática confirmada para a família 41TE/VLP. O módulo e a calibração exatos dependem do VIN e do acabamento."),
        VehicleProfile("Fiat", "Freemont", 2011..2016, "2.0 Multijet diesel 136 cv", "Manual 6 marchas", "Europa", "Aplicação europeia; não selecionar para veículo brasileiro sem confirmar VIN."),
        VehicleProfile("Fiat", "Freemont", 2011..2016, "2.0 Multijet diesel 140 cv", "Manual 6 marchas / Automático", "Europa", "Aplicação e transmissão variam por mercado."),
        VehicleProfile("Fiat", "Freemont", 2011..2016, "2.0 Multijet diesel 170 cv", "Manual 6 marchas / Automático", "Europa", "Aplicação e transmissão variam por mercado."),
        VehicleProfile("Fiat", "Freemont", 2011..2016, "3.6 V6 gasolina (ERB)", "Automático 6 marchas", "Mercados selecionados", "Confirmar disponibilidade da versão no país e ano."),
        VehicleProfile("Dodge", "Journey", 2009..2020, "2.4 16V gasolina (ED3)", "Automático 4 marchas / manual 5 marchas", "América do Norte / América Latina / Europa", "Combinações de câmbio e acabamento variam por ano e mercado."),
        VehicleProfile("Dodge", "Journey", 2009..2010, "2.7 V6 gasolina (EER)", "Automático 6 marchas", "América do Norte / Europa", "Confirmar combustível flex/E85 e configuração pelo VIN."),
        VehicleProfile("Dodge", "Journey", 2011..2019, "3.6 V6 Pentastar (ERB)", "Automático 6 marchas", "América do Norte / América Latina", "Tração e código de transmissão variam conforme versão."),
        VehicleProfile("Dodge", "Journey", 2009..2010, "2.0 CRD diesel", "Manual / automático / dupla embreagem", "Europa", "Motor diesel europeu; confirmar tipo exato de transmissão pelo VIN."),
        VehicleProfile("Dodge", "Journey", 2011..2015, "2.0 MultiJet diesel 136 cv", "Manual 6 marchas / automático", "Europa", "Aplicação europeia; confirmar código de motor."),
        VehicleProfile("Dodge", "Journey", 2011..2015, "2.0 MultiJet diesel 163 cv", "Manual 6 marchas / automático", "Europa", "Aplicação europeia; confirmar código de motor."),
        VehicleProfile("Dodge", "Journey", 2011..2015, "2.0 MultiJet diesel 170 cv", "Manual 6 marchas / automático", "Europa", "Aplicação europeia; confirmar código de motor.")
    )

    val brands = listOf("Fiat", "Dodge")

    fun modelsFor(brand: String): List<String> = profiles.filter { it.brand == brand }.map { it.model }.distinct()

    fun yearsFor(brand: String, model: String): List<Int> =
        profiles.filter { it.brand == brand && it.model == model }
            .flatMap { it.years.toList() }.distinct().sortedDescending()

    fun enginesFor(brand: String, model: String, year: Int): List<VehicleProfile> =
        profiles.filter { it.brand == brand && it.model == model && year in it.years }

    fun profile(brand: String, model: String, year: Int, engine: String): VehicleProfile? =
        enginesFor(brand, model, year).firstOrNull { it.engine == engine }
}

data class FaultKnowledge(
    val code: String,
    val system: String,
    val title: String,
    val symptoms: String,
    val possibleCauses: String,
    val checks: String,
    val applicability: String = "OBD-II genérico; confirmar estratégia da ECU",
    val confidence: String = "Descrição genérica SAE",
    val source: String = "SAE J2012 / documentação OBD-II"
)

/**
 * Curated starter database. Generic SAE definitions are not presented as
 * manufacturer-specific repair instructions. Manufacturer-specific entries
 * must be added only with a traceable service-data source.
 */
object VehicleFaultDatabase {
    val entries = listOf(
        FaultKnowledge("P0001","Combustível","Circuito do regulador de volume de combustível — aberto","Dificuldade de partida, perda de potência ou funcionamento irregular.","Circuito/chicote aberto, conector, alimentação ou atuador do sistema de combustível.","Inspecionar conectores e chicote; conferir alimentação, aterramento e comando conforme manual do motor."),
        FaultKnowledge("P0010","Sincronismo variável","Circuito do atuador de posição do comando A — banco 1","Luz de injeção, marcha lenta irregular e perda de desempenho.","Solenoide VVT, óleo inadequado/baixo, chicote, conector ou falha mecânica de sincronismo.","Verificar nível/especificação do óleo, resistência e alimentação do solenoide; comparar ângulo comandado e real."),
        FaultKnowledge("P0011","Sincronismo variável","Comando A adiantado ou desempenho do sistema — banco 1","Marcha lenta irregular, ruído na partida, consumo elevado ou perda de potência.","Óleo degradado/baixo, válvula VVT travada, passagem de óleo obstruída ou sincronismo mecânico.","Conferir óleo e pressão, inspecionar solenoide e comparar dados de fase antes de desmontar."),
        FaultKnowledge("P0012","Sincronismo variável","Comando A excessivamente atrasado — banco 1","Perda de potência, marcha lenta irregular e aumento de consumo.","Solenoide VVT, circuito elétrico, óleo ou sincronismo mecânico.","Verificar óleo, circuito do atuador e correlação entre virabrequim e comando."),
        FaultKnowledge("P0030","Emissões","Aquecedor do sensor de oxigênio — banco 1 sensor 1","Luz de injeção, consumo elevado e emissões fora do esperado.","Sensor lambda, fusível, chicote, conector ou alimentação do aquecedor.","Testar alimentação, resistência do aquecedor e continuidade do chicote."),
        FaultKnowledge("P0101","Admissão","Faixa/desempenho do sensor de fluxo de ar (MAF)","Perda de potência, marcha lenta instável e consumo alterado.","MAF contaminado/defeituoso, entrada falsa de ar, filtro obstruído ou chicote.","Inspecionar filtro e dutos; procurar entrada falsa de ar e comparar leitura MAF com dados de referência."),
        FaultKnowledge("P0115","Arrefecimento","Circuito do sensor de temperatura do líquido de arrefecimento","Ventoinha acionando incorretamente, partida difícil ou leitura anormal de temperatura.","Sensor ECT, conector, chicote, aterramento ou nível de líquido inadequado.","Com motor frio, comparar ECT com temperatura ambiente; testar circuito e conferir nível do sistema."),
        FaultKnowledge("P0116","Arrefecimento","Faixa/desempenho do sensor de temperatura do líquido de arrefecimento","Aquecimento demorado, leitura oscilante ou ventoinha fora do padrão.","Sensor ECT, termostato, conexão elétrica ou circulação do líquido.","Comparar temperatura lida durante aquecimento e verificar abertura do termostato."),
        FaultKnowledge("P0117","Arrefecimento","Sinal baixo no circuito do sensor ECT","Leitura de temperatura excessivamente alta ou estratégia de emergência.","Curto à massa, sensor defeituoso ou chicote danificado.","Inspecionar chicote e conector; medir sinal conforme diagrama elétrico."),
        FaultKnowledge("P0118","Arrefecimento","Sinal alto no circuito do sensor ECT","Leitura de temperatura extremamente baixa ou partida/enriquecimento inadequados.","Circuito aberto, conector solto, sensor ECT ou alimentação de referência.","Verificar continuidade e referência; comparar leitura com motor frio."),
        FaultKnowledge("P0128","Arrefecimento","Temperatura do motor abaixo da temperatura de regulagem do termostato","Aquecimento lento, calefação fraca e consumo elevado.","Termostato travado aberto, ECT impreciso ou condições de condução muito frias.","Monitorar curva de aquecimento e conferir termostato antes de substituir sensores."),
        FaultKnowledge("P0130","Emissões","Circuito do sensor de oxigênio — banco 1 sensor 1","Consumo elevado, marcha irregular e luz de injeção.","Sensor lambda, chicote, vazamento no escape ou mistura fora do esperado.","Analisar sinal lambda, correções de combustível e vazamentos no escape."),
        FaultKnowledge("P0135","Emissões","Aquecedor do sensor de oxigênio — banco 1 sensor 1","Aumento de emissões na fase fria e luz de injeção.","Aquecedor interno do sensor, fusível, chicote ou relé/alimentação.","Testar resistência e alimentação do aquecedor conforme especificação."),
        FaultKnowledge("P0171","Mistura","Sistema muito pobre — banco 1","Marcha lenta irregular, hesitação e perda de potência.","Entrada falsa de ar, baixa pressão de combustível, MAF, injetores ou vazamento no escape antes do sensor.","Avaliar STFT/LTFT, pressão de combustível, MAF e teste de fumaça na admissão."),
        FaultKnowledge("P0172","Mistura","Sistema muito rico — banco 1","Consumo elevado, cheiro de combustível, fumaça escura ou falhas.","Injetor gotejando, pressão alta, MAF/ECT incorreto ou purga EVAP travada.","Analisar correções, pressão, temperatura lida e estanqueidade dos injetores."),
        FaultKnowledge("P0201","Injeção","Circuito do injetor do cilindro 1","Falha de combustão, marcha irregular e perda de potência.","Injetor, conector, chicote ou driver da ECU.","Inspecionar circuito e comparar resistência/acionamento conforme manual."),
        FaultKnowledge("P0300","Ignição/combustão","Falhas aleatórias ou múltiplas de combustão","Trepidação, perda de potência, luz de injeção piscando e risco ao catalisador.","Velas, bobinas, injetores, pressão de combustível, entrada falsa de ar ou compressão.","Identificar contadores por cilindro; inspecionar ignição, mistura e compressão. Se MIL piscar, evitar rodar."),
        FaultKnowledge("P0301","Ignição/combustão","Falha de combustão no cilindro 1","Motor trepidando, perda de potência e marcha lenta irregular.","Vela, bobina, injetor, compressão ou entrada falsa de ar localizada.","Trocar componentes entre cilindros somente quando apropriado e verificar se a falha acompanha o componente."),
        FaultKnowledge("P0302","Ignição/combustão","Falha de combustão no cilindro 2","Motor trepidando, perda de potência e marcha lenta irregular.","Vela, bobina, injetor, compressão ou entrada falsa de ar localizada.","Verificar ignição, injeção e compressão do cilindro 2."),
        FaultKnowledge("P0303","Ignição/combustão","Falha de combustão no cilindro 3","Motor trepidando, perda de potência e marcha lenta irregular.","Vela, bobina, injetor, compressão ou entrada falsa de ar localizada.","Verificar ignição, injeção e compressão do cilindro 3."),
        FaultKnowledge("P0304","Ignição/combustão","Falha de combustão no cilindro 4","Motor trepidando, perda de potência e marcha lenta irregular.","Vela, bobina, injetor, compressão ou entrada falsa de ar localizada.","Verificar ignição, injeção e compressão do cilindro 4."),
        FaultKnowledge("P0420","Emissões","Eficiência do catalisador abaixo do limite — banco 1","Luz de injeção, emissões elevadas e, às vezes, perda de desempenho.","Catalisador degradado, falha de combustão, vazamento no escape ou sensores lambda.","Corrigir falhas de mistura/ignição primeiro; comparar sensores pré e pós-catalisador."),
        FaultKnowledge("P0442","EVAP","Pequeno vazamento no sistema de emissões evaporativas","Luz de injeção, geralmente sem alteração perceptível na condução.","Tampa do tanque, mangueiras, válvula de purga/ventilação ou cânister.","Verificar tampa e linhas; realizar teste de fumaça quando disponível."),
        FaultKnowledge("P0455","EVAP","Grande vazamento no sistema de emissões evaporativas","Luz de injeção e possível odor de combustível.","Tampa ausente/mal vedada, mangueira desconectada, cânister ou válvula EVAP.","Inspecionar tampa, mangueiras e válvulas; teste de fumaça é recomendado."),
        FaultKnowledge("P0500","Velocidade","Falha no sinal do sensor de velocidade do veículo","Velocímetro irregular, ABS/controle de estabilidade com alertas ou troca de marcha alterada.","Sensor de velocidade, sensores de roda, chicote ou comunicação entre módulos.","Comparar velocidade no scanner com painel e dados dos módulos; localizar qual sensor fornece o sinal."),
        FaultKnowledge("P0562","Elétrica","Tensão do sistema baixa","Partida fraca, vários avisos simultâneos e módulos reiniciando.","Bateria descarregada, alternador, cabos, aterramentos ou consumo parasita.","Medir bateria em repouso e durante partida; testar carga do alternador e quedas de tensão."),
        FaultKnowledge("P0601","Gerenciamento eletrônico","Erro de memória interna do módulo de controle","Luz de injeção e funcionamento irregular ou modo de emergência.","Alimentação/aterramento instável, corrupção interna ou falha da ECU.","Verificar alimentação e aterramentos antes de condenar o módulo; seguir procedimento OEM."),
        FaultKnowledge("P0700","Transmissão","Solicitação de indicação de falha do sistema de transmissão","Luz de avaria, modo de emergência ou mudanças anormais.","O TCM registrou um ou mais DTCs próprios; P0700 não identifica a causa.","Ler códigos diretamente no módulo da transmissão com ferramenta/protocolo compatível. Não trocar peças com base apenas no P0700."),
        FaultKnowledge("P0715","Transmissão","Circuito do sensor de rotação de entrada/turbina","Trocas bruscas, patinação ou modo de emergência.","Sensor, chicote, conector, fluido ou falha interna da transmissão.","Ler DTCs do TCM e comparar rotações de entrada/saída; seguir manual específico."),
        FaultKnowledge("P0730","Transmissão","Relação de transmissão incorreta","Patinação, rotação elevada sem aceleração proporcional ou modo de emergência.","Nível/condição do fluido, pressão hidráulica, solenoides ou desgaste interno.","Confirmar nível e especificação do fluido pelo procedimento correto; analisar dados e códigos do TCM.")
    )

    private val byCode = entries.associateBy { it.code }
    fun find(code: String): FaultKnowledge? = byCode[code.uppercase()] ?: TransmissionFaultDatabase.find(code)
}
