package com.pricedrop.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pricedrop.app.data.model.AppThemeMode
import com.pricedrop.app.domain.StoreUrlUtils
import com.pricedrop.app.notifications.AlertNotifier
import com.pricedrop.app.ui.theme.PriceDropTheme
import com.pricedrop.app.worker.WorkScheduler

class MainActivity : ComponentActivity() {
  private var sharedUrlState by mutableStateOf<String?>(null)
  private var targetProductIdState by mutableStateOf<Long?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    handleIntent(intent)

    enableEdgeToEdge()
    val app = application as PriceDropApp
    setContent {
      val settings by app.repository.settings.collectAsStateWithLifecycle()
      val isDark = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT  -> false
        AppThemeMode.DARK   -> true
      }
      val view = LocalView.current
      if (!view.isInEditMode) {
        SideEffect {
          val window = (view.context as? Activity)?.window ?: return@SideEffect
          val controller = WindowCompat.getInsetsController(window, view)
          controller.isAppearanceLightStatusBars = !isDark
          controller.isAppearanceLightNavigationBars = !isDark
        }
      }

      PriceDropTheme(
        themeMode = settings.themeMode,
        colorPalette = settings.colorPalette,
      ) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          MainNavigation(
            incomingSharedUrl = sharedUrlState,
            incomingProductId = targetProductIdState,
            onConsumeIncoming = {
              sharedUrlState = null
              targetProductIdState = null
            },
          )
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    val app = application as PriceDropApp
    val settings = app.repository.settings.value
    WorkScheduler.triggerForegroundCatchupIfDue(
      context = this,
      products = app.repository.products.value,
      wifiOnly = settings.wifiOnly,
    )
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(intent: Intent?) {
    if (intent == null) return
    when (intent.action) {
      Intent.ACTION_SEND -> {
        if (intent.type == "text/plain") {
          val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
          val url = StoreUrlUtils.extractFirstUrl(sharedText)
          if (url.isNotBlank()) {
            sharedUrlState = url
          }
        }
      }
      Intent.ACTION_VIEW -> {
        val dataUrl = intent.dataString.orEmpty()
        if (dataUrl.startsWith("http://", ignoreCase = true) ||
          dataUrl.startsWith("https://", ignoreCase = true)
        ) {
          sharedUrlState = dataUrl
        }
      }
    }
    val prodId = intent.getLongExtra(AlertNotifier.EXTRA_PRODUCT_ID, -1L)
    if (prodId > 0L) {
      targetProductIdState = prodId
    }
  }
}
