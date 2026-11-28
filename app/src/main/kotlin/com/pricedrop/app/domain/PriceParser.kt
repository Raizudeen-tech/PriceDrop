package com.pricedrop.app.domain

import com.pricedrop.app.data.model.AlertType
import com.pricedrop.app.data.model.PriceSource
import com.pricedrop.app.data.model.TrackedProduct
import java.text.NumberFormat
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class ParsedPrice(
  val amount: Double,
  val currencySymbol: String,
  val rawText: String,
)

sealed interface ExtractionOutcome {
  data class Success(
    val price: Double,
    val currencySymbol: String,
    val inStock: Boolean,
    val source: PriceSource,
    val healedSelector: String? = null,
    val titleHint: String? = null,
    val imageUrlHint: String? = null,
    val resolvedUrlHint: String? = null,
    val needsVerification: Boolean = false,
  ) : ExtractionOutcome

  data class Blocked(val reason: String) : ExtractionOutcome

  data class NeedsWebView(val reason: String) : ExtractionOutcome

  data class NetworkUnavailable(val reason: String) : ExtractionOutcome

  data class Failed(val reason: String) : ExtractionOutcome
}

data class AlertCandidate(
  val type: AlertType,
  val oldPrice: Double,
  val newPrice: Double,
  val message: String,
)

object PriceParser {
  private val json = Json { ignoreUnknownKeys = true }

  private val currencyMap = linkedMapOf(
    "₹" to "₹",
    "Rs." to "₹",
    "Rs" to "₹",
    "INR" to "₹",
    "€" to "€",
    "EUR" to "€",
    "£" to "£",
    "GBP" to "£",
    "¥" to "¥",
    "JPY" to "¥",
    "₩" to "₩",
    "CHF" to "CHF ",
    "CA$" to "CA$",
    "CAD" to "CA$",
    "A$" to "A$",
    "AUD" to "A$",
    "US$" to "$",
    "USD" to "$",
    "$" to "$",
  )

  private val outOfStockPatterns = listOf(
    "out of stock",
    "currently unavailable",
    "sold out",
    "temporarily out of stock",
    "outofstock",
    "notify me when available",
    "no longer available",
    "coming soon",
    "currently out of stock",
  )

  private val botBlockMarkers = listOf(
    "cf-browser-verification",
    "challenge-platform",
    "just a moment...",
    "attention required! | cloudflare",
    "verify you are human",
    "are you a human",
    "g-recaptcha",
    "h-captcha",
    "px-captcha",
    "robot or human",
    "enter the characters you see below",
    "sorry, we just need to make sure you're not a robot",
    "/errors/validatecaptcha",
  )

