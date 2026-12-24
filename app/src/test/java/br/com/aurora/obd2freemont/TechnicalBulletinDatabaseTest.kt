package br.com.aurora.obd2freemont

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TechnicalBulletinDatabaseTest {
    private val journey36 = VehicleProfile("Dodge","Journey",2011..2013,"3.6 V6 Pentastar (ERB)","Automático 6 marchas","América do Norte","")
    private val journey24 = VehicleProfile("Dodge","Journey",2009..2020,"2.4 16V gasolina (ED3)","Automático 4 marchas","América Latina","")
    private val freemont24 = VehicleProfile("Fiat","Freemont",2011..2016,"2.4 16V gasolina (EDG)","Automático 4 marchas","Brasil","")

    @Test fun matchesOnlyExplicitJourneyYearAndEngine() {
        val found = TechnicalBulletinDatabase.matches(journey36,2012)
        assertTrue(found.any { it.id == "09-002-14 REV. B" })
        assertFalse(found.any { it.id == "18-006-13" })
        assertFalse(found.any { it.id == "08-063-12" })
    }

    @Test fun filtersV6OnlyBulletinFromJourney24() {
        val found = TechnicalBulletinDatabase.matches(journey24,2012)
        assertTrue(found.any { it.id == "08-063-12" })
        assertFalse(found.any { it.id == "09-002-14 REV. B" })
    }

    @Test fun doesNotAssumeFreemontBulletinsApplyBecauseOfSharedPlatform() {
        assertTrue(TechnicalBulletinDatabase.matches(freemont24,2012).isEmpty())
    }

    @Test fun everyEntryHasTraceableManufacturerSourceAndApplicability() {
        assertTrue(TechnicalBulletinDatabase.entries.isNotEmpty())
        TechnicalBulletinDatabase.entries.forEach {
            assertTrue(it.sourceUrl.startsWith("https://static.nhtsa.gov/"))
            assertFalse(it.sourceLabel.isBlank())
            assertFalse(it.applicability.isBlank())
        }
    }

    @Test fun filtersByDtc() {
        val found = TechnicalBulletinDatabase.search(journey36,2012,"P0302")
        assertEquals(listOf("09-002-14 REV. B"),found.map { it.id })
    }
}
