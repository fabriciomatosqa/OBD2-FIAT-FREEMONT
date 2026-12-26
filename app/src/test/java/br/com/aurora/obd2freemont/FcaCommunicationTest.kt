package br.com.aurora.obd2freemont

import org.junit.Assert.*
import org.junit.Test

class FcaCommunicationTest {
    @Test fun mapsElmProtocolNumbersToActualBusProtocol() {
        assertEquals(FcaCommunication.BusProtocol.CAN_11_500, FcaCommunication.protocolFromElm("A6"))
        assertEquals(FcaCommunication.BusProtocol.CAN_29_500, FcaCommunication.protocolFromElm("7"))
        assertEquals(FcaCommunication.BusProtocol.KWP, FcaCommunication.protocolFromElm("4"))
        assertEquals(FcaCommunication.BusProtocol.UNKNOWN, FcaCommunication.protocolFromElm("SEARCHING"))
    }

    @Test fun onlyExposesGenericObdPowertrainAddress() {
        val matrix = FcaCommunication.accessMatrix().associateBy { it.module }
        assertEquals(0x7E0, matrix[FcaCommunication.Module.PCM]?.endpoint?.requestId)
        assertEquals(FcaCommunication.AccessState.GENERIC_OBD_ONLY, matrix[FcaCommunication.Module.PCM]?.state)
        listOf(FcaCommunication.Module.TCM, FcaCommunication.Module.ABS, FcaCommunication.Module.SRS,
            FcaCommunication.Module.BCM, FcaCommunication.Module.EPS).forEach {
            assertNull(matrix[it]?.endpoint)
            assertEquals(FcaCommunication.AccessState.ADDRESS_UNVERIFIED, matrix[it]?.state)
        }
    }

    @Test fun refusesUnverifiedOrOutOfRangeCanHeaders() {
        assertNull(FcaCommunication.headerCommand(null))
        assertNull(FcaCommunication.headerCommand(FcaCommunication.Endpoint(0x7E1, 0x7E9, "unknown", false)))
        assertNull(FcaCommunication.headerCommand(FcaCommunication.Endpoint(0x800, 0x7E8, "invalid", true)))
        assertEquals("ATSH7E0", FcaCommunication.headerCommand(FcaCommunication.Endpoint(0x7E0, 0x7E8, "OBD", true)))
    }

    @Test fun parsesCanIsoTpSingleFrameAndHeader() {
        val result = FcaCommunication.parseIsoTpFrames("7E8 03 41 0C 1A")
        assertEquals(0x7E8, result.canId)
        assertEquals(listOf(0x41, 0x0C, 0x1A), result.payload)
        assertTrue(result.complete)
    }

    @Test fun doesNotPretendMultiFrameIsReassembled() {
        val result = FcaCommunication.parseIsoTpFrames("7E8 10 14 62 F1 90 31 32")
        assertFalse(result.complete)
        assertTrue(result.explanation.contains("reassemblagem"))
    }

    @Test fun reportClearlySeparatesDemoAndRealConnection() {
        assertTrue(FcaCommunication.report("A6", false, true).first { it.startsWith("Conexão física") }.contains("DEMONSTRAÇÃO"))
        assertTrue(FcaCommunication.report("A6", true, false).any { it.contains("nenhum comando proprietário especulativo") })
    }
}
