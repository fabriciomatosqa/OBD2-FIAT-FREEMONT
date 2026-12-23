package br.com.aurora.obd2freemont

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Compares only DTCs present in locally saved diagnostic reports. */
internal object HealthHistory {
    data class Snapshot(val timestamp: Long, val report: String)
    data class Recurrence(
        val code: String,
        val occurrences: Int,
        val firstSeen: String,
        val lastSeen: String
    )
    data class RepairComparison(
        val beforeDate: String,
        val afterDate: String,
        val beforeCodes: Set<String>,
        val afterCodes: Set<String>,
        val resolvedCodes: List<String>,
        val persistentCodes: List<String>,
        val newCodes: List<String>
    )
    data class Analysis(
        val totalScans: Int,
        val recurringCodes: List<Recurrence>,
        val latestCodes: Set<String>,
        val previousCodes: Set<String>,
        val newCodes: List<String>,
        val clearedSincePrevious: List<String>,
        val persistentCodes: List<String>,
        val latestDate: String
    )

    private val dtcPattern = Regex("\\b[PCBU][0-9A-F]{4}\\b")
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))

    fun compareRepair(before: Snapshot, after: Snapshot): RepairComparison {
        val beforeCodes = dtcPattern.findAll(before.report.uppercase()).map { it.value }.toSet()
        val afterCodes = dtcPattern.findAll(after.report.uppercase()).map { it.value }.toSet()
        return RepairComparison(
            beforeDate = dateFormat.format(Date(before.timestamp)),
            afterDate = dateFormat.format(Date(after.timestamp)),
            beforeCodes = beforeCodes,
            afterCodes = afterCodes,
            resolvedCodes = (beforeCodes - afterCodes).sorted(),
            persistentCodes = (beforeCodes intersect afterCodes).sorted(),
            newCodes = (afterCodes - beforeCodes).sorted()
        )
    }

    fun analyze(input: List<Snapshot>): Analysis {
        val scans = input.sortedByDescending { it.timestamp }
        val codeSets = scans.map { dtcPattern.findAll(it.report.uppercase()).map { match -> match.value }.toSet() }
        val allCodes = codeSets.flatten().toSet()
        val recurring = allCodes.mapNotNull { code ->
            val occurrences = scans.indices.filter { code in codeSets[it] }
            if (occurrences.size < 2) return@mapNotNull null
            Recurrence(
                code = code,
                occurrences = occurrences.size,
                firstSeen = dateFormat.format(Date(scans[occurrences.last()].timestamp)),
                lastSeen = dateFormat.format(Date(scans[occurrences.first()].timestamp))
            )
        }.sortedWith(compareByDescending<Recurrence> { it.occurrences }.thenBy { it.code })

        val hasPreviousScan = codeSets.size >= 2
        val latest = codeSets.firstOrNull().orEmpty()
        val previous = codeSets.getOrNull(1).orEmpty()
        return Analysis(
            totalScans = scans.size,
            recurringCodes = recurring,
            latestCodes = latest,
            previousCodes = previous,
            newCodes = if (hasPreviousScan) (latest - previous).sorted() else emptyList(),
            clearedSincePrevious = if (hasPreviousScan) (previous - latest).sorted() else emptyList(),
            persistentCodes = if (hasPreviousScan) (latest intersect previous).sorted() else emptyList(),
            latestDate = scans.firstOrNull()?.let { dateFormat.format(Date(it.timestamp)) } ?: "indisponível"
        )
    }
}