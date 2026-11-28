package com.pricedrop.app.ui.watchlist

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults.floatingToolbarVerticalNestedScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pricedrop.app.PriceDropApp
import com.pricedrop.app.data.model.TrackedProduct
import com.pricedrop.app.data.model.TrackingStatus
import com.pricedrop.app.domain.PriceParser
import com.pricedrop.app.domain.SupportedStore
import com.pricedrop.app.ui.components.ExpressiveConnectedToggleRow
import com.pricedrop.app.ui.components.MiniSparkline
import com.pricedrop.app.ui.components.PriceDeltaBadge
import com.pricedrop.app.ui.components.StoreBrandBadge
import com.pricedrop.app.ui.components.expressivePressBounce
import com.pricedrop.app.ui.components.formatRelativeTime
import com.pricedrop.app.ui.theme.PriceColor
import com.pricedrop.app.worker.ConnectivityHelper
import com.pricedrop.app.worker.WorkScheduler

private enum class WatchlistFilter(val label: String) {
  ALL("All"),
  DROPS("Drops"),
  TARGET("Target"),
  ATTENTION("Issues"),
}

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalFoundationApi::class,
)
@Composable
fun WatchlistScreen(
  toolbarExpanded: Boolean,
  onToolbarExpandedChange: (Boolean) -> Unit,
  onAddProduct: () -> Unit,
  onProductClick: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val app = context.applicationContext as PriceDropApp
  val products by app.repository.products.collectAsStateWithLifecycle()
  val sparklines by app.repository.sparklines.collectAsStateWithLifecycle()
  val isCheckingAll by app.repository.isCheckingAll.collectAsStateWithLifecycle()
  val settings by app.repository.settings.collectAsStateWithLifecycle()

  var hasNotifPerm by remember { mutableStateOf(app.alertNotifier.hasNotificationPermission()) }
  val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted -> hasNotifPerm = granted }

  var batteryOptimized by remember { mutableStateOf(!ConnectivityHelper.isIgnoringBatteryOptimizations(context)) }
  var batteryTipDismissed by remember { mutableStateOf(false) }
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        batteryOptimized = !ConnectivityHelper.isIgnoringBatteryOptimizations(context)
        hasNotifPerm = app.alertNotifier.hasNotificationPermission()
      }
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }

  var searchVisible by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var selectedFilter by remember { mutableStateOf(WatchlistFilter.ALL) }

  val attentionCount = remember(products) {
    products.count {
      it.status == TrackingStatus.BLOCKED || it.status == TrackingStatus.NEEDS_SELECTOR || !it.inStock
    }
  }
  val filterOptions = remember(attentionCount, selectedFilter) {
    buildList {
      add(WatchlistFilter.ALL)
      add(WatchlistFilter.DROPS)
      add(WatchlistFilter.TARGET)
      if (attentionCount > 0 || selectedFilter == WatchlistFilter.ATTENTION) {
        add(WatchlistFilter.ATTENTION)
      }
    }
  }

  val filtered = remember(products, searchQuery, selectedFilter) {
    products.filter { item ->
      val matchesQuery = searchQuery.isBlank() ||
        item.title.contains(searchQuery, ignoreCase = true) ||
        item.storeHost.contains(searchQuery, ignoreCase = true) ||
        (SupportedStore.fromUrl(item.url)?.displayName?.contains(searchQuery, ignoreCase = true) == true)
      val matchesFilter = when (selectedFilter) {
        WatchlistFilter.ALL       -> true
        WatchlistFilter.DROPS     -> item.currentPrice < item.initialPrice
        WatchlistFilter.TARGET    -> item.targetPrice != null && item.currentPrice <= item.targetPrice
        WatchlistFilter.ATTENTION -> item.status == TrackingStatus.BLOCKED ||
          item.status == TrackingStatus.NEEDS_SELECTOR || !item.inStock
      }
      matchesQuery && matchesFilter
    }
  }

  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  val syncSpinTransition = rememberInfiniteTransition(label = "syncSpin")
  val syncRotation by syncSpinTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(900, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "syncAngle",
  )

  Scaffold(
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      Column {
        MediumFlexibleTopAppBar(
          scrollBehavior = scrollBehavior,
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
          title = {
            Text(
              text = "PriceDrop",
              fontWeight = FontWeight.ExtraBold,
            )
          },
          subtitle = {
            AnimatedContent(
              targetState = when {
                isCheckingAll -> "Syncing live prices…"
                products.isEmpty() -> "Track deals automatically"
                settings.lastSweepStatus.isNotBlank() -> "${products.size} tracked · ${settings.lastSweepStatus}"
                else -> "${products.size} ${if (products.size == 1) "item" else "items"} tracked"
              },
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              label = "headerStatus",
            ) { subtitleText ->
              Text(
                text = subtitleText,
                color = if (isCheckingAll) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
          actions = {
            if (products.isNotEmpty()) {
              IconButton(
                onClick = {
                  if (searchVisible && searchQuery.isNotBlank()) {
                    searchQuery = ""
                  } else {
                    searchVisible = !searchVisible
                  }
                }
              ) {
                Icon(
                  imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                  contentDescription = "Search watchlist",
                )
              }

              IconButton(
                onClick = { WorkScheduler.triggerImmediateCheck(context) },
                enabled = !isCheckingAll,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = "Refresh prices",
                  tint = if (isCheckingAll) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.graphicsLayer {
                    rotationZ = if (isCheckingAll) syncRotation else 0f
                  },
                )
              }
            }
          },
        )

        AnimatedVisibility(visible = isCheckingAll) {
          LinearWavyProgressIndicator(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 2.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primaryContainer,
          )
        }
      }
    },
  ) { innerPadding ->
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .floatingToolbarVerticalNestedScroll(
          expanded = toolbarExpanded,
          onExpand = { onToolbarExpandedChange(true) },
          onCollapse = { onToolbarExpandedChange(false) },
        ),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = innerPadding.calculateTopPadding() + 8.dp,
        bottom = innerPadding.calculateBottomPadding() + 112.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (products.isNotEmpty()) {
        item(key = "search_bar") {
          AnimatedVisibility(
            visible = searchVisible || searchQuery.isNotBlank(),
            enter = expandVertically(spatialSpec) + fadeIn(fadeSpec),
            exit = shrinkVertically(spatialSpec) + fadeOut(fadeSpec),
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
              },
              trailingIcon = {
                if (searchQuery.isNotBlank()) {
                  IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                  }
                }
              },
              placeholder = { Text("Search products or stores…") },
              singleLine = true,
              shape = CircleShape,
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
              ),
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        item(key = "notif_banner") {
          ExpressiveBannerCard(
            icon = Icons.Rounded.NotificationsActive,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            message = "Allow notifications so instant price drop alerts reach you.",
            actionLabel = "Allow",
            onAction = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
          )
        }
      }

      if (products.isNotEmpty() && batteryOptimized && !batteryTipDismissed) {
        item(key = "battery_banner") {
          ExpressiveBannerCard(
            icon = Icons.Rounded.BatteryAlert,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            message = "Battery optimization may delay scheduled checks.",
            actionLabel = "Fix",
            onAction = { ConnectivityHelper.openBatteryOptimizationSettings(context) },
            onDismiss = { batteryTipDismissed = true },
          )
        }
      }

      if (products.isNotEmpty()) {
        item(key = "overview") {
          ExpressiveSummaryTrio(products = products)
        }

        if (products.size > 1) {
          item(key = "filters") {
            ExpressiveConnectedToggleRow(
              options = filterOptions,
              selected = selectedFilter,
              labelOf = { filter ->
                if (filter == WatchlistFilter.ATTENTION && attentionCount > 0) {
                  "${filter.label} ($attentionCount)"
                } else {
                  filter.label
                }
              },
              onSelect = { selectedFilter = it },
            )
          }
        }
      }

      if (products.isEmpty()) {
        item(key = "empty") {
          EmptyWatchlistState(onAddProduct = onAddProduct)
        }
      } else if (filtered.isEmpty()) {
        item(key = "no_matches") {
          Card(
            shape = MaterialTheme.shapes.largeIncreased,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "No matching trackers",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Clear your search or switch filter back to All.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        items(filtered, key = { it.id }) { product ->
          ExpressiveProductCard(
            product = product,
            sparkline = sparklines[product.id].orEmpty(),
            onClick = { onProductClick(product.id) },
            modifier = Modifier.animateItem(),
          )
        }
      }
    }
  }
}

