package br.com.aurora.obd2freemont

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Elm327ProtocolTest {
    @Test fun classifiesDtcFamiliesAndOriginsConservatively() {
        assertEquals(Elm327Protocol.DtcFamily.POWERTRAIN, Elm327Protocol.classifyFamily("P0301"))
        assertEquals(Elm327Protocol.DtcFamily.CHASSIS, Elm327Protocol.classifyFamily("C1234"))
        assertEquals(Elm327Protocol.DtcFamily.BODY, Elm327Protocol.classifyFamily("B1000"))
        assertEquals(Elm327Protocol.DtcFamily.NETWORK, Elm327Protocol.classifyFamily("U0100"))
        assertEquals(Elm327Protocol.DtcOrigin.GENERIC_OBD, Elm327Protocol.classifyOrigin("P0301"))
        assertEquals(Elm327Protocol.DtcOrigin.MANUFACTURER_SPECIFIC, Elm327Protocol.classifyOrigin("P1A00"))
        assertEquals(Elm327Protocol.DtcOrigin.MANUFACTURER_SPECIFIC, Elm327Protocol.classifyOrigin("C1234"))
    }

    @Test fun parsesPidWithCommandEcho() {
        assertEquals(listOf(0x1A, 0xF8), Elm327Protocol.payload("010C\r41 0C 1A F8>", "410C", 2))
    }

    @Test fun parsesPidWithCanHeader() {
        assertEquals(listOf(0x1A, 0xF8), Elm327Protocol.payload("7E8 06 41 0C 1A F8", "410C", 2))
    }

    @Test fun parsesPidWithExtendedCanHeader() {
        assertEquals(listOf(0x1A, 0xF8), Elm327Protocol.payload("18DAF11004410C1AF8", "410C", 2))
    }

    @Test fun decodesStoredTroubleCode() {
        val codes = Elm327Protocol.decodeDtcs("43 01 03 00 00", 3)
        assertEquals(listOf("P0103"), codes.map { it.code })
    }

    @Test fun decodesCodesFromMultipleRespondingModules() {
        val codes = Elm327Protocol.decodeDtcs("43 01 03 43 01 04", 3)
        assertEquals(listOf("P0103", "P0104"), codes.map { it.code })
    }

    @Test fun decodesPendingTroubleCode() {
        val codes = Elm327Protocol.decodeDtcs("47 01 01 00 00", 7)
        assertEquals(listOf("P0101"), codes.map { it.code })
    }

    @Test fun ignoresNoDataAndEmptyCodes() {
        assertTrue(Elm327Protocol.decodeDtcs("NO DATA", 3).isEmpty())
        assertTrue(Elm327Protocol.decodeDtcs("43 00 00 00 00", 3).isEmpty())
    }


    @Test fun decodesVinFromMode09AsciiRecord() {
        val raw = "49 02 01 57 50 30 5A 5A 5A 39 39 5A 54 53 33 39 33 30 31"
        assertEquals("WP0ZZZ99ZTS39301", Elm327Protocol.mode09Ascii(raw, 0x02))
    }

    @Test fun parsesMode02FreezeFramePayload() {
        assertEquals(listOf(0x1A, 0xF8), Elm327Protocol.mode02Payload("42 0C 00 1A F8", 0x0C, 2))
    }

    @Test fun decodesFreezeFrameDtcPair() {
        assertEquals("P0103", Elm327Protocol.decodeDtcPair(0x01, 0x03))
        assertEquals(null, Elm327Protocol.decodeDtcPair(0x00, 0x00))
    }

    @Test fun detectsSupportedPidBitmap() {
        val supported = Elm327Protocol.supportedPids("41 00 18 18 00 00", 0x00)
        assertTrue(0x04 in supported)
        assertTrue(0x05 in supported)
        assertTrue(0x0C in supported)
    }
}
