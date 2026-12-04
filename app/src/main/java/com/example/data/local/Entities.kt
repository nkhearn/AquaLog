package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.ValveType

@Entity(tableName = "site_profile")
data class SiteProfileEntity(
  @PrimaryKey val id: Int = 1,
  val buildingName: String = "",
  val siteLocation: String = "",
  val inspectorName: String = "",
  val blendedMaxCelsius: Double = 46.0,
)

@Entity(tableName = "rooms")
data class RoomEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val sortOrder: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "sinks",
  foreignKeys = [
    ForeignKey(
      entity = RoomEntity::class,
      parentColumns = ["id"],
      childColumns = ["roomId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["roomId"])],
)
data class SinkEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val roomId: Long,
  val name: String,
  val defaultValveType: ValveType = ValveType.TWO_TAP_TMV,
  val notes: String = "",
  val sortOrder: Int = 0,
)

@Entity(
  tableName = "monthly_checks",
  foreignKeys = [
    ForeignKey(
      entity = SinkEntity::class,
      parentColumns = ["id"],
      childColumns = ["sinkId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["sinkId"]),
    Index(value = ["year", "month", "sinkId"], unique = true),
  ],
)
data class MonthlyCheckEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val year: Int,
  val month: Int,
  val sinkId: Long,
  val valveType: ValveType,
  val coldTempC: Double? = null,
  val hotSupplyC: Double? = null,
  val timeToHotSec: Int? = null,
  val blendedOutletC: Double? = null,
  val isPass: Boolean = true,
  val isManualOverride: Boolean = false,
  val correctiveNotes: String = "",
  val checkedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "finalized_reports")
data class FinalizedReportEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val buildingName: String,
  val siteLocation: String,
  val inspectorName: String,
  val year: Int,
  val month: Int,
  val blendedMaxCelsius: Double,
  val finalizedAt: Long = System.currentTimeMillis(),
  val totalSinks: Int,
  val checkedCount: Int,
  val passCount: Int,
  val failCount: Int,
)

@Entity(
  tableName = "report_rows",
  foreignKeys = [
    ForeignKey(
      entity = FinalizedReportEntity::class,
      parentColumns = ["id"],
      childColumns = ["reportId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["reportId"])],
)
data class ReportRowEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val reportId: Long,
  val roomName: String,
  val sinkName: String,
  val assetLabel: String,
  val valveType: ValveType,
  val coldTempC: Double?,
  val hotSupplyC: Double?,
  val timeToHotSec: Int?,
  val blendedOutletC: Double?,
  val isChecked: Boolean,
  val isPass: Boolean,
  val isManualOverride: Boolean,
  val correctiveNotes: String,
  val sortOrder: Int,
)

data class RoomWithSinks(
  @Embedded val room: RoomEntity,
  @Relation(parentColumn = "id", entityColumn = "roomId")
  val sinks: List<SinkEntity>,
)

data class ReportWithRows(
  @Embedded val report: FinalizedReportEntity,
  @Relation(parentColumn = "id", entityColumn = "reportId")
  val rows: List<ReportRowEntity>,
)
