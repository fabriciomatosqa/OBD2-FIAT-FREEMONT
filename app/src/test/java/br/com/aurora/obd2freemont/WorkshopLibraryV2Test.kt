package br.com.aurora.obd2freemont

import org.junit.Assert.*
import org.junit.Test

class WorkshopLibraryV2Test {
    private val freemont = VehicleProfile("Fiat", "Freemont", 2011..2016,
        "2.4 16V gasolina (EDG, 2.360 cm³, 172 cv)", "Automático 4 marchas (41TE/VLP)",
        "Brasil / América Latina", "Configuração brasileira")

    @Test fun fitmentRequiresMatchingVehicleAndYear() {
        val fitment = WorkshopLibraryV2.Fitment(brand = "Fiat", model = "Freemont",
            yearFrom = 2012, yearTo = 2014, engine = "2.4", transmission = "41TE")
        assertTrue(fitment.matches(freemont, 2012))
        assertFalse(fitment.matches(freemont, 2015))
        assertFalse(fitment.matches(null, 2012))
    }

    @Test fun sourceReferenceMustBePresentToTreatSpecificationAsPublishable() {
        val base = WorkshopLibraryV2.TechnicalRecord("id",
            WorkshopLibraryV2.RecordKind.SPECIFICATION, "Resistência", "Valor copiado",
            "Sensor", "Motor", "P0000", emptyList(),
            WorkshopLibraryV2.Fitment(brand = "Fiat", model = "Freemont"),
            WorkshopLibraryV2.SourceRef("doc", "manual.pdf", 12, "Rev A", "Conferido"), true)
        assertTrue(WorkshopLibraryV2.isSafeToPublishValue(base))
        assertFalse(WorkshopLibraryV2.isSafeToPublishValue(base.copy(verified = false)))
        assertFalse(WorkshopLibraryV2.isSafeToPublishValue(base.copy(source = base.source.copy(page = 0))))
        assertFalse(WorkshopLibraryV2.isSafeToPublishValue(base.copy(source = base.source.copy(fileName = ""))))
    }

    @Test fun verificationRequiresAnExistingSourceAndAValidPdfPage() {
        val document = WorkshopLibraryV2.ManualDocument(
            "doc", "manual.pdf", "file:///manual.pdf", 1L, 20, "Manual técnico"
        )
        val base = WorkshopLibraryV2.TechnicalRecord("id",
            WorkshopLibraryV2.RecordKind.PROCEDURE, "Teste", "Procedimento transcrito",
            "Sensor", "Motor", "", emptyList(),
            WorkshopLibraryV2.Fitment(brand = "Fiat", model = "Freemont"),
            WorkshopLibraryV2.SourceRef("doc", "manual.pdf", 12), false)

        assertTrue(WorkshopLibraryV2.verificationErrors(base, listOf(document)).isEmpty())
        assertTrue(WorkshopLibraryV2.verificationErrors(
            base.copy(source = base.source.copy(page = 21)), listOf(document)
        ).any { it.contains("excede") })
        assertTrue(WorkshopLibraryV2.verificationErrors(base, emptyList()).any { it.contains("não está mais cadastrado") })
        assertFalse(WorkshopLibraryV2.isSafeToPublishValue(
            base.copy(kind = WorkshopLibraryV2.RecordKind.SPECIFICATION, verified = true,
                source = base.source.copy(documentId = ""))
        ))
    }

    @Test fun repairMeasurementParserCreatesOneStructuredEntryPerLine() {
        val measurements = WorkshopLibraryV2.parseMeasurements(
            "Tensão = 12,4 V; motor ligado; PDF p. 8\nPressão = 320 kPa; marcha lenta; página 14",
            "12,0 a 13,0 V"
        )
        assertEquals(2, measurements.size)
        assertEquals("Tensão", measurements[0].name)
        assertEquals("12,4", measurements[0].value)
        assertEquals("V", measurements[0].unit)
        assertEquals("motor ligado", measurements[0].condition)
        assertEquals(8, measurements[0].sourcePage)
        assertEquals("Pressão", measurements[1].name)
        assertEquals("kPa", measurements[1].unit)
        assertEquals(14, measurements[1].sourcePage)
        assertEquals("12,0 a 13,0 V", measurements[1].expectedRange)
    }

    @Test fun procedureOrDiagramCannotBeMistakenForVerifiedSpecification() {
        val record = WorkshopLibraryV2.TechnicalRecord("id",
            WorkshopLibraryV2.RecordKind.DIAGRAM, "Conector", "Descrição", "ABS", "Chassi", "",
            emptyList(), WorkshopLibraryV2.Fitment(),
            WorkshopLibraryV2.SourceRef("doc", "manual.pdf", 22), true)
        assertFalse(WorkshopLibraryV2.isSafeToPublishValue(record))
    }

    @Test fun dtcIndexSupportsMultiTermSearchAcrossCodeAndSystem() {
        val matches = FreemontWorkshopDatabase.search("P0706 transmission")
        assertTrue(matches.isNotEmpty())
        assertTrue(matches.any { it.code.equals("P0706", true) })
    }

    @Test fun dtcIndexEntriesHaveValidSourceReferences() {
        assertTrue(FreemontWorkshopDatabase.integrityErrors().joinToString("\\n"),
            FreemontWorkshopDatabase.integrityErrors().isEmpty())
        assertTrue(FreemontWorkshopDatabase.entries.size >= 200)
    }

    @Test fun blankDtcSearchReturnsTheWholeIndex() {
        assertEquals(FreemontWorkshopDatabase.entries.size, FreemontWorkshopDatabase.search("  ").size)
    }
}
