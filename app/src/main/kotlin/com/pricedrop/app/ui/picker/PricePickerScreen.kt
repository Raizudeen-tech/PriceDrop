package com.pricedrop.app.ui.picker

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.pricedrop.app.PriceDropApp
import com.pricedrop.app.data.model.PriceSource
import com.pricedrop.app.data.model.TrackedProduct
import com.pricedrop.app.domain.PriceParser
import com.pricedrop.app.domain.StoreExtractors
import com.pricedrop.app.domain.StoreUrlUtils
import com.pricedrop.app.domain.SupportedStore
import com.pricedrop.app.network.AutoExtractResult
import com.pricedrop.app.network.PriceFetcher
import com.pricedrop.app.picker.SelectorScript
import com.pricedrop.app.ui.components.ExpressiveAutoDetectLoader
import com.pricedrop.app.ui.components.ExpressiveConnectedToggleRow
import com.pricedrop.app.ui.components.ExpressiveIntervalSelector
import com.pricedrop.app.ui.components.StoreBrandBadge
import com.pricedrop.app.ui.components.expressivePressBounce
import com.pricedrop.app.ui.theme.PriceColor
import com.pricedrop.app.ui.theme.adaptiveForTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONObject

private enum class PickerStage {
  ENTRY_HUB,
  AUTO_DETECTING,
  WEBVIEW_PICKER,
}