  fun formatPrice(amount: Double, currencySymbol: String): String {
    val showDecimals = !(amount % 1.0 == 0.0 && amount >= 100)
    if (currencySymbol == "₹") {
      return "$currencySymbol${formatIndianNumber(amount, showDecimals)}"
    }
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
      minimumFractionDigits = if (showDecimals) 2 else 0
      maximumFractionDigits = 2
    }
    return "$currencySymbol${nf.format(amount)}"
  }

  private fun formatIndianNumber(amount: Double, showDecimals: Boolean): String {
    val rounded = kotlin.math.round(amount * 100.0).toLong()
    val intPart = rounded / 100L
    val fracPart = (rounded % 100L).toInt()
    val intStr = intPart.toString()
    val grouped = if (intStr.length <= 3) {
      intStr
    } else {
      val lastThree = intStr.takeLast(3)
      val prefix = intStr.dropLast(3)
      val pairs = prefix.reversed().chunked(2).joinToString(",").reversed()
      "$pairs,$lastThree"
    }
    return if (showDecimals) {
      String.format(Locale.US, "%s.%02d", grouped, fracPart)
    } else {
      grouped
    }
  }

  fun parsePriceText(raw: String, defaultCurrencySymbol: String = "$"): ParsedPrice? {
    val cleaned = raw.replace('\u00A0', ' ').trim()
    if (cleaned.isEmpty()) return null

    val matchedCurrency = currencyMap.entries.firstOrNull { (key, _) ->
      cleaned.contains(key, ignoreCase = key.length > 1)
    }
    val symbol = matchedCurrency?.value ?: defaultCurrencySymbol

    // Support Indian grouping (1,19,990), Western grouping with >=1 separator (1,299.99 / 1.299,50), and ungrouped numbers (1899 / 1899.00)
    val numPattern = """(\d{1,2}(?:,\d{2})+,\d{3}(?:[.,]\d{1,2})?(?!\d)|\d{1,3}(?:[.,\s]\d{3})+(?:[.,]\d{1,2})?(?!\d)|\d+(?:[.,]\d{1,2})?)"""
    val match = if (matchedCurrency != null) {
      val escapedKey = Regex.escape(matchedCurrency.key)
      val afterCurrency = Regex("""$escapedKey\s*$numPattern""", RegexOption.IGNORE_CASE).find(cleaned)
      val beforeCurrency = Regex("""$numPattern\s*$escapedKey""", RegexOption.IGNORE_CASE).find(cleaned)
      afterCurrency?.groupValues?.getOrNull(1)
        ?: beforeCurrency?.groupValues?.getOrNull(1)
        ?: Regex(numPattern).find(cleaned)?.value
    } else {
      Regex(numPattern).find(cleaned)?.value
    } ?: return null

    var numStr = match.replace(" ", "")
    val lastDot = numStr.lastIndexOf('.')
    val lastComma = numStr.lastIndexOf(',')

    val isIndianRupee = symbol == "₹"
    numStr = when {
      lastDot != -1 && lastComma != -1 -> {
        if (lastComma > lastDot) {
          // European: 1.299,50
          numStr.replace(".", "").replace(",", ".")
        } else {
          // US/IN: 1,299.50
          numStr.replace(",", "")
        }
      }
      lastComma != -1 -> {
        if (isIndianRupee) {
          // Indian prices are always whole rupees; commas are always thousands separators
          numStr.replace(",", "")
        } else {
          val decimals = numStr.length - lastComma - 1
          if (decimals == 1 || decimals == 2) {
            numStr.replace(",", ".")
          } else {
            numStr.replace(",", "")
          }
        }
      }
      lastDot != -1 -> {
        val dotCount = numStr.count { it == '.' }
        if (dotCount > 1) {
          numStr.replace(".", "")
        } else {
          numStr
        }
      }
      else -> numStr
    }

    val amount = numStr.toDoubleOrNull() ?: return null
    if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) return null
    return ParsedPrice(amount = amount, currencySymbol = symbol, rawText = cleaned)
  }

  fun detectOutOfStock(text: String): Boolean {
    val lower = text.lowercase(Locale.ROOT)
    return outOfStockPatterns.any { lower.contains(it) }
  }

  fun looksLikeBotBlock(html: String): Boolean {
    if (html.isBlank()) return false
    val lower = html.lowercase(Locale.ROOT)
    return botBlockMarkers.any { lower.contains(it) } && !lower.contains("\"@type\":\"product\"")
  }

  fun extractFromHtml(
    html: String,
    baseUrl: String,
    primarySelector: String,
    fallbackSelectors: List<String> = emptyList(),
    anchorText: String = "",
    previousPrice: Double? = null,
  ): ExtractionOutcome {
    if (looksLikeBotBlock(html)) {
      return ExtractionOutcome.Blocked("Site returned an anti-bot / CAPTCHA challenge")
    }

    val doc = Jsoup.parse(html, baseUrl)
    val store = SupportedStore.fromUrl(baseUrl)
    val ogImage = StoreExtractors.extractStoreImage(doc, store)
    val ogTitle = StoreExtractors.extractStoreTitle(doc, store)
    val structured = extractStructuredProduct(doc)

    // 1. Try explicit user-picked or saved CSS selectors (skipping "AUTO" sentinel)
    val selectors = (listOf(primarySelector) + fallbackSelectors)
      .map { it.trim() }
      .filter { it.isNotEmpty() && !it.equals("AUTO", ignoreCase = true) }
      .distinct()

    for (selector in selectors) {
      val el = runCatching { doc.selectFirst(selector) }.getOrNull() ?: continue
      val parsed = extractSelectorPrice(el, store)
      if (parsed != null) {
        val containerText = el.parent()?.text().orEmpty() + " " + el.text()
        val inStock = structured?.inStock ?: !detectOutOfStock(containerText)
        val suspicious = isSuspiciousJump(parsed.amount, previousPrice, structured?.price)
        return ExtractionOutcome.Success(
          price = parsed.amount,
          currencySymbol = parsed.currencySymbol,
          inStock = inStock,
          source = PriceSource.FAST_HTML,
          healedSelector = if (selector != primarySelector) selector else null,
          titleHint = ogTitle,
          imageUrlHint = ogImage,
          needsVerification = suspicious,
        )
      }
    }

    // 2. Store-specific embedded JSON state (Flipkart __INITIAL_STATE__, Myntra __myx, Ajio, Meesho, etc.)
    if (store != null) {
      val stateProduct = StoreExtractors.extractStoreState(doc, store)
      if (stateProduct != null) {
        val suspicious = isSuspiciousJump(stateProduct.price, previousPrice, structured?.price)
        return ExtractionOutcome.Success(
          price = stateProduct.price,
          currencySymbol = stateProduct.currencySymbol,
          inStock = stateProduct.inStock,
          source = stateProduct.source,
          healedSelector = stateProduct.matchedSelector,
          titleHint = stateProduct.title ?: ogTitle,
          imageUrlHint = stateProduct.imageUrl ?: ogImage,
          needsVerification = suspicious,
        )
      }
    }

    // 3. Structured JSON-LD / OpenGraph / Microdata
    if (structured != null) {
      val suspicious = isSuspiciousJump(structured.price, previousPrice, structured.price)
      return ExtractionOutcome.Success(
        price = structured.price,
        currencySymbol = structured.currencySymbol,
        inStock = structured.inStock,
        source = structured.source,
        titleHint = structured.title ?: ogTitle,
        imageUrlHint = structured.imageUrl ?: ogImage,
        needsVerification = suspicious,
      )
    }

    // 4. Store-specific CSS selectors (Flipkart .Nx9bqj, Amazon .priceToPay, Myntra .pdp-price, etc.)
    if (store != null) {
      val cssProduct = StoreExtractors.extractStoreCss(doc, store)
      if (cssProduct != null) {
        val suspicious = isSuspiciousJump(cssProduct.price, previousPrice, null)
        return ExtractionOutcome.Success(
          price = cssProduct.price,
          currencySymbol = cssProduct.currencySymbol,
          inStock = cssProduct.inStock,
          source = cssProduct.source,
          healedSelector = cssProduct.matchedSelector,
          titleHint = cssProduct.title ?: ogTitle,
          imageUrlHint = cssProduct.imageUrl ?: ogImage,
          needsVerification = suspicious,
        )
      }
    }

    // 5. Anchor text heuristic in DOM
    if (anchorText.isNotBlank()) {
      val anchorMatch = findByAnchorText(doc, anchorText)
      if (anchorMatch != null) {
        val suspicious = isSuspiciousJump(anchorMatch.first.amount, previousPrice, null)
        return ExtractionOutcome.Success(
          price = anchorMatch.first.amount,
          currencySymbol = anchorMatch.first.currencySymbol,
          inStock = !detectOutOfStock(doc.body().text().take(4000)),
          source = PriceSource.FAST_HTML,
          healedSelector = anchorMatch.second,
          titleHint = ogTitle,
          imageUrlHint = ogImage,
          needsVerification = suspicious,
        )
      }
    }

    return ExtractionOutcome.NeedsWebView(
      "Price element not found in static HTML; page likely requires JavaScript rendering"
    )
  }

  private fun extractSelectorPrice(el: Element, store: SupportedStore?): ParsedPrice? {
    if (store == SupportedStore.AMAZON) {
      val offscreen = el.selectFirst(".a-offscreen")?.text()
      if (!offscreen.isNullOrBlank()) {
        return parsePriceText(offscreen)
      }
      val whole = el.selectFirst(".a-price-whole")?.text()?.trimEnd('.')
      if (!whole.isNullOrBlank()) {
        val fraction = el.selectFirst(".a-price-fraction")?.text()
        val sym = el.selectFirst(".a-price-symbol")?.text().orEmpty().ifBlank { "₹" }
        val combined = if (!fraction.isNullOrBlank()) "$sym$whole.$fraction" else "$sym$whole"
        return parsePriceText(combined)
      }
    }
    val stripped = stripStrikethroughText(el)
    return parsePriceText(stripped, defaultCurrencySymbol = if (store != null) "₹" else "$")
  }

  private fun stripStrikethroughText(element: Element): String {
    val clone = element.clone()
    clone.select("del, s, strike, [style*=line-through], .yRaY8j, ._3I9_wc, .a-text-price").remove()
    return clone.text().ifBlank { element.text() }
  }

  private fun isSuspiciousJump(
    newPrice: Double,
    previousPrice: Double?,
    corroboratedStructuredPrice: Double?,
  ): Boolean {
    if (previousPrice == null || previousPrice <= 0.0) return false
    val ratio = newPrice / previousPrice
    val bigSwing = ratio < 0.25 || ratio > 4.0
    if (!bigSwing) return false
    if (corroboratedStructuredPrice != null) {
      val diff = kotlin.math.abs(corroboratedStructuredPrice - newPrice)
      if (diff <= newPrice * 0.02) return false
    }
    return true
  }

  private data class StructuredProduct(
    val price: Double,
    val currencySymbol: String,
    val inStock: Boolean,
    val source: PriceSource,
    val title: String? = null,
    val imageUrl: String? = null,
  )

  private fun extractStructuredProduct(doc: Document): StructuredProduct? {
    val scripts = doc.select("script[type=application/ld+json]")
    for (script in scripts) {
      val rawJson = script.data().trim()
      if (rawJson.isEmpty()) continue
      val parsed = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: continue
      val found = findProductOfferInJson(parsed)
      if (found != null) return found
    }

    val metaPrice = doc.selectFirst("meta[property=product:price:amount], meta[property=og:price:amount]")
      ?.attr("content")
    if (!metaPrice.isNullOrBlank()) {
      val metaCurrency = doc.selectFirst("meta[property=product:price:currency], meta[property=og:price:currency]")
        ?.attr("content").orEmpty()
      val parsed = parsePriceText("$metaCurrency $metaPrice")
      if (parsed != null) {
        val avail = doc.selectFirst("meta[property=product:availability], meta[property=og:availability]")
          ?.attr("content").orEmpty()
        return StructuredProduct(
          price = parsed.amount,
          currencySymbol = parsed.currencySymbol,
          inStock = !detectOutOfStock(avail),
          source = PriceSource.OPEN_GRAPH,
        )
      }
    }

    val microEl = doc.selectFirst("[itemprop=price]")
    if (microEl != null) {
      val raw = microEl.attr("content").ifBlank { microEl.text() }
      val cur = doc.selectFirst("[itemprop=priceCurrency]")?.attr("content").orEmpty()
      val parsed = parsePriceText("$cur $raw")
      if (parsed != null) {
        val avail = doc.selectFirst("[itemprop=availability]")?.let {
          it.attr("href").ifBlank { it.attr("content").ifBlank { it.text() } }
        }.orEmpty()
        return StructuredProduct(
          price = parsed.amount,
          currencySymbol = parsed.currencySymbol,
          inStock = !detectOutOfStock(avail),
          source = PriceSource.JSON_LD,
        )
      }
    }

    return null
  }

  private fun findProductOfferInJson(element: JsonElement): StructuredProduct? {
    when (element) {
      is JsonArray -> {
        for (item in element) {
          findProductOfferInJson(item)?.let { return it }
        }
      }
      is JsonObject -> {
        val type = (element["@type"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        if (type.contains("Product", ignoreCase = true) || element.containsKey("offers")) {
          val offers = element["offers"]
          if (offers != null) {
            extractOfferPrice(offers)?.let { offer ->
              val name = (element["name"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
              val img = extractImageFromJson(element["image"])
              return offer.copy(title = name, imageUrl = img)
            }
          }
        }
        val graph = element["@graph"]
        if (graph != null) {
          findProductOfferInJson(graph)?.let { return it }
        }
      }
      else -> Unit
    }
    return null
  }

  private fun extractImageFromJson(el: JsonElement?): String? = when (el) {
    is JsonPrimitive -> el.contentOrNull?.takeIf { it.startsWith("http", ignoreCase = true) }
      ?.let(StoreExtractors::cleanImageUrl)
    is JsonArray -> el.firstNotNullOfOrNull { extractImageFromJson(it) }
    is JsonObject -> (el["url"] as? JsonPrimitive)?.contentOrNull
      ?.takeIf { it.startsWith("http", ignoreCase = true) }
      ?.let(StoreExtractors::cleanImageUrl)
    else -> null
  }

  private fun extractOfferPrice(offers: JsonElement): StructuredProduct? {
    return when (offers) {
      is JsonArray -> offers.firstNotNullOfOrNull { extractOfferPrice(it) }
      is JsonObject -> {
        val nestedOffers = offers["offers"]
        if (nestedOffers != null) {
          extractOfferPrice(nestedOffers)?.let { return it }
        }
        val priceStr = (offers["price"] as? JsonPrimitive)?.contentOrNull
          ?: (offers["lowPrice"] as? JsonPrimitive)?.contentOrNull
          ?: (offers["highPrice"] as? JsonPrimitive)?.contentOrNull
        if (!priceStr.isNullOrBlank()) {
          val currency = (offers["priceCurrency"] as? JsonPrimitive)?.contentOrNull.orEmpty()
          val parsed = parsePriceText("$currency $priceStr")
          if (parsed != null) {
            val availability = (offers["availability"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            return StructuredProduct(
              price = parsed.amount,
              currencySymbol = parsed.currencySymbol,
              inStock = !detectOutOfStock(availability),
              source = PriceSource.JSON_LD,
            )
          }
        }
        null
      }
      else -> null
    }
  }

  private fun findByAnchorText(doc: Document, anchorText: String): Pair<ParsedPrice, String>? {
    val keywords = anchorText.split(Regex("\\s+"))
      .map { it.trim() }
      .filter { it.length >= 4 && !it.all { ch -> ch.isDigit() } }
      .take(4)
    if (keywords.isEmpty()) return null

    val candidates = doc.select("[class*=price], [id*=price], [data-testid*=price]")
    for (el in candidates) {
      val text = stripStrikethroughText(el)
      val parsed = parsePriceText(text) ?: continue
      val surrounding = el.parent()?.text().orEmpty()
      if (keywords.any { surrounding.contains(it, ignoreCase = true) }) {
        val css = el.cssSelector()
        return parsed to css
      }
    }
    return null
  }

  fun evaluateAlerts(
    product: TrackedProduct,
    newPrice: Double,
    newInStock: Boolean,
  ): List<AlertCandidate> {
    val alerts = mutableListOf<AlertCandidate>()
    val oldPrice = product.currentPrice
    val sym = product.currencySymbol

    if (product.notifyOnStock) {
      if (!product.inStock && newInStock) {
        alerts += AlertCandidate(
          type = AlertType.BACK_IN_STOCK,
          oldPrice = oldPrice,
          newPrice = newPrice,
          message = "Back in stock at ${formatPrice(newPrice, sym)}!",
        )
      } else if (product.inStock && !newInStock) {
        alerts += AlertCandidate(
          type = AlertType.OUT_OF_STOCK,
          oldPrice = oldPrice,
          newPrice = newPrice,
          message = "Item went out of stock (last seen ${formatPrice(newPrice, sym)})",
        )
      }
    }

    if (oldPrice > 0.0 && newPrice < oldPrice) {
      val dropPct = ((oldPrice - newPrice) / oldPrice) * 100.0
      val target = product.targetPrice
      if (product.notifyOnTarget && target != null && newPrice <= target && oldPrice > target) {
        alerts += AlertCandidate(
          type = AlertType.TARGET_HIT,
          oldPrice = oldPrice,
          newPrice = newPrice,
          message = "Target price reached! Dropped to ${formatPrice(newPrice, sym)} (target ${formatPrice(target, sym)})",
        )
      } else if (product.notifyOnDrop && dropPct >= product.dropThresholdPercent && dropPct >= 0.1) {
        val pctLabel = String.format(Locale.US, "%.1f%%", dropPct)
        alerts += AlertCandidate(
          type = AlertType.PRICE_DROP,
          oldPrice = oldPrice,
          newPrice = newPrice,
          message = "Price dropped $pctLabel: ${formatPrice(oldPrice, sym)} → ${formatPrice(newPrice, sym)}",
        )
      }
    } else if (product.notifyOnIncrease && oldPrice > 0.0 && newPrice > oldPrice) {
      val risePct = ((newPrice - oldPrice) / oldPrice) * 100.0
      if (risePct >= 1.0) {
        val pctLabel = String.format(Locale.US, "%.1f%%", risePct)
        alerts += AlertCandidate(
          type = AlertType.PRICE_INCREASE,
          oldPrice = oldPrice,
          newPrice = newPrice,
          message = "Price increased $pctLabel: ${formatPrice(oldPrice, sym)} → ${formatPrice(newPrice, sym)}",
        )
      }
    }

    return alerts
  }
}
