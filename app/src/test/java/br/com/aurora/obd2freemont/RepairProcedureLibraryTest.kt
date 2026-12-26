package br.com.aurora.obd2freemont

import org.junit.Assert.*
import org.junit.Test

class RepairProcedureLibraryTest {
    @Test fun createsSourceLinkedRepairWorksheet() {
        val entry = FreemontWorkshopDatabase.search("P0706").first()
        val procedure = RepairProcedureLibrary.forEntry(entry, "Fiat Freemont 2012 2.4 • 41TE")
        assertEquals(entry.code, procedure.code)
        assertEquals(entry.sourceFile, procedure.sourceFile)
        assertEquals(entry.pdfPage, procedure.pdfPage)
        assertTrue(procedure.applicabilityWarning.contains("VIN"))
        assertTrue(procedure.steps.any { it.id == "oem" })
        assertTrue(procedure.steps.any { it.id == "verify" })
    }

    @Test fun everyWorksheetHasEvidenceCaptureAndNoInventedSpecs() {
        val entry = FreemontWorkshopDatabase.entries.first()
        val procedure = RepairProcedureLibrary.forEntry(entry, "")
        assertTrue(procedure.steps.all { it.evidencePrompt.isNotBlank() })
        assertTrue(procedure.steps.any { it.instruction.contains("não improvisar valores") })
        assertEquals(8, procedure.steps.size)
    }

    @Test fun searchUsesSourceIndexedDtcCatalog() {
        assertTrue(RepairProcedureLibrary.search("P0706").any { it.code == "P0706" })
    }
}
