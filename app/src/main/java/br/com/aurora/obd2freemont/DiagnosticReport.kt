package br.com.aurora.obd2freemont

/** Generic OBD-II only. No manufacturer-specific requests or module addressing. */
internal object DiagnosticReport {
    enum class DtcStatus(val label: String) {
        STORED("Confirmado / armazenado (Service 03)"),
        PENDING("Pendente (Service 07)"),
        PERMANENT("Permanente (Service 0A)")
    }

    data class Reading(
        val service: String,
        val status: String,
        val codes: List<Elm327Protocol.Dtc>,
        val dtcStatus: DtcStatus? = null
    )
    data class ObdStatus(val milOn: Boolean, val storedDtcCount: Int, val rawMonitorBytes: List<Int>)
    data class Finding(val dtc: Elm327Protocol.Dtc, val statuses: Set<DtcStatus>)

    fun parse(service: String, mode: Int, marker: String, raw: String): Reading {
        val bytes = Elm327Protocol.responseBytes(raw)
        val expected = marker.toInt(16)
        val status = when {
            Elm327Protocol.isNoData(raw) -> "Sem resposta / serviço indisponível"
            expected !in bytes -> "Resposta não reconhecida"
            else -> "Resposta recebida"
        }
        val codes = if (status == "Resposta recebida") Elm327Protocol.decodeDtcs(raw, mode) else emptyList()
        val dtcStatus = when (mode) {
            3 -> DtcStatus.STORED
            7 -> DtcStatus.PENDING
            10 -> DtcStatus.PERMANENT
            else -> null
        }
        return Reading(service, status, codes, dtcStatus)
    }

    fun parseObdStatus(raw: String): ObdStatus? {
        val data = Elm327Protocol.payload(raw, "4101", 4) ?: return null
        return ObdStatus((data[0] and 0x80) != 0, data[0] and 0x7F, data.drop(1))
    }

    fun findings(readings: List<Reading>): List<Finding> {
        val byCode = linkedMapOf<String, Pair<Elm327Protocol.Dtc, MutableSet<DtcStatus>>>()
        readings.forEach { reading ->
            val status = reading.dtcStatus ?: return@forEach
            reading.codes.forEach { dtc ->
                val entry = byCode.getOrPut(dtc.code) { dtc to linkedSetOf() }
                entry.second.add(status)
            }
        }
        return byCode.values.map { Finding(it.first, it.second.toSet()) }
    }

    fun isClearAcknowledged(raw: String): Boolean {
        val bytes = Elm327Protocol.responseBytes(raw)
        val rejected = bytes.indices.any { i ->
            i + 2 < bytes.size && bytes[i] == 0x7F && bytes[i + 1] == 0x04
        }
        return !rejected && bytes.any { it == 0x44 }
    }

    fun format(
        readings: List<Reading>,
        vehicle: String = "Veículo não identificado",
        obdStatus: ObdStatus? = null
    ): String = buildString {
        append("AURORA • DIAGNÓSTICO OBD-II GENÉRICO\n")
        append("Veículo selecionado: $vehicle\n")
        append("Cobertura: emissões e módulos que respondem ao OBD-II.\n")
        append("ABS, airbag, câmbio e demais módulos específicos não foram varridos.\n")
        if (obdStatus != null) {
            append("\nESTADO GERAL DA ECU (MODE 01 PID 01)\n")
            append("MIL: " + if (obdStatus.milOn) "ACESO" else "apagado")
            append(" • DTC armazenados informados pela ECU: " + obdStatus.storedDtcCount + "\n")
            append("Estado bruto dos monitores: " + obdStatus.rawMonitorBytes.joinToString(" ") { "%02X".format(it) } + "\n")
            append("O contador/MIL é um resumo da ECU e não substitui a lista de DTC.\n")
        } else append("\nEstado geral da ECU: PID 01 01 não disponibilizado.\n")

        append("\nCÓDIGOS CONSOLIDADOS\n")
        val allFindings = findings(readings)
        if (allFindings.isEmpty()) append("Nenhum DTC decodificado nos serviços que responderam. Isso não equivale a uma varredura de todos os módulos.\n")
        allFindings.forEach { finding ->
            append(finding.dtc.code + " — " + finding.dtc.description + "\n")
            append("Status: " + finding.statuses.joinToString(" • ") { it.label } + "\n")
            append("Família: " + finding.dtc.family + " • Origem: " + finding.dtc.origin + "\n")
            val knowledge = VehicleFaultDatabase.find(finding.dtc.code)
            if (knowledge != null) {
                append("Sistema: " + knowledge.system + " • " + knowledge.confidence + "\n")
                append("Sintomas possíveis: " + knowledge.symptoms + "\n")
                append("Causas possíveis: " + knowledge.possibleCauses + "\n")
                append("Verificações sugeridas: " + knowledge.checks + "\n")
                append("Aplicação: " + knowledge.applicability + "\n")
            } else append("Base local: sem ficha técnica cadastrada; consultar informação OEM pelo VIN.\n")
        }
        append("\nDETALHE POR SERVIÇO\n")
        readings.forEach { reading ->
            append(reading.service + ": " + reading.status + "\n")
            if (reading.codes.isNotEmpty()) append("Códigos retornados: " + reading.codes.joinToString { it.code } + "\n")
        }
        append("\nAusência de códigos não comprova ausência de defeitos.\n")
        append("Limpar códigos não corrige a causa; códigos permanentes podem permanecer até a ECU validar o reparo.\n")
    }
}
