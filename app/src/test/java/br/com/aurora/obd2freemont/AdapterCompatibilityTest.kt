package br.com.aurora.obd2freemont

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdapterCompatibilityTest {
    @Test fun confirmsOnlyCapabilitiesAnnouncedByTheEcu() {
        val result = AdapterCompatibility.from("ELM327 v1.5", "ISO 15765-4 CAN (11 bit ID, 500 kbaud)", "A6", "12.4V", setOf(0x05, 0x0C, 0x0D))
        val capabilities = result.capabilities().associateBy { it.name }
        assertEquals(AdapterCompatibility.Status.CONFIRMED, capabilities["Motor e emissões (OBD-II genérico)"]?.status)
        assertEquals(AdapterCompatibility.Status.CONFIRMED, capabilities["Dados ao vivo"]?.status)
        assertEquals(AdapterCompatibility.Status.NOT_SUPPORTED, capabilities["ABS / freios"]?.status)
        assertEquals(AdapterCompatibility.Status.NOT_SUPPORTED, capabilities["Airbag / SRS"]?.status)
        assertTrue(result.reportLines().any { it.contains("ELM327 v1.5") })
    }

    @Test fun emptyPidMapDoesNotClaimEngineCompatibility() {
        val result = AdapterCompatibility.from("?", "NO DATA", null, null, emptySet())
        assertEquals(AdapterCompatibility.Status.NOT_DETECTED, result.capabilities().first().status)
        assertEquals(null, result.adapterIdentification)
        assertEquals(null, result.protocolDescription)
    }

    @Test fun doesNotLabelUnimplementedModulesAsVehicleFaults() {
        val result = AdapterCompatibility.from(null, null, null, null, setOf(0x0C))
        val abs = result.capabilities().first { it.name == "ABS / freios" }
        assertEquals(AdapterCompatibility.Status.NOT_SUPPORTED, abs.status)
        assertTrue(abs.detail.contains("não está implementada"))
    }
}
