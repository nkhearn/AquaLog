package com.example

import com.example.data.local.AquaLogDao
import com.example.data.local.FinalizedReportEntity
import com.example.data.local.MonthlyCheckEntity
import com.example.data.local.ReportRowEntity
import com.example.data.local.ReportWithRows
import com.example.data.local.RoomEntity
import com.example.data.local.RoomWithSinks
import com.example.data.local.SinkEntity
import com.example.data.local.SiteProfileEntity
import com.example.data.model.ValveType
import com.example.data.repository.InspectionRepository
import com.example.domain.Hsg274Evaluator
import com.example.domain.SettingsMigrationSerializer
import com.example.utils.DateFormatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AquaLogCoreTest {

  @Test
  fun evaluator_passesValidHsg274Readings() {
    val result = Hsg274Evaluator.evaluate(
      valveType = ValveType.TWO_TAP_TMV,
      coldTempC = 12.4,
      hotSupplyC = 54.2,
      timeToHotSec = 25,
      blendedOutletC = 41.0,
    )
    assertTrue(result.autoPass)
    assertTrue(result.failureReasons.isEmpty())
  }

  @Test
  fun evaluator_flagsFailuresForThresholdsAndWashbasinCap() {
    val failCold = Hsg274Evaluator.evaluate(ValveType.SINGLE_TMT, 20.0, 54.0, 30, 40.0)
    assertFalse(failCold.autoPass)

    val failHot = Hsg274Evaluator.evaluate(ValveType.SINGLE_TMT, 14.0, 49.9, 30, 40.0)
    assertFalse(failHot.autoPass)

    val failTime = Hsg274Evaluator.evaluate(ValveType.SINGLE_TMT, 14.0, 55.0, 61, 40.0)
    assertFalse(failTime.autoPass)

    val failCareCap = Hsg274Evaluator.evaluate(
      valveType = ValveType.TWO_TAP_TMV,
      coldTempC = 14.0,
      hotSupplyC = 55.0,
      timeToHotSec = 20,
      blendedOutletC = 42.5,
      blendedMaxCelsius = Hsg274Evaluator.CARE_WASHBASIN_BLENDED_MAX_C,
    )
    assertFalse(failCareCap.autoPass)

    val noneValve = Hsg274Evaluator.evaluate(ValveType.NONE, 13.0, 55.0, 20, null)
    assertTrue(noneValve.autoPass)
  }

  @Test
  fun settingsSerializer_roundTripsAndValidates() {
    val profile = SiteProfileEntity(
      buildingName = "Oakwood Clinic",
      siteLocation = "Block C, Bristol",
      inspectorName = "Jordan Lee",
      blendedMaxCelsius = 41.0,
    )
    val rooms = listOf(
      RoomWithSinks(
        room = RoomEntity(id = 1, name = "Room 1", sortOrder = 0),
        sinks = listOf(
          SinkEntity(
            id = 10,
            roomId = 1,
            name = "Basin 1",
            defaultValveType = ValveType.TWO_TAP_TMV,
            notes = "Upstream probe",
          ),
        ),
      ),
    )

    val json = SettingsMigrationSerializer.serialize(profile, rooms)
    val parsed = SettingsMigrationSerializer.deserialize(json)
    assertTrue(parsed.isSuccess)
    val payload = parsed.getOrThrow()
    assertEquals("Oakwood Clinic", payload.buildingName)
    assertEquals("Block C, Bristol", payload.siteLocation)
    assertEquals("Jordan Lee", payload.inspectorName)
    assertEquals(41.0, payload.blendedMaxCelsius, 0.01)
    assertEquals(1, payload.rooms.size)
    assertEquals("Basin 1", payload.rooms.first().sinks.first().name)

    val invalid = SettingsMigrationSerializer.deserialize("{not valid json")
    assertTrue(invalid.isFailure)
  }

  @Test
  fun dateFormatters_shiftsMonthsAcrossYearBoundaries() {
    assertEquals(2027 to 1, DateFormatters.shiftYearMonth(2026, 12, 1))
    assertEquals(2025 to 12, DateFormatters.shiftYearMonth(2026, 1, -1))
    assertEquals("December 2026", DateFormatters.monthYearLabel(2026, 12))
  }

  @Test
  fun repository_finalizesImmutableReportSnapshotAndPreservesHistoryOnImport() = runTest {
    val dao = FakeAquaLogDao()
    val repository = InspectionRepository(dao)

    repository.saveSiteProfile("North Wing", "Manchester", "Sam Patel", 46.0)
    val roomId = repository.addRoom("Room 1")
    val sink1Id = repository.addSink(roomId, "Basin 1", ValveType.TWO_TAP_TMV)
    val sink2Id = repository.addSink(roomId, "Basin 2", ValveType.SINGLE_TMT)

    repository.saveCheck(
      MonthlyCheckEntity(
        year = 2026,
        month = 12,
        sinkId = sink1Id,
        valveType = ValveType.TWO_TAP_TMV,
        coldTempC = 12.4,
        hotSupplyC = 54.2,
        timeToHotSec = 25,
        blendedOutletC = 41.0,
        isPass = true,
        correctiveNotes = "Pipe surface temp upstream of TMV",
      )
    )
    repository.saveCheck(
      MonthlyCheckEntity(
        year = 2026,
        month = 12,
        sinkId = sink2Id,
        valveType = ValveType.SINGLE_TMT,
        coldTempC = 21.3,
        hotSupplyC = 52.0,
        timeToHotSec = 30,
        blendedOutletC = 40.5,
        isPass = false,
        correctiveNotes = "Flushing performed",
      )
    )

    val reportId = repository.finalizeMonthReport(2026, 12)
    val detail = repository.getReportWithRowsOnce(reportId)
    assertNotNull(detail)
    assertEquals("North Wing", detail!!.report.buildingName)
    assertEquals("Manchester", detail.report.siteLocation)
    assertEquals("Sam Patel", detail.report.inspectorName)
    assertEquals(2, detail.report.checkedCount)
    assertEquals(1, detail.report.passCount)
    assertEquals(1, detail.report.failCount)
    assertEquals(2, detail.rows.size)

    // Import replacement settings and confirm historical reports stay untouched
    val importedProfile = SiteProfileEntity(
      buildingName = "South Wing",
      siteLocation = "Leeds",
      inspectorName = "Taylor",
    )
    val importedRooms = listOf("Ward A" to listOf(Triple("Tap 1", ValveType.NONE, "")))
    repository.importConfiguration(importedProfile, importedRooms, replaceExisting = true)

    val newRooms = repository.roomsWithSinks.first()
    assertEquals(1, newRooms.size)
    assertEquals("Ward A", newRooms.first().room.name)
    val reportsAfterImport = repository.reports.first()
    assertEquals(1, reportsAfterImport.size)
    assertEquals("North Wing", reportsAfterImport.first().buildingName)
  }

  private class FakeAquaLogDao : AquaLogDao {
    private val profileFlow = MutableStateFlow<SiteProfileEntity?>(null)
    private val roomsFlow = MutableStateFlow<List<RoomEntity>>(emptyList())
    private val sinksFlow = MutableStateFlow<List<SinkEntity>>(emptyList())
    private val checksFlow = MutableStateFlow<List<MonthlyCheckEntity>>(emptyList())
    private val reportsFlow = MutableStateFlow<List<FinalizedReportEntity>>(emptyList())
    private val rowsFlow = MutableStateFlow<List<ReportRowEntity>>(emptyList())
    private var nextId = 1L

    override fun observeSiteProfile(): Flow<SiteProfileEntity?> = profileFlow
    override suspend fun getSiteProfileOnce(): SiteProfileEntity? = profileFlow.value
    override suspend fun upsertSiteProfile(profile: SiteProfileEntity) {
      profileFlow.value = profile
    }

    override fun observeRoomsWithSinks(): Flow<List<RoomWithSinks>> = roomsFlow.map { rooms ->
      val sinks = sinksFlow.value
      rooms.sortedBy { it.sortOrder }.map { r ->
        RoomWithSinks(r, sinks.filter { it.roomId == r.id }.sortedBy { it.sortOrder })
      }
    }

    override suspend fun getRoomsWithSinksOnce(): List<RoomWithSinks> = observeRoomsWithSinks().first()
    override suspend fun nextRoomSortOrder(): Int = (roomsFlow.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
    override suspend fun nextSinkSortOrder(roomId: Long): Int =
      (sinksFlow.value.filter { it.roomId == roomId }.maxOfOrNull { it.sortOrder } ?: -1) + 1

    override suspend fun insertRoom(room: RoomEntity): Long {
      val id = nextId++
      roomsFlow.value = roomsFlow.value + room.copy(id = id)
      return id
    }

    override suspend fun updateRoom(room: RoomEntity) {
      roomsFlow.value = roomsFlow.value.map { if (it.id == room.id) room else it }
    }

    override suspend fun deleteRoomById(roomId: Long) {
      roomsFlow.value = roomsFlow.value.filterNot { it.id == roomId }
      sinksFlow.value = sinksFlow.value.filterNot { it.roomId == roomId }
    }

    override suspend fun deleteAllRooms() {
      roomsFlow.value = emptyList()
      sinksFlow.value = emptyList()
    }

    override suspend fun insertSink(sink: SinkEntity): Long {
      val id = nextId++
      sinksFlow.value = sinksFlow.value + sink.copy(id = id)
      return id
    }

    override suspend fun updateSink(sink: SinkEntity) {
      sinksFlow.value = sinksFlow.value.map { if (it.id == sink.id) sink else it }
    }

    override suspend fun deleteSinkById(sinkId: Long) {
      sinksFlow.value = sinksFlow.value.filterNot { it.id == sinkId }
    }

    override fun observeChecksForMonth(year: Int, month: Int): Flow<List<MonthlyCheckEntity>> =
      checksFlow.map { list -> list.filter { it.year == year && it.month == month } }

    override suspend fun getChecksForMonthOnce(year: Int, month: Int): List<MonthlyCheckEntity> =
      checksFlow.value.filter { it.year == year && it.month == month }

    override suspend fun upsertCheck(check: MonthlyCheckEntity) {
      val existing = checksFlow.value.filterNot {
        it.year == check.year && it.month == check.month && it.sinkId == check.sinkId
      }
      checksFlow.value = existing + check.copy(id = nextId++)
    }

    override suspend fun deleteCheck(year: Int, month: Int, sinkId: Long) {
      checksFlow.value = checksFlow.value.filterNot {
        it.year == year && it.month == month && it.sinkId == sinkId
      }
    }

    override suspend fun clearChecksForMonth(year: Int, month: Int) {
      checksFlow.value = checksFlow.value.filterNot { it.year == year && it.month == month }
    }

    override fun observeReports(): Flow<List<FinalizedReportEntity>> = reportsFlow

    override fun observeReportWithRows(reportId: Long): Flow<ReportWithRows?> = reportsFlow.map { list ->
      list.firstOrNull { it.id == reportId }?.let { rep ->
        ReportWithRows(rep, rowsFlow.value.filter { it.reportId == reportId })
      }
    }

    override suspend fun getReportWithRowsOnce(reportId: Long): ReportWithRows? =
      observeReportWithRows(reportId).first()

    override suspend fun insertReport(report: FinalizedReportEntity): Long {
      val id = nextId++
      reportsFlow.value = listOf(report.copy(id = id)) + reportsFlow.value
      return id
    }

    override suspend fun insertReportRows(rows: List<ReportRowEntity>) {
      rowsFlow.value = rowsFlow.value + rows.map { it.copy(id = nextId++) }
    }

    override suspend fun deleteReportById(reportId: Long) {
      reportsFlow.value = reportsFlow.value.filterNot { it.id == reportId }
      rowsFlow.value = rowsFlow.value.filterNot { it.reportId == reportId }
    }
  }
}
