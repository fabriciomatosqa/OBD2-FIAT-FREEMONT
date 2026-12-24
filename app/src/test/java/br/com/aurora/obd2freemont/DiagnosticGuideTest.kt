package br.com.aurora.obd2freemont

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticGuideTest {
    @Test fun createsOrderedDiagnosticSequenceWithoutPrematurePartsReplacement() {
        val plan = DiagnosticGuide.create("P0301")
        assertEquals("P0301", plan.code)
        assertEquals("Segurança e contexto", plan.steps.first().title)
        assertEquals("Validar após a intervenção", plan.steps.last().title)
        assertTrue(plan.steps.any { it.title == "Testes direcionados ao código" })
        assertTrue(plan.replacementRule.contains("Não substituir"))
        assertTrue(plan.steps.none { it.instruction.contains("substitua a bobina") })
    }

    @Test fun guidesTransmissionCodeWithoutTreatingP0700AsRootCause() {
        val plan = DiagnosticGuide.create("P0700")
        assertTrue(plan.faultTitle.contains("Solicitação"))
        assertTrue(plan.steps.any { it.instruction.contains("módulo da transmissão") })
        assertTrue(plan.replacementRule.contains("não condena"))
    }

    @Test fun unknownCodeRequiresManufacturerProcedureInsteadOfGuessing() {
        val plan = DiagnosticGuide.create("P1ABC")
        assertTrue(plan.steps.any { it.title == "Obter procedimento do fabricante" })
        assertTrue(plan.applicability.contains("não validado"))
        assertTrue(plan.possibleCauses.contains("não pode ser determinada"))
    }

    @Test fun freemont24GuidedDiagnosisCarriesWorkshopManualReference() {
        val profile = VehicleCatalog.profiles.first {
            it.brand == "Fiat" && it.model == "Freemont" && it.engine.contains("2.4")
        }
        val plan = DiagnosticGuide.create("P000A", profile)
        assertTrue(plan.faultTitle.contains("POSIÇÃO DO EIXO DE COMANDO"))
        assertTrue(plan.sourceReference?.contains("MODULO PCM - DIAGNOSTICO.pdf") == true)
        assertTrue(plan.sourceReference?.contains("PDF p. 1") == true)
    }

    @Test fun otherVehiclesDoNotInheritFreemontManualApplicability() {
        val profile = VehicleCatalog.profiles.first {
            it.brand == "Dodge" && it.model == "Journey"
        }
        val plan = DiagnosticGuide.create("P000A", profile)
        assertEquals(null, plan.sourceReference)
    }
}
