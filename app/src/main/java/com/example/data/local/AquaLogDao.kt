package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.ValveType
import kotlinx.coroutines.flow.Flow

@Dao
interface AquaLogDao {

  @Query("SELECT * FROM site_profile WHERE id = 1")
  fun observeSiteProfile(): Flow<SiteProfileEntity?>

  @Query("SELECT * FROM site_profile WHERE id = 1")
  suspend fun getSiteProfileOnce(): SiteProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSiteProfile(profile: SiteProfileEntity)

  @Transaction
  @Query("SELECT * FROM rooms ORDER BY sortOrder ASC, id ASC")
  fun observeRoomsWithSinks(): Flow<List<RoomWithSinks>>

  @Transaction
  @Query("SELECT * FROM rooms ORDER BY sortOrder ASC, id ASC")
  suspend fun getRoomsWithSinksOnce(): List<RoomWithSinks>

  @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM rooms")
  suspend fun nextRoomSortOrder(): Int

  @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM sinks WHERE roomId = :roomId")
  suspend fun nextSinkSortOrder(roomId: Long): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRoom(room: RoomEntity): Long

  @Update
  suspend fun updateRoom(room: RoomEntity)

  @Query("DELETE FROM rooms WHERE id = :roomId")
  suspend fun deleteRoomById(roomId: Long)

  @Query("DELETE FROM rooms")
  suspend fun deleteAllRooms()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSink(sink: SinkEntity): Long

  @Update
  suspend fun updateSink(sink: SinkEntity)

  @Query("DELETE FROM sinks WHERE id = :sinkId")
  suspend fun deleteSinkById(sinkId: Long)

  @Query("SELECT * FROM monthly_checks WHERE year = :year AND month = :month")
  fun observeChecksForMonth(year: Int, month: Int): Flow<List<MonthlyCheckEntity>>

  @Query("SELECT * FROM monthly_checks WHERE year = :year AND month = :month")
  suspend fun getChecksForMonthOnce(year: Int, month: Int): List<MonthlyCheckEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCheck(check: MonthlyCheckEntity)

  @Query("DELETE FROM monthly_checks WHERE year = :year AND month = :month AND sinkId = :sinkId")
  suspend fun deleteCheck(year: Int, month: Int, sinkId: Long)

  @Query("DELETE FROM monthly_checks WHERE year = :year AND month = :month")
  suspend fun clearChecksForMonth(year: Int, month: Int)

  @Query("SELECT * FROM finalized_reports ORDER BY finalizedAt DESC")
  fun observeReports(): Flow<List<FinalizedReportEntity>>

  @Transaction
  @Query("SELECT * FROM finalized_reports WHERE id = :reportId")
  fun observeReportWithRows(reportId: Long): Flow<ReportWithRows?>

  @Transaction
  @Query("SELECT * FROM finalized_reports WHERE id = :reportId")
  suspend fun getReportWithRowsOnce(reportId: Long): ReportWithRows?

  @Insert
  suspend fun insertReport(report: FinalizedReportEntity): Long

  @Insert
  suspend fun insertReportRows(rows: List<ReportRowEntity>)

  @Query("DELETE FROM finalized_reports WHERE id = :reportId")
  suspend fun deleteReportById(reportId: Long)

  @Transaction
  suspend fun saveFinalizedReport(
    report: FinalizedReportEntity,
    rows: List<ReportRowEntity>,
  ): Long {
    val reportId = insertReport(report)
    insertReportRows(rows.map { it.copy(reportId = reportId) })
    return reportId
  }

  @Transaction
  suspend fun applyImportedConfiguration(
    profile: SiteProfileEntity,
    rooms: List<Pair<String, List<Triple<String, ValveType, String>>>>,
    replaceExisting: Boolean,
  ) {
    upsertSiteProfile(profile.copy(id = 1))
    if (replaceExisting) {
      deleteAllRooms()
    }
    var roomOrder = if (replaceExisting) 0 else nextRoomSortOrder()
    val existingRooms = if (replaceExisting) emptyList() else getRoomsWithSinksOnce()
    for ((roomName, sinks) in rooms) {
      val existingRoom = existingRooms.firstOrNull {
        it.room.name.equals(roomName, ignoreCase = true)
      }
      val roomId = if (existingRoom != null) {
        existingRoom.room.id
      } else {
        insertRoom(RoomEntity(name = roomName, sortOrder = roomOrder++))
      }
      var sinkOrder = nextSinkSortOrder(roomId)
      val existingSinks = existingRoom?.sinks.orEmpty()
      for ((sinkName, valveType, notes) in sinks) {
        val alreadyExists = existingSinks.any {
          it.name.equals(sinkName, ignoreCase = true)
        }
        if (!alreadyExists) {
          insertSink(
            SinkEntity(
              roomId = roomId,
              name = sinkName,
              defaultValveType = valveType,
              notes = notes,
              sortOrder = sinkOrder++,
            )
          )
        }
      }
    }
  }
}
