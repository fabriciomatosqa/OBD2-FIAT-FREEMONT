package br.com.aurora.obd2freemont

/** Curated manufacturer communications indexed from public NHTSA PDFs. Shared platform does not imply interchangeability. */
internal object TechnicalBulletinDatabase {
    data class Bulletin(
        val id: String, val title: String, val date: String, val system: String,
        val symptom: String, val dtcs: List<String>, val make: String, val model: String,
        val years: IntRange, val engineTokens: List<String>, val applicability: String,
        val action: String, val sourceUrl: String, val sourceLabel: String
    )

    val entries = listOf(
        Bulletin("08-063-12","Indicador de combustível não marca cheio após abastecimento","11/12/2012","Elétrica / alimentação",
            "Após completar o tanque, o marcador pode não chegar a cheio. A condição pode ocorrer sem DTC.",
            listOf("P0460","P2065","P0461","P0462","P0463","U110C","U1411"),"Dodge","Journey",2011..2012,listOf("2.4","3.6","2.0"),
            "Motor 3.6L (ERB) ou 2.0L diesel (EBT) com tanque 20,5 galões (NFP), ou 2.4L (ED3) com tanque NFP/XDC; fabricado antes de 30/05/2012. NÃO se aplica a AWD.",
            "O fabricante descreve substituição do módulo da bomba após confirmar a condição e a aplicação. Verificar VIN, tanque, tração e mercado antes de considerar o boletim.",
            "https://static.nhtsa.gov/odi/tsbs/2012/MC-10128940-9999.pdf","Chrysler Service Bulletin 08-063-12 • NHTSA"),
        Bulletin("18-032-12","Aceleração abaixo do desejado a partir da marcha lenta","03/11/2012","Motor / PCM",
            "Resposta de aceleração abaixo do esperado ao sair da marcha lenta.",emptyList(),"Dodge","Journey",2011..2013,listOf("2.0"),
            "Somente Journey internacional com motor 2.0 diesel (EBT), fabricado antes de 08/10/2012. Não extrapolar para 2.4/3.6 ou Freemont.",
            "Prevê verificação dos sistemas do motor e reprogramação seletiva do PCM com ferramenta e procedimento de fábrica. Exige wiTECH e suporte de tensão; não executar via ELM327.",
            "https://static.nhtsa.gov/odi/tsbs/2012/MC-10216326-9999.pdf","Chrysler Service Bulletin 18-032-12 • NHTSA"),
        Bulletin("18-006-13","Perda de desempenho com acelerador totalmente pressionado","01/02/2013","Motor / PCM",
            "Redução de potência (derate) em aceleração com acelerador totalmente pressionado.",emptyList(),"Dodge","Journey",2011..2012,listOf("2.0"),
            "Somente Journey internacional 2.0 turbo diesel (EBT), câmbio manual C635 de 6 marchas (DE1), potência 136/140 cv, fabricado antes de 16/01/2013.",
            "Confirmar elegibilidade pelo VIN e reprogramar o PCM com ferramenta de fábrica. Não é atualização via ELM327 nem autorização para reprogramação improvisada.",
            "https://static.nhtsa.gov/odi/tsbs/2013/MC-10138985-9999.pdf","Chrysler Service Bulletin 18-006-13 • NHTSA"),
        Bulletin("02-001-13","Ruído na dianteira ao passar por irregularidades ou esterçar","06/03/2013","Suspensão dianteira",
            "Ruído na região superior do conjunto do amortecedor dianteiro ao passar em ondulações ou virar o volante.",emptyList(),"Dodge","Journey",2012..2013,emptyList(),
            "Veículos fabricados entre 01/12/2011 e 05/12/2012. Confirmar data de fabricação.",
            "Localizar o ruído no rolamento superior do suporte com ferramenta de escuta de chassi. O boletim orienta não substituir o amortecedor se a causa não foi confirmada.",
            "https://static.nhtsa.gov/odi/tsbs/2013/MC-10216273-9999.pdf","Chrysler Service Bulletin 02-001-13 • NHTSA"),
        Bulletin("09-002-14 REV. B","MIL com P0300, P0302, P0304 ou P0306 — motor 3.6L","15/12/2014","Motor / combustão",
            "Luz de injeção associada a falhas múltiplas ou nos cilindros 2, 4 e 6.",listOf("P0300","P0302","P0304","P0306"),"Dodge","Journey",2011..2013,listOf("3.6"),
            "Somente motor 3.6L Pentastar (ERB), Journey código JC, anos 2011–2013. Cobertura depende de VIN, país e regras locais.",
            "Exige teste de vazamento dos cilindros 2, 4 e 6. A troca do cabeçote só é indicada se o teste confirmar vazamento igual ou superior a 25%. Não condenar pelo DTC isolado.",
            "https://static.nhtsa.gov/odi/tsbs/2014/MC-10139897-9999.pdf","Chrysler Service Bulletin 09-002-14 Rev. B • NHTSA"),
        Bulletin("08-028-14","Melhorias de software do rádio UConnect Touch","07/03/2014","Multimídia / rádio",
            "Possíveis falhas de roteamento para postos, opção de banco aquecido indisponível, ícone de navegação invertido ou erro de checksum de mapas.",emptyList(),"Dodge","Journey",2011..2012,emptyList(),
            "Veículos fabricados até 02/07/2012 com rádio UConnect Touch códigos RB5, RE2, RB4, RB6, RE3 ou RE6.",
            "Atualização do software do rádio com mídia e procedimento específicos. Confirmar código e versão instalada; não aplicar firmware de outra unidade.",
            "https://static.nhtsa.gov/odi/tsbs/2014/MC-10136991-9999.pdf","Chrysler Service Bulletin 08-028-14 • NHTSA")
    )

    fun matches(profile: VehicleProfile?, year: Int?): List<Bulletin> {
        if (profile == null || year == null) return emptyList()
        return entries.filter { b ->
            b.make.equals(profile.brand,true) && b.model.equals(profile.model,true) &&
                year in b.years && (b.engineTokens.isEmpty() || b.engineTokens.any { profile.engine.contains(it,true) })
        }
    }

    fun search(profile: VehicleProfile?, year: Int?, query: String): List<Bulletin> {
        val source = if (profile == null || year == null) entries else matches(profile, year)
        if (query.isBlank()) return source
        return source.filter { b ->
            listOf(b.id,b.title,b.system,b.symptom,b.applicability,b.action,b.dtcs.joinToString(" "))
                .any { it.contains(query.trim(),true) }
        }
    }
}
