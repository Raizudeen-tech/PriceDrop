package com.pricedrop.app.network

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.pricedrop.app.data.model.PriceSource
import com.pricedrop.app.data.model.TrackedProduct
import com.pricedrop.app.domain.ExtractionOutcome
import com.pricedrop.app.domain.PriceParser
import com.pricedrop.app.domain.StoreExtractors
import com.pricedrop.app.domain.StoreUrlUtils
import com.pricedrop.app.domain.SupportedStore
import com.pricedrop.app.picker.SelectorScript
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import kotlin.coroutines.resume

sealed interface AutoExtractResult {
  data class Success(
    val resolvedUrl: String,
    val store: SupportedStore,
    val price: Double,
    val currencySymbol: String,
    val inStock: Boolean,
    val source: PriceSource,
    val primarySelector: String,
    val fallbackSelectors: List<String>,
    val title: String,
    val imageUrl: String?,
    val anchorText: String,
  ) : AutoExtractResult

  data class Failed(
    val resolvedUrl: String,
    val store: SupportedStore?,
    val reason: String,
  ) : AutoExtractResult

  data class UnsupportedStore(
    val resolvedUrl: String,
  ) : AutoExtractResult
}

private class InMemoryCookieJar : CookieJar {
  private val store = ConcurrentHashMap<String, List<Cookie>>()

  override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
    if (cookies.isEmpty()) return
    val key = url.topPrivateDomain() ?: url.host
    val existing = store[key].orEmpty().associateBy { "${it.name}|${it.path}" }.toMutableMap()
    for (c in cookies) {
      existing["${c.name}|${c.path}"] = c
    }
    store[key] = existing.values.filter { it.expiresAt > System.currentTimeMillis() }
  }

  override fun loadForRequest(url: HttpUrl): List<Cookie> {
    val key = url.topPrivateDomain() ?: url.host
    val now = System.currentTimeMillis()
    return store[key].orEmpty().filter { it.expiresAt > now && it.matches(url) }
  }
}

