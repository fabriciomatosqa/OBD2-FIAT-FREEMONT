package br.com.aurora.obd2freemont

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreemontWorkshopDatabaseTest {
    @Test fun importsSourceBackedDtcIndex() {
        assertEquals(257, FreemontWorkshopDatabase.entries.size)
        assertEquals(253, FreemontWorkshopDatabase.entries.map { it.code }.distinct().size)
        assertTrue(FreemontWorkshopDatabase.entries.all { it.code.matches(Regex("[PBCU][0-9A-F]{4}")) })
        assertTrue(FreemontWorkshopDatabase.entries.all { it.pdfPage > 0 && it.sourceFile.endsWith(".pdf") })
    }

    @Test fun searchesByCodeAndDescription() {
        val transmission = FreemontWorkshopDatabase.search("P0706")
        assertFalse(transmission.isEmpty())
        assertTrue(transmission.any { it.description.contains("FAIXA DA TRANSMISSÃO") })
        assertTrue(FreemontWorkshopDatabase.search("temperatura").isNotEmpty())
    }

    @Test fun preservesDocumentAndPageReferences() {
        val p = FreemontWorkshopDatabase.search("P000A").single()
        assertEquals("MODULO PCM - DIAGNOSTICO.pdf", p.sourceFile)
        assertEquals(1, p.pdfPage)
        assertTrue(p.system.contains("Freemont 2.4"))
    }
}
