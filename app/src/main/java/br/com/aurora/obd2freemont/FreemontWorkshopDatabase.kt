package br.com.aurora.obd2freemont

import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

/**
 * Índice dos títulos DTC extraídos dos manuais técnicos fornecidos pelo usuário.
 * Não inventa sintomas, causas ou testes. Página PDF (1-based), não paginação impressa.
 */
internal object FreemontWorkshopDatabase {
    data class Entry(val code: String, val description: String, val system: String, val sourceFile: String, val pdfPage: Int)

    private const val COMPRESSED_INDEX = """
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
"""
    private val index: List<Entry> by lazy {
        val compressed = decodeBase64(COMPRESSED_INDEX)
        val text = GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use { it.readText() }
        text.lineSequence().filter { it.isNotBlank() }.map { line ->
            val p = line.split('|')
            Entry(p[0], p[1], p[2], p[3], p[4].toInt())
        }.toList()
    }

    private fun decodeBase64(input: String): ByteArray {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val output = ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (ch in input) {
            if (ch == '=') break
            val digit = alphabet.indexOf(ch)
            if (digit < 0) continue
            buffer = (buffer shl 6) or digit
            bits += 6
            if (bits >= 8) {
                bits -= 8
                output.write((buffer shr bits) and 0xFF)
            }
        }
        return output.toByteArray()
    }

    val entries: List<Entry> get() = index

    fun search(query: String): List<Entry> {
        val terms = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (terms.isEmpty()) return entries
        return entries.filter { entry ->
            val searchable = listOf(entry.code, entry.description, entry.system, entry.sourceFile)
            terms.all { term -> searchable.any { it.contains(term, ignoreCase = true) } }
        }.sortedWith(compareBy<Entry> { !it.code.equals(query.trim(), ignoreCase = true) }
            .thenBy { it.code }.thenBy { it.pdfPage })
    }

    /** Structural checks for the compressed source index; does not certify OEM applicability. */
    fun integrityErrors(): List<String> {
        val errors = mutableListOf<String>()
        if (entries.isEmpty()) errors += "Índice DTC vazio."
        entries.forEachIndexed { index, entry ->
            if (!Regex("^[PBCU][0-9A-F]{4}$", RegexOption.IGNORE_CASE).matches(entry.code)) {
                errors += "Código inválido na posição $index: ${entry.code}"
            }
            if (entry.description.isBlank()) errors += "Descrição vazia para ${entry.code}."
            if (entry.system.isBlank()) errors += "Sistema vazio para ${entry.code}."
            if (entry.sourceFile.isBlank()) errors += "Arquivo de origem vazio para ${entry.code}."
            if (entry.pdfPage < 1) errors += "Página PDF inválida para ${entry.code}."
        }
        return errors
    }
}
