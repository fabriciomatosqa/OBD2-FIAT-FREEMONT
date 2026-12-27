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

    @Test fun p0706UsesManualSpecificDiagnosticFlowAndThresholds() {
        val entry = FreemontWorkshopDatabase.search("P0706").first {
            it.sourceFile.contains("DIAGNOSTICO MOTOR E CAMBIO", ignoreCase = true)
        }
        val procedure = RepairProcedureLibrary.forEntry(entry, "Freemont 2012 2.4 41TE")
        assertEquals(14, procedure.pdfPage)
        assertTrue(procedure.sourceFile.contains("DIAGNOSTICO MOTOR E CAMBIO"))
        assertTrue(procedure.steps.any { it.instruction.contains("5,0 ohms") })
        assertTrue(procedure.steps.any { it.instruction.contains("100 kOhms") })
        assertTrue(procedure.steps.any { it.instruction.contains("8333A") })
        assertTrue(procedure.applicabilityWarning.contains("ELM327 genérico"))
    }

    @Test fun searchUsesSourceIndexedDtcCatalog() {
        assertTrue(RepairProcedureLibrary.search("P0706").any { it.code == "P0706" })
    }
}
