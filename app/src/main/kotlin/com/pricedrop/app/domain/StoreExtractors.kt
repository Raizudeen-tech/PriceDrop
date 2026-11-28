package com.pricedrop.app.domain

import com.pricedrop.app.data.model.PriceSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import org.json.JSONArray
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class StoreExtractedProduct(
  val price: Double,
  val currencySymbol: String,
  val inStock: Boolean,
  val source: PriceSource,
  val matchedSelector: String? = null,
  val title: String? = null,
  val imageUrl: String? = null,
  val outOfStockWithoutPrice: Boolean = false,
)

object StoreExtractors {
  private val json = Json { ignoreUnknownKeys = true }

  fun extractForStore(
    doc: Document,
    store: SupportedStore,
  ): StoreExtractedProduct? {
    return extractStoreState(doc, store) ?: extractStoreCss(doc, store)
  }

  fun extractStoreState(
    doc: Document,
    store: SupportedStore,
  ): StoreExtractedProduct? {
    val defaultTitle = extractStoreTitle(doc, store)
    val defaultImage = extractStoreImage(doc, store)
    val stateResult = when (store) {
      SupportedStore.FLIPKART -> extractFlipkartState(doc)
      SupportedStore.MYNTRA -> extractMyntraState(doc)
      SupportedStore.AJIO -> extractAjioState(doc)
      SupportedStore.MEESHO,
      SupportedStore.NYKAA,
      SupportedStore.CROMA,
      SupportedStore.TATA_CLIQ,
      SupportedStore.RELIANCE_DIGITAL -> extractNextOrPreloadedState(doc, store)
      SupportedStore.AMAZON -> null
    } ?: return null

    return stateResult.copy(
      title = stateResult.title?.takeIf { it.isNotBlank() } ?: defaultTitle,
      imageUrl = stateResult.imageUrl?.takeIf { it.isNotBlank() } ?: defaultImage,
    )
  }

  fun extractStoreCss(
    doc: Document,
    store: SupportedStore,
  ): StoreExtractedProduct? {
    val defaultTitle = extractStoreTitle(doc, store)
    val defaultImage = extractStoreImage(doc, store)
    val inStockFromStore = detectStoreInStock(doc, store)
    for (selector in store.priceSelectors) {
      val el = runCatching { doc.selectFirst(selector) }.getOrNull() ?: continue
      val parsed = extractPriceFromStoreElement(el, store)
      if (parsed != null) {
        return StoreExtractedProduct(
          price = parsed.amount,
          currencySymbol = parsed.currencySymbol,
          inStock = inStockFromStore,
          source = PriceSource.FAST_HTML,
          matchedSelector = selector,
          title = defaultTitle,
          imageUrl = defaultImage,
        )
      }
    }
    return null
  }

  fun extractStoreTitle(doc: Document, store: SupportedStore?): String? {
    if (store != null) {
      for (sel in store.titleSelectors) {
        val txt = runCatching { doc.selectFirst(sel)?.text()?.trim() }.getOrNull()
        if (!txt.isNullOrBlank() && txt.length >= 3) {
          return cleanProductTitle(txt, store)
        }
      }
    }
    val ogTitle = doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
    if (!ogTitle.isNullOrBlank()) return cleanProductTitle(ogTitle, store)
    return doc.title().trim().takeIf { it.isNotBlank() }?.let { cleanProductTitle(it, store) }
  }

  fun extractStoreImage(doc: Document, store: SupportedStore?): String? {
    if (store != null) {
      for (sel in store.imageSelectors) {
        val el = runCatching { doc.selectFirst(sel) }.getOrNull() ?: continue
        val src = el.attr("data-old-hires")
          .ifBlank { el.attr("data-src") }
          .ifBlank { el.attr("src") }
          .trim()
        if (src.startsWith("http", ignoreCase = true)) {
          return cleanImageUrl(src)
        }
      }
    }
    val ogImg = doc.selectFirst("meta[property=og:image], meta[name=twitter:image]")
      ?.attr("content")
      ?.trim()
    return ogImg?.takeIf { it.startsWith("http", ignoreCase = true) }?.let(::cleanImageUrl)
  }

