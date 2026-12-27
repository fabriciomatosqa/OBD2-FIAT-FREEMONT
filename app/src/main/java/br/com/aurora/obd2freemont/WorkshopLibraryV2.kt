package br.com.aurora.obd2freemont

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Local, source-traceable workshop library.
 * Entries are metadata supplied by the user/import workflow; no OEM values are inferred.
 */
internal object WorkshopLibraryV2 {
    const val PREFS = "aurora_workshop_library_v2"
    const val DOCS = "documents"
    const val RECORDS = "records"
    const val CASES = "repair_cases"

    enum class RecordKind { PROCEDURE, DIAGRAM, SPECIFICATION, COMPONENT_LOCATION, NOTE }

    data class SourceRef(
        val documentId: String,
        val fileName: String,
        val page: Int,
        val revision: String = "",
        val confidence: String = "Aguardando conferência"
    )

    data class Fitment(
        val brand: String = "",
        val model: String = "",
        val yearFrom: Int? = null,
        val yearTo: Int? = null,
        val engine: String = "",
        val transmission: String = "",
        val market: String = "",
        val vinPattern: String = "",
        val calibration: String = ""
    ) {
        fun matches(profile: VehicleProfile?, year: Int?): Boolean {
            if (profile == null) return false
            if (brand.isNotBlank() && !profile.brand.equals(brand, true)) return false
            if (model.isNotBlank() && !profile.model.equals(model, true)) return false
            if (engine.isNotBlank() && !profile.engine.contains(engine, true)) return false
            if (transmission.isNotBlank() && !profile.transmission.contains(transmission, true)) return false
            if (market.isNotBlank() && !profile.market.contains(market, true)) return false
            if (yearFrom != null && (year == null || year < yearFrom)) return false
            if (yearTo != null && (year == null || year > yearTo)) return false
            return true
        }
    }

    data class TechnicalRecord(
        val id: String,
        val kind: RecordKind,
        val title: String,
        val content: String,
        val component: String,
        val system: String,
        val dtc: String,
        val keywords: List<String>,
        val fitment: Fitment,
        val source: SourceRef,
        val verified: Boolean = false,
        val applicationNote: String = ""
    )

    data class ManualDocument(
        val id: String,
        val name: String,
        val uri: String,
        val importedAt: Long,
        val pageCount: Int? = null,
        val note: String = ""
    )

    data class Measurement(
        val name: String,
        val value: String,
        val unit: String,
        val condition: String,
        val sourcePage: Int?,
        val expectedRange: String = ""
    )

    data class RepairCase(
        val id: String,
        val dtc: String,
        val vehicle: String,
        val complaint: String,
        val causeConfirmed: String,
        val repairPerformed: String,
        val measurements: List<Measurement>,
        val attachmentUris: List<String>,
        val createdAt: Long,
        val updatedAt: Long
    )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun documents(context: Context): List<ManualDocument> {
        val array = JSONArray(prefs(context).getString(DOCS, "[]"))
        return (0 until array.length()).mapNotNull { i ->
            runCatching {
                val o = array.getJSONObject(i)
                ManualDocument(o.getString("id"), o.getString("name"), o.getString("uri"),
                    o.getLong("importedAt"), if (o.has("pageCount")) o.optInt("pageCount").takeIf { it > 0 } else null,
                    o.optString("note"))
            }.getOrNull()
        }
    }

    fun addDocument(context: Context, name: String, uri: Uri, pageCount: Int? = null, note: String = ""): ManualDocument {
        val doc = ManualDocument(java.util.UUID.randomUUID().toString(), name, uri.toString(), System.currentTimeMillis(), pageCount, note)
        val all = documents(context).filterNot { it.uri == doc.uri } + doc
        val array = JSONArray()
        all.forEach { d -> array.put(JSONObject().apply {
            put("id", d.id); put("name", d.name); put("uri", d.uri); put("importedAt", d.importedAt)
            d.pageCount?.let { put("pageCount", it) }; put("note", d.note)
        }) }
        prefs(context).edit().putString(DOCS, array.toString()).apply()
        return doc
    }

