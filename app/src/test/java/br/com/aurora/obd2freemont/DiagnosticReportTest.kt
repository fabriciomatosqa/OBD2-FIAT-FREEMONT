package br.com.aurora.obd2freemont

import org.junit.Assert.*
import org.junit.Test

class DiagnosticReportTest {
    @Test fun noDataIsNotCleanScan() {
        val r = DiagnosticReport.parse("Confirmadas", 3, "43", "NO DATA")
        assertNotEquals("Resposta recebida", r.status)
        assertTrue(r.codes.isEmpty())
    }
    @Test fun recognizesCodes() {
        val r = DiagnosticReport.parse("Confirmadas", 3, "43", "43 01 33 00 00")
        assertEquals("P0133", r.codes.first().code)
        assertTrue(DiagnosticReport.format(listOf(r)).contains("P0133"))
    }
    @Test fun unknownResponseIsNotCleanScan() {
        assertEquals("Resposta não reconhecida",
            DiagnosticReport.parse("Pendentes", 7, "47", "ERROR").status)
    }
}
