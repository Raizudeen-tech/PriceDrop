package com.pricedrop.app.worker

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.pricedrop.app.PriceDropApp
import com.pricedrop.app.data.model.AlertEvent
import com.pricedrop.app.data.model.TrackedProduct
import com.pricedrop.app.data.model.TrackingStatus
import com.pricedrop.app.domain.ExtractionOutcome
import com.pricedrop.app.domain.PriceParser
import java.util.concurrent.TimeUnit

object SchedulePolicy {
  fun effectiveIntervalMinutes(
    defaultIntervalMinutes: Int,
    products: List<TrackedProduct>,
  ): Int {
    val activeMin = products
      .filter { it.status != TrackingStatus.PAUSED }
      .minOfOrNull { it.checkIntervalMinutes }
    return minOf(defaultIntervalMinutes, activeMin ?: defaultIntervalMinutes)
      .coerceAtLeast(15)
  }

  fun isProductDue(
    product: TrackedProduct,
    nowMs: Long,
    forceAll: Boolean,
  ): Boolean {
    if (product.status == TrackingStatus.PAUSED) return false
    if (forceAll) return true
    val intervalMs = product.checkIntervalMinutes.coerceAtLeast(15) * 60_000L
    // Allow 15% early flex (between 1 and 5 minutes) so early WorkManager triggers never skip a cycle
    val flexMs = (intervalMs * 0.15).toLong().coerceIn(60_000L, 5 * 60_000L)
    return (nowMs - product.lastCheckedAt) >= (intervalMs - flexMs)
  }
}

object ConnectivityHelper {
  fun isNetworkSatisfied(context: Context, wifiOnly: Boolean): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    if (!hasInternet) return false
    return if (wifiOnly) {
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    } else {
      true
    }
  }

  fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  fun openBatteryOptimizationSettings(context: Context) {
    val pkgUri = Uri.parse("package:${context.packageName}")
    val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val startedDirect = runCatching { context.startActivity(directIntent) }.isSuccess
    if (!startedDirect) {
      val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      val startedList = runCatching { context.startActivity(listIntent) }.isSuccess
      if (!startedList) {
        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(appDetails) }
      }
    }
  }
}

class PriceCheckWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val app = applicationContext as PriceDropApp
    val repo = app.repository
    val fetcher = app.priceFetcher
    val notifier = app.alertNotifier

    val targetProductId = inputData.getLong(KEY_PRODUCT_ID, -1L)
    val forceAll = inputData.getBoolean(KEY_FORCE_ALL, false)
    val now = System.currentTimeMillis()
    val settings = repo.settings.value

    // If periodic or catch-up sweep wakes up offline (or on mobile data when Wi-Fi Only is set),
    // avoid marking products broken and wait automatically for matching network recovery.
    if (targetProductId <= 0L && !ConnectivityHelper.isNetworkSatisfied(applicationContext, settings.wifiOnly)) {
      val reason = if (settings.wifiOnly) {
        "Waiting for Wi-Fi (will auto-check when connected)"
      } else {
        "Offline — will auto-check when network returns"
      }
      repo.updateSettings { it.copy(lastSweepStatus = reason) }
      WorkScheduler.scheduleNetworkCatchup(applicationContext, settings.wifiOnly)
      return Result.retry()
    }

    if (targetProductId <= 0L) repo.setCheckingAll(true)
    try {
      val allProducts = repo.getAllProductsSync()
      val productsToCheck = if (targetProductId > 0L) {
        listOfNotNull(repo.getProduct(targetProductId))
      } else {
        allProducts.filter { SchedulePolicy.isProductDue(it, now, forceAll) }
      }

      if (targetProductId <= 0L && productsToCheck.isEmpty()) {
        repo.updateSettings {
          it.copy(
            lastBackgroundRunAt = System.currentTimeMillis(),
            lastSweepStatus = if (allProducts.isEmpty()) "No products tracked" else "All tracked items up to date",
          )
        }
        return Result.success()
      }

      var checkedOk = 0
      var failedCount = 0
      var networkDrops = 0

      for (product in productsToCheck) {
        when (val outcome = fetcher.fetchProductPrice(product)) {
          is ExtractionOutcome.Success -> {
            checkedOk++
            val alerts = PriceParser.evaluateAlerts(
              product = product,
              newPrice = outcome.price,
              newInStock = outcome.inStock,
            )
            val updated = repo.recordPriceCheck(
              product = product,
              newPrice = outcome.price,
              inStock = outcome.inStock,
              source = outcome.source,
              healedSelector = outcome.healedSelector,
              imageUrlHint = outcome.imageUrlHint,
            )
            for (candidate in alerts) {
              val desktopSent = notifier.dispatchAlert(updated, candidate, settings)
              repo.addAlertEvent(
                AlertEvent(
                  productId = updated.id,
                  productTitle = updated.title,
                  type = candidate.type,
                  oldPrice = candidate.oldPrice,
                  newPrice = candidate.newPrice,
                  currencySymbol = updated.currencySymbol,
                  message = candidate.message,
                  desktopSent = desktopSent,
                )
              )
            }
          }
          is ExtractionOutcome.NetworkUnavailable -> {
            networkDrops++
          }
          is ExtractionOutcome.Blocked -> {
            failedCount++
            repo.recordCheckFailure(product, TrackingStatus.BLOCKED, outcome.reason, escalateImmediately = true)
          }
          is ExtractionOutcome.NeedsWebView -> {
            failedCount++
            repo.recordCheckFailure(product, TrackingStatus.NEEDS_SELECTOR, outcome.reason)
          }
          is ExtractionOutcome.Failed -> {
            failedCount++
            repo.recordCheckFailure(product, TrackingStatus.NEEDS_SELECTOR, outcome.reason)
          }
        }
      }

      if (targetProductId <= 0L) {
        val summary = when {
          networkDrops > 0 && checkedOk == 0 -> "Offline — queued auto-check for when network returns"
          networkDrops > 0 -> "Updated $checkedOk · $networkDrops waiting for network"
          failedCount > 0 -> "Updated $checkedOk · $failedCount need attention"
          else -> "Updated $checkedOk ${if (checkedOk == 1) "item" else "items"}"
        }
        repo.updateSettings {
          it.copy(
            lastBackgroundRunAt = System.currentTimeMillis(),
            lastSweepStatus = summary,
          )
        }
        WorkScheduler.syncPeriodicSchedule(
          context = applicationContext,
          defaultIntervalMinutes = settings.defaultIntervalMinutes,
          products = repo.getAllProductsSync(),
          wifiOnly = settings.wifiOnly,
        )
      }

      if (networkDrops > 0) {
        WorkScheduler.scheduleNetworkCatchup(applicationContext, settings.wifiOnly)
        return Result.retry()
      }
      return Result.success()
    } finally {
      if (targetProductId <= 0L) repo.setCheckingAll(false)
    }
  }

  companion object {
    const val KEY_PRODUCT_ID = "product_id"
    const val KEY_FORCE_ALL = "force_all"
  }
}

