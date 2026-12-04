package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ValveType
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.MonoMetricStyle

enum class CheckBadgeState {
  PASS,
  FAIL,
  PENDING,
}

@Composable
fun PassFailBadge(
  state: CheckBadgeState,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val statusColors = LocalStatusColors.current
  val (bg, fg, label, icon) = when (state) {
    CheckBadgeState.PASS -> Quad(
      statusColors.passContainer,
      statusColors.pass,
      "PASS",
      Icons.Rounded.CheckCircle,
    )
    CheckBadgeState.FAIL -> Quad(
      statusColors.failContainer,
      statusColors.fail,
      "FAIL",
      Icons.Rounded.Error,
    )
    CheckBadgeState.PENDING -> Quad(
      MaterialTheme.colorScheme.surfaceVariant,
      MaterialTheme.colorScheme.onSurfaceVariant,
      "PENDING",
      Icons.Rounded.Schedule,
    )
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(
        horizontal = if (compact) 8.dp else 10.dp,
        vertical = if (compact) 4.dp else 5.dp,
      ),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(if (compact) 13.dp else 15.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = fg,
      )
    }
  }
}

private data class Quad<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)

@Composable
fun ValveTypeSelector(
  selected: ValveType,
  onSelect: (ValveType) -> Unit,
  modifier: Modifier = Modifier,
) {
  val options = ValveType.entries
  SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
    options.forEachIndexed { index, type ->
      SegmentedButton(
        selected = selected == type,
        onClick = { onSelect(type) },
        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(
          text = type.shortLabel,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          style = MaterialTheme.typography.labelMedium,
        )
      }
    }
  }
}

@Composable
fun MetricPill(
  label: String,
  value: String,
  accentColor: Color = MaterialTheme.colorScheme.onSurface,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MonoMetricStyle,
        color = accentColor,
      )
    }
  }
}

@Composable
fun StatusDot(
  color: Color,
  label: String,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(color),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
