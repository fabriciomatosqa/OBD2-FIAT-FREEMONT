package br.com.aurora.obd2freemont

/** Generic OBD-II only. No manufacturer-specific requests or module addressing. */
internal object DiagnosticReport {
    data class Reading(val service: String, val status: String, val codes: List<Elm327Protocol.Dtc>)

    fun parse(service: String, mode: Int, marker: String, raw: String): Reading {
        val bytes = Elm327Protocol.responseBytes(raw)
        val expected = marker.toInt(16)
        val status = when {
            Elm327Protocol.isNoData(raw) -> "Sem resposta / serviço indisponível"
            expected !in bytes -> "Resposta não reconhecida"
            else -> "Resposta recebida"
        }
        val codes = if (status == "Resposta recebida") Elm327Protocol.decodeDtcs(raw, mode) else emptyList()
        return Reading(service, status, codes)
    }

    fun format(readings: List<Reading>, vehicle: String = "Veículo não identificado"): String = buildString {
        append("AURORA • DIAGNÓSTICO OBD-II GENÉRICO\n")
        append("Veículo selecionado: $vehicle\n")
        append("Cobertura: emissões e módulos que respondem ao OBD-II.\n")
        append("ABS, airbag, câmbio e demais módulos específicos não foram varridos.\n\n")
        for (reading in readings) {
            append("${reading.service}: ${reading.status}\n")
            if (reading.codes.isNotEmpty()) {
                reading.codes.forEach { dtc ->
                    append("${dtc.code} — ${dtc.description}\n")
                    VehicleFaultDatabase.find(dtc.code)?.let { knowledge ->
                        append("Sistema: ${knowledge.system} • ${knowledge.confidence}\n")
                        append("Sintomas possíveis: ${knowledge.symptoms}\n")
                        append("Causas possíveis: ${knowledge.possibleCauses}\n")
                        append("Verificações sugeridas: ${knowledge.checks}\n")
                        append("Aplicação: ${knowledge.applicability}\n")
                    } ?: append("Base local: sem ficha técnica cadastrada para este código; consultar informação OEM pelo VIN.\n")
                }
            } else if (reading.status == "Resposta recebida") {
                append("Nenhum código decodificado nesta resposta.\n")
            }
            append("\n")
        }
        append("Ausência de códigos não comprova ausência de defeitos.\n")
        append("Limpar códigos não corrige a causa; códigos permanentes dependem da ECU.\n")
    }
}
