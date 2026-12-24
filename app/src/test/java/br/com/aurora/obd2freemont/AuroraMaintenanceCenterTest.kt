package br.com.aurora.obd2freemont
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
class AuroraMaintenanceCenterTest {
 @Test fun recordsRoundTripAndRemindersRespectUserIntervals() {
  val file=Files.createTempFile("aurora-maintenance",".txt").toFile()
  try {
   val record=AuroraMaintenanceCenter.Record(1000,50000,"Óleo","5W30 | filtro",60000,null)
   AuroraMaintenanceCenter.save(file,listOf(record))
   val loaded=AuroraMaintenanceCenter.load(file)
   assertEquals(record,loaded.single())
   assertTrue(AuroraMaintenanceCenter.reminders(loaded,59000,2000).single().contains("PRÓXIMO"))
   assertTrue(AuroraMaintenanceCenter.reminders(loaded,61000,2000).single().contains("VENCIDO"))
  } finally { file.delete() }
 }
 @Test fun noOdometerDoesNotInventDistanceStatus() {
  val record=AuroraMaintenanceCenter.Record(1000,null,"Freios","",70000,null)
  assertTrue(AuroraMaintenanceCenter.reminders(listOf(record),null,2000).single().contains("ODÔMETRO PENDENTE"))
 }
}