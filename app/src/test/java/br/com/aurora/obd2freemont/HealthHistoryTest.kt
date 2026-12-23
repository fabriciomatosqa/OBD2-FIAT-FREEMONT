package br.com.aurora.obd2freemont

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthHistoryTest {
    @Test fun identifiesRecurringNewAndDisappearedCodes() {
        val result = HealthHistory.analyze(
            listOf(
                HealthHistory.Snapshot(3000L, "Confirmadas: P0301 P0420"),
                HealthHistory.Snapshot(2000L, "Confirmadas: P0301 P0171"),
                HealthHistory.Snapshot(1000L, "Confirmadas: P0301")
            )
        )
        assertEquals(3, result.totalScans)
        assertEquals("P0301", result.recurringCodes.single().code)
        assertEquals(3, result.recurringCodes.single().occurrences)
        assertEquals(listOf("P0420"), result.newCodes)
        assertEquals(listOf("P0171"), result.clearedSincePrevious)
        assertEquals(listOf("P0301"), result.persistentCodes)
    }

    @Test fun handlesSingleScanWithoutClaimingRecurrence() {
        val result = HealthHistory.analyze(
            listOf(HealthHistory.Snapshot(1000L, "Confirmadas: P0301"))
        )
        assertEquals(1, result.totalScans)
        assertEquals(emptyList<HealthHistory.Recurrence>(), result.recurringCodes)
        assertEquals(emptyList<String>(), result.newCodes)
        assertEquals("P0301", result.latestCodes.single())
    }

    @Test fun comparesBeforeAndAfterRepairReports() {
        val result = HealthHistory.compareRepair(
            HealthHistory.Snapshot(1000L, "Confirmadas: P0301 P0171"),
            HealthHistory.Snapshot(2000L, "Confirmadas: P0301 P0420")
        )
        assertEquals(listOf("P0171"), result.resolvedCodes)
        assertEquals(listOf("P0301"), result.persistentCodes)
        assertEquals(listOf("P0420"), result.newCodes)
    }

    @Test fun comparesEmptyReportsWithoutInventingFailures() {
        val result = HealthHistory.compareRepair(
            HealthHistory.Snapshot(1000L, "Nenhum DTC"),
            HealthHistory.Snapshot(2000L, "Nenhum DTC")
        )
        assertEquals(emptyList<String>(), result.resolvedCodes)
        assertEquals(emptyList<String>(), result.persistentCodes)
        assertEquals(emptyList<String>(), result.newCodes)
    }

    @Test fun ignoresTextThatDoesNotContainDtcCodes() {
        val result = HealthHistory.analyze(
            listOf(HealthHistory.Snapshot(1000L, "Nenhum código OBD detectado"))
        )
        assertEquals(emptySet<String>(), result.latestCodes)
    }
}