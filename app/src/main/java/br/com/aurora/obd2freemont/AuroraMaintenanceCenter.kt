package br.com.aurora.obd2freemont

import java.io.File
import java.util.Base64

/** Histórico local de serviços informado pelo usuário; não presume intervalos universais. */
internal object AuroraMaintenanceCenter {
    data class Record(val timestamp: Long, val odometerKm: Long?, val service: String, val details: String, val nextOdometerKm: Long?, val nextDueAt: Long?)

    fun load(file: File): List<Record> = runCatching {
        if (!file.exists()) return emptyList()
        file.readLines().mapNotNull { line ->
            val p = line.split('|')
            if (p.size != 6) return@mapNotNull null
            Record(p[0].toLong(), p[1].toLongOrNull(), decode(p[2]), decode(p[3]), p[4].toLongOrNull(), p[5].toLongOrNull())
        }
    }.getOrDefault(emptyList()).sortedByDescending { it.timestamp }

    fun save(file: File, records: List<Record>) {
        file.parentFile?.mkdirs()
        file.writeText(records.sortedByDescending { it.timestamp }.joinToString("\n") { r ->
            listOf(r.timestamp.toString(), r.odometerKm?.toString().orEmpty(), encode(r.service), encode(r.details), r.nextOdometerKm?.toString().orEmpty(), r.nextDueAt?.toString().orEmpty()).joinToString("|")
        })
    }

    fun reminders(records: List<Record>, currentOdometerKm: Long?, now: Long): List<String> = buildList {
        records.forEach { r ->
            r.nextOdometerKm?.let { due ->
                if (currentOdometerKm != null) {
                    when {
                        currentOdometerKm >= due -> add("VENCIDO • " + r.service + ": próxima referência em " + due + " km (odômetro informado: " + currentOdometerKm + " km).")
                        due - currentOdometerKm <= 1000 -> add("PRÓXIMO • " + r.service + ": previsão em " + due + " km (" + (due - currentOdometerKm) + " km restantes).")
                    }
                } else add("ODÔMETRO PENDENTE • " + r.service + ": próxima referência em " + due + " km; informe a quilometragem atual.")
            }
            r.nextDueAt?.let { due ->
                when {
                    now >= due -> add("DATA ATINGIDA • " + r.service + ": revisão prevista para " + java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("pt", "BR")).format(java.util.Date(due)) + ".")
                    due - now <= 30L * 24 * 60 * 60 * 1000 -> add("DATA PRÓXIMA • " + r.service + ": revisão prevista nos próximos 30 dias.")
                }
            }
        }
    }

    private fun encode(value: String): String = Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))
    private fun decode(value: String): String = String(Base64.getDecoder().decode(value), Charsets.UTF_8)
}
