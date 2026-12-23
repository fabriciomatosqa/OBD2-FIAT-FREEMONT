package br.com.aurora.obd2freemont

/** Pure OBD-II response parsing, independent from Android UI and Bluetooth. */
internal object Elm327Protocol {
    enum class DtcFamily { POWERTRAIN, BODY, CHASSIS, NETWORK }
    enum class DtcOrigin { GENERIC_OBD, MANUFACTURER_SPECIFIC }
    data class Dtc(
        val code: String,
        val description: String,
        val family: DtcFamily = classifyFamily(code),
        val origin: DtcOrigin = classifyOrigin(code)
    )

    fun classifyFamily(code: String): DtcFamily = when (code.uppercase().firstOrNull()) {
        'P' -> DtcFamily.POWERTRAIN
        'B' -> DtcFamily.BODY
        'C' -> DtcFamily.CHASSIS
        'U' -> DtcFamily.NETWORK
        else -> DtcFamily.POWERTRAIN
    }

    /** Conservative classification: P0xxx is generic powertrain; others need OEM validation. */
    fun classifyOrigin(code: String): DtcOrigin {
        val normalized = code.uppercase()
        if (!normalized.matches(Regex("[PCBU][0-9A-F]{4}"))) return DtcOrigin.MANUFACTURER_SPECIFIC
        return if (normalized.startsWith("P0")) DtcOrigin.GENERIC_OBD
        else DtcOrigin.MANUFACTURER_SPECIFIC
    }

    private val descriptions = mapOf(
        "P0300" to "Falhas aleatórias de combustão detectadas",
        "P0301" to "Falha de combustão no cilindro 1",
        "P0302" to "Falha de combustão no cilindro 2",
        "P0303" to "Falha de combustão no cilindro 3",
        "P0304" to "Falha de combustão no cilindro 4",
        "P0115" to "Circuito do sensor de temperatura do líquido de arrefecimento",
        "P0116" to "Faixa/desempenho do sensor de temperatura do arrefecimento",
        "P0117" to "Sinal baixo no circuito de temperatura do arrefecimento",
        "P0118" to "Sinal alto no circuito de temperatura do arrefecimento",
        "P0128" to "Temperatura do motor abaixo da regulagem esperada",
        "P0171" to "Sistema muito pobre — banco 1",
        "P0172" to "Sistema muito rico — banco 1",
        "P0420" to "Eficiência do catalisador abaixo do limite — banco 1",
        "P0442" to "Pequeno vazamento detectado no sistema EVAP",
        "P0455" to "Grande vazamento detectado no sistema EVAP",
        "P0500" to "Falha no circuito do sensor de velocidade do veículo",
        "P0700" to "Solicitação de indicação de falha do sistema de transmissão"
    )

    /** Removes ELM status lines and common CAN headers, returning response bytes. */
    fun responseBytes(raw: String): List<Int> {
        val tokens = raw.uppercase()
            .replace("SEARCHING...", " ")
            .replace("BUS INIT: OK", " ")
            .replace("STOPPED", " ")
            .replace("NO DATA", " ")
            .replace("UNABLE TO CONNECT", " ")
            .replace("CAN ERROR", " ")
            .split(Regex("[\\s\\r\\n]+"))
            .map { it.trim().replace(Regex("[^0-9A-F]"), "") }
            .filter { it.isNotEmpty() }
        val result = mutableListOf<Int>()
        for (token in tokens) {
            val payload = when {
                token.length >= 8 && token.startsWith("18") -> token.drop(8)
                token.length >= 6 && token.startsWith("7") && token.take(3).matches(Regex("7E[89A-F]")) -> token.drop(3)
                else -> token
            }
            payload.chunked(2).filter { it.length == 2 }.forEach { part ->
                part.toIntOrNull(16)?.let(result::add)
            }
        }
        return result
    }

    fun payload(raw: String, servicePid: String, count: Int): List<Int>? {
        val marker = servicePid.uppercase().chunked(2).mapNotNull { it.toIntOrNull(16) }
        val bytes = responseBytes(raw)
        val start = bytes.indices.firstOrNull { i ->
            i + marker.size <= bytes.size && marker.indices.all { j -> bytes[i + j] == marker[j] }
        } ?: return null
        val dataStart = start + marker.size
        if (dataStart + count > bytes.size) return null
        return bytes.subList(dataStart, dataStart + count)
    }

