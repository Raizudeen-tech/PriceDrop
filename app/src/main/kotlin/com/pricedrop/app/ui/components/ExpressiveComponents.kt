package com.pricedrop.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pricedrop.app.domain.SupportedStore
import com.pricedrop.app.ui.theme.PriceColor
import com.pricedrop.app.ui.theme.adaptiveForTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─────────────────────────────────────────────────────────────────────────────
// Theme-powered Spring Press Interaction
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun Modifier.expressivePressBounce(
  interactionSource: MutableInteractionSource,
  targetScale: Float = 0.965f,
): Modifier = composed {
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) targetScale else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "expressivePressScale",
  )
  graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

// ─────────────────────────────────────────────────────────────────────────────
// Symmetrical Concentric Floating Pill Dock
// ─────────────────────────────────────────────────────────────────────────────

enum class DockTab(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  WATCHLIST("Watchlist", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks),
  ALERTS("Alerts", Icons.Rounded.Notifications, Icons.Outlined.Notifications),
  SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveFloatingDock(
  expanded: Boolean,
  selectedTab: DockTab,
  alertCount: Int,
  onSelectTab: (DockTab) -> Unit,
  onTrackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sizeSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()
  val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
  val spinSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
  val popSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

  // Detached '+' animations: quarter-turn + subtle pulse pop on tab/collapse changes,
  // plus circle -> rounded squircle morph & 45° twist when pressed.
  val addInteraction = remember { MutableInteractionSource() }
  val isAddPressed by addInteraction.collectIsPressedAsState()
  var lastTab by remember { mutableStateOf(selectedTab) }
  var lastExpanded by remember { mutableStateOf(expanded) }
  var spinTurns by remember { mutableIntStateOf(0) }
  val addPulseScale = remember { Animatable(1f) }

  LaunchedEffect(selectedTab, expanded) {
    if (selectedTab != lastTab || expanded != lastExpanded) {
      lastTab = selectedTab
      lastExpanded = expanded
      spinTurns += 1
      addPulseScale.snapTo(1.10f)
      addPulseScale.animateTo(1f, animationSpec = popSpec)
    }
  }

  val iconRotation by animateFloatAsState(
    targetValue = spinTurns * 90f + if (isAddPressed) 90f else 0f,
    animationSpec = spinSpec,
    label = "addIconSpin",
  )
  val pressScale by animateFloatAsState(
    targetValue = if (isAddPressed) 0.90f else 1f,
    animationSpec = popSpec,
    label = "addPressScale",
  )
  val addCornerPercent by animateIntAsState(
    targetValue = if (isAddPressed) 28 else 50,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "addCornerMorph",
  )
  val addShadow by animateDpAsState(
    targetValue = if (isAddPressed) 2.dp else 4.dp,
    label = "addShadow",
  )

  val dockOutline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

  Row(
    modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    // 1. Floating 3-Tab Navigation Pill (generous outer margin inside AnimatedVisibility avoids shadow clipping)
    AnimatedVisibility(
      visible = expanded,
      enter = expandHorizontally(sizeSpec) + fadeIn(fadeSpec),
      exit = shrinkHorizontally(sizeSpec) + fadeOut(fadeSpec),
    ) {
      Box(
        modifier = Modifier.padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          tonalElevation = 3.dp,
          shadowElevation = 4.dp,
          border = BorderStroke(1.dp, dockOutline),
          modifier = Modifier.height(64.dp),
        ) {
          Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            DockTab.entries.forEach { tab ->
              val isSelected = tab == selectedTab
              val interactionSource = remember { MutableInteractionSource() }

              val pillColor by animateColorAsState(
                targetValue = if (isSelected) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  Color.Transparent
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "dockTabBg",
              )
              val contentColor by animateColorAsState(
                targetValue = if (isSelected) {
                  MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "dockTabFg",
              )
              val iconScale by animateFloatAsState(
                targetValue = if (isSelected) 1.08f else 1f,
                animationSpec = popSpec,
                label = "dockIconScale",
              )

              Surface(
                shape = CircleShape,
                color = pillColor,
                modifier = Modifier
                  .width(72.dp)
                  .height(52.dp)
                  .expressivePressBounce(interactionSource, targetScale = 0.94f)
                  .clip(CircleShape)
                  .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                  ) { onSelectTab(tab) },
              ) {
                Column(
                  verticalArrangement = Arrangement.Center,
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  val icon = if (isSelected) tab.selectedIcon else tab.unselectedIcon
                  Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                      imageVector = icon,
                      contentDescription = tab.label,
                      tint = contentColor,
                      modifier = Modifier
                        .size(19.dp)
                        .graphicsLayer {
                          scaleX = iconScale
                          scaleY = iconScale
                        },
                    )
                    if (tab == DockTab.ALERTS && alertCount > 0) {
                      Box(
                        modifier = Modifier
                          .offset(x = 5.dp, y = (-3).dp)
                          .size(8.dp)
                          .clip(CircleShape)
                          .background(MaterialTheme.colorScheme.tertiary),
                      )
                    }
                  }
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = tab.label,
                    color = contentColor,
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }
          }
        }
      }
    }

    // 2. Separated Animated '+' Track Action Button
    Box(
      modifier = Modifier.padding(start = 2.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
    ) {
      Surface(
        onClick = onTrackClick,
        interactionSource = addInteraction,
        shape = RoundedCornerShape(addCornerPercent),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        tonalElevation = 3.dp,
        shadowElevation = addShadow,
        modifier = Modifier
          .size(60.dp)
          .graphicsLayer {
            val combinedScale = pressScale * addPulseScale.value
            scaleX = combinedScale
            scaleY = combinedScale
          },
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Track product",
            modifier = Modifier
              .size(26.dp)
              .graphicsLayer {
                rotationZ = iconRotation
              },
          )
        }
      }
    }
  }
}

