package com.pricedrop.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object WatchlistKey : NavKey

@Serializable data object AlertsKey : NavKey

@Serializable data object SettingsKey : NavKey

@Serializable data class PickerKey(
  val initialUrl: String? = null,
  val rePickProductId: Long? = null,
  val forceManualWebView: Boolean = false,
) : NavKey

@Serializable data class ProductDetailKey(
  val productId: Long,
) : NavKey
