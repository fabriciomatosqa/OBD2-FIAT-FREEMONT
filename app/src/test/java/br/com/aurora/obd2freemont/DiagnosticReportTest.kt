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
    @Test fun consolidatesDtcStatusesAcrossServices() {
        val stored = DiagnosticReport.parse("Confirmadas", 3, "43", "43 01 33 00 00")
        val pending = DiagnosticReport.parse("Pendentes", 7, "47", "47 01 33 00 00")
        val permanent = DiagnosticReport.parse("Permanentes", 10, "4A", "4A 01 33 00 00")
        val finding = DiagnosticReport.findings(listOf(stored, pending, permanent)).single()
        assertEquals("P0133", finding.dtc.code)
        assertEquals(setOf(DiagnosticReport.DtcStatus.STORED, DiagnosticReport.DtcStatus.PENDING,
            DiagnosticReport.DtcStatus.PERMANENT), finding.statuses)
    }
    @Test fun decodesMilAndDtcCountFromPid0101() {
        val status = DiagnosticReport.parseObdStatus("41 01 82 07 65 00")
        assertNotNull(status)
        assertTrue(status!!.milOn)
        assertEquals(2, status.storedDtcCount)
        assertEquals(listOf(0x07, 0x65, 0x00), status.rawMonitorBytes)
    }
    @Test fun recognizesOnlyPositiveClearResponse() {
        assertTrue(DiagnosticReport.isClearAcknowledged("44"))
        assertFalse(DiagnosticReport.isClearAcknowledged("7F 04 22"))
        assertFalse(DiagnosticReport.isClearAcknowledged("NO DATA"))
        assertFalse(DiagnosticReport.isClearAcknowledged("04"))
    }
}
