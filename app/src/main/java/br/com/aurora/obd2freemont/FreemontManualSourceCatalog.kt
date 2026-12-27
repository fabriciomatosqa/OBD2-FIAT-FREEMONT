package br.com.aurora.obd2freemont

/** Inventário das fontes prioritárias da etapa 13. PDFs permanecem locais. */
internal object FreemontManualSourceCatalog {
 data class Source(val fileName:String,val category:FreemontManualCatalog.Category,val pages:Int,val purpose:String)
 const val PDF_COUNT=80
 const val TOTAL_PAGES=2231
 const val PINOUT_COUNT=10
 const val WIRING_DIAGRAM_COUNT=26
 const val GENERAL_DIAGNOSTIC_COUNT=41
 const val COMPONENT_LOCATION_COUNT=2
 const val OWNER_MANUAL_COUNT=1
 val prioritySources=listOf(
  Source("MODULO PCM - DIAGNOSTICO.pdf",FreemontManualCatalog.Category.WIRING,696,"Procedimentos de diagnóstico PCM 2.4; consultar página PDF do DTC."),
  Source("DIAGNOSTICO MOTOR E CAMBIO.pdf",FreemontManualCatalog.Category.SYSTEM,207,"Diagnóstico PCM/41TE-GPEC; confirmar aplicação antes de usar."),
  Source("CONECTOR_PCM.pdf",FreemontManualCatalog.Category.CONNECTOR,8,"Referência de conectores PCM; conferir desenho na página."),
  Source("CONECTOR_TRANSMISSAO_C105.pdf",FreemontManualCatalog.Category.CONNECTOR,2,"Referência do conector de transmissão C105."),
  Source("FREEMONT_LOCALIZACAO_CENTRAIS.pdf",FreemontManualCatalog.Category.COMPONENT_LOCATION,1,"Arquitetura e localização das centrais."),
  Source("FREEMONT_LOCALIZACAO_PONTOS_MASSA.pdf",FreemontManualCatalog.Category.COMPONENT_LOCATION,1,"Localização dos pontos de massa.")
 )
 fun search(query:String):List<Source> {
  val terms=query.trim().lowercase().split(Regex("\\\\s+")).filter { it.isNotBlank() }
  if(terms.isEmpty()) return prioritySources
  return prioritySources.filter { s -> val hay=(s.fileName+" "+s.purpose).lowercase(); terms.all { hay.contains(it) } }
 }
}
