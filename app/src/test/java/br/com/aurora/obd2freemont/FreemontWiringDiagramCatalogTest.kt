package br.com.aurora.obd2freemont

import org.junit.Assert.*
import org.junit.Test

class FreemontWiringDiagramCatalogTest {
    @Test fun catalogHasUniqueSourcePdfForEachIndexedDiagram() {
        val diagrams = FreemontWiringDiagramCatalog.diagrams
        assertEquals(22, diagrams.size)
        assertEquals(diagrams.size, diagrams.map { it.fileName.lowercase() }.distinct().size)
        assertTrue(diagrams.all { it.fileName.endsWith(".pdf", true) && it.pages > 0 })
    }

    @Test fun searchesBySystemComponentAndKeyword() {
        assertTrue(FreemontWiringDiagramCatalog.search("ABS").any { it.title.contains("ABS") })
        assertTrue(FreemontWiringDiagramCatalog.search("bomba combustível").any { it.title.contains("motor", true) })
        assertTrue(FreemontWiringDiagramCatalog.search("CAN").any { it.system.contains("comunicação", true) })
        assertTrue(FreemontWiringDiagramCatalog.search("retrovisor").isNotEmpty())
    }

    @Test fun multiTermSearchRequiresEveryTerm() {
        assertTrue(FreemontWiringDiagramCatalog.search("transmissão 41TE").any { it.title == "Transmissão automática" })
        assertTrue(FreemontWiringDiagramCatalog.search("ABS Uconnect").isEmpty())
        assertEquals(22, FreemontWiringDiagramCatalog.search("").size)
    }
}