  private fun detectStoreInStock(doc: Document, store: SupportedStore): Boolean {
    for (sel in store.outOfStockSelectors) {
      val txt = runCatching { doc.selectFirst(sel)?.text() }.getOrNull().orEmpty()
      if (txt.isNotBlank() && PriceParser.detectOutOfStock(txt)) {
        return false
      }
    }
    if (store == SupportedStore.FLIPKART) {
      val notifyBtn = doc.selectFirst("button:contains(Notify Me), div:containsOwn(Sold Out), div:containsOwn(Currently out of stock)")
      if (notifyBtn != null) return false
    }
    return true
  }

  private fun extractPriceFromStoreElement(element: Element, store: SupportedStore): ParsedPrice? {
    if (store == SupportedStore.AMAZON) {
      val offscreen = element.selectFirst(".a-offscreen")?.text()
      if (!offscreen.isNullOrBlank()) {
        return PriceParser.parsePriceText(offscreen)
      }
      val whole = element.selectFirst(".a-price-whole")?.text()?.trimEnd('.')
      val fraction = element.selectFirst(".a-price-fraction")?.text()
      if (!whole.isNullOrBlank()) {
        val symbol = element.selectFirst(".a-price-symbol")?.text().orEmpty().ifBlank { "₹" }
        val combined = if (!fraction.isNullOrBlank()) "$symbol$whole.$fraction" else "$symbol$whole"
        return PriceParser.parsePriceText(combined)
      }
    }

    val clone = element.clone()
    // Remove strikethrough MRP (.yRaY8j / ._3I9_wc on Flipkart, .a-text-price on Amazon)
    clone.select("del, s, strike, [style*=line-through], .yRaY8j, ._3I9_wc, .a-text-price").remove()
    val rawText = clone.text().ifBlank { element.text() }
    val text = rawText.replace(Regex("""(\d),\s+(\d)"""), "$1,$2")
    return PriceParser.parsePriceText(text, defaultCurrencySymbol = "₹")
  }

  private fun extractFlipkartState(doc: Document): StoreExtractedProduct? {
    for (script in doc.select("script")) {
      val content = script.data()
      if (!content.contains("__INITIAL_STATE__")) continue
      val rawJson = extractJsonObjectAfter(content, "__INITIAL_STATE__") ?: continue
      val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: continue
      val found = findFlipkartProductInJson(root)
      if (found != null) return found
    }
    return null
  }

