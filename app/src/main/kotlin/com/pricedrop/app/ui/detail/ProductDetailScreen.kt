package com.pricedrop.app.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pricedrop.app.PriceDropApp
import com.pricedrop.app.data.model.AlertEvent
import com.pricedrop.app.data.model.PricePoint
import com.pricedrop.app.data.model.TrackingStatus
import com.pricedrop.app.domain.ExtractionOutcome
import com.pricedrop.app.domain.PriceParser
import com.pricedrop.app.ui.components.ExpressiveConnectedToggleRow
import com.pricedrop.app.ui.components.ExpressiveIntervalSelector
import com.pricedrop.app.ui.components.PriceDeltaBadge
import com.pricedrop.app.ui.components.PriceHistoryChart
import com.pricedrop.app.ui.components.StoreBrandBadge
import com.pricedrop.app.ui.components.formatRelativeTime
import com.pricedrop.app.ui.theme.PriceColor
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryRange(val label: String, val millis: Long?) {
  D7("7D", 7L * 24 * 60 * 60 * 1000),
  D30("30D", 30L * 24 * 60 * 60 * 1000),
  Y1("1Y", 365L * 24 * 60 * 60 * 1000),
  ALL("All", null),
}

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalLayoutApi::class,
)
@Composable
fun ProductDetailScreen(
  productId: Long,
  onBack: () -> Unit,
  onRePickSelector: (Long, String) -> Unit,
) {
  val context = LocalContext.current
  val app = context.applicationContext as PriceDropApp
  val repo = app.repository
  val scope = rememberCoroutineScope()

  val product by repo.observeProduct(productId).collectAsStateWithLifecycle(initialValue = null)
  var history by remember { mutableStateOf<List<PricePoint>>(emptyList()) }
  var selectedRange by remember { mutableStateOf(HistoryRange.D30) }
  var scrubbedPoint by remember { mutableStateOf<PricePoint?>(null) }
  var checkingNow by remember { mutableStateOf(false) }
  var checkStatusMsg by remember { mutableStateOf<String?>(null) }
  var rulesExpanded by remember { mutableStateOf(false) }
  var showOverflow by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }

  LaunchedEffect(productId, product?.lastCheckedAt) {
    history = repo.getHistory(productId)
  }

  val current = product
  if (current == null) {
    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          },
          title = { Text("Tracker") },
        )
      }
    ) { padding ->
      Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        Text("Product not found", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    return
  }

  var targetInput by remember(current.id, current.targetPrice) {
    mutableStateOf(
      current.targetPrice?.let {
        if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
      } ?: ""
    )
  }

  val filteredHistory = remember(history, selectedRange) {
    val cutoff = selectedRange.millis?.let { System.currentTimeMillis() - it }
    if (cutoff == null) history else history.filter { it.checkedAt >= cutoff }
  }

  val avgPrice = if (history.isNotEmpty()) history.map { it.price }.average() else current.currentPrice
  val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

  val isPaused = current.status == TrackingStatus.PAUSED
  val activeRuleCount = listOf(
    current.notifyOnDrop,
    current.notifyOnTarget,
    current.notifyOnStock,
    current.notifyOnIncrease,
  ).count { it }

  val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
  val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        title = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            StoreBrandBadge(storeHost = current.storeHost, url = current.url)
            val stockBg = if (current.inStock) PriceColor.dropContainer else PriceColor.riseContainer
            val stockFg = if (current.inStock) PriceColor.onDropContainer else PriceColor.onRiseContainer
            Surface(color = stockBg, contentColor = stockFg, shape = CircleShape) {
              Text(
                text = if (current.inStock) "In Stock" else "Out of Stock",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
              )
            }
            if (isPaused) {
              Surface(
                color = PriceColor.targetContainer,
                contentColor = PriceColor.onTargetContainer,
                shape = CircleShape,
              ) {
                Text(
                  text = "Paused",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
              }
            }
          }
        },
        actions = {
          IconButton(
            onClick = {
              val intent = Intent(Intent.ACTION_VIEW, Uri.parse(current.url))
              context.startActivity(intent)
            }
          ) {
            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open store page")
          }

          Box {
            IconButton(onClick = { showOverflow = true }) {
              Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
            }
            DropdownMenu(
              expanded = showOverflow,
              onDismissRequest = { showOverflow = false },
            ) {
              DropdownMenuItem(
                text = { Text(if (isPaused) "Resume tracking" else "Pause tracking") },
                leadingIcon = {
                  Icon(
                    if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                  )
                },
                onClick = {
                  showOverflow = false
                  val nextStatus = if (isPaused) TrackingStatus.ACTIVE else TrackingStatus.PAUSED
                  scope.launch { repo.updateProduct(current.copy(status = nextStatus)) }
                },
              )
              DropdownMenuItem(
                text = { Text("Delete tracker", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                  Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                },
                onClick = {
                  showOverflow = false
                  showDeleteDialog = true
                },
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // ── Hero Card (Product + Giant Tabular Price) ─────────────────────────
      Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              modifier = Modifier.size(68.dp),
            ) {
              if (!current.imageUrl.isNullOrBlank()) {
                AsyncImage(
                  model = current.imageUrl,
                  contentDescription = current.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    Icons.Rounded.ShoppingBag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(26.dp),
                  )
                }
              }
            }

            Text(
              text = current.title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 3,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val displayPrice = scrubbedPoint?.price ?: current.currentPrice
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = PriceParser.formatPrice(displayPrice, current.currencySymbol),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (scrubbedPoint == null) {
                PriceDeltaBadge(changePercent = current.changePercentFromInitial)
              }
            }
            Text(
              text = if (scrubbedPoint != null) {
                dateFormat.format(Date(scrubbedPoint!!.checkedAt))
              } else {
                "Checked ${formatRelativeTime(current.lastCheckedAt)}" +
                  if (current.initialPrice != current.currentPrice) {
                    " · Started at ${PriceParser.formatPrice(current.initialPrice, current.currencySymbol)}"
                  } else ""
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (current.lastError != null) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = current.lastError,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(14.dp),
          )
        }
      }

      AnimatedVisibility(visible = checkStatusMsg != null) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = checkStatusMsg.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(14.dp),
          )
        }
      }

      // ── Chart + M3E Connected Time Range Toggle Group ─────────────────────
      Card(
        shape = MaterialTheme.shapes.largeIncreased,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          PriceHistoryChart(
            points = filteredHistory,
            targetPrice = current.targetPrice,
            currencySymbol = current.currencySymbol,
            onPointScrubbed = { pt -> scrubbedPoint = pt },
          )

          ExpressiveConnectedToggleRow(
            options = HistoryRange.entries,
            selected = selectedRange,
            labelOf = { it.label },
            onSelect = { selectedRange = it },
          )
        }
      }

      // ── Primary Actions (M3E Shape-Morphing Buttons) ──────────────────────
      val btnHeight = ButtonDefaults.MediumContainerHeight
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = {
            checkingNow = true
            checkStatusMsg = null
            scope.launch {
              when (val res = app.priceFetcher.fetchProductPrice(current)) {
                is ExtractionOutcome.Success -> {
                  val alerts = PriceParser.evaluateAlerts(current, res.price, res.inStock)
                  val updated = repo.recordPriceCheck(
                    product = current,
                    newPrice = res.price,
                    inStock = res.inStock,
                    source = res.source,
                    healedSelector = res.healedSelector,
                    imageUrlHint = res.imageUrlHint,
                  )
                  val settings = repo.settings.value
                  for (a in alerts) {
                    val desktopSent = app.alertNotifier.dispatchAlert(updated, a, settings)
                    repo.addAlertEvent(
                      AlertEvent(
                        productId = updated.id,
                        productTitle = updated.title,
                        type = a.type,
                        oldPrice = a.oldPrice,
                        newPrice = a.newPrice,
                        currencySymbol = updated.currencySymbol,
                        message = a.message,
                        desktopSent = desktopSent,
                      )
                    )
                  }
                  checkStatusMsg = "Verified: ${PriceParser.formatPrice(res.price, res.currencySymbol)}"
                }
                is ExtractionOutcome.Blocked -> {
                  repo.recordCheckFailure(current, TrackingStatus.BLOCKED, res.reason, escalateImmediately = true)
                  checkStatusMsg = res.reason
                }
                is ExtractionOutcome.NetworkUnavailable -> {
                  checkStatusMsg = "Offline. Will retry automatically when back online."
                }
                is ExtractionOutcome.NeedsWebView -> {
                  repo.recordCheckFailure(current, TrackingStatus.NEEDS_SELECTOR, res.reason, escalateImmediately = true)
                  checkStatusMsg = res.reason
                }
                is ExtractionOutcome.Failed -> {
                  repo.recordCheckFailure(current, TrackingStatus.NEEDS_SELECTOR, res.reason, escalateImmediately = true)
                  checkStatusMsg = res.reason
                }
              }
              checkingNow = false
            }
          },
          enabled = !checkingNow,
          shapes = ButtonDefaults.shapesFor(btnHeight),
          contentPadding = ButtonDefaults.contentPaddingFor(btnHeight, hasStartIcon = true),
          modifier = Modifier
            .weight(1.25f)
            .heightIn(min = btnHeight),
        ) {
          if (checkingNow) {
            LoadingIndicator(
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(ButtonDefaults.iconSizeFor(btnHeight)),
            )
          } else {
            Icon(
              Icons.Rounded.Refresh,
              contentDescription = null,
              modifier = Modifier.size(ButtonDefaults.iconSizeFor(btnHeight)),
            )
          }
          Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(btnHeight)))
          Text(if (checkingNow) "Checking…" else "Check Now", fontWeight = FontWeight.Bold)
        }

        FilledTonalButton(
          onClick = { onRePickSelector(current.id, current.url) },
          shapes = ButtonDefaults.shapesFor(btnHeight),
          contentPadding = ButtonDefaults.contentPaddingFor(btnHeight, hasStartIcon = true),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = btnHeight),
        ) {
          Icon(
            Icons.Rounded.TouchApp,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(btnHeight)),
          )
          Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(btnHeight)))
          Text("Re-pick", fontWeight = FontWeight.Bold)
        }
      }

      // ── 2×2 Colorful Key Metrics ──────────────────────────────────────────
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          DetailMetricTile(
            label = "Lowest",
            value = PriceParser.formatPrice(current.lowestPrice, current.currencySymbol),
            containerColor = PriceColor.dropContainer,
            contentColor = PriceColor.onDropContainer,
            modifier = Modifier.weight(1f),
          )
          DetailMetricTile(
            label = "Highest",
            value = PriceParser.formatPrice(current.highestPrice, current.currencySymbol),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          DetailMetricTile(
            label = "Average",
            value = PriceParser.formatPrice(avgPrice, current.currencySymbol),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          DetailMetricTile(
            label = "Starting",
            value = PriceParser.formatPrice(current.initialPrice, current.currencySymbol),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // ── Alerts & Check Frequency ──────────────────────────────────────────
      Card(
        shape = MaterialTheme.shapes.largeIncreased,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Text(
            text = "Alerts & Frequency",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = targetInput,
              onValueChange = { targetInput = it },
              label = { Text("Target Price (${current.currencySymbol})") },
              singleLine = true,
              shape = MaterialTheme.shapes.large,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
            val saveHeight = ButtonDefaults.MediumContainerHeight
            FilledTonalButton(
              onClick = {
                val parsedTarget = targetInput.toDoubleOrNull()?.takeIf { it > 0.0 }
                scope.launch { repo.updateProduct(current.copy(targetPrice = parsedTarget)) }
              },
              shapes = ButtonDefaults.shapesFor(saveHeight),
              modifier = Modifier.heightIn(min = saveHeight),
            ) {
              Text("Save", fontWeight = FontWeight.Bold)
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              "Check Interval",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExpressiveIntervalSelector(
              selectedMinutes = current.checkIntervalMinutes,
              onSelectMinutes = { mins ->
                scope.launch { repo.updateProduct(current.copy(checkIntervalMinutes = mins)) }
              },
            )
          }

          Column {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable { rulesExpanded = !rulesExpanded }
                .padding(vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  "Notification Rules",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  "$activeRuleCount of 4 triggers enabled",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Icon(
                imageVector = if (rulesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            AnimatedVisibility(
              visible = rulesExpanded,
              enter = expandVertically(spatialSpec) + fadeIn(fadeSpec),
              exit = shrinkVertically(spatialSpec) + fadeOut(fadeSpec),
            ) {
              Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                RuleSwitch("Price Drops", current.notifyOnDrop) { v ->
                  scope.launch { repo.updateProduct(current.copy(notifyOnDrop = v)) }
                }
                RuleSwitch("Target Price Reached", current.notifyOnTarget) { v ->
                  scope.launch { repo.updateProduct(current.copy(notifyOnTarget = v)) }
                }
                RuleSwitch("Back in Stock", current.notifyOnStock) { v ->
                  scope.launch { repo.updateProduct(current.copy(notifyOnStock = v)) }
                }
                RuleSwitch("Price Increases", current.notifyOnIncrease) { v ->
                  scope.launch { repo.updateProduct(current.copy(notifyOnIncrease = v)) }
                }
              }
            }
          }
        }
      }

      // ── Recent Check History ──────────────────────────────────────────────
      if (history.isNotEmpty()) {
        Card(
          shape = MaterialTheme.shapes.largeIncreased,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "Recent Checks (${history.size})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            history.takeLast(6).reversed().forEach { pt ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = PriceParser.formatPrice(pt.price, current.currencySymbol),
                  style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = dateFormat.format(Date(pt.checkedAt)),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Remove Tracker?") },
      text = { Text("Stop tracking \"${current.title}\" and delete its price history?") },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteDialog = false
            scope.launch {
              repo.deleteProduct(current.id)
              onBack()
            }
          }
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun DetailMetricTile(
  label: String,
  value: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    color = containerColor,
    contentColor = contentColor,
  ) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor.copy(alpha = 0.78f),
      )
      Spacer(Modifier.height(3.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.ExtraBold,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun RuleSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
