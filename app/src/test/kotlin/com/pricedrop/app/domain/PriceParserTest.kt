package com.pricedrop.app.domain

import com.pricedrop.app.data.model.AlertType
import com.pricedrop.app.data.model.PriceSource
import com.pricedrop.app.data.model.TrackedProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceParserTest {

  @Test
  fun parsePriceText_handlesUsdInrEuropeanAndCurrencyAdjacentText() {
    val usd = PriceParser.parsePriceText("$1,299.99")
    assertNotNull(usd)
    assertEquals(1299.99, usd!!.amount, 0.001)
    assertEquals("$", usd.currencySymbol)

    val inr = PriceParser.parsePriceText("₹49,999")
    assertNotNull(inr)
    assertEquals(49999.0, inr!!.amount, 0.001)
    assertEquals("₹", inr.currencySymbol)

    val eur = PriceParser.parsePriceText("1.299,50 €")
    assertNotNull(eur)
    assertEquals(1299.50, eur!!.amount, 0.001)
    assertEquals("€", eur.currencySymbol)

    val noisy = PriceParser.parsePriceText("4.5★ | 40% off ₹1,499")
    assertNotNull(noisy)
    assertEquals(1499.0, noisy!!.amount, 0.001)
    assertEquals("₹", noisy.currencySymbol)

    val indianLakh = PriceParser.parsePriceText("₹12,49,999.50")
    assertNotNull(indianLakh)
    assertEquals(1249999.50, indianLakh!!.amount, 0.001)

    val westernMillion = PriceParser.parsePriceText("$1,299,500")
    assertNotNull(westernMillion)
    assertEquals(1299500.0, westernMillion!!.amount, 0.001)

    assertEquals("₹1,49,999", PriceParser.formatPrice(149999.0, "₹"))

    // Regression: unformatted 4+ digit prices (e.g., Flipkart JSON-LD "INR 1899") must not truncate to 3 digits
    val unformattedInr = PriceParser.parsePriceText("INR 1899")
    assertNotNull(unformattedInr)
    assertEquals(1899.0, unformattedInr!!.amount, 0.001)
    assertEquals("₹", unformattedInr.currencySymbol)

    val unformattedDecimalInr = PriceParser.parsePriceText("INR 1999.00")
    assertNotNull(unformattedDecimalInr)
    assertEquals(1999.0, unformattedDecimalInr!!.amount, 0.001)

    val plainFourDigit = PriceParser.parsePriceText("₹1899")
    assertNotNull(plainFourDigit)
    assertEquals(1899.0, plainFourDigit!!.amount, 0.001)

    val plainFiveDigit = PriceParser.parsePriceText("23999", defaultCurrencySymbol = "₹")
    assertNotNull(plainFiveDigit)
    assertEquals(23999.0, plainFiveDigit!!.amount, 0.001)
  }

  @Test
  fun extractFromHtml_stripsStrikethroughAndReadsCurrentPrice() {
    val html = """
      <html><body>
        <div class="price-box">
          <del>$99.99</del>
          <span>$64.50</span>
        </div>
      </body></html>
    """.trimIndent()

    val res = PriceParser.extractFromHtml(
      html = html,
      baseUrl = "https://example.com/item",
      primarySelector = ".price-box",
    )
    assertTrue(res is ExtractionOutcome.Success)
    val ok = res as ExtractionOutcome.Success
    assertEquals(64.50, ok.price, 0.001)
    assertEquals(PriceSource.FAST_HTML, ok.source)
    assertTrue(ok.inStock)
  }

  @Test
  fun extractFromHtml_healsBrokenSelectorWithJsonLd() {
    val html = """
      <html>
      <head>
        <script type="application/ld+json">
        {
          "@context": "https://schema.org/",
          "@type": "Product",
          "name": "Headphones",
          "offers": {
            "@type": "Offer",
            "priceCurrency": "USD",
            "price": "149.00",
            "availability": "https://schema.org/OutOfStock"
          }
        }
        </script>
      </head>
      <body><div id="new-layout">$149.00</div></body>
      </html>
    """.trimIndent()

    val res = PriceParser.extractFromHtml(
      html = html,
      baseUrl = "https://example.com/headphones",
      primarySelector = "#old-removed-selector",
    )
    assertTrue(res is ExtractionOutcome.Success)
    val ok = res as ExtractionOutcome.Success
    assertEquals(149.00, ok.price, 0.001)
    assertEquals(PriceSource.JSON_LD, ok.source)
    assertFalse(ok.inStock)
  }

  @Test
  fun extractFromHtml_flagsBotBlockAndSuspiciousJumps() {
    val blockedHtml = "<html><title>Just a moment...</title><body>cf-browser-verification</body></html>"
    val blocked = PriceParser.extractFromHtml(blockedHtml, "https://example.com", "#price")
    assertTrue(blocked is ExtractionOutcome.Blocked)

    val jumpHtml = "<html><body><span id='p'>$1.00</span></body></html>"
    val suspicious = PriceParser.extractFromHtml(
      html = jumpHtml,
      baseUrl = "https://example.com",
      primarySelector = "#p",
      previousPrice = 200.0,
    )
    assertTrue(suspicious is ExtractionOutcome.Success)
    assertTrue((suspicious as ExtractionOutcome.Success).needsVerification)
  }

  @Test
  fun evaluateAlerts_detectsTargetHitDropAndBackInStock() {
    val base = TrackedProduct(
      id = 1,
      title = "Monitor",
      url = "https://example.com/m",
      storeHost = "example.com",
      currentPrice = 300.0,
      initialPrice = 350.0,
      lowestPrice = 300.0,
      highestPrice = 350.0,
      targetPrice = 260.0,
      dropThresholdPercent = 5.0,
      inStock = false,
      primarySelector = "#price",
    )

    val alerts = PriceParser.evaluateAlerts(base, newPrice = 250.0, newInStock = true)
    assertTrue(alerts.any { it.type == AlertType.BACK_IN_STOCK })
    assertTrue(alerts.any { it.type == AlertType.TARGET_HIT })
  }

  @Test
  fun flipkart_extractsFromInitialStateAndCssAndCanonicalizesUrl() {
    val stateHtml = """
      <html><head><title>Nothing Phone (2a) - Buy Online | Flipkart.com</title></head>
      <body>
        <script>
          window.__INITIAL_STATE__ = {
            "pageDataV4": {
              "page": {
                "data": {
                  "10002": [{
                    "widget": {
                      "data": {
                        "pricing": { "finalPrice": { "decimalValue": "23999.0" } },
                        "titles": { "title": "Nothing Phone (2a) 5G", "subtitle": "Black, 128 GB" },
                        "media": { "images": [{ "url": "https://rukminim2.flixcart.com/image/{@width}/{@height}/x.jpg?q={@quality}" }] },
                        "availability": { "displayState": "IN_STOCK" }
                      }
                    }
                  }]
                }
              }
            }
          };
        </script>
      </body></html>
    """.trimIndent()

    val stateRes = PriceParser.extractFromHtml(
      html = stateHtml,
      baseUrl = "https://www.flipkart.com/nothing-phone-2a/p/itm123?pid=MOB123",
      primarySelector = "AUTO",
    ) as ExtractionOutcome.Success
    assertEquals(23999.0, stateRes.price, 0.001)
    assertEquals("₹", stateRes.currencySymbol)
    assertTrue(stateRes.inStock)
    assertTrue(stateRes.titleHint!!.contains("Nothing Phone (2a)"))
    assertEquals("https://rukminim2.flixcart.com/image/600/600/x.jpg?q=80", stateRes.imageUrlHint)

    val cssHtml = """
      <html><body>
        <h1 class="C7fEHH"><span class="VU-ZEz">Sony WH-1000XM5</span></h1>
        <div class="hl05eU">
          <div class="yRaY8j">₹34,990</div>
          <div class="Nx9bqj CxhGGd">₹26,990</div>
        </div>
      </body></html>
    """.trimIndent()
    val cssRes = PriceParser.extractFromHtml(
      html = cssHtml,
      baseUrl = "https://www.flipkart.com/sony-wh-1000xm5/p/itmabc?pid=ACC123",
      primarySelector = "AUTO",
    ) as ExtractionOutcome.Success
    assertEquals(26990.0, cssRes.price, 0.001)
    assertEquals("Sony WH-1000XM5", cssRes.titleHint)

    val canonical = StoreUrlUtils.canonicalizeProductUrl(
      "https://dl.flipkart.com/dl/sony/p/itmabc?pid=ACC123&affid=partner&otracker=search"
    )
    assertEquals("https://www.flipkart.com/sony/p/itmabc?pid=ACC123", canonical)

    val intentFallback = StoreUrlUtils.extractIntentFallbackUrl(
      "intent://www.flipkart.com/p/itm1#Intent;scheme=https;package=com.flipkart.android;S.browser_fallback_url=https%3A%2F%2Fwww.flipkart.com%2Fp%2Fitm1%3Fpid%3DXYZ;end"
    )
    assertEquals("https://www.flipkart.com/p/itm1?pid=XYZ", intentFallback)

    // Ignore Play Store intent fallbacks and handle homepages vs product pages
    assertNull(
      StoreUrlUtils.extractIntentFallbackUrl(
        "intent://dl.flipkart.com/s/abc#Intent;scheme=flipkart;S.browser_fallback_url=https%3A%2F%2Fplay.google.com%2Fstore%2Fapps%2Fdetails%3Fid%3Dcom.flipkart.android;end"
      )
    )
    assertTrue(StoreUrlUtils.isStoreHomePage("https://www.flipkart.com"))
    assertFalse(StoreUrlUtils.isStoreHomePage("https://www.flipkart.com/cosmic-byte-blitz/p/itm123"))
    assertFalse(StoreUrlUtils.isStoreHomePage("https://dl.flipkart.com/s/abc"))
    assertEquals(
      "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36",
      StoreUrlUtils.cleanWebViewUserAgent(
        "Mozilla/5.0 (Linux; Android 14; Pixel 8; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/134.0.0.0 Mobile Safari/537.36"
      )
    )
  }

  @Test
  fun amazon_extractsSplitWholeFractionAndDetectsCaptcha() {
    val html = """
      <html><body>
        <span id="productTitle">Apple AirPods Pro (2nd Gen)</span>
        <div id="corePriceDisplay_desktop_feature_div">
          <span class="a-price a-text-price"><span class="a-offscreen">₹24,900.00</span></span>
          <span class="a-price priceToPay">
            <span class="a-price-symbol">₹</span>
            <span class="a-price-whole">18,999<span class="a-price-decimal">.</span></span>
            <span class="a-price-fraction">00</span>
          </span>
        </div>
        <div id="availability">In stock</div>
      </body></html>
    """.trimIndent()

    val res = PriceParser.extractFromHtml(
      html = html,
      baseUrl = "https://www.amazon.in/dp/B0CHWRXH8B?ref_=cm_sw_r",
      primarySelector = "AUTO",
    ) as ExtractionOutcome.Success
    assertEquals(18999.0, res.price, 0.001)
    assertEquals("₹", res.currencySymbol)
    assertTrue(res.inStock)
    assertEquals("Apple AirPods Pro (2nd Gen)", res.titleHint)

    assertEquals(
      "https://www.amazon.in/dp/B0CHWRXH8B",
      StoreUrlUtils.canonicalizeProductUrl("https://www.amazon.in/Apple-AirPods/dp/B0CHWRXH8B/ref=sr_1_1?qid=123")
    )

    val captchaHtml = "<html><body>Enter the characters you see below to continue</body></html>"
    assertTrue(
      PriceParser.extractFromHtml(captchaHtml, "https://www.amazon.in/dp/B0CHWRXH8B", "AUTO")
        is ExtractionOutcome.Blocked
    )
  }

  @Test
  fun myntraAjioMeeshoNykaaCromaTataCliqRelianceDigital_autoExtract() {
    // Myntra window.__myx
    val myntraHtml = """
      <html><body>
        <script>
          window.__myx = {
            "pdpData": {
              "name": "Men Running Shoes",
              "brand": { "name": "Nike" },
              "price": { "mrp": 4995, "discounted": 3496 },
              "flags": { "outOfStock": false },
              "media": { "albums": [{ "images": [{ "src": "https://assets.myntassets.com/h_(${'$'}height),w_(${'$'}width)/shoe.jpg" }] }] },
              "sizes": [{ "available": true }]
            }
          };
        </script>
      </body></html>
    """.trimIndent()
    val myntraRes = PriceParser.extractFromHtml(myntraHtml, "https://www.myntra.com/shoes/nike/123/buy", "AUTO") as ExtractionOutcome.Success
    assertEquals(3496.0, myntraRes.price, 0.001)
    assertEquals("Nike Men Running Shoes", myntraRes.titleHint)
    assertEquals("https://assets.myntassets.com/h_800,w_600/shoe.jpg", myntraRes.imageUrlHint)

    // Ajio __PRELOADED_STATE__
    val ajioHtml = """
      <html><body><script>
        window.__PRELOADED_STATE__ = {
          "product": { "productDetails": { "brandName": "Puma", "name": "Sneakers", "price": { "value": 2199.0 }, "stock": { "stockLevelStatus": "inStock" } } }
        };
      </script></body></html>
    """.trimIndent()
    val ajioRes = PriceParser.extractFromHtml(ajioHtml, "https://www.ajio.com/puma-sneakers/p/123", "AUTO") as ExtractionOutcome.Success
    assertEquals(2199.0, ajioRes.price, 0.001)

    // Meesho __NEXT_DATA__
    val meeshoHtml = """
      <html><body>
        <script id="__NEXT_DATA__" type="application/json">
          {"props":{"pageProps":{"product":{"name":"Cotton Kurta","mrp":799,"discounted_price":449,"in_stock":true}}}}
        </script>
      </body></html>
    """.trimIndent()
    val meeshoRes = PriceParser.extractFromHtml(meeshoHtml, "https://www.meesho.com/cotton-kurta/p/abc", "AUTO") as ExtractionOutcome.Success
    assertEquals(449.0, meeshoRes.price, 0.001)

    // Nykaa / Croma / Tata CLiQ / Reliance Digital CSS/JSON-LD detection
    val cromaHtml = """
      <html><body>
        <h1 class="pd-title">LG 4K OLED TV</h1>
        <span id="pdp-product-price">₹1,19,990</span>
      </body></html>
    """.trimIndent()
    val cromaRes = PriceParser.extractFromHtml(cromaHtml, "https://www.croma.com/lg-oled/p/999", "AUTO") as ExtractionOutcome.Success
    assertEquals(119990.0, cromaRes.price, 0.001)

    val nykaaHtml = """<html><body><h1>Serum</h1><span class="css-1jczs19">₹599</span></body></html>"""
    val nykaaRes = PriceParser.extractFromHtml(nykaaHtml, "https://www.nykaa.com/serum/p/12", "AUTO") as ExtractionOutcome.Success
    assertEquals(599.0, nykaaRes.price, 0.001)

    val cliqHtml = """<html><body><div data-test="pdp-price">₹2,499</div></body></html>"""
    val cliqRes = PriceParser.extractFromHtml(cliqHtml, "https://www.tatacliq.com/watch/p-mp12", "AUTO") as ExtractionOutcome.Success
    assertEquals(2499.0, cliqRes.price, 0.001)

    val rdHtml = """<html><body><span class="pdp__offerPrice">₹42,999</span></body></html>"""
    val rdRes = PriceParser.extractFromHtml(rdHtml, "https://www.reliancedigital.in/tv/p/12", "AUTO") as ExtractionOutcome.Success
    assertEquals(42999.0, rdRes.price, 0.001)

    assertEquals(SupportedStore.FLIPKART, SupportedStore.fromUrl("https://dl.flipkart.com/s/abc"))
    assertEquals(SupportedStore.MYNTRA, SupportedStore.fromUrl("https://myntr.it/abc"))
    assertNull(SupportedStore.fromUrl("https://www.randomstore.xyz/item"))
  }
}