data class PickedElement(
  val priceText: String,
  val amount: Double,
  val currencySymbol: String,
  val primarySelector: String,
  val fallbackSelectors: List<String>,
  val anchorText: String,
  val title: String,
  val imageUrl: String?,
  val url: String,
  val inStock: Boolean = true,
  val initialSource: PriceSource = PriceSource.WEBVIEW,
  val autoDetectedStore: SupportedStore? = null,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PricePickerScreen(
  initialUrl: String?,
  rePickProductId: Long? = null,
  forceManualWebView: Boolean = false,
  onBack: () -> Unit,
  onSaved: (Long) -> Unit,
) {
  val context = LocalContext.current
  val app = context.applicationContext as PriceDropApp
  val repo = app.repository
  @Suppress("DEPRECATION")
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()

  var existingProduct by remember { mutableStateOf<TrackedProduct?>(null) }
  var urlInput by remember { mutableStateOf(StoreUrlUtils.normalizeUrlInput(initialUrl.orEmpty())) }
  var activeUrl by remember { mutableStateOf(StoreUrlUtils.normalizeUrlInput(initialUrl.orEmpty())) }
  var stage by remember {
    mutableStateOf(
      when {
        !initialUrl.isNullOrBlank() && (forceManualWebView || rePickProductId != null) -> PickerStage.WEBVIEW_PICKER
        !initialUrl.isNullOrBlank() -> PickerStage.AUTO_DETECTING
        else -> PickerStage.ENTRY_HUB
      }
    )
  }
  var detectStatus by remember { mutableStateOf("Checking store…") }
  var detectStore by remember { mutableStateOf(SupportedStore.fromUrl(initialUrl)) }
  var autoDetectJob by remember { mutableStateOf<Job?>(null) }

  var pickerMode by remember { mutableStateOf(false) }
  var desktopMode by remember { mutableStateOf(SupportedStore.fromUrl(initialUrl) == SupportedStore.FLIPKART) }
  var pageLoadingProgress by remember { mutableIntStateOf(0) }
  var pickedElement by remember { mutableStateOf<PickedElement?>(null) }
  var parseWarning by remember { mutableStateOf<String?>(null) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var clipboardCandidate by remember { mutableStateOf("") }

  fun launchUrlSubmission(rawUrl: String, forceDirectWebView: Boolean = false) {
    val normalized = StoreUrlUtils.normalizeUrlInput(rawUrl)
    if (normalized.isBlank()) {
      parseWarning = "Paste a valid product link first."
      return
    }
    urlInput = normalized
    activeUrl = normalized
    parseWarning = null
    autoDetectJob?.cancel()

    val isFlipkart = SupportedStore.fromUrl(normalized) == SupportedStore.FLIPKART
    desktopMode = isFlipkart

    val isCandidateForAutoAdd = !forceDirectWebView &&
      rePickProductId == null &&
      !StoreUrlUtils.isStoreHomePage(normalized) &&
      (SupportedStore.fromUrl(normalized) != null || SupportedStore.isShortLink(normalized))

    if (!isCandidateForAutoAdd) {
      val alreadyWebView = stage == PickerStage.WEBVIEW_PICKER
      stage = PickerStage.WEBVIEW_PICKER
      if (alreadyWebView) {
        webViewRef?.let { view ->
          val ua = if (isFlipkart) {
            PriceFetcher.DESKTOP_CHROME_UA
          } else {
            StoreUrlUtils.cleanWebViewUserAgent(WebSettings.getDefaultUserAgent(context))
          }
          if (view.settings.userAgentString != ua) {
            view.settings.userAgentString = ua
          }
          view.loadUrl(normalized)
        }
      }
      return
    }

    detectStore = SupportedStore.fromUrl(normalized)
    detectStatus = "Resolving product link…"
    stage = PickerStage.AUTO_DETECTING

    autoDetectJob = scope.launch {
      when (val result = app.priceFetcher.autoExtractProduct(normalized) { msg -> detectStatus = msg }) {
        is AutoExtractResult.Success -> {
          urlInput = result.resolvedUrl
          activeUrl = result.resolvedUrl
          detectStore = result.store
          pickedElement = PickedElement(
            priceText = PriceParser.formatPrice(result.price, result.currencySymbol),
            amount = result.price,
            currencySymbol = result.currencySymbol,
            primarySelector = result.primarySelector,
            fallbackSelectors = result.fallbackSelectors,
            anchorText = result.anchorText,
            title = result.title,
            imageUrl = result.imageUrl,
            url = result.resolvedUrl,
            inStock = result.inStock,
            initialSource = result.source,
            autoDetectedStore = result.store,
          )
          stage = PickerStage.ENTRY_HUB
        }
        is AutoExtractResult.UnsupportedStore -> {
          urlInput = result.resolvedUrl
          activeUrl = result.resolvedUrl
          stage = PickerStage.WEBVIEW_PICKER
        }
        is AutoExtractResult.Failed -> {
          urlInput = result.resolvedUrl
          activeUrl = result.resolvedUrl
          parseWarning = "Auto-detect couldn't read ${result.store?.displayName ?: "this page"} (${result.reason}). Tap the price directly below."
          stage = PickerStage.WEBVIEW_PICKER
        }
      }
    }
  }

  LaunchedEffect(Unit) {
    val clipText = clipboard.getText()?.text.orEmpty()
    clipboardCandidate = StoreUrlUtils.extractFirstUrl(clipText)
  }

  LaunchedEffect(initialUrl, rePickProductId, forceManualWebView) {
    if (rePickProductId != null && rePickProductId > 0L) {
      val prod = repo.getProduct(rePickProductId)
      existingProduct = prod
      if (prod != null) {
        urlInput = prod.url
        activeUrl = prod.url
        stage = PickerStage.WEBVIEW_PICKER
      }
    } else if (!initialUrl.isNullOrBlank()) {
      if (forceManualWebView) {
        val norm = StoreUrlUtils.normalizeUrlInput(initialUrl)
        urlInput = norm
        activeUrl = norm
        stage = PickerStage.WEBVIEW_PICKER
      } else {
        launchUrlSubmission(initialUrl, forceDirectWebView = false)
      }
    }
  }

  LaunchedEffect(pickerMode, webViewRef) {
    webViewRef?.evaluateJavascript(SelectorScript.buildPickerScript(pickerMode), null)
  }

  val enterFade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
  val exitFade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        navigationIcon = {
          IconButton(
            onClick = {
              autoDetectJob?.cancel()
              onBack()
            }
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        title = {
          if (stage == PickerStage.WEBVIEW_PICKER) {
            OutlinedTextField(
              value = urlInput,
              onValueChange = { urlInput = it },
              placeholder = { Text("Paste product URL…") },
              singleLine = true,
              shape = CircleShape,
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
              ),
              textStyle = MaterialTheme.typography.bodySmall,
              modifier = Modifier.fillMaxWidth(),
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go,
              ),
              keyboardActions = KeyboardActions(
                onGo = { launchUrlSubmission(urlInput, forceDirectWebView = false) }
              ),
            )
          } else {
            Text(
              text = if (rePickProductId != null) "Re-pick Price" else "Track Product",
              fontWeight = FontWeight.ExtraBold,
            )
          }
        },
        actions = {
          if (stage == PickerStage.WEBVIEW_PICKER) {
            IconButton(onClick = { launchUrlSubmission(urlInput, forceDirectWebView = false) }) {
              Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Go")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      if (stage == PickerStage.WEBVIEW_PICKER && pageLoadingProgress in 1..99) {
        LinearWavyProgressIndicator(
          progress = { pageLoadingProgress / 100f },
          modifier = Modifier.fillMaxWidth(),
        )
      }

      AnimatedVisibility(visible = parseWarning != null) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
          shape = MaterialTheme.shapes.large,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = parseWarning.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = { parseWarning = null },
              modifier = Modifier.size(28.dp),
            ) {
              Icon(
                Icons.Rounded.Close,
                contentDescription = "Dismiss",
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }

      AnimatedContent(
        targetState = stage,
        transitionSpec = { fadeIn(enterFade) togetherWith fadeOut(exitFade) },
        label = "pickerStage",
        modifier = Modifier.weight(1f),
      ) { activeStage ->
        when (activeStage) {
          PickerStage.ENTRY_HUB -> {
            UrlEntryHub(
              urlInput = urlInput,
              onUrlInputChange = { urlInput = it },
              clipboardCandidate = clipboardCandidate,
              onSubmitUrl = { launchUrlSubmission(it, forceDirectWebView = false) },
              onPasteClipboard = {
                val clip = clipboard.getText()?.text.orEmpty()
                val extracted = StoreUrlUtils.extractFirstUrl(clip)
                if (extracted.isNotBlank()) {
                  clipboardCandidate = extracted
                  launchUrlSubmission(extracted, forceDirectWebView = false)
                } else {
                  parseWarning = "No URL found in clipboard"
                }
              },
              onBrowseStore = { storeUrl ->
                launchUrlSubmission(storeUrl, forceDirectWebView = true)
              },
            )
          }

          PickerStage.AUTO_DETECTING -> {
            AutoDetectingScreen(
              store = detectStore,
              statusText = detectStatus,
              url = activeUrl,
              onSwitchToManual = {
                autoDetectJob?.cancel()
                stage = PickerStage.WEBVIEW_PICKER
                webViewRef?.loadUrl(activeUrl)
              },
            )
          }

          PickerStage.WEBVIEW_PICKER -> {
            val currentStore = SupportedStore.fromUrl(activeUrl)
            Column(modifier = Modifier.fillMaxSize()) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(MaterialTheme.colorScheme.surfaceContainerLow)
                  .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                }
                IconButton(
                  onClick = { webViewRef?.reload() },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = "Reload", modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                StoreBrandBadge(
                  storeHost = Uri.parse(activeUrl).host ?: activeUrl,
                  url = activeUrl,
                )
                Spacer(Modifier.weight(1f))
                FilledTonalButton(
                  onClick = {
                    val nextDesktop = !desktopMode
                    desktopMode = nextDesktop
                    parseWarning = null
                    webViewRef?.let { view ->
                      view.settings.userAgentString = if (nextDesktop) {
                        PriceFetcher.DESKTOP_CHROME_UA
                      } else {
                        StoreUrlUtils.cleanWebViewUserAgent(WebSettings.getDefaultUserAgent(context))
                      }
                      view.loadUrl(view.url ?: activeUrl)
                    }
                  },
                  shape = CircleShape,
                  contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.height(30.dp),
                ) {
                  Icon(
                    imageVector = if (desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.Smartphone,
                    contentDescription = if (desktopMode) "Desktop view" else "Mobile view",
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = if (desktopMode) "Desktop" else "Mobile",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }

              Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                FloatingWebPickerDock(
                  pickerMode = pickerMode,
                  onPickerModeChange = { pickerMode = it },
                  supportedStore = currentStore,
                  onAutoGrabFromPage = {
                    val store = currentStore ?: return@FloatingWebPickerDock
                    val js = StoreExtractors.buildStoreAutoExtractJs(store)
                    webViewRef?.evaluateJavascript(js) { raw ->
                      val decoded = app.priceFetcher.decodeEvaluateJsResult(raw ?: "")
                      val obj = decoded?.let { runCatching { JSONObject(it) }.getOrNull() }
                      val priceText = obj?.optString("priceText", "").orEmpty()
                      val parsed = PriceParser.parsePriceText(priceText, defaultCurrencySymbol = "₹")
                      if (parsed == null) {
                        parseWarning = "No product price detected here. Open a product page or enable Tap-to-Track."
                      } else {
                        parseWarning = null
                        val rawPageUrl = obj?.optString("pageUrl", "").orEmpty()
                          .takeIf { it.startsWith("http", ignoreCase = true) }
                          ?: webViewRef?.url?.takeIf { it.startsWith("http", ignoreCase = true) }
                          ?: activeUrl
                        val pageUrl = StoreUrlUtils.canonicalizeProductUrl(rawPageUrl)
                        val rawTitle = obj?.optString("title", "").orEmpty().ifBlank { "${store.displayName} Product" }
                        val rawImg = obj?.optString("imageUrl", "")?.takeIf { it.isNotBlank() }
                          ?.let(StoreExtractors::cleanImageUrl)
                        val matched = obj?.optString("matchedSelector", "").orEmpty()
                          .ifBlank { store.priceSelectors.firstOrNull() ?: "AUTO" }
                        pickedElement = PickedElement(
                          priceText = PriceParser.formatPrice(parsed.amount, parsed.currencySymbol),
                          amount = parsed.amount,
                          currencySymbol = parsed.currencySymbol,
                          primarySelector = matched,
                          fallbackSelectors = store.priceSelectors,
                          anchorText = "",
                          title = StoreExtractors.cleanProductTitle(rawTitle, store),
                          imageUrl = rawImg,
                          url = pageUrl,
                          inStock = obj?.optBoolean("inStock", true) ?: true,
                          initialSource = PriceSource.WEBVIEW,
                          autoDetectedStore = store,
                        )
                      }
                    }
                  },
                  modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = FloatingToolbarDefaults.ScreenOffset)
                    .zIndex(1f),
                )

                AndroidView(
                  modifier = Modifier.fillMaxSize(),
                  factory = { ctx ->
                    WebView(ctx).apply {
                      CookieManager.getInstance().setAcceptCookie(true)
                      CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                      val initialDesktop = SupportedStore.fromUrl(activeUrl) == SupportedStore.FLIPKART
                      desktopMode = initialDesktop
                      var autoDesktopFallbackTried = initialDesktop
                      var lastIntentFallback: String? = null

                      settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        allowContentAccess = true
                        loadsImagesAutomatically = true
                        builtInZoomControls = true
                        displayZoomControls = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        val defaultUa = WebSettings.getDefaultUserAgent(ctx)
                        userAgentString = if (initialDesktop) {
                          PriceFetcher.DESKTOP_CHROME_UA
                        } else {
                          StoreUrlUtils.cleanWebViewUserAgent(defaultUa)
                        }
                        javaScriptCanOpenWindowsAutomatically = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        setSupportMultipleWindows(false)
                      }

                      addJavascriptInterface(
                        object {
                          @JavascriptInterface
                          fun onElementPicked(payloadJson: String) {
                            post {
                              val obj = runCatching { JSONObject(payloadJson) }.getOrNull() ?: return@post
                              val priceText = obj.optString("priceText", "")
                              val pickedUrl = obj.optString("url", activeUrl)
                              val storeForUrl = SupportedStore.fromUrl(pickedUrl)
                              val parsed = PriceParser.parsePriceText(
                                raw = priceText,
                                defaultCurrencySymbol = if (storeForUrl != null) "₹" else "$",
                              )
                              if (parsed == null) {
                                parseWarning = "No price detected in \"$priceText\". Tap the exact price number."
                                return@post
                              }
                              parseWarning = null
                              val fallbacksJson = obj.optJSONArray("fallbackSelectors")
                              val fallbacks = buildList {
                                if (fallbacksJson != null) {
                                  for (i in 0 until fallbacksJson.length()) {
                                    val s = fallbacksJson.optString(i)
                                    if (s.isNotBlank()) add(s)
                                  }
                                }
                              }
                              val rawTitle = obj.optString("title", "").ifBlank {
                                Uri.parse(pickedUrl).host ?: "Tracked Product"
                              }
                              val rawImg = obj.optString("imageUrl", "").takeIf { it.isNotBlank() }
                                ?.let(StoreExtractors::cleanImageUrl)
                              pickedElement = PickedElement(
                                priceText = priceText,
                                amount = parsed.amount,
                                currencySymbol = parsed.currencySymbol,
                                primarySelector = obj.optString("primarySelector", ""),
                                fallbackSelectors = fallbacks,
                                anchorText = obj.optString("anchorText", ""),
                                title = StoreExtractors.cleanProductTitle(rawTitle, storeForUrl),
                                imageUrl = rawImg,
                                url = StoreUrlUtils.canonicalizeProductUrl(pickedUrl),
                                initialSource = PriceSource.WEBVIEW,
                                autoDetectedStore = null,
                              )
                            }
                          }
                        },
                        "PriceDropBridge",
                      )

                      webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                          pageLoadingProgress = newProgress
                        }
                      }

                      webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                          view: WebView?,
                          request: WebResourceRequest?,
                        ): Boolean {
                          val target = request?.url?.toString() ?: return false
                          if (target.startsWith("http://", ignoreCase = true) ||
                            target.startsWith("https://", ignoreCase = true)
                          ) {
                            return StoreUrlUtils.isAppStoreRedirectUrl(target)
                          }
                          if (target.startsWith("intent://", ignoreCase = true)) {
                            val fallback = StoreUrlUtils.extractIntentFallbackUrl(target)
                            if (!fallback.isNullOrBlank() && fallback != lastIntentFallback) {
                              lastIntentFallback = fallback
                              view?.loadUrl(fallback)
                              return true
                            }
                          }
                          if ((target.startsWith("flipkart://", ignoreCase = true) ||
                              target.startsWith("intent://", ignoreCase = true)) &&
                            (view?.url.isNullOrBlank() || view?.url == "about:blank")
                          ) {
                            val fallbackHome = SupportedStore.fromUrl(activeUrl)?.homeUrl ?: "https://www.flipkart.com"
                            if (fallbackHome != lastIntentFallback) {
                              lastIntentFallback = fallbackHome
                              view?.loadUrl(fallbackHome)
                            }
                          }
                          return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                          if (!url.isNullOrBlank() &&
                            (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))
                          ) {
                            parseWarning = null
                            urlInput = url
                            activeUrl = url
                          }
                        }

                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                          if (!url.isNullOrBlank() &&
                            (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))
                          ) {
                            urlInput = url
                            activeUrl = url
                          }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                          view?.evaluateJavascript(SelectorScript.buildPickerScript(pickerMode), null)
                        }

                        override fun onReceivedError(
                          view: WebView?,
                          request: WebResourceRequest?,
                          error: WebResourceError?,
                        ) {
                          if (request?.isForMainFrame != true) return
                          val code = error?.errorCode ?: 0
                          if (code == -3) return // net::ERR_ABORTED (superseded by redirect)
                          val reqUrl = request.url?.toString() ?: activeUrl
                          if (!autoDesktopFallbackTried && SupportedStore.fromUrl(reqUrl)?.prefersDesktopHttp == true) {
                            autoDesktopFallbackTried = true
                            desktopMode = true
                            view?.settings?.userAgentString = PriceFetcher.DESKTOP_CHROME_UA
                            view?.loadUrl(reqUrl)
                            return
                          }
                          parseWarning = "Page failed to load (${error?.description ?: "network error"}). Try Desktop/Mobile toggle or Reload."
                        }

                        override fun onReceivedHttpError(
                          view: WebView?,
                          request: WebResourceRequest?,
                          errorResponse: WebResourceResponse?,
                        ) {
                          if (request?.isForMainFrame != true) return
                          val status = errorResponse?.statusCode ?: 0
                          if (status < 400) return
                          val reqUrl = request.url?.toString() ?: activeUrl
                          if (!autoDesktopFallbackTried && SupportedStore.fromUrl(reqUrl)?.prefersDesktopHttp == true) {
                            autoDesktopFallbackTried = true
                            desktopMode = true
                            view?.settings?.userAgentString = PriceFetcher.DESKTOP_CHROME_UA
                            view?.loadUrl(reqUrl)
                            return
                          }
                          if (status == 403 || status == 429 || status >= 500) {
                            parseWarning = "Store returned HTTP $status. Try switching Mobile/Desktop mode or reloading."
                          }
                        }

                        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                          parseWarning = "Browser renderer restarted. Tap Reload to continue."
                          return true
                        }
                      }

                      webViewRef = this
                      if (activeUrl.isNotBlank()) {
                        loadUrl(activeUrl)
                      }
                    }
                  },
                  update = { view ->
                    if (view.url == null && activeUrl.isNotBlank()) {
                      view.loadUrl(activeUrl)
                    }
                  },
                  onRelease = { view ->
                    runCatching {
                      view.stopLoading()
                      view.destroy()
                    }
                    if (webViewRef === view) {
                      webViewRef = null
                    }
                  },
                )
              }
            }
          }
        }
      }
    }
  }

  val currentPicked = pickedElement
  if (currentPicked != null) {
    ConfirmTrackBottomSheet(
      picked = currentPicked,
      existingProduct = existingProduct,
      defaultIntervalMinutes = repo.settings.value.defaultIntervalMinutes,
      onDismiss = { pickedElement = null },
      onPickManually = if (currentPicked.autoDetectedStore != null && stage != PickerStage.WEBVIEW_PICKER) {
        {
          pickedElement = null
          stage = PickerStage.WEBVIEW_PICKER
          webViewRef?.loadUrl(currentPicked.url)
        }
      } else null,
      onSave = { savedProduct ->
        scope.launch {
          val id = if (existingProduct != null) {
            repo.updateProduct(savedProduct)
            savedProduct.id
          } else {
            repo.addTrackedProduct(savedProduct, initialSource = currentPicked.initialSource)
          }
          pickedElement = null
          onSaved(id)
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UrlEntryHub(
  urlInput: String,
  onUrlInputChange: (String) -> Unit,
  clipboardCandidate: String,
  onSubmitUrl: (String) -> Unit,
  onPasteClipboard: () -> Unit,
  onBrowseStore: (String) -> Unit,
) {
  val isDark = PriceColor.isDark

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .navigationBarsPadding()
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // ── Hero Auto-Track Input Card ──────────────────────────────────────────
    Card(
      shape = MaterialTheme.shapes.extraLarge,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(44.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(22.dp))
            }
          }
          Column {
            Text(
              text = "Smart Auto-Track",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Auto-reads price on Indian stores; opens interactive Tap-to-Track for all other websites.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        OutlinedTextField(
          value = urlInput,
          onValueChange = onUrlInputChange,
          placeholder = { Text("Paste Flipkart, Amazon, Myntra or any link…") },
          singleLine = true,
          shape = CircleShape,
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier.fillMaxWidth(),
          trailingIcon = {
            if (urlInput.isNotBlank()) {
              IconButton(onClick = { onUrlInputChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear")
              }
            }
          },
          keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Go,
          ),
          keyboardActions = KeyboardActions(
            onGo = { onSubmitUrl(urlInput) }
          ),
        )

        val btnHeight = ButtonDefaults.MediumContainerHeight
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = onPasteClipboard,
            shapes = ButtonDefaults.shapesFor(btnHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(btnHeight, hasStartIcon = true),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = btnHeight),
          ) {
            Icon(
              Icons.Rounded.ContentPaste,
              contentDescription = null,
              modifier = Modifier.size(ButtonDefaults.iconSizeFor(btnHeight)),
            )
            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(btnHeight)))
            Text("Paste", fontWeight = FontWeight.SemiBold)
          }

          Button(
            onClick = { onSubmitUrl(urlInput) },
            enabled = urlInput.isNotBlank(),
            shapes = ButtonDefaults.shapesFor(btnHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(btnHeight, hasEndIcon = true),
            modifier = Modifier
              .weight(1.35f)
              .heightIn(min = btnHeight),
          ) {
            Text("Track Link", fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(btnHeight)))
            Icon(
              Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = null,
              modifier = Modifier.size(ButtonDefaults.iconSizeFor(btnHeight)),
            )
          }
        }
      }
    }

    // ── Clipboard Banner ────────────────────────────────────────────────────
    if (clipboardCandidate.isNotBlank()) {
      Card(
        onClick = { onSubmitUrl(clipboardCandidate) },
        shape = MaterialTheme.shapes.largeIncreased,
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Clipboard Link Detected",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = clipboardCandidate,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(Modifier.width(10.dp))
          Surface(
            color = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            shape = CircleShape,
          ) {
            Text(
              text = "Auto-Add",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
          }
        }
      }
    }

    // ── Quick Store Cards ───────────────────────────────────────────────────
    Text(
      text = "Supported Indian Stores",
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 4.dp),
    )

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      maxItemsInEachRow = 3,
    ) {
      SupportedStore.entries.forEach { store ->
        val brand = Color(store.brandColorHex).adaptiveForTheme(isDark)
        Card(
          onClick = { onBrowseStore(store.homeUrl) },
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
          modifier = Modifier.weight(1f),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = brand.copy(alpha = 0.16f),
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = store.shortCode,
                  color = brand,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.ExtraBold,
                )
              }
            }
            Text(
              text = store.displayName,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }

    // ── Universal Web Browser Card ──────────────────────────────────────────
    Card(
      onClick = { onBrowseStore("https://www.google.com") },
      shape = MaterialTheme.shapes.largeIncreased,
      colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.tertiary,
          contentColor = MaterialTheme.colorScheme.onTertiary,
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(22.dp))
          }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Browse Any Other Store",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Open Tap-to-Track browser for any website worldwide",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
          )
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AutoDetectingScreen(
  store: SupportedStore?,
  statusText: String,
  url: String,
  onSwitchToManual: () -> Unit,
) {
  val accent = if (store != null) Color(store.brandColorHex) else MaterialTheme.colorScheme.primary
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      shape = MaterialTheme.shapes.extraLarge,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        ExpressiveAutoDetectLoader(accentColor = accent)

        if (store != null) {
          StoreBrandBadge(storeHost = store.displayName, url = url)
        }

        Text(
          text = statusText,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
        Text(
          text = url,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
          onClick = onSwitchToManual,
          shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
        ) {
          Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Pick Manually Instead")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingWebPickerDock(
  pickerMode: Boolean,
  onPickerModeChange: (Boolean) -> Unit,
  supportedStore: SupportedStore?,
  onAutoGrabFromPage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val barBg by animateColorAsState(
    targetValue = if (pickerMode) {
      MaterialTheme.colorScheme.secondaryContainer
    } else {
      MaterialTheme.colorScheme.surfaceContainerHigh
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "pickerToolbarColor",
  )
  val barFg by animateColorAsState(
    targetValue = if (pickerMode) {
      MaterialTheme.colorScheme.onSecondaryContainer
    } else {
      MaterialTheme.colorScheme.onSurface
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "pickerToolbarFg",
  )

  val sizeSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()
  val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

  Surface(
    shape = CircleShape,
    color = barBg,
    contentColor = barFg,
    tonalElevation = 3.dp,
    shadowElevation = 4.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    modifier = modifier.height(62.dp),
  ) {
    Row(
      modifier = Modifier.padding(6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier
          .height(50.dp)
          .clip(CircleShape)
          .clickable { onPickerModeChange(!pickerMode) }
          .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.TouchApp,
          contentDescription = null,
          tint = barFg,
          modifier = Modifier.size(20.dp),
        )
        Column(verticalArrangement = Arrangement.Center) {
          Text(
            text = if (pickerMode) "Tap price now" else "Tap-to-Track",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
          )
          Text(
            text = if (pickerMode) "Tap again to pause" else "Switch ON when ready",
            style = MaterialTheme.typography.labelSmall,
            color = barFg.copy(alpha = 0.78f),
            maxLines = 1,
            softWrap = false,
          )
        }
        Switch(
          checked = pickerMode,
          onCheckedChange = onPickerModeChange,
        )
      }

      AnimatedVisibility(
        visible = supportedStore != null,
        enter = expandHorizontally(sizeSpec) + fadeIn(fadeSpec),
        exit = shrinkHorizontally(sizeSpec) + fadeOut(fadeSpec),
      ) {
        val autoInteraction = remember { MutableInteractionSource() }
        Surface(
          onClick = onAutoGrabFromPage,
          interactionSource = autoInteraction,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier
            .height(50.dp)
            .expressivePressBounce(autoInteraction, targetScale = 0.94f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = "Auto-Grab Price", modifier = Modifier.size(18.dp))
            Text("Auto", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalLayoutApi::class,
)
@Composable
private fun ConfirmTrackBottomSheet(
  picked: PickedElement,
  existingProduct: TrackedProduct?,
  defaultIntervalMinutes: Int,
  onDismiss: () -> Unit,
  onPickManually: (() -> Unit)?,
  onSave: (TrackedProduct) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var title by remember { mutableStateOf(existingProduct?.title ?: picked.title) }
  var targetPriceText by remember {
    mutableStateOf(existingProduct?.targetPrice?.toString() ?: "")
  }
  var dropThreshold by remember { mutableStateOf(existingProduct?.dropThresholdPercent ?: 0.0) }
  var intervalMinutes by remember {
    mutableIntStateOf(existingProduct?.checkIntervalMinutes ?: defaultIntervalMinutes)
  }
  var showAdvancedRules by remember { mutableStateOf(false) }
  var notifyOnDrop by remember { mutableStateOf(existingProduct?.notifyOnDrop ?: true) }
  var notifyOnTarget by remember { mutableStateOf(existingProduct?.notifyOnTarget ?: true) }
  var notifyOnStock by remember { mutableStateOf(existingProduct?.notifyOnStock ?: true) }
  var notifyOnIncrease by remember { mutableStateOf(existingProduct?.notifyOnIncrease ?: false) }

  val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
  val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.largeIncreased,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.size(64.dp),
          ) {
            if (!picked.imageUrl.isNullOrBlank()) {
              AsyncImage(
                model = picked.imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ShoppingBag, contentDescription = null)
              }
            }
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              StoreBrandBadge(
                storeHost = Uri.parse(picked.url).host ?: "store",
                url = picked.url,
              )
              Surface(
                color = PriceColor.dropContainer,
                contentColor = PriceColor.onDropContainer,
                shape = CircleShape,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(12.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = if (picked.autoDetectedStore != null) "Auto" else "Picked",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
            Text(
              text = PriceParser.formatPrice(picked.amount, picked.currencySymbol),
              style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              text = if (picked.inStock) "In Stock" else "Currently Out of Stock",
              style = MaterialTheme.typography.labelSmall,
              color = if (picked.inStock) PriceColor.drop else PriceColor.rise,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Product Name") },
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      )

      OutlinedTextField(
        value = targetPriceText,
        onValueChange = { targetPriceText = it },
        label = { Text("Target Price (optional, ${picked.currencySymbol})") },
        placeholder = { Text("Alert me when price <= target") },
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
      )

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          "Minimum Drop to Notify",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExpressiveConnectedToggleRow(
          options = listOf(0.0, 5.0, 10.0, 20.0),
          selected = dropThreshold,
          labelOf = { pct -> if (pct == 0.0) "Any" else "${pct.toInt()}%+" },
          onSelect = { dropThreshold = it },
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          "Check Interval",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExpressiveIntervalSelector(
          selectedMinutes = intervalMinutes,
          onSelectMinutes = { intervalMinutes = it },
        )
      }

      Column {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { showAdvancedRules = !showAdvancedRules }
            .padding(vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            "Alert Triggers",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Icon(
            imageVector = if (showAdvancedRules) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        AnimatedVisibility(
          visible = showAdvancedRules,
          enter = expandVertically(spatialSpec) + fadeIn(fadeSpec),
          exit = shrinkVertically(spatialSpec) + fadeOut(fadeSpec),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Notify on Price Drop")
              Switch(checked = notifyOnDrop, onCheckedChange = { notifyOnDrop = it })
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Notify on Target Price")
              Switch(checked = notifyOnTarget, onCheckedChange = { notifyOnTarget = it })
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Notify on Back in Stock")
              Switch(checked = notifyOnStock, onCheckedChange = { notifyOnStock = it })
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Notify on Price Increase")
              Switch(checked = notifyOnIncrease, onCheckedChange = { notifyOnIncrease = it })
            }
          }
        }
      }

      val saveHeight = ButtonDefaults.MediumContainerHeight
      Button(
        onClick = {
          val host = Uri.parse(picked.url).host ?: "store"
          val targetVal = targetPriceText.toDoubleOrNull()?.takeIf { it > 0.0 }
          val product = if (existingProduct != null) {
            existingProduct.copy(
              title = title.ifBlank { existingProduct.title },
              url = picked.url,
              storeHost = host,
              imageUrl = existingProduct.imageUrl ?: picked.imageUrl,
              currencySymbol = picked.currencySymbol,
              currentPrice = picked.amount,
              lowestPrice = minOf(existingProduct.lowestPrice, picked.amount),
              highestPrice = maxOf(existingProduct.highestPrice, picked.amount),
              inStock = picked.inStock,
              targetPrice = targetVal,
              dropThresholdPercent = dropThreshold,
              notifyOnDrop = notifyOnDrop,
              notifyOnIncrease = notifyOnIncrease,
              notifyOnTarget = notifyOnTarget,
              notifyOnStock = notifyOnStock,
              primarySelector = picked.primarySelector,
              fallbackSelectors = picked.fallbackSelectors,
              anchorText = picked.anchorText,
              checkIntervalMinutes = intervalMinutes,
              lastError = null,
            )
          } else {
            TrackedProduct(
              title = title.ifBlank { host },
              url = picked.url,
              storeHost = host,
              imageUrl = picked.imageUrl,
              currencySymbol = picked.currencySymbol,
              currentPrice = picked.amount,
              initialPrice = picked.amount,
              lowestPrice = picked.amount,
              highestPrice = picked.amount,
              inStock = picked.inStock,
              targetPrice = targetVal,
              dropThresholdPercent = dropThreshold,
              notifyOnDrop = notifyOnDrop,
              notifyOnIncrease = notifyOnIncrease,
              notifyOnTarget = notifyOnTarget,
              notifyOnStock = notifyOnStock,
              primarySelector = picked.primarySelector,
              fallbackSelectors = picked.fallbackSelectors,
              anchorText = picked.anchorText,
              checkIntervalMinutes = intervalMinutes,
            )
          }
          onSave(product)
        },
        shapes = ButtonDefaults.shapesFor(saveHeight),
        contentPadding = ButtonDefaults.contentPaddingFor(saveHeight),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = saveHeight),
      ) {
        Text(
          text = if (existingProduct != null) "Update Tracker" else "Start Tracking",
          style = ButtonDefaults.textStyleFor(saveHeight),
          fontWeight = FontWeight.Bold,
        )
      }

      if (onPickManually != null) {
        TextButton(
          onClick = onPickManually,
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        ) {
          Text("Wrong variant? Pick manually on page")
        }
      } else {
        Spacer(Modifier.height(12.dp))
      }
    }
  }
}

fun normalizeUrlInput(raw: String): String = StoreUrlUtils.normalizeUrlInput(raw)

fun extractFirstUrl(text: String): String = StoreUrlUtils.extractFirstUrl(text)
