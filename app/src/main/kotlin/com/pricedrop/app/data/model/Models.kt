package com.pricedrop.app.data.model

import kotlinx.serialization.Serializable

enum class TrackingStatus {
  ACTIVE,
  PAUSED,
  BLOCKED,
  NEEDS_SELECTOR,
}

enum class PriceSource {
  FAST_HTML,
  JSON_LD,
  OPEN_GRAPH,
  WEBVIEW,
  MANUAL,
}

enum class AlertType {
  PRICE_DROP,
  TARGET_HIT,
  PRICE_INCREASE,
  BACK_IN_STOCK,
  OUT_OF_STOCK,
}

@Serializable
data class TrackedProduct(
  val id: Long = 0L,
  val title: String,
  val url: String,
  val storeHost: String,
  val imageUrl: String? = null,
  val currencySymbol: String = "$",
  val currentPrice: Double,
  val initialPrice: Double,
  val lowestPrice: Double,
  val highestPrice: Double,
  val targetPrice: Double? = null,
  val dropThresholdPercent: Double = 0.0,
  val notifyOnDrop: Boolean = true,
  val notifyOnIncrease: Boolean = false,
  val notifyOnTarget: Boolean = true,
  val notifyOnStock: Boolean = true,
  val inStock: Boolean = true,
  val primarySelector: String,
  val fallbackSelectors: List<String> = emptyList(),
  val anchorText: String = "",
  val checkIntervalMinutes: Int = 60,
  val lastCheckedAt: Long = System.currentTimeMillis(),
  val lastError: String? = null,
  val consecutiveFailures: Int = 0,
  val status: TrackingStatus = TrackingStatus.ACTIVE,
  val createdAt: Long = System.currentTimeMillis(),
) {
  val savingsFromInitial: Double
    get() = (initialPrice - currentPrice).coerceAtLeast(0.0)

  val changePercentFromInitial: Double
    get() = if (initialPrice > 0.0) ((currentPrice - initialPrice) / initialPrice) * 100.0 else 0.0
}

@Serializable
data class PricePoint(
  val id: Long = 0L,
  val productId: Long,
  val price: Double,
  val inStock: Boolean,
  val source: PriceSource,
  val checkedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class AlertEvent(
  val id: Long = 0L,
  val productId: Long,
  val productTitle: String,
  val type: AlertType,
  val oldPrice: Double,
  val newPrice: Double,
  val currencySymbol: String,
  val message: String,
  val triggeredAt: Long = System.currentTimeMillis(),
  val desktopSent: Boolean = false,
)

enum class AppThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
}

enum class AppColorPalette(val label: String) {
  OCEAN_BLUE("Ocean"),
  EMERALD_FRESH("Mint"),
  SUNSET_CORAL("Coral"),
  ROYAL_INDIGO("Indigo"),
  BERRY_PLUM("Berry"),
  DYNAMIC_WALLPAPER("System"),
}

@Serializable
data class NotificationSettings(
  val notificationsEnabled: Boolean = true,
  val desktopPushEnabled: Boolean = false,
  val ntfyServerUrl: String = "https://ntfy.sh",
  val ntfyTopic: String = "",
  val customWebhookUrl: String = "",
  val defaultIntervalMinutes: Int = 60,
  val wifiOnly: Boolean = false,
  val lastBackgroundRunAt: Long = 0L,
  val lastSweepStatus: String = "",
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val colorPalette: AppColorPalette = AppColorPalette.OCEAN_BLUE,
) {
  val ntfyWebUrl: String
    get() = "${ntfyServerUrl.trimEnd('/')}/$ntfyTopic"
}