    fun records(context: Context): List<TechnicalRecord> {
        val array = JSONArray(prefs(context).getString(RECORDS, "[]"))
        return (0 until array.length()).mapNotNull { i ->
            runCatching {
                val o = array.getJSONObject(i)
                val f = o.optJSONObject("fitment") ?: JSONObject()
                val s = o.optJSONObject("source") ?: JSONObject()
                TechnicalRecord(o.getString("id"), RecordKind.valueOf(o.getString("kind")),
                    o.optString("title"), o.optString("content"), o.optString("component"), o.optString("system"),
                    o.optString("dtc"), (0 until o.optJSONArray("keywords").let { it?.length() ?: 0 }).map { o.getJSONArray("keywords").getString(it) },
                    Fitment(f.optString("brand"), f.optString("model"),
                        f.optInt("yearFrom").takeIf { f.has("yearFrom") }, f.optInt("yearTo").takeIf { f.has("yearTo") },
                        f.optString("engine"), f.optString("transmission"), f.optString("market"),
                        f.optString("vinPattern"), f.optString("calibration")),
                    SourceRef(s.optString("documentId"), s.optString("fileName"), s.optInt("page"),
                        s.optString("revision"), s.optString("confidence")), o.optBoolean("verified"),
                    o.optString("applicationNote"))
            }.getOrNull()
        }
    }

    fun saveRecord(context: Context, record: TechnicalRecord) {
        val all = records(context).filterNot { it.id == record.id } + record
        val array = JSONArray()
        all.forEach { r -> array.put(JSONObject().apply {
            put("id", r.id); put("kind", r.kind.name); put("title", r.title); put("content", r.content)
            put("component", r.component); put("system", r.system); put("dtc", r.dtc)
            put("keywords", JSONArray(r.keywords))
            put("fitment", JSONObject().apply {
                put("brand", r.fitment.brand); put("model", r.fitment.model)
                r.fitment.yearFrom?.let { put("yearFrom", it) }; r.fitment.yearTo?.let { put("yearTo", it) }
                put("engine", r.fitment.engine); put("transmission", r.fitment.transmission)
                put("market", r.fitment.market); put("vinPattern", r.fitment.vinPattern)
                put("calibration", r.fitment.calibration)
            })
            put("source", JSONObject().apply {
                put("documentId", r.source.documentId); put("fileName", r.source.fileName)
                put("page", r.source.page); put("revision", r.source.revision); put("confidence", r.source.confidence)
            })
            put("verified", r.verified)
            put("applicationNote", r.applicationNote)
        }) }
        prefs(context).edit().putString(RECORDS, array.toString()).apply()
    }

