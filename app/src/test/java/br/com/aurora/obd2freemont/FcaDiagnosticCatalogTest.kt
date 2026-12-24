package br.com.aurora.obd2freemont
import org.junit.Assert.*
import org.junit.Test
class FcaDiagnosticCatalogTest {
 @Test fun genericPcmDoesNotClaimFullFcaCoverage() {
  val r=FcaDiagnosticCatalog.evaluate(setOf(0x0C,0x05),true,"Fiat","Freemont")
  assertEquals(FcaDiagnosticCatalog.State.GENERIC_OBD_CONFIRMED,r.first{it.module.id=="PCM"}.state)
  assertEquals(FcaDiagnosticCatalog.State.NOT_SCANNED,r.first{it.module.id=="ABS"}.state)
 }
 @Test fun noResponseNeverMeansModuleAbsent() {
  val r=FcaDiagnosticCatalog.evaluate(emptySet(),true,"Dodge","Journey")
  assertTrue(r.all{it.state==FcaDiagnosticCatalog.State.NOT_SCANNED})
 }
}