class PriceFetcher(
  private val context: Context,
) {
  val client: OkHttpClient = OkHttpClient.Builder()
    .cookieJar(InMemoryCookieJar())
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

  suspend fun resolveCanonicalUrl(rawUrl: String): String = withContext(Dispatchers.IO) {
    val normalized = StoreUrlUtils.normalizeUrlInput(rawUrl)
    if (normalized.isBlank()) return@withContext ""
    val initialCanonical = StoreUrlUtils.canonicalizeProductUrl(normalized)
    if (!SupportedStore.isShortLink(normalized)) {
      return@withContext initialCanonical
    }

    val desktopReq = buildHttpRequest(normalized, desktop = true)
    val resolved = runCatching {
      client.newCall(desktopReq).execute().use { res ->
        val finalHttpUrl = res.request.url.toString()
        if (!SupportedStore.isShortLink(finalHttpUrl)) {
          return@use finalHttpUrl
        }
        val body = res.body?.string().orEmpty()
        if (body.isNotBlank()) {
          val doc = Jsoup.parse(body, finalHttpUrl)
          val metaRefresh = doc.selectFirst("meta[http-equiv=refresh]")?.attr("content")
          val refreshUrl = metaRefresh?.let {
            Regex("""url\s*=\s*['"]?([^'";\s]+)""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1)
          }
          if (!refreshUrl.isNullOrBlank() && refreshUrl.startsWith("http", ignoreCase = true)) {
            return@use refreshUrl
          }
          val canonical = doc.selectFirst("link[rel=canonical]")?.attr("href")
          if (!canonical.isNullOrBlank() && canonical.startsWith("http", ignoreCase = true) && !SupportedStore.isShortLink(canonical)) {
            return@use canonical
          }
        }
        finalHttpUrl
      }
    }.getOrDefault(initialCanonical)

    StoreUrlUtils.canonicalizeProductUrl(resolved)
  }

  suspend fun autoExtractProduct(
    rawUrl: String,
    onProgress: (String) -> Unit = {},
  ): AutoExtractResult {
    onProgress("Resolving product link...")
    val resolvedUrl = resolveCanonicalUrl(rawUrl)
    if (resolvedUrl.isBlank()) {
      return AutoExtractResult.Failed(rawUrl, null, "Invalid product URL")
    }

    val store = SupportedStore.fromUrl(resolvedUrl)
      ?: return AutoExtractResult.UnsupportedStore(resolvedUrl)

    onProgress("Reading price from ${store.displayName}...")
    val httpRes = fetchViaHttpUrl(
      url = resolvedUrl,
      primarySelector = "AUTO",
      fallbackSelectors = store.priceSelectors,
      anchorText = "",
      previousPrice = null,
      store = store,
    )

    if (httpRes is ExtractionOutcome.Success) {
      return AutoExtractResult.Success(
        resolvedUrl = resolvedUrl,
        store = store,
        price = httpRes.price,
        currencySymbol = httpRes.currencySymbol,
        inStock = httpRes.inStock,
        source = httpRes.source,
        primarySelector = httpRes.healedSelector ?: store.priceSelectors.firstOrNull() ?: "AUTO",
        fallbackSelectors = store.priceSelectors,
        title = httpRes.titleHint?.takeIf { it.isNotBlank() } ?: "${store.displayName} Product",
        imageUrl = httpRes.imageUrlHint,
        anchorText = "",
      )
    }

    if (httpRes is ExtractionOutcome.NetworkUnavailable) {
      return AutoExtractResult.Failed(resolvedUrl, store, httpRes.reason)
    }

    onProgress("Loading ${store.displayName} smart browser...")
    val webRes = extractViaWebView(
      url = resolvedUrl,
      selectors = store.priceSelectors,
      anchorText = "",
      primarySelector = "AUTO",
      store = store,
    )

    return when (webRes) {
      is ExtractionOutcome.Success -> {
        val finalUrl = webRes.resolvedUrlHint
          ?.takeIf { it.startsWith("http", ignoreCase = true) }
          ?.let(StoreUrlUtils::canonicalizeProductUrl)
          ?: resolvedUrl
        val finalStore = SupportedStore.fromUrl(finalUrl) ?: store
        AutoExtractResult.Success(
          resolvedUrl = finalUrl,
          store = finalStore,
          price = webRes.price,
          currencySymbol = webRes.currencySymbol,
          inStock = webRes.inStock,
          source = webRes.source,
          primarySelector = webRes.healedSelector ?: finalStore.priceSelectors.firstOrNull() ?: "AUTO",
          fallbackSelectors = finalStore.priceSelectors,
          title = webRes.titleHint?.takeIf { it.isNotBlank() } ?: "${finalStore.displayName} Product",
          imageUrl = webRes.imageUrlHint,
          anchorText = "",
        )
      }
      is ExtractionOutcome.Blocked -> AutoExtractResult.Failed(resolvedUrl, store, webRes.reason)
      is ExtractionOutcome.NeedsWebView -> AutoExtractResult.Failed(resolvedUrl, store, webRes.reason)
      is ExtractionOutcome.NetworkUnavailable -> AutoExtractResult.Failed(resolvedUrl, store, webRes.reason)
      is ExtractionOutcome.Failed -> AutoExtractResult.Failed(resolvedUrl, store, webRes.reason)
    }
  }

  suspend fun fetchProductPrice(product: TrackedProduct): ExtractionOutcome {
    if (!hasInternetConnection()) {
      return ExtractionOutcome.NetworkUnavailable("No internet connection")
    }
    val store = SupportedStore.fromUrl(product.url)
    val effectiveFallbacks = if (store != null) {
      (product.fallbackSelectors + store.priceSelectors).distinct()
    } else {
      product.fallbackSelectors
    }
    val fastResult = fetchViaHttpUrl(
      url = product.url,
      primarySelector = product.primarySelector,
      fallbackSelectors = effectiveFallbacks,
      anchorText = product.anchorText,
      previousPrice = product.currentPrice,
      store = store,
    )
    return when (fastResult) {
      is ExtractionOutcome.Success -> {
        if (fastResult.needsVerification) {
          val webResult = extractViaWebView(
            url = product.url,
            selectors = (listOf(product.primarySelector) + effectiveFallbacks)
              .filter { it.isNotBlank() && !it.equals("AUTO", ignoreCase = true) }
              .distinct(),
            anchorText = product.anchorText,
            primarySelector = product.primarySelector,
            store = store,
          )
          if (webResult is ExtractionOutcome.Success) webResult else fastResult
        } else {
          fastResult
        }
      }
      is ExtractionOutcome.NetworkUnavailable -> fastResult
      is ExtractionOutcome.NeedsWebView -> extractViaWebView(
        url = product.url,
        selectors = (listOf(product.primarySelector) + effectiveFallbacks)
          .filter { it.isNotBlank() && !it.equals("AUTO", ignoreCase = true) }
          .distinct(),
        anchorText = product.anchorText,
        primarySelector = product.primarySelector,
        store = store,
      )
      is ExtractionOutcome.Blocked -> {
        if (store != null) {
          val webResult = extractViaWebView(
            url = product.url,
            selectors = (listOf(product.primarySelector) + effectiveFallbacks)
              .filter { it.isNotBlank() && !it.equals("AUTO", ignoreCase = true) }
              .distinct(),
            anchorText = product.anchorText,
            primarySelector = product.primarySelector,
            store = store,
          )
          if (webResult is ExtractionOutcome.Success) webResult else fastResult
        } else {
          fastResult
        }
      }
      is ExtractionOutcome.Failed -> {
        val webResult = extractViaWebView(
          url = product.url,
          selectors = (listOf(product.primarySelector) + effectiveFallbacks)
            .filter { it.isNotBlank() && !it.equals("AUTO", ignoreCase = true) }
            .distinct(),
          anchorText = product.anchorText,
          primarySelector = product.primarySelector,
          store = store,
        )
        if (webResult is ExtractionOutcome.Success) webResult else fastResult
      }
    }
  }

  private fun hasInternetConnection(): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  private fun buildHttpRequest(url: String, desktop: Boolean): Request {
    val ua = if (desktop) DESKTOP_CHROME_UA else MOBILE_CHROME_UA
    return Request.Builder()
      .url(url)
      .header("User-Agent", ua)
      .header(
        "Accept",
        "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
      )
      .header("Accept-Language", "en-IN,en-GB;q=0.9,en-US;q=0.8,en;q=0.7")
      .header("Upgrade-Insecure-Requests", "1")
      .header("Sec-Fetch-Dest", "document")
      .header("Sec-Fetch-Mode", "navigate")
      .header("Sec-Fetch-Site", "none")
      .header("Sec-Fetch-User", "?1")
      .header("Cache-Control", "max-age=0")
      .build()
  }

  private suspend fun fetchViaHttpUrl(
    url: String,
    primarySelector: String,
    fallbackSelectors: List<String>,
    anchorText: String,
    previousPrice: Double?,
    store: SupportedStore?,
  ): ExtractionOutcome = withContext(Dispatchers.IO) {
    val request = buildHttpRequest(url, desktop = store?.prefersDesktopHttp ?: false)
    val response = runCatching { client.newCall(request).execute() }.getOrElse { err ->
      return@withContext if (!hasInternetConnection() || err is IOException) {
        ExtractionOutcome.NetworkUnavailable("Network unavailable: ${err.message ?: "offline"}")
      } else {
        ExtractionOutcome.Failed("Request error: ${err.message ?: "unreachable"}")
      }
    }

    response.use { res ->
      val body = res.body?.string().orEmpty()
      if (res.code == 403 || res.code == 429 || res.code == 503 || res.code == 529) {
        if (PriceParser.looksLikeBotBlock(body)) {
          return@withContext ExtractionOutcome.Blocked("HTTP ${res.code} anti-bot protection")
        }
        return@withContext ExtractionOutcome.NeedsWebView("HTTP ${res.code}; retrying in WebView")
      }
      if (!res.isSuccessful) {
        return@withContext ExtractionOutcome.Failed("HTTP ${res.code} from store")
      }
      PriceParser.extractFromHtml(
        html = body,
        baseUrl = res.request.url.toString(),
        primarySelector = primarySelector,
        fallbackSelectors = fallbackSelectors,
        anchorText = anchorText,
        previousPrice = previousPrice,
      )
    }
  }

  @SuppressLint("SetJavaScriptEnabled")
  private suspend fun extractViaWebView(
    url: String,
    selectors: List<String>,
    anchorText: String,
    primarySelector: String,
    store: SupportedStore?,
  ): ExtractionOutcome {
    val script = if (store != null && (primarySelector.equals("AUTO", ignoreCase = true) || selectors == store.priceSelectors)) {
      StoreExtractors.buildStoreAutoExtractJs(store)
    } else {
      SelectorScript.buildExtractScript(selectors, anchorText)
    }
    val fallbackStoreScript = if (store != null) StoreExtractors.buildStoreAutoExtractJs(store) else null

    val rawJson = withTimeoutOrNull(20_000L) {
      withContext(Dispatchers.Main) {
        suspendCancellableCoroutine<String?> { cont ->
          val webView = WebView(context.applicationContext)
          val handler = Handler(Looper.getMainLooper())
          var finished = false
          var pollScheduled = false

          fun cleanupAndResume(value: String?) {
            if (finished) return
            finished = true
            handler.removeCallbacksAndMessages(null)
            runCatching {
              webView.stopLoading()
              webView.destroy()
            }
            if (cont.isActive) cont.resume(value)
          }

          fun evaluateAndMaybeRetry(attempt: Int) {
            if (finished) return
            webView.evaluateJavascript(script) { result ->
              if (finished) return@evaluateJavascript
              val decoded = result?.let(::decodeEvaluateJsResult)
              val obj = decoded?.let { runCatching { JSONObject(it) }.getOrNull() }
              val blocked = obj?.optBoolean("blocked", false) == true
              val hasPrice = obj?.optString("priceText", "")?.let { PriceParser.parsePriceText(it) != null } == true

              if (blocked || hasPrice || attempt >= 8) {
                if (!hasPrice && !blocked && fallbackStoreScript != null && fallbackStoreScript != script) {
                  webView.evaluateJavascript(fallbackStoreScript) { storeRes ->
                    cleanupAndResume(storeRes ?: result)
                  }
                } else {
                  cleanupAndResume(result)
                }
              } else {
                handler.postDelayed({ evaluateAndMaybeRetry(attempt + 1) }, 750L)
              }
            }
          }

          CookieManager.getInstance().setAcceptCookie(true)
          CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

          var lastIntentFallback: String? = null
          webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = if (store?.prefersDesktopHttp == true) {
              DESKTOP_CHROME_UA
            } else {
              StoreUrlUtils.cleanWebViewUserAgent(
                WebSettings.getDefaultUserAgent(context.applicationContext)
              )
            }
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
          }

          webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
              val targetUrl = request?.url?.toString() ?: return false
              if (targetUrl.startsWith("http://", ignoreCase = true) ||
                targetUrl.startsWith("https://", ignoreCase = true)
              ) {
                return StoreUrlUtils.isAppStoreRedirectUrl(targetUrl)
              }
              if (targetUrl.startsWith("intent://", ignoreCase = true)) {
                val fallback = StoreUrlUtils.extractIntentFallbackUrl(targetUrl)
                if (!fallback.isNullOrBlank() && fallback != lastIntentFallback) {
                  lastIntentFallback = fallback
                  view?.loadUrl(fallback)
                }
              }
              return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
              if (!finished) {
                pollScheduled = false
              }
            }

            override fun onPageFinished(view: WebView?, loadedUrl: String?) {
              if (finished || pollScheduled) return
              pollScheduled = true
              handler.postDelayed({ evaluateAndMaybeRetry(0) }, 1100L)
            }

            override fun onReceivedError(
              view: WebView?,
              request: WebResourceRequest?,
              error: WebResourceError?,
            ) {
              if (request?.isForMainFrame == true && !pollScheduled && !finished) {
                // Give 500ms for potential redirect before giving up
                handler.postDelayed({ if (!pollScheduled && !finished) cleanupAndResume(null) }, 500L)
              }
            }
          }

          cont.invokeOnCancellation {
            handler.post {
              handler.removeCallbacksAndMessages(null)
              runCatching {
                webView.stopLoading()
                webView.destroy()
              }
            }
          }

          webView.loadUrl(url)
        }
      }
    } ?: return ExtractionOutcome.Failed("Browser check timed out")

    val unescaped = decodeEvaluateJsResult(rawJson) ?: return ExtractionOutcome.Failed(
      "Could not read price from rendered page"
    )
    val obj = runCatching { JSONObject(unescaped) }.getOrNull()
      ?: return ExtractionOutcome.Failed("Invalid extraction payload")

    if (obj.optBoolean("blocked", false)) {
      return ExtractionOutcome.Blocked("Store requested human / CAPTCHA verification")
    }

    val priceText = obj.optString("priceText", "")
    val parsed = PriceParser.parsePriceText(priceText, defaultCurrencySymbol = if (store != null) "₹" else "$")
      ?: return ExtractionOutcome.Failed("Price element not found on rendered page")

    val inStock = obj.optBoolean("inStock", true)
    val matched = obj.optString("matchedSelector", "").takeIf {
      it.isNotBlank() && it != primarySelector
    }
    val rawTitle = obj.optString("title", "").takeIf { it.isNotBlank() }
      ?.let { StoreExtractors.cleanProductTitle(it, store) }
    val imgHint = obj.optString("imageUrl", "").takeIf { it.isNotBlank() }
      ?.let(StoreExtractors::cleanImageUrl)
    val pageUrlHint = obj.optString("pageUrl", "").takeIf {
      it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
    }

    return ExtractionOutcome.Success(
      price = parsed.amount,
      currencySymbol = parsed.currencySymbol,
      inStock = inStock,
      source = PriceSource.WEBVIEW,
      healedSelector = matched,
      titleHint = rawTitle,
      imageUrlHint = imgHint,
      resolvedUrlHint = pageUrlHint,
      needsVerification = false,
    )
  }

  fun decodeEvaluateJsResult(raw: String): String? {
    if (raw == "null" || raw.isBlank()) return null
    return runCatching {
      JSONObject("{\"v\":$raw}").getString("v")
    }.getOrNull()
  }

  companion object {
    const val DESKTOP_CHROME_UA =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
    const val MOBILE_CHROME_UA =
      "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
  }
}