object WorkScheduler {
  private const val PERIODIC_WORK_NAME = "pricedrop_periodic_price_check"
  private const val IMMEDIATE_WORK_NAME = "pricedrop_immediate_price_check"
  private const val CATCHUP_WORK_NAME = "pricedrop_network_catchup_check"
  private const val PREFS_NAME = "pricedrop_scheduler_meta"
  private const val KEY_SCHED_INTERVAL = "sched_interval"
  private const val KEY_SCHED_WIFI = "sched_wifi"

  @Volatile
  private var lastForegroundCatchupAt = 0L

  fun syncPeriodicSchedule(
    context: Context,
    defaultIntervalMinutes: Int,
    products: List<TrackedProduct>,
    wifiOnly: Boolean,
    forceUpdate: Boolean = false,
  ) {
    val appCtx = context.applicationContext
    val effectiveInterval = SchedulePolicy.effectiveIntervalMinutes(defaultIntervalMinutes, products)
    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val prevInterval = prefs.getInt(KEY_SCHED_INTERVAL, -1)
    val prevWifi = prefs.getBoolean(KEY_SCHED_WIFI, !wifiOnly)
    val changed = forceUpdate || prevInterval != effectiveInterval || prevWifi != wifiOnly

    val constraints = Constraints.Builder()
      .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
      .build()

    val request = PeriodicWorkRequestBuilder<PriceCheckWorker>(effectiveInterval.toLong(), TimeUnit.MINUTES)
      .setConstraints(constraints)
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
      .build()

    WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
      PERIODIC_WORK_NAME,
      if (changed) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
      request,
    )

    if (changed) {
      prefs.edit()
        .putInt(KEY_SCHED_INTERVAL, effectiveInterval)
        .putBoolean(KEY_SCHED_WIFI, wifiOnly)
        .apply()
    }
  }

  fun scheduleNetworkCatchup(context: Context, wifiOnly: Boolean) {
    val appCtx = context.applicationContext
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
      .build()

    val request = OneTimeWorkRequestBuilder<PriceCheckWorker>()
      .setConstraints(constraints)
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 3, TimeUnit.MINUTES)
      .setInputData(
        workDataOf(
          PriceCheckWorker.KEY_PRODUCT_ID to -1L,
          PriceCheckWorker.KEY_FORCE_ALL to false,
        )
      )
      .build()

    WorkManager.getInstance(appCtx).enqueueUniqueWork(
      CATCHUP_WORK_NAME,
      ExistingWorkPolicy.REPLACE,
      request,
    )
  }

  fun triggerForegroundCatchupIfDue(
    context: Context,
    products: List<TrackedProduct>,
    wifiOnly: Boolean,
  ) {
    if (products.isEmpty()) return
    val now = System.currentTimeMillis()
    if (now - lastForegroundCatchupAt < 60_000L) return

    val hasDue = products.any { SchedulePolicy.isProductDue(it, now, forceAll = false) }
    if (!hasDue) return

    if (!ConnectivityHelper.isNetworkSatisfied(context, wifiOnly)) {
      scheduleNetworkCatchup(context, wifiOnly)
      return
    }

    lastForegroundCatchupAt = now
    val request = OneTimeWorkRequestBuilder<PriceCheckWorker>()
      .setInputData(
        workDataOf(
          PriceCheckWorker.KEY_PRODUCT_ID to -1L,
          PriceCheckWorker.KEY_FORCE_ALL to false,
        )
      )
      .build()

    WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
      "${IMMEDIATE_WORK_NAME}_catchup",
      ExistingWorkPolicy.KEEP,
      request,
    )
  }

  fun triggerImmediateCheck(context: Context, productId: Long = -1L) {
    val request = OneTimeWorkRequestBuilder<PriceCheckWorker>()
      .setInputData(
        workDataOf(
          PriceCheckWorker.KEY_PRODUCT_ID to productId,
          PriceCheckWorker.KEY_FORCE_ALL to (productId <= 0L),
        )
      )
      .build()

    WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
      "${IMMEDIATE_WORK_NAME}_$productId",
      ExistingWorkPolicy.REPLACE,
      request,
    )
  }
}
