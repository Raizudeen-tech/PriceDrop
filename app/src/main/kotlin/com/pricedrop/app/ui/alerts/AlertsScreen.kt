package com.pricedrop.app.ui.alerts

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults.floatingToolbarVerticalNestedScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pricedrop.app.PriceDropApp
import com.pricedrop.app.data.model.AlertType
import com.pricedrop.app.domain.PriceParser
import com.pricedrop.app.ui.components.expressivePressBounce
import com.pricedrop.app.ui.components.formatRelativeTime
import com.pricedrop.app.ui.theme.PriceColor
import kotlinx.coroutines.launch

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalFoundationApi::class,
)
@Composable
fun AlertsScreen(
  toolbarExpanded: Boolean,
  onToolbarExpandedChange: (Boolean) -> Unit,
  onProductClick: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val app = context.applicationContext as PriceDropApp
  val alerts by app.repository.alerts.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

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
        title = { Text("Price Alerts", fontWeight = FontWeight.ExtraBold) },
        subtitle = {
          Text(
            text = if (alerts.isEmpty()) "All quiet" else "${alerts.size} recent triggers",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        actions = {
          if (alerts.isNotEmpty()) {
            IconButton(onClick = { scope.launch { app.repository.clearAlerts() } }) {
              Icon(
                Icons.Rounded.DeleteSweep,
                contentDescription = "Clear alert history",
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    if (alerts.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(bottom = 84.dp)
          .padding(32.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Surface(
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(76.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                Icons.Rounded.NotificationsNone,
                contentDescription = null,
                modifier = Modifier.size(34.dp),
              )
            }
          }
          Text(
            text = "No Alerts Yet",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "When a tracked product drops in price, reaches your goal, or comes back in stock, it will appear here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    } else {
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(alerts, key = { it.id }) { event ->
          val interactionSource = remember { MutableInteractionSource() }
          val containerColor = when (event.type) {
            AlertType.TARGET_HIT                             -> PriceColor.targetContainer
            AlertType.PRICE_DROP, AlertType.BACK_IN_STOCK    -> PriceColor.dropContainer
            AlertType.PRICE_INCREASE, AlertType.OUT_OF_STOCK -> PriceColor.riseContainer
          }
          val onContainerColor = when (event.type) {
            AlertType.TARGET_HIT                             -> PriceColor.onTargetContainer
            AlertType.PRICE_DROP, AlertType.BACK_IN_STOCK    -> PriceColor.onDropContainer
            AlertType.PRICE_INCREASE, AlertType.OUT_OF_STOCK -> PriceColor.onRiseContainer
          }
          val badgeShape = when (event.type) {
            AlertType.TARGET_HIT -> MaterialShapes.SoftBurst.toShape()
            AlertType.PRICE_DROP -> MaterialShapes.Cookie9Sided.toShape()
            else                 -> CircleShape
          }
          val icon = when (event.type) {
            AlertType.PRICE_DROP     -> Icons.AutoMirrored.Filled.TrendingDown
            AlertType.TARGET_HIT     -> Icons.Rounded.Star
            AlertType.BACK_IN_STOCK,
            AlertType.OUT_OF_STOCK   -> Icons.Rounded.Inventory2
            AlertType.PRICE_INCREASE -> Icons.AutoMirrored.Filled.TrendingUp
          }
          val typeLabel = when (event.type) {
            AlertType.PRICE_DROP     -> "Price Drop"
            AlertType.TARGET_HIT     -> "Target Hit"
            AlertType.BACK_IN_STOCK  -> "Back in Stock"
            AlertType.OUT_OF_STOCK   -> "Out of Stock"
            AlertType.PRICE_INCREASE -> "Price Increase"
          }

          Card(
            onClick = { onProductClick(event.productId) },
            interactionSource = interactionSource,
            shape = MaterialTheme.shapes.largeIncreased,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier
              .fillMaxWidth()
              .animateItem()
              .expressivePressBounce(interactionSource, targetScale = 0.975f),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Surface(
                shape = badgeShape,
                color = containerColor,
                contentColor = onContainerColor,
                modifier = Modifier.size(44.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                }
              }

              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Surface(color = containerColor, contentColor = onContainerColor, shape = CircleShape) {
                    Text(
                      text = typeLabel,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                  }
                  Text(
                    text = formatRelativeTime(event.triggeredAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                Text(
                  text = event.productTitle,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = PriceParser.formatPrice(event.oldPrice, event.currencySymbol),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text("→", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Text(
                    text = PriceParser.formatPrice(event.newPrice, event.currencySymbol),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    color = onContainerColor,
                  )
                  if (event.desktopSent) {
                    Text(
                      text = "· Desktop push",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
