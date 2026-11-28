package com.pricedrop.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.pricedrop.app.ui.alerts.AlertsScreen
import com.pricedrop.app.ui.components.DockTab
import com.pricedrop.app.ui.components.ExpressiveFloatingDock
import com.pricedrop.app.ui.detail.ProductDetailScreen
import com.pricedrop.app.ui.picker.PricePickerScreen
import com.pricedrop.app.ui.settings.SettingsScreen
import com.pricedrop.app.ui.watchlist.WatchlistScreen

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainNavigation(
  incomingSharedUrl: String?,
  incomingProductId: Long?,
  onConsumeIncoming: () -> Unit,
) {
  val context = LocalContext.current
  val app = context.applicationContext as PriceDropApp
  val alerts by app.repository.alerts.collectAsStateWithLifecycle()
  val products by app.repository.products.collectAsStateWithLifecycle()
  val backStack = rememberNavBackStack(WatchlistKey)

  var selectedTab by rememberSaveable { mutableStateOf(DockTab.WATCHLIST) }
  var toolbarExpanded by rememberSaveable { mutableStateOf(true) }

  LaunchedEffect(incomingSharedUrl, incomingProductId) {
    if (!incomingSharedUrl.isNullOrBlank()) {
      backStack.add(PickerKey(initialUrl = incomingSharedUrl))
      onConsumeIncoming()
    } else if (incomingProductId != null && incomingProductId > 0L) {
      backStack.add(ProductDetailKey(productId = incomingProductId))
      onConsumeIncoming()
    }
  }

  LaunchedEffect(selectedTab, products.isEmpty()) {
    toolbarExpanded = true
  }

  val isOnHomeShell = backStack.lastOrNull() is WatchlistKey

  BackHandler(enabled = isOnHomeShell && selectedTab != DockTab.WATCHLIST) {
    selectedTab = DockTab.WATCHLIST
  }

  Box(modifier = Modifier.fillMaxSize()) {
    // Declare FloatingDock before content for TalkBack priority; use unclipped vertical slide + fade
    // so elevation shadows around rounded surfaces are never sliced into rectangular boxes.
    val dockMotionSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
    val dockFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val screenSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val screenScaleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val screenEnterFade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val screenExitFade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    val pickerTransitionMetadata = NavDisplay.transitionSpec {
      (slideInVertically(animationSpec = screenSpatialSpec) { it / 5 } +
        scaleIn(initialScale = 0.96f, animationSpec = screenScaleSpec) +
        fadeIn(animationSpec = screenEnterFade)) togetherWith
        (scaleOut(targetScale = 0.97f, animationSpec = screenScaleSpec) +
          fadeOut(animationSpec = screenExitFade))
    } + NavDisplay.popTransitionSpec {
      (scaleIn(initialScale = 0.97f, animationSpec = screenScaleSpec) +
        fadeIn(animationSpec = screenEnterFade)) togetherWith
        (slideOutVertically(animationSpec = screenSpatialSpec) { it / 5 } +
          scaleOut(targetScale = 0.96f, animationSpec = screenScaleSpec) +
          fadeOut(animationSpec = screenExitFade))
    } + NavDisplay.predictivePopTransitionSpec { _ ->
      (scaleIn(initialScale = 0.97f, animationSpec = screenScaleSpec) +
        fadeIn(animationSpec = screenEnterFade)) togetherWith
        (slideOutVertically(animationSpec = screenSpatialSpec) { it / 5 } +
          scaleOut(targetScale = 0.96f, animationSpec = screenScaleSpec) +
          fadeOut(animationSpec = screenExitFade))
    }

    val detailTransitionMetadata = NavDisplay.transitionSpec {
      (slideInHorizontally(animationSpec = screenSpatialSpec) { it / 4 } +
        fadeIn(animationSpec = screenEnterFade)) togetherWith
        (slideOutHorizontally(animationSpec = screenSpatialSpec) { -it / 8 } +
          fadeOut(animationSpec = screenExitFade))
    } + NavDisplay.popTransitionSpec {
      (slideInHorizontally(animationSpec = screenSpatialSpec) { -it / 8 } +
        fadeIn(animationSpec = screenEnterFade)) togetherWith
        (slideOutHorizontally(animationSpec = screenSpatialSpec) { it / 4 } +
          fadeOut(animationSpec = screenExitFade))
    } + NavDisplay.predictivePopTransitionSpec { _ ->
      (slideInHorizontally(animationSpec = screenSpatialSpec) { -it / 8 } +
        fadeIn(animationSpec = screenEnterFade)) togetherWith
        (slideOutHorizontally(animationSpec = screenSpatialSpec) { it / 4 } +
          fadeOut(animationSpec = screenExitFade))
    }

    AnimatedVisibility(
      visible = isOnHomeShell,
      enter = slideInVertically(animationSpec = dockMotionSpec) { it } + fadeIn(animationSpec = dockFadeSpec),
      exit = slideOutVertically(animationSpec = dockMotionSpec) { it } + fadeOut(animationSpec = dockFadeSpec),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 4.dp)
        .zIndex(1f),
    ) {
      ExpressiveFloatingDock(
        expanded = toolbarExpanded,
        selectedTab = selectedTab,
        alertCount = alerts.size,
        onSelectTab = { tab ->
          selectedTab = tab
          toolbarExpanded = true
        },
        onTrackClick = { backStack.add(PickerKey()) },
      )
    }

    NavDisplay(
      backStack = backStack,
      onBack = { backStack.removeLastOrNull() },
      entryProvider = entryProvider {
        entry<WatchlistKey> {
          val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
          val enterFade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
          val exitFade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

          AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
              val forward = targetState.ordinal >= initialState.ordinal
              val slideIn = slideInHorizontally(animationSpec = spatialSpec) { w ->
                if (forward) w / 6 else -w / 6
              } + fadeIn(animationSpec = enterFade)
              val slideOut = slideOutHorizontally(animationSpec = spatialSpec) { w ->
                if (forward) -w / 8 else w / 8
              } + fadeOut(animationSpec = exitFade)
              slideIn togetherWith slideOut
            },
            label = "homeTabTransition",
          ) { tab ->
            when (tab) {
              DockTab.WATCHLIST -> {
                WatchlistScreen(
                  toolbarExpanded = toolbarExpanded,
                  onToolbarExpandedChange = { toolbarExpanded = it },
                  onAddProduct = { backStack.add(PickerKey()) },
                  onProductClick = { id -> backStack.add(ProductDetailKey(id)) },
                )
              }
              DockTab.ALERTS -> {
                AlertsScreen(
                  toolbarExpanded = toolbarExpanded,
                  onToolbarExpandedChange = { toolbarExpanded = it },
                  onProductClick = { id -> backStack.add(ProductDetailKey(id)) },
                )
              }
              DockTab.SETTINGS -> {
                SettingsScreen(
                  toolbarExpanded = toolbarExpanded,
                  onToolbarExpandedChange = { toolbarExpanded = it },
                )
              }
            }
          }
        }
        entry<PickerKey>(metadata = pickerTransitionMetadata) { key ->
          PricePickerScreen(
            initialUrl = key.initialUrl,
            rePickProductId = key.rePickProductId,
            forceManualWebView = key.forceManualWebView,
            onBack = { backStack.removeLastOrNull() },
            onSaved = { savedId ->
              backStack.removeLastOrNull()
              if (key.rePickProductId == null) {
                backStack.add(ProductDetailKey(savedId))
              }
            },
          )
        }
        entry<ProductDetailKey>(metadata = detailTransitionMetadata) { key ->
          ProductDetailScreen(
            productId = key.productId,
            onBack = { backStack.removeLastOrNull() },
            onRePickSelector = { pid, url ->
              backStack.add(
                PickerKey(
                  initialUrl = url,
                  rePickProductId = pid,
                  forceManualWebView = true,
                )
              )
            },
          )
        }
      },
    )
  }
}