  private fun findFlipkartProductInJson(root: JsonElement): StoreExtractedProduct? {
    var bestPrice: Double? = null
    var title: String? = null
    var imageUrl: String? = null
    var inStock = true

    fun walk(el: JsonElement, depth: Int, skipPricing: Boolean) {
      if (depth > 14) return
      when (el) {
        is JsonArray -> el.forEach { walk(it, depth + 1, skipPricing) }
        is JsonObject -> {
          // Pricing node inside Flipkart state (skip EMI / exchange / VAS / WOW deal subtrees)
          if (!skipPricing) {
            val finalPriceObj = el["finalPrice"] as? JsonObject
            val priceValue = (finalPriceObj?.get("decimalValue") as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
              ?: (finalPriceObj?.get("value") as? JsonPrimitive)?.doubleOrNull
              ?: (finalPriceObj?.get("value") as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
              ?: (el["sellingPrice"] as? JsonObject)?.let { sp ->
                (sp["decimalValue"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
                  ?: (sp["value"] as? JsonPrimitive)?.doubleOrNull
                  ?: (sp["value"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
              }
            if (priceValue != null && priceValue > 0.0 && bestPrice == null) {
              bestPrice = priceValue
            }
          }

          if (title == null) {
            val titles = el["titles"] as? JsonObject
            val candidateTitle = (titles?.get("title") as? JsonPrimitive)?.contentOrNull
              ?: (el["productTitle"] as? JsonPrimitive)?.contentOrNull
            if (!candidateTitle.isNullOrBlank()) {
              val sub = (titles?.get("subtitle") as? JsonPrimitive)?.contentOrNull
              title = if (!sub.isNullOrBlank()) "$candidateTitle ($sub)" else candidateTitle
            }
          }

          if (imageUrl == null) {
            val media = el["media"] as? JsonObject
            val images = media?.get("images") as? JsonArray
            val firstUrl = (images?.firstOrNull() as? JsonObject)?.get("url") as? JsonPrimitive
            val rawUrl = firstUrl?.contentOrNull
            if (!rawUrl.isNullOrBlank()) {
              imageUrl = cleanImageUrl(rawUrl)
            }
          }

          val avail = el["availability"] as? JsonObject
          if (avail != null) {
            val status = (avail["displayState"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val intent = (avail["intent"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (status.contains("OUT_OF_STOCK", ignoreCase = true) ||
              status.contains("NOT_SERVICEABLE", ignoreCase = true) ||
              intent.contains("OUT_OF_STOCK", ignoreCase = true)
            ) {
              inStock = false
            }
          }

          val buyability = el["buyability"] as? JsonObject
          val isAvailable = (buyability?.get("isAvailable") as? JsonPrimitive)?.booleanOrNull
          if (isAvailable == false) {
            inStock = false
          }

          el.entries.forEach { (k, child) ->
            val childSkip = skipPricing ||
              k.contains("emi", ignoreCase = true) ||
              k.contains("exchange", ignoreCase = true) ||
              k.contains("wow", ignoreCase = true) ||
              k.contains("vas", ignoreCase = true) ||
              k.contains("protect", ignoreCase = true) ||
              k.contains("recommendation", ignoreCase = true) ||
              k.contains("bankOffer", ignoreCase = true)
            walk(child, depth + 1, childSkip)
          }
        }
        else -> Unit
      }
    }

    walk(root, 0, false)
    val finalPrice = bestPrice ?: return null
    return StoreExtractedProduct(
      price = finalPrice,
      currencySymbol = "₹",
      inStock = inStock,
      source = PriceSource.JSON_LD,
      matchedSelector = "window.__INITIAL_STATE__",
      title = title,
      imageUrl = imageUrl,
    )
  }

  private fun extractMyntraState(doc: Document): StoreExtractedProduct? {
    for (script in doc.select("script")) {
      val content = script.data()
      if (!content.contains("pdpData")) continue
      val rawJson = extractJsonObjectAfter(content, "window.__myx")
        ?: extractJsonObjectAfter(content, "__myx")
        ?: continue
      val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: continue
      val pdpData = root["pdpData"] as? JsonObject ?: continue
      val priceObj = pdpData["price"] as? JsonObject
      val priceVal = (priceObj?.get("discounted") as? JsonPrimitive)?.doubleOrNull
        ?: (priceObj?.get("effective") as? JsonPrimitive)?.doubleOrNull
        ?: (priceObj?.get("mrp") as? JsonPrimitive)?.doubleOrNull
      if (priceVal == null || priceVal <= 0.0) continue

      val brand = ((pdpData["brand"] as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull.orEmpty()
      val name = (pdpData["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
      val fullTitle = when {
        brand.isNotBlank() && name.isNotBlank() && !name.startsWith(brand, ignoreCase = true) -> "$brand $name"
        name.isNotBlank() -> name
        else -> brand.takeIf { it.isNotBlank() }
      }

      val media = pdpData["media"] as? JsonObject
      val albums = media?.get("albums") as? JsonArray
      val firstAlbum = albums?.firstOrNull() as? JsonObject
      val images = firstAlbum?.get("images") as? JsonArray
      val firstImg = ((images?.firstOrNull() as? JsonObject)?.get("src") as? JsonPrimitive)?.contentOrNull
        ?.let(::cleanImageUrl)

      val flags = pdpData["flags"] as? JsonObject
      val oosFlag = (flags?.get("outOfStock") as? JsonPrimitive)?.booleanOrNull == true
      val sizes = pdpData["sizes"] as? JsonArray
      val anySizeAvailable = sizes?.any { sz ->
        ((sz as? JsonObject)?.get("available") as? JsonPrimitive)?.booleanOrNull == true
      } ?: true

      return StoreExtractedProduct(
        price = priceVal,
        currencySymbol = "₹",
        inStock = !oosFlag && anySizeAvailable,
        source = PriceSource.JSON_LD,
        matchedSelector = "window.__myx.pdpData",
        title = fullTitle,
        imageUrl = firstImg,
      )
    }
    return null
  }

  private fun extractAjioState(doc: Document): StoreExtractedProduct? {
    for (script in doc.select("script")) {
      val content = script.data()
      if (!content.contains("__PRELOADED_STATE__")) continue
      val rawJson = extractJsonObjectAfter(content, "__PRELOADED_STATE__") ?: continue
      val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: continue
      val productObj = (root["product"] as? JsonObject)?.get("productDetails") as? JsonObject ?: continue

      val priceObj = productObj["price"] as? JsonObject
      val priceVal = (priceObj?.get("value") as? JsonPrimitive)?.doubleOrNull
        ?: (priceObj?.get("value") as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
        ?: continue
      if (priceVal <= 0.0) continue

      val brand = (productObj["brandName"] as? JsonPrimitive)?.contentOrNull.orEmpty()
      val name = (productObj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
      val title = listOf(brand, name).filter { it.isNotBlank() }.distinct().joinToString(" ").takeIf { it.isNotBlank() }

      val stockStatus = ((productObj["stock"] as? JsonObject)?.get("stockLevelStatus") as? JsonPrimitive)?.contentOrNull.orEmpty()
      val inStock = !stockStatus.contains("outOfStock", ignoreCase = true)

      val images = productObj["images"] as? JsonArray
      val imgUrl = ((images?.firstOrNull() as? JsonObject)?.get("url") as? JsonPrimitive)?.contentOrNull
        ?.let(::cleanImageUrl)

      return StoreExtractedProduct(
        price = priceVal,
        currencySymbol = "₹",
        inStock = inStock,
        source = PriceSource.JSON_LD,
        matchedSelector = "window.__PRELOADED_STATE__",
        title = title,
        imageUrl = imgUrl,
      )
    }
    return null
  }

  private fun extractNextOrPreloadedState(doc: Document, store: SupportedStore): StoreExtractedProduct? {
    val nextScript = doc.selectFirst("script#__NEXT_DATA__")?.data()?.trim()
    val candidates = buildList {
      if (!nextScript.isNullOrBlank()) add(nextScript)
      for (script in doc.select("script")) {
        val text = script.data()
        if (text.contains("__PRELOADED_STATE__")) {
          extractJsonObjectAfter(text, "__PRELOADED_STATE__")?.let(::add)
        } else if (text.contains("__INITIAL_DATA__")) {
          extractJsonObjectAfter(text, "__INITIAL_DATA__")?.let(::add)
        } else if (text.contains("__INITIAL_STATE__")) {
          extractJsonObjectAfter(text, "__INITIAL_STATE__")?.let(::add)
        }
      }
    }

    for (raw in candidates) {
      val root = runCatching { json.parseToJsonElement(raw) }.getOrNull() ?: continue
      val found = searchGenericProductJson(root, store)
      if (found != null) return found
    }
    return null
  }

  private fun searchGenericProductJson(root: JsonElement, store: SupportedStore): StoreExtractedProduct? {
    var bestPrice: Double? = null
    var title: String? = null
    var imageUrl: String? = null
    var inStock = true

    fun walk(el: JsonElement, depth: Int) {
      if (depth > 12) return
      when (el) {
        is JsonArray -> el.forEach { walk(it, depth + 1) }
        is JsonObject -> {
          val candidatePrice = listOf(
            "discounted_price",
            "min_catalog_price",
            "offerPrice",
            "finalPrice",
            "sellingPrice",
            "salePrice",
            "price",
          ).firstNotNullOfOrNull { key ->
            when (val v = el[key]) {
              is JsonPrimitive -> v.doubleOrNull ?: v.contentOrNull?.toDoubleOrNull()
              is JsonObject -> (v["doubleValue"] as? JsonPrimitive)?.doubleOrNull
                ?: (v["value"] as? JsonPrimitive)?.doubleOrNull
                ?: (v["amount"] as? JsonPrimitive)?.doubleOrNull
              else -> null
            }
          }

          val hasProductContext = el.containsKey("mrp") ||
            el.containsKey("name") ||
            el.containsKey("productName") ||
            el.containsKey("inStock") ||
            el.containsKey("in_stock") ||
            el.containsKey("sku")

          if (candidatePrice != null && candidatePrice > 0.0 && hasProductContext && bestPrice == null) {
            bestPrice = candidatePrice
          }

          if (title == null) {
            val t = (el["productName"] as? JsonPrimitive)?.contentOrNull
              ?: (el["title"] as? JsonPrimitive)?.contentOrNull
              ?: (el["name"] as? JsonPrimitive)?.contentOrNull
            if (!t.isNullOrBlank() && t.length in 6..220 && hasProductContext) {
              title = t
            }
          }

          if (imageUrl == null) {
            val img = (el["imageUrl"] as? JsonPrimitive)?.contentOrNull
              ?: (el["image"] as? JsonPrimitive)?.contentOrNull
              ?: ((el["images"] as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.contentOrNull
            if (!img.isNullOrBlank() && img.startsWith("http", ignoreCase = true)) {
              imageUrl = cleanImageUrl(img)
            }
          }

          val stockBool = (el["inStock"] as? JsonPrimitive)?.booleanOrNull
            ?: (el["in_stock"] as? JsonPrimitive)?.booleanOrNull
          if (stockBool == false) inStock = false

          el.values.forEach { walk(it, depth + 1) }
        }
        else -> Unit
      }
    }

    walk(root, 0)
    val priceVal = bestPrice ?: return null
    return StoreExtractedProduct(
      price = priceVal,
      currencySymbol = "₹",
      inStock = inStock,
      source = PriceSource.JSON_LD,
      matchedSelector = "${store.id}-state",
      title = title,
      imageUrl = imageUrl,
    )
  }

  fun extractJsonObjectAfter(source: String, marker: String): String? {
    val markerIdx = source.indexOf(marker)
    if (markerIdx < 0) return null
    val braceStart = source.indexOf('{', markerIdx + marker.length)
    if (braceStart < 0) return null

    var depth = 0
    var inString = false
    var escaped = false
    for (i in braceStart until source.length) {
      val ch = source[i]
      if (escaped) {
        escaped = false
        continue
      }
      if (ch == '\\' && inString) {
        escaped = true
        continue
      }
      if (ch == '"') {
        inString = !inString
        continue
      }
      if (!inString) {
        if (ch == '{') depth++
        else if (ch == '}') {
          depth--
          if (depth == 0) {
            return source.substring(braceStart, i + 1)
          }
        }
      }
    }
    return null
  }

  fun cleanImageUrl(raw: String): String {
    return raw
      .replace("{@width}", "600")
      .replace("{@height}", "600")
      .replace("{@quality}", "80")
      .replace("(\$width)", "600")
      .replace("(\$height)", "800")
      .replace("(\$qualityPercentage)", "85")
      .let { if (it.startsWith("//")) "https:$it" else it }
  }

  fun cleanProductTitle(raw: String, store: SupportedStore?): String {
    var t = raw.trim()
    val suffixes = listOf(
      " - Buy .* Online at Best Prices.*",
      " \\| Flipkart.*",
      " : Amazon\\.in.*",
      " : Amazon\\.com.*",
      " - Buy .* on Myntra.*",
      " \\| Myntra.*",
      " \\| AJIO.*",
      " - AJIO.*",
      " \\| Meesho.*",
      " \\| Nykaa.*",
      " \\| Croma.*",
      " \\| Tata CLiQ.*",
      " \\| Reliance Digital.*",
    )
    for (pattern in suffixes) {
      t = t.replace(Regex(pattern, RegexOption.IGNORE_CASE), "")
    }
    if (store == SupportedStore.AMAZON) {
      t = t.removePrefix("Amazon.in:").removePrefix("Buy ").trim()
    }
    return t.trim().take(160)
  }

  /**
   * Builds a JavaScript snippet executed inside an offscreen or visible WebView
   * to extract product title, image, stock status, and price on supported Indian stores.
   */
  fun buildStoreAutoExtractJs(store: SupportedStore?): String {
    val priceSelectorsJson = JSONArray(store?.priceSelectors ?: emptyList<String>()).toString()
    val titleSelectorsJson = JSONArray(store?.titleSelectors ?: emptyList<String>()).toString()
    val imageSelectorsJson = JSONArray(store?.imageSelectors ?: emptyList<String>()).toString()
    val storeId = org.json.JSONObject.quote(store?.id ?: "")
    return """
      (function() {
        var storeId = $storeId;
        var priceSelectors = $priceSelectorsJson;
        var titleSelectors = $titleSelectorsJson;
        var imageSelectors = $imageSelectorsJson;

        function cleanPriceEl(el) {
          if (!el) return '';
          var off = el.querySelector && el.querySelector('.a-offscreen');
          if (off && (off.textContent || '').trim()) return off.textContent.trim();
          var whole = el.querySelector && el.querySelector('.a-price-whole');
          if (whole) {
            var sym = el.querySelector('.a-price-symbol');
            var frac = el.querySelector('.a-price-fraction');
            var wTxt = (whole.textContent || '').replace(/\.$/, '').trim();
            var fTxt = frac ? (frac.textContent || '').trim() : '';
            var sTxt = sym ? (sym.textContent || '').trim() : '₹';
            if (wTxt) return sTxt + wTxt + (fTxt ? '.' + fTxt : '');
          }
          var marked = [];
          try {
            var liveNodes = el.querySelectorAll('*');
            for (var n = 0; n < liveNodes.length; n++) {
              var dec = window.getComputedStyle(liveNodes[n]).textDecorationLine || '';
              if (dec.indexOf('line-through') !== -1) {
                liveNodes[n].setAttribute('data-pd-strike', '1');
                marked.push(liveNodes[n]);
              }
            }
          } catch (e) {}
          var clone = el.cloneNode(true);
          for (var m = 0; m < marked.length; m++) marked[m].removeAttribute('data-pd-strike');
          // Remove MRP strikethrough and discount% badges
          var strikes = clone.querySelectorAll('del, s, strike, [style*="line-through"], [data-pd-strike], .yRaY8j, ._3I9_wc, .a-text-price');
          for (var i = 0; i < strikes.length; i++) strikes[i].remove();
          var txt = (clone.innerText || clone.textContent || '').trim();
          // Stitch split digit groups across spans: "₹1, 999" -> "₹1,999"
          txt = txt.replace(/(\d),\s+(\d)/g, '$1,$2');
          return txt;
        }

        function tryCssSelectors() {
          for (var i = 0; i < priceSelectors.length; i++) {
            try {
              var el = document.querySelector(priceSelectors[i]);
              if (el) {
                var t = cleanPriceEl(el);
                if (hasPriceDigits(t) && t.length <= 60) {
                  priceText = t;
                  matchedSelector = priceSelectors[i];
                  return true;
                }
              }
            } catch (e) {}
          }
          return false;
        }

        function tryFlipkartMobileHeuristic() {
          if (storeId !== 'flipkart') return false;
          try {
            var best = null;
            var bestScore = -1;
            var els = document.querySelectorAll('div, span, p');
            var maxScan = Math.min(els.length, 1800);
            for (var i = 0; i < maxScan; i++) {
              var el = els[i];
              if (el.children.length > 3) continue;
              var raw = (el.innerText || el.textContent || '').replace(/(\d),\s+(\d)/g, '$1,$2').trim();
              if (!raw || raw.length > 24 || !/^₹\s*\d[\d,]*$/.test(raw)) continue;
              var style = window.getComputedStyle(el);
              if (!style || style.display === 'none' || style.visibility === 'hidden') continue;
              if ((style.textDecorationLine || '').indexOf('line-through') !== -1) continue;
              var rect = el.getBoundingClientRect();
              if (rect.width <= 0 || rect.height <= 0 || rect.top < 0 || rect.top > window.innerHeight * 1.6) continue;
              if (el.closest('button, a[href*="cart"], del, s')) continue;
              var ctxText = (el.parentElement && el.parentElement.parentElement ? el.parentElement.parentElement.innerText : '') || '';
              if (/protect promise|fee|emi|\/m\b|exchange|cashback|wow|buy at|buy now|save\s*₹/i.test(ctxText)) continue;
              var fontSize = parseFloat(style.fontSize || '14') || 14;
              var score = fontSize * 10 - (rect.top * 0.02);
              if (score > bestScore) {
                bestScore = score;
                best = { text: raw };
              }
            }
            if (best) {
              priceText = best.text;
              matchedSelector = 'AUTO';
              return true;
            }
          } catch (e) {}
          return false;
        }

        function hasPriceDigits(txt) {
          return /[₹$€£]\s*\d|\d[\d,.]*\s*(?:₹|Rs|INR)|\d{2,}/.test(txt || '');
        }

        function checkBlocked() {
          var body = (document.body ? document.body.innerText : '').toLowerCase();
          var title = (document.title || '').toLowerCase();
          return title.indexOf('just a moment') !== -1 ||
            body.indexOf('enter the characters you see below') !== -1 ||
            body.indexOf('verify you are human') !== -1 ||
            body.indexOf('make sure you\'re not a robot') !== -1 ||
            !!document.querySelector('#captchacharacters, .g-recaptcha, .h-captcha');
        }

        if (checkBlocked()) {
          return JSON.stringify({ blocked: true });
        }

        var priceText = '';
        var matchedSelector = '';
        var title = '';
        var imageUrl = '';
        var inStock = true;

        // 1. Store global runtime state (Myntra window.__myx, Flipkart __INITIAL_STATE__, etc.)
        try {
          if (storeId === 'myntra' && window.__myx && window.__myx.pdpData) {
            var pdp = window.__myx.pdpData;
            var p = pdp.price && (pdp.price.discounted || pdp.price.effective || pdp.price.mrp);
            if (p) {
              priceText = '₹' + p;
              matchedSelector = 'window.__myx.pdpData';
            }
            if (pdp.brand && pdp.brand.name && pdp.name) {
              title = pdp.name.toLowerCase().indexOf(pdp.brand.name.toLowerCase()) === 0
                ? pdp.name : (pdp.brand.name + ' ' + pdp.name);
            } else if (pdp.name) {
              title = pdp.name;
            }
            if (pdp.flags && pdp.flags.outOfStock) inStock = false;
            if (pdp.media && pdp.media.albums && pdp.media.albums[0] && pdp.media.albums[0].images && pdp.media.albums[0].images[0]) {
              imageUrl = pdp.media.albums[0].images[0].src || '';
            }
          }
        } catch (e) {}

        // 2. For Flipkart SPA navigations, check live DOM selectors before static JSON-LD
        if (!priceText && storeId === 'flipkart') {
          tryCssSelectors();
        }

        // 3. JSON-LD in DOM
        if (!priceText) {
          var ldScripts = document.querySelectorAll('script[type="application/ld+json"]');
          for (var k = 0; k < ldScripts.length; k++) {
            try {
              var parsed = JSON.parse(ldScripts[k].textContent || '{}');
              var arr = Array.isArray(parsed) ? parsed : (parsed['@graph'] || [parsed]);
              for (var a = 0; a < arr.length; a++) {
                var item = arr[a];
                if (item && item.offers) {
                  var offer = Array.isArray(item.offers) ? item.offers[0] : item.offers;
                  var val = offer && (offer.price || offer.lowPrice);
                  if (val) {
                    var cur = offer.priceCurrency || 'INR';
                    priceText = cur + ' ' + val;
                    matchedSelector = 'script[type="application/ld+json"]';
                    if (offer.availability && String(offer.availability).toLowerCase().indexOf('outofstock') !== -1) {
                      inStock = false;
                    }
                    if (!title && item.name) title = item.name;
                    if (!imageUrl && item.image) {
                      imageUrl = Array.isArray(item.image) ? item.image[0] : (item.image.url || item.image);
                    }
                    break;
                  }
                }
              }
              if (priceText) break;
            } catch (e) {}
          }
        }

        // 4. Store CSS selectors (and Flipkart mobile RNW fallback)
        if (!priceText) {
          tryCssSelectors();
        }
        if (!priceText) {
          tryFlipkartMobileHeuristic();
        }

        // 4. Title & image extraction
        if (!title) {
          for (var tIdx = 0; tIdx < titleSelectors.length; tIdx++) {
            try {
              var tEl = document.querySelector(titleSelectors[tIdx]);
              if (tEl && (tEl.innerText || '').trim().length >= 3) {
                title = (tEl.innerText || '').trim();
                break;
              }
            } catch (e) {}
          }
        }
        if (!title) {
          var ogT = document.querySelector('meta[property="og:title"]');
          var h1 = document.querySelector('h1');
          title = (h1 && h1.innerText ? h1.innerText.trim() : '') ||
            (ogT && ogT.content ? ogT.content.trim() : '') ||
            document.title || '';
        }

        if (!imageUrl) {
          for (var iIdx = 0; iIdx < imageSelectors.length; iIdx++) {
            try {
              var iEl = document.querySelector(imageSelectors[iIdx]);
              var src = iEl ? (iEl.getAttribute('data-old-hires') || iEl.getAttribute('data-src') || iEl.src || '') : '';
              if (src && src.indexOf('http') === 0) {
                imageUrl = src;
                break;
              }
            } catch (e) {}
          }
        }
        if (!imageUrl) {
          var ogI = document.querySelector('meta[property="og:image"]');
          if (ogI && ogI.content) imageUrl = ogI.content;
        }

        // 5. Stock check
        if (storeId === 'amazon') {
          var av = document.querySelector('#availability, #outOfStock');
          var avTxt = (av ? av.innerText : '').toLowerCase();
          if (avTxt.indexOf('currently unavailable') !== -1 || avTxt.indexOf('out of stock') !== -1) {
            inStock = false;
          }
        } else {
          var sample = (document.body ? document.body.innerText : '').slice(0, 3500).toLowerCase();
          if (sample.indexOf('sold out') !== -1 ||
              sample.indexOf('currently out of stock') !== -1 ||
              sample.indexOf('notify me') !== -1) {
            inStock = false;
          }
        }

        return JSON.stringify({
          blocked: false,
          priceText: priceText,
          matchedSelector: matchedSelector,
          title: title,
          imageUrl: imageUrl,
          inStock: inStock,
          pageUrl: window.location.href
        });
      })();
    """.trimIndent()
  }
}
