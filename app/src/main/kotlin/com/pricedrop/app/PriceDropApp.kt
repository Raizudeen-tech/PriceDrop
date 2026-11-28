package com.pricedrop.app

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.pricedrop.app.data.PriceDropRepository
import com.pricedrop.app.network.PriceFetcher
import com.pricedrop.app.notifications.AlertNotifier
import com.pricedrop.app.worker.WorkScheduler

class PriceDropApp : Application() {
  lateinit var repository: PriceDropRepository
    private set
  lateinit var priceFetcher: PriceFetcher
    private set
  lateinit var alertNotifier: AlertNotifier
    private set

  override fun onCreate() {
    super.onCreate()
    repository = PriceDropRepository(this)
    priceFetcher = PriceFetcher(this)
    alertNotifier = AlertNotifier(this, priceFetcher.client)
    alertNotifier.ensureChannels()

    val currentSettings = repository.settings.value
    WorkScheduler.syncPeriodicSchedule(
      context = this,
      defaultIntervalMinutes = currentSettings.defaultIntervalMinutes,
      products = repository.products.value,
      wifiOnly = currentSettings.wifiOnly,
    )

    registerNetworkRecoveryObserver()
  }

  private fun registerNetworkRecoveryObserver() {
    val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
    runCatching {
      val request = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
      cm.registerNetworkCallback(
        request,
        object : ConnectivityManager.NetworkCallback() {
          override fun onAvailable(network: Network) {
            val s = repository.settings.value
            WorkScheduler.triggerForegroundCatchupIfDue(
              context = this@PriceDropApp,
              products = repository.products.value,
              wifiOnly = s.wifiOnly,
            )
          }
        },
      )
    }
  }
}
