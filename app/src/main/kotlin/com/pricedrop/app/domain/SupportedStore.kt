package com.pricedrop.app.domain

import java.net.URLDecoder
import java.util.Locale

enum class SupportedStore(
  val id: String,
  val displayName: String,
  val shortCode: String,
  val brandColorHex: Long,
  val homeUrl: String,
  val domains: List<String>,
  val shortDomains: List<String> = emptyList(),
  val prefersDesktopHttp: Boolean = false,
  val priceSelectors: List<String>,
  val titleSelectors: List<String>,
  val imageSelectors: List<String>,
  val outOfStockSelectors: List<String> = emptyList(),
) {
  FLIPKART(
    id = "flipkart",
    displayName = "Flipkart",
    shortCode = "FK",
    brandColorHex = 0xFF2874F0,
    homeUrl = "https://www.flipkart.com",
    domains = listOf("flipkart.com", "flipkart.in", "shopsy.in"),
    shortDomains = listOf("dl.flipkart.com", "fkrt.it", "fkrt.cc"),
    prefersDesktopHttp = true,
    priceSelectors = listOf(
      "div.Nx9bqj.CxhGGd",
      "div.Nx9bqj._4b5DiR",
      "div.hl05eU div.Nx9bqj",
      "div.Nx9bqj",
      "div._30jeq3._16Jk6d",
      "div._30jeq3",
      "span._30jeq3",
      "[data-testid='price']",
    ),
    titleSelectors = listOf(
      "h1.C7fEHH span.VU-ZEz",
      "h1._6EBuvT span.VU-ZEz",
      "span.VU-ZEz",
      "span.B_NuCI",
      "h1",
    ),
    imageSelectors = listOf(
      "img.DByuf4.IZexXJ.jLEJ7H",
      "img._396cs4._2amPTt._3qGmMb",
      "img.DByuf4",
      "img[src*='rukminim']",
    ),
    outOfStockSelectors = listOf(
      "div.Z8JjpR",
      "div._16FRp0",
      "button._2KpZ6l._2U9uOA._3v1-ww",
    ),
  ),
  AMAZON(
    id = "amazon",
    displayName = "Amazon",
    shortCode = "AZ",
    brandColorHex = 0xFFFF9900,
    homeUrl = "https://www.amazon.in",
    domains = listOf("amazon.in", "amazon.com", "amazon.co.uk"),
    shortDomains = listOf("amzn.in", "amzn.to", "amzn.eu", "a.co"),
    prefersDesktopHttp = true,
    priceSelectors = listOf(
      "#corePriceDisplay_desktop_feature_div .priceToPay .a-offscreen",
      "#corePriceDisplay_desktop_feature_div .priceToPay",
      "#corePrice_feature_div .priceToPay .a-offscreen",
      "#corePrice_feature_div .priceToPay",
      "#corePrice_desktop .apexPriceToPay .a-offscreen",
      ".apexPriceToPay .a-offscreen",
      "#corePriceDisplay_mobile_feature_div .priceToPay .a-offscreen",
      "#corePrice_mobile_feature_div .priceToPay .a-offscreen",
      "#priceblock_dealprice",
      "#priceblock_ourprice",
      "#priceblock_saleprice",
      "#tp_price_block_total_price_ww .a-offscreen",
      ".a-price:not(.a-text-price) .a-offscreen",
    ),
    titleSelectors = listOf(
      "#productTitle",
      "#title",
      "h1#title span",
    ),
    imageSelectors = listOf(
      "#landingImage",
      "#imgBlkFront",
      "img#main-image",
    ),
    outOfStockSelectors = listOf(
      "#availability",
      "#outOfStock",
    ),
  ),
  MYNTRA(
    id = "myntra",
    displayName = "Myntra",
    shortCode = "MY",
    brandColorHex = 0xFFFF3F6C,
    homeUrl = "https://www.myntra.com",
    domains = listOf("myntra.com"),
    shortDomains = listOf("myntr.it"),
    prefersDesktopHttp = true,
    priceSelectors = listOf(
      "span.pdp-price strong",
      ".pdp-price strong",
      "span.pdp-price",
      ".pdp-discount-container .pdp-price",
    ),
    titleSelectors = listOf(
      "h1.pdp-title",
      "h1.pdp-name",
      "h1",
    ),
    imageSelectors = listOf(
      ".image-grid-image",
      "img[src*='assets.myntassets.com']",
    ),
    outOfStockSelectors = listOf(
      ".size-buttons-out-of-stock",
      ".pdp-out-of-stock",
    ),
  ),
  AJIO(
    id = "ajio",
    displayName = "Ajio",
    shortCode = "AJ",
    brandColorHex = 0xFF2C4152,
    homeUrl = "https://www.ajio.com",
    domains = listOf("ajio.com", "luxe.ajio.com"),
    shortDomains = listOf("ajio.in"),
    prefersDesktopHttp = true,
    priceSelectors = listOf(
      ".prod-sp",
      ".prod-price-sec .prod-sp",
      ".pdp-price",
      "[data-qa='prod-price']",
    ),
    titleSelectors = listOf(
      "h1.prod-name",
      ".brand-name",
      "h1",
    ),
    imageSelectors = listOf(
      "img.rilrtl-lazy-img.img-alignment",
      "img[src*='assets.ajio.com']",
    ),
  ),
  MEESHO(
    id = "meesho",
    displayName = "Meesho",
    shortCode = "ME",
    brandColorHex = 0xFF9F2089,
    homeUrl = "https://www.meesho.com",
    domains = listOf("meesho.com"),
    shortDomains = emptyList(),
    prefersDesktopHttp = false,
    priceSelectors = listOf(
      "[data-testid='pdp-price']",
      "h4[class*='Price']",
      "h4[class*='sc-']",
      "[class*='ProductPrice']",
    ),
    titleSelectors = listOf(
      "span[class*='ProductTitle']",
      "h1",
    ),
    imageSelectors = listOf(
      "img[src*='images.meesho.com']",
    ),
  ),
  NYKAA(
    id = "nykaa",
    displayName = "Nykaa",
    shortCode = "NY",
    brandColorHex = 0xFFFC2779,
    homeUrl = "https://www.nykaa.com",
    domains = listOf("nykaa.com", "nykaafashion.com", "nykaaman.com"),
    shortDomains = listOf("nyk0.page.link"),
    prefersDesktopHttp = true,
    priceSelectors = listOf(
      "span.css-1jczs19",
      "[class*='offerPrice']",
      "[data-testid='price']",
      ".post-card__content-price-offer",
    ),
    titleSelectors = listOf(
      "h1.css-1gc4x7i",
      "h1",
    ),
    imageSelectors = listOf(
      "img[src*='images-static.nykaa.com']",
    ),
  ),
  CROMA(
    id = "croma",
    displayName = "Croma",
    shortCode = "CR",
    brandColorHex = 0xFF00B5B8,
    homeUrl = "https://www.croma.com",
    domains = listOf("croma.com"),
    shortDomains = emptyList(),
    prefersDesktopHttp = true,
    priceSelectors = listOf(
      "#pdp-product-price",
      "[data-testid='new-price']",
      ".new-price .amount",
      ".pdp-cp-price",
    ),
    titleSelectors = listOf(
      "h1.pd-title",
      "h1",
    ),
    imageSelectors = listOf(
      "img[src*='media-ik.croma.com']",
      "img[src*='media.croma.com']",
    ),
  ),
  TATA_CLIQ(
    id = "tatacliq",
    displayName = "Tata CLiQ",
    shortCode = "TQ",
    brandColorHex = 0xFFDA1C5C,
    homeUrl = "https://www.tatacliq.com",
    domains = listOf("tatacliq.com", "luxury.tatacliq.com"),
    shortDomains = emptyList(),
    prefersDesktopHttp = true,
    priceSelectors = listOf(
      "[class*='ProductDetailsMain__price'] h3",
      "[class*='ProductDetailsMain__price']",
      "[data-test='pdp-price']",
      ".ProductDetailsMain__price",
    ),
    titleSelectors = listOf(
      "[class*='ProductDetailsMain__productName']",
      "h1",
    ),
    imageSelectors = listOf(
      "img[src*='assets.tatacliq.com']",
    ),
  ),
  RELIANCE_DIGITAL(
    id = "reliancedigital",
    displayName = "Reliance Digital",
    shortCode = "RD",
    brandColorHex = 0xFFE42529,
    homeUrl = "https://www.reliancedigital.in",
    domains = listOf("reliancedigital.in"),
    shortDomains = emptyList(),
    prefersDesktopHttp = true,
    priceSelectors = listOf(
      ".pdp__offerPrice",
      "li.pdp__priceSection__priceListText span",
      "[class*='pdp__offerPrice']",
      "[data-testid='pdp-price']",
    ),
    titleSelectors = listOf(
      "h1.pdp__title",
      "h1",
    ),
    imageSelectors = listOf(
      "img[src*='reliancedigital.in/medias']",
    ),
  );

  companion object {
    private val generalShortDomains = setOf(
      "bit.ly",
      "tinyurl.com",
      "t.co",
      "goo.gl",
      "rb.gy",
      "cutt.ly",
    )

    fun fromUrl(url: String?): SupportedStore? {
      if (url.isNullOrBlank()) return null
      val host = extractHost(url) ?: return null
      return entries.firstOrNull { store ->
        store.domains.any { matchesDomain(host, it) } ||
          store.shortDomains.any { matchesDomain(host, it) }
      }
    }

    fun isShortLink(url: String): Boolean {
      val host = extractHost(url) ?: return false
      if (generalShortDomains.any { matchesDomain(host, it) }) return true
      return entries.any { store ->
        store.shortDomains.any { matchesDomain(host, it) }
      }
    }

    fun extractHost(url: String): String? {
      val normalized = StoreUrlUtils.normalizeUrlInput(url)
      return runCatching {
        java.net.URI(normalized).host?.lowercase(Locale.ROOT)?.removePrefix("www.")
      }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun matchesDomain(host: String, domain: String): Boolean {
      val cleanDomain = domain.lowercase(Locale.ROOT).removePrefix("www.")
      return host == cleanDomain || host.endsWith(".$cleanDomain")
    }
  }
}

object StoreUrlUtils {
  private val trackingQueryParams = setOf(
    "utm_source",
    "utm_medium",
    "utm_campaign",
    "utm_term",
    "utm_content",
    "affid",
    "affExtParam1",
    "affExtParam2",
    "cmpid",
    "otracker",
    "otracker1",
    "ssid",
    "fm",
    "iid",
    "ppt",
    "ppn",
    "qH",
    "sattr",
    "st",
    "pageUID",
    "pf_rd_p",
    "pf_rd_r",
    "pf_rd_s",
    "pf_rd_t",
    "pf_rd_i",
    "pf_rd_m",
    "pd_rd_w",
    "pd_rd_wg",
    "pd_rd_r",
    "pd_rd_i",
    "qid",
    "sr",
    "dib",
    "dib_tag",
    "ref_",
    "gclid",
    "fbclid",
    "ef_id",
  )

  fun extractFirstUrl(text: String): String {
    val match = Regex("""https?://\S+""", RegexOption.IGNORE_CASE).find(text)
    return match?.value
      ?.trimEnd('.', ',', ')', ']', '>', '"', '\'', '”', ';')
      .orEmpty()
  }

  fun normalizeUrlInput(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val extracted = extractFirstUrl(trimmed)
    val candidate = extracted.ifBlank { trimmed }
    return if (
      candidate.startsWith("http://", ignoreCase = true) ||
      candidate.startsWith("https://", ignoreCase = true)
    ) {
      candidate
    } else {
      "https://$candidate"
    }
  }

  fun canonicalizeProductUrl(rawUrl: String): String {
    val normalized = normalizeUrlInput(rawUrl)
    if (normalized.isBlank()) return ""
    val uri = runCatching { java.net.URI(normalized) }.getOrNull() ?: return normalized
    val host = uri.host?.lowercase(Locale.ROOT) ?: return normalized

    // Convert Flipkart deep-link / mobile host into clean canonical web host
    val targetHost = when {
      host == "dl.flipkart.com" && (uri.path.orEmpty().startsWith("/dl/") || uri.path.orEmpty().contains("/p/")) ->
        "www.flipkart.com"
      host == "m.flipkart.com" -> "www.flipkart.com"
      else -> host
    }
    val rawPath = if (host == "dl.flipkart.com" && uri.path.orEmpty().startsWith("/dl/")) {
      uri.path.removePrefix("/dl")
    } else {
      uri.path.orEmpty()
    }

    // Amazon clean /dp/ASIN canonicalization when ASIN is obvious
    if (targetHost.contains("amazon.")) {
      val asinMatch = Regex("""/(?:dp|gp/product)/([A-Z0-9]{10})(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
        .find(rawPath)
      if (asinMatch != null) {
        val asin = asinMatch.groupValues[1].uppercase(Locale.ROOT)
        return "https://$targetHost/dp/$asin"
      }
    }

    val query = uri.rawQuery
    val keptQuery = if (!query.isNullOrBlank()) {
      query.split("&")
        .filter { pair ->
          val key = pair.substringBefore("=").lowercase(Locale.ROOT)
          key.isNotBlank() && !trackingQueryParams.any { it.equals(key, ignoreCase = true) }
        }
        .joinToString("&")
    } else {
      ""
    }

    return buildString {
      append(uri.scheme ?: "https")
      append("://")
      append(targetHost)
      if (uri.port != -1) {
        append(":").append(uri.port)
      }
      append(rawPath)
      if (keptQuery.isNotBlank()) {
        append("?").append(keptQuery)
      }
    }
  }

  fun extractIntentFallbackUrl(intentUriString: String): String? {
    if (!intentUriString.startsWith("intent://", ignoreCase = true)) return null
    val marker = "S.browser_fallback_url="
    val idx = intentUriString.indexOf(marker, ignoreCase = true)
    if (idx >= 0) {
      val start = idx + marker.length
      val end = intentUriString.indexOf(';', start).let { if (it == -1) intentUriString.length else it }
      val encoded = intentUriString.substring(start, end)
      val decoded = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull()
      if (!decoded.isNullOrBlank() &&
        (decoded.startsWith("http://", ignoreCase = true) || decoded.startsWith("https://", ignoreCase = true)) &&
        !isAppStoreRedirectUrl(decoded)
      ) {
        return decoded
      }
    }
    // Fallback: rebuild http/https URL from intent://host/path#Intent;scheme=https;...
    val withoutPrefix = intentUriString.replaceFirst(Regex("^intent://", RegexOption.IGNORE_CASE), "")
    val beforeHash = withoutPrefix.substringBefore("#Intent")
    if (beforeHash.isNotBlank()) {
      when {
        intentUriString.contains("scheme=https", ignoreCase = true) -> {
          val rebuilt = "https://$beforeHash"
          if (!isAppStoreRedirectUrl(rebuilt)) return rebuilt
        }
        intentUriString.contains("scheme=http", ignoreCase = true) -> {
          val rebuilt = "http://$beforeHash"
          if (!isAppStoreRedirectUrl(rebuilt)) return rebuilt
        }
      }
    }
    return null
  }

  fun isAppStoreRedirectUrl(url: String): Boolean {
    val lower = url.lowercase(Locale.ROOT)
    return lower.contains("play.google.com/store/apps") ||
      lower.contains("market.android.com") ||
      lower.contains("apps.apple.com")
  }

  fun isStoreHomePage(url: String): Boolean {
    val normalized = normalizeUrlInput(url)
    if (normalized.isBlank()) return false
    val uri = runCatching { java.net.URI(normalized) }.getOrNull() ?: return false
    val path = uri.path.orEmpty().trim('/')
    return path.isEmpty() && uri.rawQuery.isNullOrBlank() && !SupportedStore.isShortLink(normalized)
  }

  fun cleanWebViewUserAgent(defaultUa: String): String {
    // Removing '; wv' prevents Indian shopping sites (Flipkart/Myntra/Amazon) from serving app-redirect walls
    return defaultUa
      .replace(Regex(""";\s*wv\b"""), "")
      .replace(Regex("""Version/\d+(?:\.\d+)*\s*"""), "")
      .trim()
  }
}