// ─────────────────────────────────────────────────────────────────────────────
// M3E Connected Single-Choice Toggle Row
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveConnectedToggleRow(
  options: List<T>,
  selected: T,
  labelOf: (T) -> String,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    options.forEachIndexed { index, option ->
      val checked = option == selected
      val shapes = when {
        options.size == 1          -> ToggleButtonDefaults.shapes()
        index == 0                 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
        else                       -> ButtonGroupDefaults.connectedMiddleButtonShapes()
      }

      ToggleButton(
        checked = checked,
        onCheckedChange = { if (it || !checked) onSelect(option) },
        shapes = shapes,
        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier
          .weight(1f)
          .defaultMinSize(minHeight = 40.dp)
          .semantics { role = Role.RadioButton },
      ) {
        Text(
          text = labelOf(option),
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
          style = MaterialTheme.typography.labelMedium,
        )
      }
    }
  }
}

// ─────────────────────────────────────────────────────────────────────────────
// Clean Neutral Store Badge with Brand Dot
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun StoreBrandBadge(
  storeHost: String,
  url: String? = null,
  modifier: Modifier = Modifier,
) {
  val store = SupportedStore.fromUrl(url ?: "https://$storeHost")
  val isDark = PriceColor.isDark
  val rawColor = if (store != null) Color(store.brandColorHex) else MaterialTheme.colorScheme.primary
  val dotColor = rawColor.adaptiveForTheme(isDark)
  val label = store?.displayName
    ?: storeHost.removePrefix("www.").split(".").firstOrNull()?.replaceFirstChar { it.uppercase() }
    ?: storeHost

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shape = CircleShape,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(dotColor),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

// ─────────────────────────────────────────────────────────────────────────────
// Price Delta Badge (Tabular Figures)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun PriceDeltaBadge(
  changePercent: Double,
  modifier: Modifier = Modifier,
) {
  if (kotlin.math.abs(changePercent) < 0.1) return
  val isDrop = changePercent < 0
  val container = if (isDrop) PriceColor.dropContainer else PriceColor.riseContainer
  val content = if (isDrop) PriceColor.onDropContainer else PriceColor.onRiseContainer
  val arrow = if (isDrop) "▼" else "▲"
  val absPct = kotlin.math.abs(changePercent)

  Surface(
    color = container,
    shape = CircleShape,
    modifier = modifier,
  ) {
    Text(
      text = String.format(Locale.US, "%s %.1f%%", arrow, absPct),
      color = content,
      style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
  }
}

// ─────────────────────────────────────────────────────────────────────────────
// M3 Expressive Morphing Polygon Loading Indicator
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveAutoDetectLoader(
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  ContainedLoadingIndicator(
    modifier = modifier.size(72.dp),
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    indicatorColor = MaterialTheme.colorScheme.primary,
  )
}

// ─────────────────────────────────────────────────────────────────────────────
// Interval Presets + Custom Interval Picker
// ─────────────────────────────────────────────────────────────────────────────

val DefaultIntervalPresets: List<Int> = listOf(15, 30, 60, 360)

fun formatIntervalShort(minutes: Int): String {
  val clamped = minutes.coerceAtLeast(15)
  return when {
    clamped < 60 -> "${clamped}m"
    clamped % 60 == 0 -> "${clamped / 60}h"
    else -> "${clamped / 60}h ${clamped % 60}m"
  }
}

@Composable
fun ExpressiveIntervalSelector(
  selectedMinutes: Int,
  onSelectMinutes: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showCustomDialog by remember { mutableStateOf(false) }
  val isCustom = selectedMinutes !in DefaultIntervalPresets
  val customOptionKey = -1

  ExpressiveConnectedToggleRow(
    options = DefaultIntervalPresets + customOptionKey,
    selected = if (isCustom) customOptionKey else selectedMinutes,
    labelOf = { opt ->
      when (opt) {
        customOptionKey -> if (isCustom) formatIntervalShort(selectedMinutes) else "Custom"
        else -> formatIntervalShort(opt)
      }
    },
    onSelect = { opt ->
      if (opt == customOptionKey) {
        showCustomDialog = true
      } else {
        onSelectMinutes(opt)
      }
    },
    modifier = modifier,
  )

  if (showCustomDialog) {
    CustomIntervalDialog(
      initialMinutes = selectedMinutes,
      onDismiss = { showCustomDialog = false },
      onConfirm = { customMins ->
        showCustomDialog = false
        onSelectMinutes(customMins)
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomIntervalDialog(
  initialMinutes: Int,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  val startInHours = initialMinutes >= 120 && initialMinutes % 60 == 0
  var useHours by remember { mutableStateOf(startInHours) }
  var rawInput by remember {
    mutableStateOf(
      if (startInHours) (initialMinutes / 60).toString() else initialMinutes.coerceAtLeast(15).toString()
    )
  }

  val numericValue = rawInput.toIntOrNull()
  val computedMinutes = numericValue?.let { if (useHours) it * 60 else it }
  val validationError = when {
    computedMinutes == null -> "Enter a valid number"
    computedMinutes < 15 -> "Minimum interval is 15 minutes (Android WorkManager limit)"
    computedMinutes > 10080 -> "Maximum interval is 7 days (168 hours)"
    else -> null
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = MaterialTheme.shapes.extraLarge,
    title = {
      Text(
        "Custom Check Interval",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExpressiveConnectedToggleRow(
          options = listOf(false, true),
          selected = useHours,
          labelOf = { hours -> if (hours) "Hours" else "Minutes" },
          onSelect = { hours ->
            if (hours != useHours) {
              val currentMins = computedMinutes ?: initialMinutes.coerceAtLeast(15)
              useHours = hours
              rawInput = if (hours) {
                (currentMins / 60).coerceAtLeast(1).toString()
              } else {
                currentMins.coerceAtLeast(15).toString()
              }
            }
          },
        )

        OutlinedTextField(
          value = rawInput,
          onValueChange = { input ->
            if (input.length <= 5 && input.all { it.isDigit() }) {
              rawInput = input
            }
          },
          label = { Text(if (useHours) "Interval in hours (1–168)" else "Interval in minutes (15–10080)") },
          singleLine = true,
          isError = validationError != null,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          shape = MaterialTheme.shapes.large,
          supportingText = {
            Text(
              validationError ?: "Runs every ${formatIntervalShort(computedMinutes ?: 60)} when scheduled",
            )
          },
          modifier = Modifier.fillMaxWidth(),
        )

        val quickCustomPresets = listOf(20, 45, 120, 720, 1440)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          quickCustomPresets.forEach { preset ->
            FilterChip(
              selected = computedMinutes == preset,
              onClick = {
                if (preset >= 60 && preset % 60 == 0) {
                  useHours = true
                  rawInput = (preset / 60).toString()
                } else {
                  useHours = false
                  rawInput = preset.toString()
                }
              },
              label = { Text(formatIntervalShort(preset), fontWeight = FontWeight.SemiBold) },
              shape = CircleShape,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val validMins = computedMinutes ?: return@Button
          onConfirm(validMins.coerceIn(15, 10080))
        },
        enabled = validationError == null && computedMinutes != null,
        shape = CircleShape,
      ) {
        Text("Apply", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

// ─────────────────────────────────────────────────────────────────────────────
// Relative time formatter
// ─────────────────────────────────────────────────────────────────────────────

fun formatRelativeTime(timestampMillis: Long): String {
  if (timestampMillis <= 0L) return "never"
  val diff = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
  val mins = diff / 60_000L
  return when {
    mins < 1           -> "just now"
    mins < 60          -> "${mins}m ago"
    mins < 24 * 60     -> "${mins / 60}h ago"
    mins < 7 * 24 * 60 -> "${mins / (24 * 60)}d ago"
    else               -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMillis))
  }
}