@Composable
private fun ExpressiveSummaryTrio(
  products: List<TrackedProduct>,
  modifier: Modifier = Modifier,
) {
  val dropsCount = products.count { it.currentPrice < it.initialPrice }
  val targetHitCount = products.count { it.targetPrice != null && it.currentPrice <= it.targetPrice }
  val totalSavings = products.sumOf { it.savingsFromInitial }
  val currency = products.firstOrNull()?.currencySymbol ?: "₹"

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    BentoStatTile(
      label = "Total Saved",
      value = PriceParser.formatPrice(totalSavings, currency),
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.weight(1.35f),
    )
    BentoStatTile(
      label = "Drops",
      value = dropsCount.toString(),
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      modifier = Modifier.weight(0.85f),
    )
    BentoStatTile(
      label = "Targets",
      value = targetHitCount.toString(),
      containerColor = MaterialTheme.colorScheme.tertiaryContainer,
      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      modifier = Modifier.weight(0.9f),
    )
  }
}

@Composable
private fun BentoStatTile(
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
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor.copy(alpha = 0.8f),
        maxLines = 1,
      )
      AnimatedContent(
        targetState = value,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "bentoValue",
      ) { animatedValue ->
        Text(
          text = animatedValue,
          style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.ExtraBold,
          color = contentColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveProductCard(
  product: TrackedProduct,
  sparkline: List<Double>,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val changePct = product.changePercentFromInitial
  val isDrop = changePct < -0.1
  val targetHit = product.targetPrice != null && product.currentPrice <= product.targetPrice
  val hasIssue = product.status == TrackingStatus.BLOCKED || product.status == TrackingStatus.NEEDS_SELECTOR

  val cardColor = when {
    targetHit -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    else      -> MaterialTheme.colorScheme.surfaceContainerLow
  }

  Card(
    onClick = onClick,
    interactionSource = interactionSource,
    shape = MaterialTheme.shapes.largeIncreased,
    colors = CardDefaults.cardColors(containerColor = cardColor),
    modifier = modifier
      .fillMaxWidth()
      .expressivePressBounce(interactionSource, targetScale = 0.975f),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.size(62.dp),
      ) {
        if (!product.imageUrl.isNullOrBlank()) {
          AsyncImage(
            model = product.imageUrl,
            contentDescription = product.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.Rounded.ShoppingBag,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
              modifier = Modifier.size(24.dp),
            )
          }
        }
      }

      Spacer(Modifier.width(14.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StoreBrandBadge(storeHost = product.storeHost, url = product.url)
          if (targetHit) {
            Surface(
              color = MaterialTheme.colorScheme.tertiary,
              contentColor = MaterialTheme.colorScheme.onTertiary,
              shape = MaterialShapes.SoftBurst.toShape(),
              modifier = Modifier.size(20.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Rounded.Star,
                  contentDescription = "Target reached",
                  modifier = Modifier.size(12.dp),
                )
              }
            }
          } else if (hasIssue) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = "Needs attention",
              tint = PriceColor.rise,
              modifier = Modifier.size(16.dp),
            )
          }
          Text(
            text = formatRelativeTime(product.lastCheckedAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }

        Text(
          text = product.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = PriceParser.formatPrice(product.currentPrice, product.currencySymbol),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = when {
                  targetHit || isDrop -> PriceColor.drop
                  else                -> MaterialTheme.colorScheme.onSurface
                },
              )
              if (isDrop) {
                Text(
                  text = PriceParser.formatPrice(product.initialPrice, product.currencySymbol),
                  style = MaterialTheme.typography.labelSmall.copy(
                    textDecoration = TextDecoration.LineThrough,
                    fontFeatureSettings = "tnum",
                  ),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              PriceDeltaBadge(changePercent = changePct)
            }

            if (!product.inStock) {
              Text(
                text = "Out of stock",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
              )
            } else if (product.targetPrice != null && !targetHit) {
              Text(
                text = "Goal ${PriceParser.formatPrice(product.targetPrice, product.currencySymbol)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          MiniSparkline(
            prices = sparkline,
            isDrop = isDrop,
            modifier = Modifier.size(width = 56.dp, height = 26.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveBannerCard(
  icon: ImageVector,
  containerColor: Color,
  contentColor: Color,
  message: String,
  actionLabel: String,
  onAction: () -> Unit,
  onDismiss: (() -> Unit)? = null,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(
      containerColor = containerColor,
      contentColor = contentColor,
    ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(10.dp))
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.weight(1f),
      )
      Spacer(Modifier.width(8.dp))
      Button(
        onClick = onAction,
        shapes = ButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.ExtraSmallContainerHeight),
        modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight),
      ) {
        Text(actionLabel, fontWeight = FontWeight.Bold)
      }
      if (onDismiss != null) {
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
          Icon(
            Icons.Rounded.Close,
            contentDescription = "Dismiss",
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyWatchlistState(
  onAddProduct: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.extraLarge,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 24.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Surface(
        shape = MaterialShapes.Cookie9Sided.toShape(),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(80.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            Icons.AutoMirrored.Filled.TrendingDown,
            contentDescription = null,
            modifier = Modifier.size(36.dp),
          )
        }
      }

      Text(
        text = "Track Any Price Drop",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
      )

      Text(
        text = "Paste or share any product link to monitor prices automatically and get notified when they drop.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      val btnHeight = ButtonDefaults.MediumContainerHeight
      Button(
        onClick = onAddProduct,
        shapes = ButtonDefaults.shapesFor(btnHeight),
        contentPadding = ButtonDefaults.contentPaddingFor(btnHeight, hasStartIcon = true),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = btnHeight),
      ) {
        Icon(
          Icons.Rounded.Add,
          contentDescription = null,
          modifier = Modifier.size(ButtonDefaults.iconSizeFor(btnHeight)),
        )
        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(btnHeight)))
        Text(
          text = "Track First Product",
          style = ButtonDefaults.textStyleFor(btnHeight),
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}