    fun search(context: Context, query: String, kind: RecordKind? = null,
               profile: VehicleProfile? = null, year: Int? = null): List<TechnicalRecord> {
        val terms = query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotBlank() }
        return records(context).filter { r ->
            (kind == null || r.kind == kind) &&
            (profile == null || r.fitment.matches(profile, year)) &&
            (terms.isEmpty() || terms.all { term ->
                listOf(r.title, r.content, r.component, r.system, r.dtc, r.source.fileName, r.applicationNote)
                    .any { it.lowercase(Locale.ROOT).contains(term) } ||
                    r.keywords.any { it.lowercase(Locale.ROOT).contains(term) }
            })
        }.sortedWith(compareByDescending<TechnicalRecord> { it.verified }.thenBy { it.title })
    }

    fun saveCase(context: Context, repairCase: RepairCase) {
        val all = cases(context).filterNot { it.id == repairCase.id } + repairCase
        val array = JSONArray()
        all.forEach { c -> array.put(JSONObject().apply {
            put("id", c.id); put("dtc", c.dtc); put("vehicle", c.vehicle); put("complaint", c.complaint)
            put("causeConfirmed", c.causeConfirmed); put("repairPerformed", c.repairPerformed)
            put("createdAt", c.createdAt); put("updatedAt", c.updatedAt)
            put("measurements", JSONArray().apply { c.measurements.forEach { m -> put(JSONObject().apply {
                put("name", m.name); put("value", m.value); put("unit", m.unit); put("condition", m.condition)
                m.sourcePage?.let { put("sourcePage", it) }; put("expectedRange", m.expectedRange)
            }) } })
            put("attachments", JSONArray(c.attachmentUris))
        }) }
        prefs(context).edit().putString(CASES, array.toString()).apply()
    }

    fun cases(context: Context): List<RepairCase> {
        val array = JSONArray(prefs(context).getString(CASES, "[]"))
        return (0 until array.length()).mapNotNull { i -> runCatching {
            val o = array.getJSONObject(i); val ms = o.optJSONArray("measurements") ?: JSONArray()
            val attachments = o.optJSONArray("attachments") ?: JSONArray()
            RepairCase(o.getString("id"), o.optString("dtc"), o.optString("vehicle"),
                o.optString("complaint"), o.optString("causeConfirmed"), o.optString("repairPerformed"),
                (0 until ms.length()).map { j -> ms.getJSONObject(j).let { m ->
                    Measurement(m.optString("name"), m.optString("value"), m.optString("unit"),
                        m.optString("condition"), m.optInt("sourcePage").takeIf { m.has("sourcePage") }, m.optString("expectedRange"))
                } }, (0 until attachments.length()).map { attachments.getString(it) }, o.optLong("createdAt"), o.optLong("updatedAt"))
        }.getOrNull() }
    }

    fun indexedDtcEntries(): List<FreemontWorkshopDatabase.Entry> = FreemontWorkshopDatabase.entries

    /** One measurement per line: "name = value unit; condition; page 12". */
    fun parseMeasurements(raw: String, expectedRange: String = ""): List<Measurement> {
        val valuePattern = Regex("^(.+?)\\s*=\\s*([-+]?\\d+(?:[.,]\\d+)?)\\s*(.*)$")
        val pagePattern = Regex("(?:pdf\\s*)?p(?:ágina)?[.]?\\s*[:#]?\\s*(\\d+)", RegexOption.IGNORE_CASE)
        return raw.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.map { line ->
            val parts = line.split(';').map { it.trim() }
            val rawValue = parts.firstOrNull().orEmpty()
            val match = valuePattern.matchEntire(rawValue)
            val page = pagePattern.find(line)?.groupValues?.get(1)?.toIntOrNull()
            Measurement(
                name = match?.groupValues?.get(1)?.trim().orEmpty().ifBlank { "Medição registrada" },
                value = match?.groupValues?.get(2)?.trim() ?: rawValue,
                unit = match?.groupValues?.get(3)?.trim().orEmpty(),
                condition = parts.getOrNull(1).orEmpty().ifBlank { "Condição não informada" },
                sourcePage = page,
                expectedRange = expectedRange.trim()
            )
        }.toList()
    }

    fun verificationErrors(record: TechnicalRecord, availableDocuments: List<ManualDocument>): List<String> {
        val errors = mutableListOf<String>()
        if (record.title.isBlank()) errors += "O registro precisa de um título."
        if (record.content.isBlank()) errors += "O conteúdo técnico está vazio."
        if (record.source.documentId.isBlank()) errors += "O documento de origem não foi vinculado."
        val sourceDocument = availableDocuments.firstOrNull { it.id == record.source.documentId }
        if (sourceDocument == null) {
            errors += "O documento de origem não está mais cadastrado na biblioteca."
        } else {
            if (!sourceDocument.name.equals(record.source.fileName, ignoreCase = true)) {
                errors += "O nome do arquivo não corresponde ao documento vinculado."
            }
            if (record.source.page < 1) errors += "A página de origem deve ser maior que zero."
            if (sourceDocument.pageCount != null && record.source.page > sourceDocument.pageCount) {
                errors += "A página informada excede as ${sourceDocument.pageCount} páginas do PDF."
            }
        }
        return errors
    }

    fun sourceQuality(record: TechnicalRecord): String =
        if (record.verified && record.source.documentId.isNotBlank() &&
            record.source.page > 0 && record.source.fileName.isNotBlank())
            "Fonte e aplicação revisadas"
        else "Referência cadastrada; conteúdo/aplicação ainda precisam de conferência"

    fun isSafeToPublishValue(record: TechnicalRecord): Boolean =
        record.kind == RecordKind.SPECIFICATION && record.verified &&
            record.source.documentId.isNotBlank() && record.source.page > 0 &&
            record.source.fileName.isNotBlank() && record.content.isNotBlank()
}