    fun decodeDtcs(raw: String, mode: Int): List<Dtc> {
        val marker = when (mode) { 3 -> 0x43; 7 -> 0x47; 10 -> 0x4A; else -> return emptyList() }
        val bytes = responseBytes(raw)
        val result = linkedMapOf<String, Dtc>()
        var cursor = 0
        while (cursor < bytes.size) {
            val responseStart = bytes.indices.firstOrNull { it >= cursor && bytes[it] == marker } ?: -1
            if (responseStart < 0) break
            cursor = responseStart + 1
            while (cursor + 1 < bytes.size && bytes[cursor] != marker) {
                val first = bytes[cursor]
                val secondByte = bytes[cursor + 1]
                cursor += 2
                if (first == 0 && secondByte == 0) continue
                val family = listOf('P', 'C', 'B', 'U')[first ushr 6]
                val second = (first ushr 4) and 0x3
                val third = first and 0xF
                val code = "${family}${second}${third.toString(16).uppercase()}${secondByte.toString(16).uppercase().padStart(2, '0')}"
                result[code] = Dtc(code, descriptions[code] ?: VehicleFaultDatabase.find(code)?.title ?: "Descrição específica não cadastrada; consulte a documentação do fabricante.")
            }
        }
        return result.values.toList()
    }

    fun supportedPids(raw: String, basePid: Int): Set<Int> {
        val bytes = payload(raw, "41%02X".format(basePid), 4) ?: return emptySet()
        val result = linkedSetOf<Int>()
        bytes.forEachIndexed { byteIndex, value ->
            for (bit in 0..7) if ((value and (1 shl (7 - bit))) != 0) {
                result += basePid + byteIndex * 8 + bit + 1
            }
        }
        return result
    }


    data class EcuIdentity(
        val vin: String? = null,
        val calibrationIds: List<String> = emptyList(),
        val calibrationVerificationNumbers: List<String> = emptyList(),
        val ecuNames: List<String> = emptyList()
    ) {
        fun reportLines(): List<String> = buildList {
            add("Módulo consultado: ECU que responde ao diagnóstico OBD-II (PCM/ECM quando aplicável)")
            ecuNames.forEach { add("Nome informado pela ECU: $it") }
            vin?.let { add("VIN informado pela ECU: $it") }
            calibrationIds.forEach { add("CAL ID: $it") }
            calibrationVerificationNumbers.forEach { add("CVN: $it") }
            if (size == 1) add("Identificação/calibração não disponibilizada pela ECU.")
        }
    }

    /** Extrai todos os registros ASCII do serviço OBD 09, preservando a ordem de resposta. */
    fun mode09AsciiRecords(raw: String, pid: Int): List<String> {
        val bytes = responseBytes(raw)
        val starts = bytes.indices.filter { i ->
            i + 2 < bytes.size && bytes[i] == 0x49 && bytes[i + 1] == pid
        }
        return starts.mapNotNull { start ->
            var cursor = start + 2
            if (cursor < bytes.size && bytes[cursor] in 1..0x20) cursor++ // índice do registro
            val chars = StringBuilder()
            while (cursor < bytes.size && !(cursor + 1 < bytes.size && bytes[cursor] == 0x49 && bytes[cursor + 1] == pid)) {
                val value = bytes[cursor++]
                if (value == 0x00) break
                if (value in 0x20..0x7E) chars.append(value.toChar())
                else if (chars.isNotEmpty()) break
            }
            chars.toString().trim().takeIf { it.isNotBlank() }
        }.distinct()
    }

    /** CVNs são registros binários de quatro bytes; são exibidos em hexadecimal, sem interpretação. */
    fun mode09HexRecords(raw: String, pid: Int, bytesPerRecord: Int = 4): List<String> {
        val bytes = responseBytes(raw)
        val starts = bytes.indices.filter { i ->
            i + 2 < bytes.size && bytes[i] == 0x49 && bytes[i + 1] == pid
        }
        return starts.mapNotNull { start ->
            var cursor = start + 2
            if (cursor < bytes.size && bytes[cursor] in 1..0x20) cursor++
            if (cursor + bytesPerRecord > bytes.size) return@mapNotNull null
            val data = bytes.subList(cursor, cursor + bytesPerRecord)
            if (data.any { it !in 0..255 }) null else data.joinToString("") { "%02X".format(it) }
        }.distinct()
    }

    /** Compatibility helper: first ASCII record from OBD service 09. */
    fun mode09Ascii(raw: String, pid: Int, record: Int = 1): String? =
        mode09AsciiRecords(raw, pid).getOrNull(record - 1)

    /** Mode 02 freeze-frame payload; frame 00 is the first stored snapshot. */
    fun mode02Payload(raw: String, pid: Int, count: Int): List<Int>? =
        payload(raw, "42%02X00".format(pid), count)

    fun decodeDtcPair(first: Int, second: Int): String? {
        if (first == 0 && second == 0) return null
        val family = listOf('P', 'C', 'B', 'U')[first ushr 6]
        val digit2 = (first ushr 4) and 0x3
        val digit3 = first and 0xF
        return "$family$digit2${digit3.toString(16).uppercase()}${second.toString(16).uppercase().padStart(2, '0')}"
    }

    fun isNoData(raw: String): Boolean = listOf("NO DATA", "UNABLE TO CONNECT", "CAN ERROR")
        .any { raw.contains(it, true) }
}
