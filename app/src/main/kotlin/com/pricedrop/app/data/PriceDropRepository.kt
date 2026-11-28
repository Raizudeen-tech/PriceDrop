package com.pricedrop.app.data

import android.content.Context
import android.content.SharedPreferences
import com.pricedrop.app.data.local.PriceDropDatabase
import com.pricedrop.app.data.model.AlertEvent
import com.pricedrop.app.data.model.AppColorPalette
import com.pricedrop.app.data.model.AppThemeMode
import com.pricedrop.app.data.model.NotificationSettings
import com.pricedrop.app.data.model.PricePoint
import com.pricedrop.app.data.model.PriceSource
import com.pricedrop.app.data.model.TrackedProduct
import com.pricedrop.app.data.model.TrackingStatus
import com.pricedrop.app.worker.WorkScheduler
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PriceDropRepository(context: Context) {
  private val appContext = context.applicationContext
  private val db = PriceDropDatabase(appContext)
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences("pricedrop_settings", Context.MODE_PRIVATE)

  private val _products = MutableStateFlow<List<TrackedProduct>>(emptyList())
  val products: StateFlow<List<TrackedProduct>> = _products.asStateFlow()

  private val _sparklines = MutableStateFlow<Map<Long, List<Double>>>(emptyMap())
  val sparklines: StateFlow<Map<Long, List<Double>>> = _sparklines.asStateFlow()

  private val _alerts = MutableStateFlow<List<AlertEvent>>(emptyList())
  val alerts: StateFlow<List<AlertEvent>> = _alerts.asStateFlow()

  private val _settings = MutableStateFlow(loadSettings())
  val settings: StateFlow<NotificationSettings> = _settings.asStateFlow()

  private val _isCheckingAll = MutableStateFlow(false)
  val isCheckingAll: StateFlow<Boolean> = _isCheckingAll.asStateFlow()

  fun setCheckingAll(checking: Boolean) {
    _isCheckingAll.value = checking
  }

  init {
    refreshCache()
  }

  fun refreshCache() {
    _products.value = db.getAllProducts()
    _sparklines.value = db.getRecentSparklines()
    _alerts.value = db.getAlertEvents()
  }

  fun observeProduct(productId: Long): Flow<TrackedProduct?> =
    products.map { list -> list.firstOrNull { it.id == productId } }

  suspend fun getProduct(productId: Long): TrackedProduct? = withContext(Dispatchers.IO) {
    db.getProductById(productId)
  }

  suspend fun getAllProductsSync(): List<TrackedProduct> = withContext(Dispatchers.IO) {
    db.getAllProducts()
  }

  suspend fun getHistory(productId: Long): List<PricePoint> = withContext(Dispatchers.IO) {
    db.getPriceHistory(productId)
  }

  suspend fun addTrackedProduct(
    product: TrackedProduct,
    initialSource: PriceSource = PriceSource.WEBVIEW,
  ): Long = withContext(Dispatchers.IO) {
    val now = System.currentTimeMillis()
    val id = db.insertProduct(product.copy(createdAt = now, lastCheckedAt = now))
    db.insertPricePoint(
      PricePoint(
        productId = id,
        price = product.currentPrice,
        inStock = product.inStock,
        source = initialSource,
        checkedAt = now,
      )
    )
    refreshCache()
    val s = _settings.value
    WorkScheduler.syncPeriodicSchedule(appContext, s.defaultIntervalMinutes, _products.value, s.wifiOnly)
    id
  }

  suspend fun updateProduct(product: TrackedProduct) = withContext(Dispatchers.IO) {
    db.updateProduct(product)
    refreshCache()
    val s = _settings.value
    WorkScheduler.syncPeriodicSchedule(appContext, s.defaultIntervalMinutes, _products.value, s.wifiOnly)
  }

  suspend fun recordPriceCheck(
    product: TrackedProduct,
    newPrice: Double,
    inStock: Boolean,
    source: PriceSource,
    healedSelector: String? = null,
    imageUrlHint: String? = null,
  ): TrackedProduct = withContext(Dispatchers.IO) {
    val now = System.currentTimeMillis()
    val updated = product.copy(
      currentPrice = newPrice,
      lowestPrice = minOf(product.lowestPrice, newPrice),
      highestPrice = maxOf(product.highestPrice, newPrice),
      inStock = inStock,
      primarySelector = healedSelector ?: product.primarySelector,
      imageUrl = product.imageUrl ?: imageUrlHint,
      lastCheckedAt = now,
      lastError = null,
      consecutiveFailures = 0,
      status = TrackingStatus.ACTIVE,
    )
    db.updateProduct(updated)
    db.insertPricePoint(
      PricePoint(
        productId = product.id,
        price = newPrice,
        inStock = inStock,
        source = source,
        checkedAt = now,
      )
    )
    refreshCache()
    updated
  }

  suspend fun recordCheckFailure(
    product: TrackedProduct,
    status: TrackingStatus,
    error: String,
    escalateImmediately: Boolean = false,
  ) = withContext(Dispatchers.IO) {
    val failures = product.consecutiveFailures + 1
    val nextStatus = if (escalateImmediately || status == TrackingStatus.BLOCKED || failures >= 2) {
      status
    } else {
      product.status
    }
    val nextError = if (nextStatus == TrackingStatus.ACTIVE) null else error
    db.updateProduct(
      product.copy(
        lastCheckedAt = System.currentTimeMillis(),
        lastError = nextError,
        consecutiveFailures = failures,
        status = nextStatus,
      )
    )
    refreshCache()
  }

  suspend fun deleteProduct(productId: Long) = withContext(Dispatchers.IO) {
    db.deleteProduct(productId)
    refreshCache()
    val s = _settings.value
    WorkScheduler.syncPeriodicSchedule(appContext, s.defaultIntervalMinutes, _products.value, s.wifiOnly)
  }

  suspend fun addAlertEvent(event: AlertEvent) = withContext(Dispatchers.IO) {
    db.insertAlertEvent(event)
    refreshCache()
  }

  suspend fun clearAlerts() = withContext(Dispatchers.IO) {
    db.clearAlerts()
    refreshCache()
  }

  fun updateSettings(transform: (NotificationSettings) -> NotificationSettings) {
    val updated = transform(_settings.value)
    prefs.edit()
      .putBoolean("notifications_enabled", updated.notificationsEnabled)
      .putBoolean("desktop_push_enabled", updated.desktopPushEnabled)
      .putString("ntfy_server_url", updated.ntfyServerUrl)
      .putString("ntfy_topic", updated.ntfyTopic)
      .putString("custom_webhook_url", updated.customWebhookUrl)
      .putInt("default_interval_minutes", updated.defaultIntervalMinutes)
      .putBoolean("wifi_only", updated.wifiOnly)
      .putLong("last_background_run_at", updated.lastBackgroundRunAt)
      .putString("last_sweep_status", updated.lastSweepStatus)
      .putString("theme_mode", updated.themeMode.name)
      .putString("color_palette", updated.colorPalette.name)
      .apply()
    _settings.value = updated
  }

  private fun loadSettings(): NotificationSettings {
    var topic = prefs.getString("ntfy_topic", "") ?: ""
    if (topic.isBlank()) {
      topic = "pricedrop-" + UUID.randomUUID().toString().take(8)
      prefs.edit().putString("ntfy_topic", topic).apply()
    }
    val themeMode = runCatching {
      AppThemeMode.valueOf(prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name)
    }.getOrDefault(AppThemeMode.SYSTEM)
    val palette = runCatching {
      AppColorPalette.valueOf(prefs.getString("color_palette", AppColorPalette.OCEAN_BLUE.name) ?: AppColorPalette.OCEAN_BLUE.name)
    }.getOrDefault(AppColorPalette.OCEAN_BLUE)
    return NotificationSettings(
      notificationsEnabled = prefs.getBoolean("notifications_enabled", true),
      desktopPushEnabled = prefs.getBoolean("desktop_push_enabled", false),
      ntfyServerUrl = prefs.getString("ntfy_server_url", "https://ntfy.sh") ?: "https://ntfy.sh",
      ntfyTopic = topic,
      customWebhookUrl = prefs.getString("custom_webhook_url", "") ?: "",
      defaultIntervalMinutes = prefs.getInt("default_interval_minutes", 60),
      wifiOnly = prefs.getBoolean("wifi_only", false),
      lastBackgroundRunAt = prefs.getLong("last_background_run_at", 0L),
      lastSweepStatus = prefs.getString("last_sweep_status", "") ?: "",
      themeMode = themeMode,
      colorPalette = palette,
    )
  }
}
