package com.pricedrop.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pricedrop.app.MainActivity
import com.pricedrop.app.R
import com.pricedrop.app.data.model.AlertType
import com.pricedrop.app.data.model.NotificationSettings
import com.pricedrop.app.data.model.TrackedProduct
import com.pricedrop.app.domain.AlertCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class AlertNotifier(
  private val context: Context,
  private val httpClient: OkHttpClient,
) {
  fun ensureChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val priceChannel = NotificationChannel(
        CHANNEL_PRICE_ALERTS,
        "Price Drop Alerts",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Notifies when tracked product prices drop or hit your target price"
      }
      val stockChannel = NotificationChannel(
        CHANNEL_STOCK_ALERTS,
        "Stock & Price Trend Alerts",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "Back-in-stock and price-increase notifications"
      }
      nm.createNotificationChannel(priceChannel)
      nm.createNotificationChannel(stockChannel)
    }
  }

  fun hasNotificationPermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  suspend fun dispatchAlert(
    product: TrackedProduct,
    alert: AlertCandidate,
    settings: NotificationSettings,
  ): Boolean {
    if (settings.notificationsEnabled && hasNotificationPermission()) {
      postLocalNotification(
        productId = product.id,
        title = notificationTitle(alert.type, product.title),
        body = alert.message,
        isHighPriority = alert.type == AlertType.PRICE_DROP ||
          alert.type == AlertType.TARGET_HIT ||
          alert.type == AlertType.BACK_IN_STOCK,
      )
    }

    var desktopSent = false
    if (settings.desktopPushEnabled) {
      desktopSent = sendDesktopPush(
        settings = settings,
        title = notificationTitle(alert.type, product.title),
        body = alert.message,
        clickUrl = product.url,
        productTitle = product.title,
        price = alert.newPrice,
      )
    }
    return desktopSent
  }

  suspend fun sendTestDesktopPush(settings: NotificationSettings): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val ok = sendDesktopPush(
          settings = settings,
          title = "PriceDrop — Test Alert",
          body = "Desktop / browser push notifications are connected and working!",
          clickUrl = settings.ntfyWebUrl,
          productTitle = "Test Notification",
          price = 0.0,
        )
        if (!ok) error("Enable Desktop Push and configure ntfy topic or webhook URL first.")
        "Push sent to ${settings.ntfyWebUrl}"
      }
    }

  private fun postLocalNotification(
    productId: Long,
    title: String,
    body: String,
    isHighPriority: Boolean,
  ) {
    ensureChannels()
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_PRODUCT_ID, productId)
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      productId.toInt(),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val channel = if (isHighPriority) CHANNEL_PRICE_ALERTS else CHANNEL_STOCK_ALERTS
    val notification = NotificationCompat.Builder(context, channel)
      .setSmallIcon(R.drawable.ic_notification)
      .setColor(0xFF1A6CE0.toInt())
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(
        if (isHighPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
      )
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    NotificationManagerCompat.from(context).notify(
      (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
      notification,
    )
  }

  private suspend fun sendDesktopPush(
    settings: NotificationSettings,
    title: String,
    body: String,
    clickUrl: String,
    productTitle: String,
    price: Double,
  ): Boolean = withContext(Dispatchers.IO) {
    var anySent = false

    val topic = settings.ntfyTopic.trim()
    val server = settings.ntfyServerUrl.trim().trimEnd('/')
    if (server.isNotEmpty() && topic.isNotEmpty()) {
      val req = Request.Builder()
        .url("$server/$topic")
        .header("Title", title.take(120))
        .header("Tags", "chart_with_downwards_trend,bell")
        .header("Click", clickUrl)
        .post(body.toRequestBody("text/plain; charset=utf-8".toMediaType()))
        .build()
      val ok = runCatching { httpClient.newCall(req).execute().use { it.isSuccessful } }.getOrDefault(false)
      if (ok) anySent = true
    }

    val webhook = settings.customWebhookUrl.trim()
    if (webhook.isNotEmpty()) {
      val jsonBody = JSONObject()
        .put("title", title)
        .put("content", "**$title**\n$body\n$clickUrl")
        .put("text", "$title: $body ($clickUrl)")
        .put("product", productTitle)
        .put("price", price)
        .put("url", clickUrl)
        .toString()
      val req = Request.Builder()
        .url(webhook)
        .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()
      val ok = runCatching { httpClient.newCall(req).execute().use { it.isSuccessful } }.getOrDefault(false)
      if (ok) anySent = true
    }

    anySent
  }

  private fun notificationTitle(type: AlertType, productTitle: String): String {
    val shortTitle = productTitle.take(48)
    return when (type) {
      AlertType.TARGET_HIT -> "Target Hit: $shortTitle"
      AlertType.PRICE_DROP -> "Price Drop: $shortTitle"
      AlertType.PRICE_INCREASE -> "Price Up: $shortTitle"
      AlertType.BACK_IN_STOCK -> "Back in Stock: $shortTitle"
      AlertType.OUT_OF_STOCK -> "Out of Stock: $shortTitle"
    }
  }

  companion object {
    const val CHANNEL_PRICE_ALERTS = "pricedrop_price_alerts"
    const val CHANNEL_STOCK_ALERTS = "pricedrop_stock_alerts"
    const val EXTRA_PRODUCT_ID = "extra_product_id"
  }
}
