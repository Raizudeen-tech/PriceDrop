package com.pricedrop.app.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults.floatingToolbarVerticalNestedScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pricedrop.app.PriceDropApp
import com.pricedrop.app.data.model.AppColorPalette
import com.pricedrop.app.data.model.AppThemeMode
import com.pricedrop.app.domain.SupportedStore
import com.pricedrop.app.ui.components.DefaultIntervalPresets
import com.pricedrop.app.ui.components.ExpressiveConnectedToggleRow
import com.pricedrop.app.ui.components.ExpressiveIntervalSelector
import com.pricedrop.app.ui.components.expressivePressBounce
import com.pricedrop.app.ui.components.formatIntervalShort
import com.pricedrop.app.ui.components.formatRelativeTime
import com.pricedrop.app.ui.theme.PalettePreview
import com.pricedrop.app.ui.theme.PaletteSwatches
import com.pricedrop.app.ui.theme.PriceColor
import com.pricedrop.app.ui.theme.adaptiveForTheme
import com.pricedrop.app.worker.ConnectivityHelper
import com.pricedrop.app.worker.SchedulePolicy
import com.pricedrop.app.worker.WorkScheduler
import kotlinx.coroutines.launch

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalLayoutApi::class,
)
@Composable
fun SettingsScreen(
  toolbarExpanded: Boolean,
  onToolbarExpandedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val app = context.applicationContext as PriceDropApp
  val repo = app.repository
  val settings by repo.settings.collectAsStateWithLifecycle()
  val products by repo.products.collectAsStateWithLifecycle()
  @Suppress("DEPRECATION")
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()

  var hasNotifPermission by remember { mutableStateOf(app.alertNotifier.hasNotificationPermission()) }
  val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted -> hasNotifPermission = granted }

  var isBatteryUnrestricted by remember {
    mutableStateOf(ConnectivityHelper.isIgnoringBatteryOptimizations(context))
  }
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        isBatteryUnrestricted = ConnectivityHelper.isIgnoringBatteryOptimizations(context)
        hasNotifPermission = app.alertNotifier.hasNotificationPermission()
      }
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }

  var testPushStatus by remember { mutableStateOf<String?>(null) }
  var sendingTest by remember { mutableStateOf(false) }

  val effectiveInterval = remember(settings.defaultIntervalMinutes, products) {
    SchedulePolicy.effectiveIntervalMinutes(settings.defaultIntervalMinutes, products)
  }
  val isDark = PriceColor.isDark
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  val availablePalettes = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      PaletteSwatches
    } else {
      PaletteSwatches.filter { it.palette != AppColorPalette.DYNAMIC_WALLPAPER }
    }
  }

  Scaffold(
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      MediumFlexibleTopAppBar(
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        title = { Text("Settings", fontWeight = FontWeight.ExtraBold) },
        subtitle = {
          Text(
            "Colors, monitoring & alerts",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
      )
    },
  ) { innerPadding ->
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Column(
      modifier = Modifier
        .fillMaxSize()
        .floatingToolbarVerticalNestedScroll(
          expanded = toolbarExpanded,
          onExpand = { onToolbarExpandedChange(true) },
          onCollapse = { onToolbarExpandedChange(false) },
        )
        .verticalScroll(rememberScrollState())
        .padding(
          start = 16.dp,
          end = 16.dp,
          top = innerPadding.calculateTopPadding() + 8.dp,
          bottom = innerPadding.calculateBottomPadding() + 112.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {

      // ── Appearance & Color Palette ────────────────────────────────────────
      ExpressiveSettingsCard(title = "Appearance & Colors") {
        SettingsSubLabel("Theme Mode")
        ExpressiveConnectedToggleRow(
          options = listOf(AppThemeMode.SYSTEM, AppThemeMode.LIGHT, AppThemeMode.DARK),
          selected = settings.themeMode,
          labelOf = { mode ->
            when (mode) {
              AppThemeMode.SYSTEM -> "System"
              AppThemeMode.LIGHT  -> "Light"
              AppThemeMode.DARK   -> "Dark"
            }
          },
          onSelect = { mode -> repo.updateSettings { it.copy(themeMode = mode) } },
        )

        SettingsSubLabel("Color Palette")
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          maxItemsInEachRow = 3,
        ) {
          availablePalettes.forEach { item ->
            PaletteSwatchOption(
              preview = item,
              selected = settings.colorPalette == item.palette,
              onClick = { repo.updateSettings { it.copy(colorPalette = item.palette) } },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // ── Background Monitoring ─────────────────────────────────────────────
      ExpressiveSettingsCard(title = "Background Monitoring") {
        val statusBg = if (isBatteryUnrestricted) PriceColor.dropContainer else PriceColor.targetContainer
        val statusFg = if (isBatteryUnrestricted) PriceColor.onDropContainer else PriceColor.onTargetContainer

        Surface(
          shape = MaterialTheme.shapes.large,
          color = statusBg,
          contentColor = statusFg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (isBatteryUnrestricted) Icons.Rounded.CheckCircle else Icons.Rounded.BatteryChargingFull,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isBatteryUnrestricted) "Battery: Unrestricted" else "Battery saver active",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = if (isBatteryUnrestricted) "Background checks run reliably on schedule."
                else "Tap Fix so Android won't pause checks.",
                style = MaterialTheme.typography.bodySmall,
                color = statusFg.copy(alpha = 0.85f),
              )
            }
            if (!isBatteryUnrestricted) {
              Spacer(Modifier.width(8.dp))
              Button(
                onClick = { ConnectivityHelper.openBatteryOptimizationSettings(context) },
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.ExtraSmallContainerHeight),
                modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight),
              ) {
                Text("Fix", fontWeight = FontWeight.Bold)
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          SettingsSubLabel("Check Interval")
          if (settings.defaultIntervalMinutes !in DefaultIntervalPresets) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              shape = CircleShape,
            ) {
              Text(
                text = "Custom · ${formatIntervalShort(settings.defaultIntervalMinutes)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
              )
            }
          }
        }
        ExpressiveIntervalSelector(
          selectedMinutes = settings.defaultIntervalMinutes,
          onSelectMinutes = { mins ->
            repo.updateSettings { it.copy(defaultIntervalMinutes = mins) }
            WorkScheduler.syncPeriodicSchedule(context, mins, products, settings.wifiOnly, forceUpdate = true)
          },
        )

        SettingsSwitchRow(
          label = "Wi-Fi Only",
          subtitle = "Pause automatic sweeps on mobile data",
          checked = settings.wifiOnly,
          onCheckedChange = { wifi ->
            repo.updateSettings { it.copy(wifiOnly = wifi) }
            WorkScheduler.syncPeriodicSchedule(context, settings.defaultIntervalMinutes, products, wifi, forceUpdate = true)
          },
        )

        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Every ${formatIntervalShort(effectiveInterval)}" + if (settings.wifiOnly) " · Wi-Fi only" else " · All networks",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = if (settings.lastBackgroundRunAt > 0L) {
                "Last run ${formatRelativeTime(settings.lastBackgroundRunAt)}" +
                  if (settings.lastSweepStatus.isNotBlank()) " · ${settings.lastSweepStatus}" else ""
              } else {
                "Checks run on schedule, app open & network recovery"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        val checkHeight = ButtonDefaults.MinHeight
        FilledTonalButton(
          onClick = { WorkScheduler.triggerImmediateCheck(context) },
          enabled = products.isNotEmpty(),
          shapes = ButtonDefaults.shapesFor(checkHeight),
          contentPadding = ButtonDefaults.contentPaddingFor(checkHeight, hasStartIcon = true),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = checkHeight),
        ) {
          Icon(
            Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(checkHeight)),
          )
          Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(checkHeight)))
          Text("Check All Now", fontWeight = FontWeight.SemiBold)
        }
      }

      // ── Notifications ─────────────────────────────────────────────────────
      ExpressiveSettingsCard(title = "Notifications") {
        SettingsSwitchRow(
          label = "Phone Alerts",
          subtitle = "Push notifications for price drops & restocks",
          checked = settings.notificationsEnabled,
          onCheckedChange = { enabled ->
            repo.updateSettings { it.copy(notificationsEnabled = enabled) }
          },
        )
        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          OutlinedButton(
            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Grant Notification Permission")
          }
        }
      }

      // ── Desktop Push Bridge ───────────────────────────────────────────────
      ExpressiveSettingsCard(title = "Desktop Push Bridge") {
        SettingsSwitchRow(
          label = "Desktop Browser Alerts",
          subtitle = "Send alerts via ntfy.sh or custom webhook",
          checked = settings.desktopPushEnabled,
          onCheckedChange = { enabled ->
            repo.updateSettings { it.copy(desktopPushEnabled = enabled) }
          },
        )

        AnimatedVisibility(
          visible = settings.desktopPushEnabled,
          enter = expandVertically(spatialSpec) + fadeIn(fadeSpec),
          exit = shrinkVertically(spatialSpec) + fadeOut(fadeSpec),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = settings.ntfyServerUrl,
              onValueChange = { url -> repo.updateSettings { it.copy(ntfyServerUrl = url) } },
              label = { Text("ntfy Server URL") },
              singleLine = true,
              shape = MaterialTheme.shapes.large,
              modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
              value = settings.ntfyTopic,
              onValueChange = { topic -> repo.updateSettings { it.copy(ntfyTopic = topic) } },
              label = { Text("ntfy Topic") },
              singleLine = true,
              shape = MaterialTheme.shapes.large,
              trailingIcon = {
                IconButton(
                  onClick = {
                    clipboard.setText(AnnotatedString(settings.ntfyWebUrl))
                    testPushStatus = "Copied ${settings.ntfyWebUrl}"
                  }
                ) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy browser URL")
                }
              },
              modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
              value = settings.customWebhookUrl,
              onValueChange = { hook -> repo.updateSettings { it.copy(customWebhookUrl = hook) } },
              label = { Text("Webhook URL (optional)") },
              singleLine = true,
              shape = MaterialTheme.shapes.large,
              modifier = Modifier.fillMaxWidth(),
            )

            val sendHeight = ButtonDefaults.MinHeight
            Button(
              onClick = {
                sendingTest = true
                testPushStatus = null
                scope.launch {
                  val res = app.alertNotifier.sendTestDesktopPush(settings)
                  testPushStatus = res.fold(onSuccess = { it }, onFailure = { it.message ?: "Failed" })
                  sendingTest = false
                }
              },
              enabled = !sendingTest,
              shapes = ButtonDefaults.shapesFor(sendHeight),
              contentPadding = ButtonDefaults.contentPaddingFor(sendHeight, hasStartIcon = true),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sendHeight),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.iconSizeFor(sendHeight)),
              )
              Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(sendHeight)))
              Text(if (sendingTest) "Sending…" else "Send Test Push", fontWeight = FontWeight.Bold)
            }

            if (testPushStatus != null) {
              Text(
                text = testPushStatus.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }
      }

      // ── Supported Auto-Add Stores ─────────────────────────────────────────
      ExpressiveSettingsCard(title = "Auto-Detect Stores") {
        Text(
          text = "Automatic price & stock extraction on major Indian stores. Any other site opens directly in Tap-to-Track.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SupportedStore.entries.forEach { store ->
            val dotColor = Color(store.brandColorHex).adaptiveForTheme(isDark)
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
                )
                Text(
                  text = store.displayName,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PaletteSwatchOption(
  preview: PalettePreview,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
  val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer
  else MaterialTheme.colorScheme.surfaceContainerHigh

  Surface(
    shape = MaterialTheme.shapes.large,
    color = bgColor,
    border = border,
    modifier = modifier
      .expressivePressBounce(interactionSource, targetScale = 0.95f)
      .clip(MaterialTheme.shapes.large)
      .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(preview.primarySwatch),
          contentAlignment = Alignment.Center,
        ) {
          if (selected) {
            Icon(
              Icons.Rounded.Check,
              contentDescription = "Selected",
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        // Small secondary & tertiary accent dots
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .offset(x = 5.dp, y = 2.dp)
            .size(12.dp)
            .clip(CircleShape)
            .background(preview.secondarySwatch),
        )
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .offset(x = (-5).dp, y = 2.dp)
            .size(10.dp)
            .clip(CircleShape)
            .background(preview.tertiarySwatch),
        )
      }

      Text(
        text = preview.palette.label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ExpressiveSettingsCard(
  title: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.largeIncreased,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      content()
    }
  }
}

@Composable
private fun SettingsSubLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontWeight = FontWeight.SemiBold,
  )
}

@Composable
private fun SettingsSwitchRow(
  label: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.width(12.dp))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
