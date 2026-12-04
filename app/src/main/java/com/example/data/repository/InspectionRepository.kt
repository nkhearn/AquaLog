package com.example.data.repository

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class SinkCheckItem(
  val sink: SinkEntity,
  val roomName: String,
  val check: MonthlyCheckEntity?,
)

data class RoomChecklistGroup(
  val room: RoomEntity,
  val items: List<SinkCheckItem>,
) {
  val totalCount: Int get() = items.size
  val checkedCount: Int get() = items.count { it.check != null }
  val passCount: Int get() = items.count { it.check?.isPass == true }
  val failCount: Int get() = items.count { it.check != null && !it.check.isPass }
}

class InspectionRepository(private val dao: AquaLogDao) {

  val siteProfile: Flow<SiteProfileEntity> = dao.observeSiteProfile().map {
    it ?: SiteProfileEntity()
  }

  val roomsWithSinks: Flow<List<RoomWithSinks>> = dao.observeRoomsWithSinks().map { list ->
    list.map { group ->
      group.copy(sinks = group.sinks.sortedWith(compareBy({ it.sortOrder }, { it.id })))
    }
  }

  val reports: Flow<List<FinalizedReportEntity>> = dao.observeReports()

  fun observeRoomChecklist(year: Int, month: Int): Flow<List<RoomChecklistGroup>> {
    return combine(
      roomsWithSinks,
      dao.observeChecksForMonth(year, month),
    ) { roomGroups, checks ->
      val checkBySinkId = checks.associateBy { it.sinkId }
      roomGroups.map { group ->
        RoomChecklistGroup(
          room = group.room,
          items = group.sinks.map { sink ->
            SinkCheckItem(
              sink = sink,
              roomName = group.room.name,
              check = checkBySinkId[sink.id],
            )
          },
        )
      }
    }
  }

  fun observeReportWithRows(reportId: Long): Flow<ReportWithRows?> {
    return dao.observeReportWithRows(reportId).map { item ->
      item?.copy(rows = item.rows.sortedBy { it.sortOrder })
    }
  }

  suspend fun getReportWithRowsOnce(reportId: Long): ReportWithRows? {
    return dao.getReportWithRowsOnce(reportId)?.let { item ->
      item.copy(rows = item.rows.sortedBy { it.sortOrder })
    }
  }

  suspend fun saveSiteProfile(
    buildingName: String,
    siteLocation: String,
    inspectorName: String,
    blendedMaxCelsius: Double,
  ) {
    dao.upsertSiteProfile(
      SiteProfileEntity(
        id = 1,
        buildingName = buildingName.trim(),
        siteLocation = siteLocation.trim(),
        inspectorName = inspectorName.trim(),
        blendedMaxCelsius = blendedMaxCelsius,
      )
    )
  }

  suspend fun addRoom(name: String): Long {
    val nextOrder = dao.nextRoomSortOrder()
    return dao.insertRoom(RoomEntity(name = name.trim(), sortOrder = nextOrder))
  }

  suspend fun renameRoom(room: RoomEntity, newName: String) {
    dao.updateRoom(room.copy(name = newName.trim()))
  }

  suspend fun deleteRoom(roomId: Long) {
    dao.deleteRoomById(roomId)
  }

  suspend fun addSink(
    roomId: Long,
    name: String,
    valveType: ValveType,
    notes: String = "",
  ): Long {
    val nextOrder = dao.nextSinkSortOrder(roomId)
    return dao.insertSink(
      SinkEntity(
        roomId = roomId,
        name = name.trim(),
        defaultValveType = valveType,
        notes = notes.trim(),
        sortOrder = nextOrder,
      )
    )
  }

  suspend fun updateSink(sink: SinkEntity) {
    dao.updateSink(sink.copy(name = sink.name.trim(), notes = sink.notes.trim()))
  }

  suspend fun deleteSink(sinkId: Long) {
    dao.deleteSinkById(sinkId)
  }

  suspend fun saveCheck(check: MonthlyCheckEntity) {
    dao.upsertCheck(check)
  }

  suspend fun clearCheck(year: Int, month: Int, sinkId: Long) {
    dao.deleteCheck(year, month, sinkId)
  }

  suspend fun clearAllChecksForMonth(year: Int, month: Int) {
    dao.clearChecksForMonth(year, month)
  }

  suspend fun finalizeMonthReport(year: Int, month: Int): Long {
    val profile = dao.getSiteProfileOnce() ?: SiteProfileEntity()
    val roomGroups = dao.getRoomsWithSinksOnce().map { group ->
      group.copy(sinks = group.sinks.sortedWith(compareBy({ it.sortOrder }, { it.id })))
    }
    val checksBySink = dao.getChecksForMonthOnce(year, month).associateBy { it.sinkId }

    val rows = mutableListOf<ReportRowEntity>()
    var order = 0
    var checkedCount = 0
    var passCount = 0
    var failCount = 0

    for (group in roomGroups) {
      for (sink in group.sinks) {
        val check = checksBySink[sink.id]
        val isChecked = check != null
        val isPass = check?.isPass ?: false
        if (isChecked) {
          checkedCount++
          if (isPass) passCount++ else failCount++
        }
        rows.add(
          ReportRowEntity(
            reportId = 0L,
            roomName = group.room.name,
            sinkName = sink.name,
            assetLabel = "${group.room.name} – ${sink.name}",
            valveType = check?.valveType ?: sink.defaultValveType,
            coldTempC = check?.coldTempC,
            hotSupplyC = check?.hotSupplyC,
            timeToHotSec = check?.timeToHotSec,
            blendedOutletC = check?.blendedOutletC,
            isChecked = isChecked,
            isPass = isPass,
            isManualOverride = check?.isManualOverride ?: false,
            correctiveNotes = check?.correctiveNotes ?: if (isChecked) "" else "Not checked",
            sortOrder = order++,
          )
        )
      }
    }

    val report = FinalizedReportEntity(
      buildingName = profile.buildingName.ifBlank { "Unnamed Building" },
      siteLocation = profile.siteLocation.ifBlank { "Unspecified Location" },
      inspectorName = profile.inspectorName.ifBlank { "Unspecified Inspector" },
      year = year,
      month = month,
      blendedMaxCelsius = profile.blendedMaxCelsius,
      finalizedAt = System.currentTimeMillis(),
      totalSinks = rows.size,
      checkedCount = checkedCount,
      passCount = passCount,
      failCount = failCount,
    )

    return dao.saveFinalizedReport(report, rows)
  }

  suspend fun deleteReport(reportId: Long) {
    dao.deleteReportById(reportId)
  }

  suspend fun getCurrentConfigurationSnapshot(): Pair<SiteProfileEntity, List<RoomWithSinks>> {
    val profile = dao.getSiteProfileOnce() ?: SiteProfileEntity()
    val rooms = dao.getRoomsWithSinksOnce().map { group ->
      group.copy(sinks = group.sinks.sortedWith(compareBy({ it.sortOrder }, { it.id })))
    }
    return profile to rooms
  }

  suspend fun importConfiguration(
    profile: SiteProfileEntity,
    rooms: List<Pair<String, List<Triple<String, ValveType, String>>>>,
    replaceExisting: Boolean,
  ) {
    dao.applyImportedConfiguration(profile, rooms, replaceExisting)
  }
}
