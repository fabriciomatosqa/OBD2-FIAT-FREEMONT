package br.com.aurora.obd2freemont

import org.junit.Assert.*
import org.junit.Test

class FreemontManualCatalogTest {
    @Test fun classifiesManualFolders() {
        assertEquals(FreemontManualCatalog.Category.CONNECTOR,
            FreemontManualCatalog.category("Conectores PIN Out/CONECTOR_PCM.pdf"))
        assertEquals(FreemontManualCatalog.Category.WIRING,
            FreemontManualCatalog.category("Diagramas/FREEMONT_TRANSMISSAO_AUTOMATICA.pdf"))
        assertEquals(FreemontManualCatalog.Category.COMPONENT_LOCATION,
            FreemontManualCatalog.category("Localização Componentes/FREEMONT_LOCALIZACAO_CENTRAIS.pdf"))
    }

    @Test fun rejectsArchiveTraversalAndNonPdfEntries() {
        assertNull(FreemontManualCatalog.safeRelativePath("../outside.pdf"))
        assertNull(FreemontManualCatalog.safeRelativePath("folder/../../outside.pdf"))
        assertNull(FreemontManualCatalog.safeRelativePath("folder/readme.txt"))
        assertEquals("Diagramas/PCM.pdf",
            FreemontManualCatalog.safeRelativePath(FreemontManualCatalog.ROOT_FOLDER + "Diagramas/PCM.pdf"))
    }
}
