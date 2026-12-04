package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RoomEntity
import com.example.data.local.RoomWithSinks
import com.example.data.local.SinkEntity
import com.example.data.local.SiteProfileEntity
import com.example.data.model.ValveType
import com.example.domain.ExportedSettingsPayload
import com.example.domain.Hsg274Evaluator
import com.example.ui.components.ValveTypeSelector

@Composable
fun SettingsScreen(
  siteProfile: SiteProfileEntity,
  roomsWithSinks: List<RoomWithSinks>,
  pendingImportPayload: ExportedSettingsPayload?,
  onSaveSiteProfile: (building: String, location: String, inspector: String, blendedMaxC: Double) -> Unit,
  onAddRoom: (name: String) -> Unit,
  onRenameRoom: (room: RoomEntity, newName: String) -> Unit,
  onDeleteRoom: (room: RoomEntity) -> Unit,
  onAddSink: (roomId: Long, name: String, valveType: ValveType, notes: String) -> Unit,
  onUpdateSink: (sink: SinkEntity) -> Unit,
  onDeleteSink: (sink: SinkEntity) -> Unit,
  onExportSettingsFile: () -> Unit,
  onShareSettingsFile: () -> Unit,
  onImportSettingsFile: () -> Unit,
  onConfirmImport: (replaceExisting: Boolean) -> Unit,
  onDismissImport: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var buildingInput by remember { mutableStateOf(siteProfile.buildingName) }
  var locationInput by remember { mutableStateOf(siteProfile.siteLocation) }
  var inspectorInput by remember { mutableStateOf(siteProfile.inspectorName) }
  var blendedMaxInput by remember { mutableDoubleStateOf(siteProfile.blendedMaxCelsius) }

  LaunchedEffect(siteProfile) {
    buildingInput = siteProfile.buildingName
    locationInput = siteProfile.siteLocation
    inspectorInput = siteProfile.inspectorName
    blendedMaxInput = siteProfile.blendedMaxCelsius
  }

  val hasProfileChanges =
    buildingInput.trim() != siteProfile.buildingName ||
      locationInput.trim() != siteProfile.siteLocation ||
      inspectorInput.trim() != siteProfile.inspectorName ||
      blendedMaxInput != siteProfile.blendedMaxCelsius

  var showAddRoomDialog by remember { mutableStateOf(false) }
  var roomToEdit by remember { mutableStateOf<RoomEntity?>(null) }
  var roomToDelete by remember { mutableStateOf<RoomEntity?>(null) }
  var roomIdForNewSink by remember { mutableStateOf<Long?>(null) }
  var sinkToEdit by remember { mutableStateOf<SinkEntity?>(null) }
  var sinkToDelete by remember { mutableStateOf<SinkEntity?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // 1. Building, Site Location & Inspector Details
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Apartment,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column {
              Text(
                text = "Building & Inspector Details",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Included in the header of every finalized report & PDF",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          OutlinedTextField(
            value = buildingInput,
            onValueChange = { buildingInput = it },
            label = { Text("Building Name") },
            placeholder = { Text("e.g. North Wing Clinic") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("building_name_input"),
          )

          OutlinedTextField(
            value = locationInput,
            onValueChange = { locationInput = it },
            label = { Text("Site Location") },
            placeholder = { Text("e.g. Bristol Campus, Block B") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("site_location_input"),
          )

          OutlinedTextField(
            value = inspectorInput,
            onValueChange = { inspectorInput = it },
            label = { Text("Inspector Name") },
            placeholder = { Text("e.g. Alex Morgan") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("inspector_name_input"),
          )

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Blended Outlet Max Threshold",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = blendedMaxInput == Hsg274Evaluator.DEFAULT_BLENDED_MAX_C,
                onClick = { blendedMaxInput = Hsg274Evaluator.DEFAULT_BLENDED_MAX_C },
                label = { Text("46.0 °C (Standard)") },
                modifier = Modifier.weight(1f),
              )
              FilterChip(
                selected = blendedMaxInput == Hsg274Evaluator.CARE_WASHBASIN_BLENDED_MAX_C,
                onClick = { blendedMaxInput = Hsg274Evaluator.CARE_WASHBASIN_BLENDED_MAX_C },
                label = { Text("41.0 °C (Care/School)") },
                modifier = Modifier.weight(1f),
              )
            }
          }

          Button(
            onClick = {
              onSaveSiteProfile(buildingInput, locationInput, inspectorInput, blendedMaxInput)
            },
            enabled = hasProfileChanges,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("save_site_profile_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Save,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(if (hasProfileChanges) "Save Site Details" else "Details Saved")
          }
        }
      }
    }

    // 2. Rooms & Sinks Configuration
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = "Rooms & Sinks",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${roomsWithSinks.size} room(s), ${roomsWithSinks.sumOf { it.sinks.size }} sink(s)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = { showAddRoomDialog = true },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("add_room_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Add Room")
        }
      }
    }

    if (roomsWithSinks.isEmpty()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "No rooms added yet",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Tap Add Room above to create your first room, then add one or more sinks inside it.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(roomsWithSinks, key = { it.room.id }) { group ->
        RoomConfigCard(
          group = group,
          onAddSink = { roomIdForNewSink = group.room.id },
          onEditRoom = { roomToEdit = group.room },
          onDeleteRoom = { roomToDelete = group.room },
          onEditSink = { sinkToEdit = it },
          onDeleteSink = { sinkToDelete = it },
        )
      }
    }

    // 3. Settings Export / Import (Device Migration)
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Device Migration (Export & Import)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Export your Building details, Inspector name, Rooms, and Sinks as a portable JSON file to transfer setup onto another Android device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onExportSettingsFile,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("export_settings_button"),
            ) {
              Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Export File")
            }
            OutlinedButton(
              onClick = onShareSettingsFile,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("share_settings_button"),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Share JSON")
            }
          }
          Button(
            onClick = onImportSettingsFile,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("import_settings_button"),
          ) {
            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Import Settings File (JSON)")
          }
        }
      }
    }
  }

  // Add Room Dialog
  if (showAddRoomDialog) {
    RoomNameDialog(
      title = "Add Room",
      initialName = "",
      confirmLabel = "Add Room",
      onDismiss = { showAddRoomDialog = false },
      onConfirm = { name ->
        showAddRoomDialog = false
        onAddRoom(name)
      },
    )
  }

  // Rename Room Dialog
  roomToEdit?.let { room ->
    RoomNameDialog(
      title = "Rename Room",
      initialName = room.name,
      confirmLabel = "Save",
      onDismiss = { roomToEdit = null },
      onConfirm = { newName ->
        roomToEdit = null
        onRenameRoom(room, newName)
      },
    )
  }

  // Delete Room Confirmation
  roomToDelete?.let { room ->
    AlertDialog(
      onDismissRequest = { roomToDelete = null },
      title = { Text("Delete Room?") },
      text = {
        Text("Delete \"${room.name}\" and all sinks inside it? Previously finalized reports will not be affected.")
      },
      confirmButton = {
        Button(
          onClick = {
            roomToDelete = null
            onDeleteRoom(room)
          },
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { roomToDelete = null }) {
          Text("Cancel")
        }
      },
    )
  }

  // Add Sink Dialog
  roomIdForNewSink?.let { targetRoomId ->
    SinkEditorDialog(
      title = "Add Sink",
      initialName = "",
      initialValveType = ValveType.TWO_TAP_TMV,
      initialNotes = "",
      confirmLabel = "Add Sink",
      onDismiss = { roomIdForNewSink = null },
      onConfirm = { name, valveType, notes ->
        roomIdForNewSink = null
        onAddSink(targetRoomId, name, valveType, notes)
      },
    )
  }

  // Edit Sink Dialog
  sinkToEdit?.let { sink ->
    SinkEditorDialog(
      title = "Edit Sink",
      initialName = sink.name,
      initialValveType = sink.defaultValveType,
      initialNotes = sink.notes,
      confirmLabel = "Save",
      onDismiss = { sinkToEdit = null },
      onConfirm = { name, valveType, notes ->
        sinkToEdit = null
        onUpdateSink(
          sink.copy(
            name = name,
            defaultValveType = valveType,
            notes = notes,
          )
        )
      },
    )
  }

  // Delete Sink Confirmation
  sinkToDelete?.let { sink ->
    AlertDialog(
      onDismissRequest = { sinkToDelete = null },
      title = { Text("Delete Sink?") },
      text = {
        Text("Remove \"${sink.name}\" from this room? Previously finalized reports will not be affected.")
      },
      confirmButton = {
        Button(
          onClick = {
            sinkToDelete = null
            onDeleteSink(sink)
          },
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { sinkToDelete = null }) {
          Text("Cancel")
        }
      },
    )
  }

  // Import Settings Confirmation Dialog
  pendingImportPayload?.let { payload ->
    val importedSinksCount = payload.rooms.sumOf { it.sinks.size }
    AlertDialog(
      onDismissRequest = onDismissImport,
      title = { Text("Import Settings?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Ready to import configuration from another device:",
            style = MaterialTheme.typography.bodyMedium,
          )
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "Building: ${payload.buildingName.ifBlank { "Unnamed" }}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Location: ${payload.siteLocation.ifBlank { "Unspecified" }}",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                text = "Inspector: ${payload.inspectorName.ifBlank { "Unspecified" }}",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                text = "Rooms: ${payload.rooms.size}  •  Sinks: $importedSinksCount",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
              )
            }
          }
          Text(
            text = "Choose Replace to overwrite current rooms/sinks, or Merge to keep existing rooms and add new ones. Finalized reports are preserved.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { onConfirmImport(false) },
            modifier = Modifier.testTag("import_merge_button"),
          ) {
            Text("Merge")
          }
          Button(
            onClick = { onConfirmImport(true) },
            modifier = Modifier.testTag("import_replace_button"),
          ) {
            Text("Replace")
          }
        }
      },
      dismissButton = {
        TextButton(onClick = onDismissImport) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun RoomConfigCard(
  group: RoomWithSinks,
  onAddSink: () -> Unit,
  onEditRoom: () -> Unit,
  onDeleteRoom: () -> Unit,
  onEditSink: (SinkEntity) -> Unit,
  onDeleteSink: (SinkEntity) -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.MeetingRoom,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = group.room.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${group.sinks.size} sink(s)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onEditRoom, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Rounded.Edit, contentDescription = "Rename room")
        }
        IconButton(onClick = onDeleteRoom, modifier = Modifier.size(48.dp)) {
          Icon(
            Icons.Rounded.DeleteOutline,
            contentDescription = "Delete room",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }

      if (group.sinks.isNotEmpty()) {
        HorizontalDivider()
        group.sinks.forEach { sink ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.WaterDrop,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = sink.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = buildString {
                  append(sink.defaultValveType.label)
                  if (sink.notes.isNotBlank()) {
                    append(" • ")
                    append(sink.notes)
                  }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onEditSink(sink) }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.Edit, contentDescription = "Edit sink")
            }
            IconButton(onClick = { onDeleteSink(sink) }, modifier = Modifier.size(48.dp)) {
              Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = "Delete sink",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }

      OutlinedButton(
        onClick = onAddSink,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("add_sink_to_room_${group.room.id}"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Add Sink to ${group.room.name}")
      }
    }
  }
}

@Composable
private fun RoomNameDialog(
  title: String,
  initialName: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Room Name / ID") },
        placeholder = { Text("e.g. Room 1, Accessible WC") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("room_name_dialog_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name.trim()) },
        enabled = name.isNotBlank(),
        modifier = Modifier.testTag("confirm_room_dialog_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
private fun SinkEditorDialog(
  title: String,
  initialName: String,
  initialValveType: ValveType,
  initialNotes: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (name: String, valveType: ValveType, notes: String) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var valveType by remember { mutableStateOf(initialValveType) }
  var notes by remember { mutableStateOf(initialNotes) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Sink / Outlet Name") },
          placeholder = { Text("e.g. Basin 1, Handwash Sink") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("sink_name_dialog_input"),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Default Valve Type",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          ValveTypeSelector(
            selected = valveType,
            onSelect = { valveType = it },
          )
        }
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Default Asset Note (optional)") },
          placeholder = { Text("e.g. Measured at hot isolator feed") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name.trim(), valveType, notes.trim()) },
        enabled = name.isNotBlank(),
        modifier = Modifier.testTag("confirm_sink_dialog_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
