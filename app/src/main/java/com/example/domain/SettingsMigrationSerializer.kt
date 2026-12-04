package com.example.domain

import com.example.data.local.RoomWithSinks
import com.example.data.local.SiteProfileEntity
import com.example.data.model.ValveType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@JsonClass(generateAdapter = true)
data class ExportedSink(
  val name: String,
  val valveType: String,
  val notes: String = "",
)

@JsonClass(generateAdapter = true)
data class ExportedRoom(
  val name: String,
  val sinks: List<ExportedSink>,
)

@JsonClass(generateAdapter = true)
data class ExportedSettingsPayload(
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val app: String = "AquaLog",
  val exportedAtIso: String,
  val buildingName: String,
  val siteLocation: String,
  val inspectorName: String,
  val blendedMaxCelsius: Double = Hsg274Evaluator.DEFAULT_BLENDED_MAX_C,
  val rooms: List<ExportedRoom>,
) {
  companion object {
    const val CURRENT_SCHEMA_VERSION = 1
  }
}

object SettingsMigrationSerializer {
  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val adapter = moshi.adapter(ExportedSettingsPayload::class.java).indent("  ")

  fun serialize(
    profile: SiteProfileEntity,
    rooms: List<RoomWithSinks>,
    exportedAtMillis: Long = System.currentTimeMillis(),
  ): String {
    val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    val payload = ExportedSettingsPayload(
      schemaVersion = ExportedSettingsPayload.CURRENT_SCHEMA_VERSION,
      app = "AquaLog",
      exportedAtIso = isoFormat.format(Date(exportedAtMillis)),
      buildingName = profile.buildingName,
      siteLocation = profile.siteLocation,
      inspectorName = profile.inspectorName,
      blendedMaxCelsius = profile.blendedMaxCelsius,
      rooms = rooms.map { group ->
        ExportedRoom(
          name = group.room.name,
          sinks = group.sinks.map { sink ->
            ExportedSink(
              name = sink.name,
              valveType = sink.defaultValveType.name,
              notes = sink.notes,
            )
          },
        )
      },
    )
    return adapter.toJson(payload)
  }

  fun deserialize(rawJson: String): Result<ExportedSettingsPayload> {
    return runCatching {
      val trimmed = rawJson.trim()
      require(trimmed.isNotEmpty()) { "The selected file is empty." }
      val parsed = adapter.fromJson(trimmed)
        ?: error("Unable to read settings from the selected JSON file.")
      require(parsed.schemaVersion in 1..ExportedSettingsPayload.CURRENT_SCHEMA_VERSION) {
        "Unsupported settings schema version: ${parsed.schemaVersion}"
      }
      val sanitizedRooms = parsed.rooms
        .filter { it.name.isNotBlank() }
        .map { room ->
          room.copy(
            name = room.name.trim(),
            sinks = room.sinks
              .filter { it.name.isNotBlank() }
              .map { sink ->
                sink.copy(
                  name = sink.name.trim(),
                  valveType = ValveType.fromWireName(sink.valveType).name,
                  notes = sink.notes.trim(),
                )
              },
          )
        }
      parsed.copy(
        buildingName = parsed.buildingName.trim(),
        siteLocation = parsed.siteLocation.trim(),
        inspectorName = parsed.inspectorName.trim(),
        blendedMaxCelsius = if (parsed.blendedMaxCelsius in 38.0..60.0) {
          parsed.blendedMaxCelsius
        } else {
          Hsg274Evaluator.DEFAULT_BLENDED_MAX_C
        },
        rooms = sanitizedRooms,
      )
    }
  }

  fun toDatabaseInputs(
    payload: ExportedSettingsPayload,
  ): Pair<SiteProfileEntity, List<Pair<String, List<Triple<String, ValveType, String>>>>> {
    val profile = SiteProfileEntity(
      id = 1,
      buildingName = payload.buildingName,
      siteLocation = payload.siteLocation,
      inspectorName = payload.inspectorName,
      blendedMaxCelsius = payload.blendedMaxCelsius,
    )
    val rooms = payload.rooms.map { room ->
      room.name to room.sinks.map { sink ->
        Triple(sink.name, ValveType.fromWireName(sink.valveType), sink.notes)
      }
    }
    return profile to rooms
  }
}
