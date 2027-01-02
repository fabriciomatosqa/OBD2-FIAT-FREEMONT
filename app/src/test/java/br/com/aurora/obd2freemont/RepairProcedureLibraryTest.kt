package br.com.aurora.obd2freemont

import org.junit.Assert.*
import org.junit.Test

class RepairProcedureLibraryTest {
    @Test fun createsSourceLinkedRepairWorksheet() {
        val entry = FreemontWorkshopDatabase.search("P0706").first()
        val procedure = RepairProcedureLibrary.forEntry(entry, "Fiat Freemont 2012 2.4 • 41TE")
        assertEquals(entry.code, procedure.code)
        assertEquals("DIAGNOSTICO MOTOR E CAMBIO.pdf", procedure.sourceFile)
        assertEquals(14, procedure.pdfPage)
        assertTrue(procedure.applicabilityWarning.contains("VIN"))
        // P0706 uses the dedicated OEM flow, not the generic "oem" worksheet step.
        assertTrue(procedure.steps.any { it.id == "p0706-current" })
        assertTrue(procedure.steps.any { it.id == "p0706-verify" })
    }

    @Test fun everyWorksheetHasEvidenceCaptureAndNoInventedSpecs() {
        val entry = FreemontWorkshopDatabase.entries.first()
        val procedure = RepairProcedureLibrary.forEntry(entry, "")
        assertTrue(procedure.steps.all { it.evidencePrompt.isNotBlank() })
        assertTrue(procedure.steps.any { it.instruction.contains("não improvisar") })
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
