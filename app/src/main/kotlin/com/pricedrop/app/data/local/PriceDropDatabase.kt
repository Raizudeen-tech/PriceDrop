package com.pricedrop.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.pricedrop.app.data.model.AlertEvent
import com.pricedrop.app.data.model.AlertType
import com.pricedrop.app.data.model.PricePoint
import com.pricedrop.app.data.model.PriceSource
import com.pricedrop.app.data.model.TrackedProduct
import com.pricedrop.app.data.model.TrackingStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PriceDropDatabase(context: Context) :
  SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

  private val json = Json { ignoreUnknownKeys = true }

  override fun onConfigure(db: SQLiteDatabase) {
    super.onConfigure(db)
    db.setForeignKeyConstraintsEnabled(true)
  }

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL(
      """
      CREATE TABLE products (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        title TEXT NOT NULL,
        url TEXT NOT NULL,
        store_host TEXT NOT NULL,
        image_url TEXT,
        currency_symbol TEXT NOT NULL,
        current_price REAL NOT NULL,
        initial_price REAL NOT NULL,
        lowest_price REAL NOT NULL,
        highest_price REAL NOT NULL,
        target_price REAL,
        drop_threshold_percent REAL NOT NULL DEFAULT 0.0,
        notify_on_drop INTEGER NOT NULL DEFAULT 1,
        notify_on_increase INTEGER NOT NULL DEFAULT 0,
        notify_on_target INTEGER NOT NULL DEFAULT 1,
        notify_on_stock INTEGER NOT NULL DEFAULT 1,
        in_stock INTEGER NOT NULL DEFAULT 1,
        primary_selector TEXT NOT NULL,
        fallback_selectors TEXT NOT NULL DEFAULT '[]',
        anchor_text TEXT NOT NULL DEFAULT '',
        check_interval_minutes INTEGER NOT NULL DEFAULT 60,
        last_checked_at INTEGER NOT NULL,
        last_error TEXT,
        consecutive_failures INTEGER NOT NULL DEFAULT 0,
        status TEXT NOT NULL DEFAULT 'ACTIVE',
        created_at INTEGER NOT NULL
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE price_history (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        product_id INTEGER NOT NULL,
        price REAL NOT NULL,
        in_stock INTEGER NOT NULL,
        source TEXT NOT NULL,
        checked_at INTEGER NOT NULL,
        FOREIGN KEY(product_id) REFERENCES products(id) ON DELETE CASCADE
      )
      """.trimIndent()
    )
    db.execSQL("CREATE INDEX idx_history_product_time ON price_history(product_id, checked_at)")

    db.execSQL(
      """
      CREATE TABLE alert_events (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        product_id INTEGER NOT NULL,
        product_title TEXT NOT NULL,
        type TEXT NOT NULL,
        old_price REAL NOT NULL,
        new_price REAL NOT NULL,
        currency_symbol TEXT NOT NULL,
        message TEXT NOT NULL,
        triggered_at INTEGER NOT NULL,
        desktop_sent INTEGER NOT NULL DEFAULT 0,
        FOREIGN KEY(product_id) REFERENCES products(id) ON DELETE CASCADE
      )
      """.trimIndent()
    )
    db.execSQL("CREATE INDEX idx_alerts_time ON alert_events(triggered_at DESC)")
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    if (oldVersion < 2) {
      db.execSQL("ALTER TABLE products ADD COLUMN consecutive_failures INTEGER NOT NULL DEFAULT 0")
    }
  }

  fun insertProduct(product: TrackedProduct): Long {
    val db = writableDatabase
    return db.insertOrThrow("products", null, product.toValues())
  }

  fun updateProduct(product: TrackedProduct) {
    writableDatabase.update(
      "products",
      product.toValues(),
      "id = ?",
      arrayOf(product.id.toString()),
    )
  }

  fun deleteProduct(productId: Long) {
    writableDatabase.delete("products", "id = ?", arrayOf(productId.toString()))
  }

  fun getAllProducts(): List<TrackedProduct> {
    val items = mutableListOf<TrackedProduct>()
    readableDatabase.rawQuery(
      "SELECT * FROM products ORDER BY created_at DESC",
      null,
    ).use { c ->
      while (c.moveToNext()) items += c.toProduct()
    }
    return items
  }

  fun getProductById(id: Long): TrackedProduct? {
    readableDatabase.rawQuery(
      "SELECT * FROM products WHERE id = ? LIMIT 1",
      arrayOf(id.toString()),
    ).use { c ->
      return if (c.moveToFirst()) c.toProduct() else null
    }
  }

  fun insertPricePoint(point: PricePoint): Long {
    val values = ContentValues().apply {
      put("product_id", point.productId)
      put("price", point.price)
      put("in_stock", if (point.inStock) 1 else 0)
      put("source", point.source.name)
      put("checked_at", point.checkedAt)
    }
    return writableDatabase.insertOrThrow("price_history", null, values)
  }

  fun getPriceHistory(productId: Long): List<PricePoint> {
    val list = mutableListOf<PricePoint>()
    readableDatabase.rawQuery(
      "SELECT * FROM price_history WHERE product_id = ? ORDER BY checked_at ASC",
      arrayOf(productId.toString()),
    ).use { c ->
      while (c.moveToNext()) {
        list += PricePoint(
          id = c.getLong(c.getColumnIndexOrThrow("id")),
          productId = c.getLong(c.getColumnIndexOrThrow("product_id")),
          price = c.getDouble(c.getColumnIndexOrThrow("price")),
          inStock = c.getInt(c.getColumnIndexOrThrow("in_stock")) == 1,
          source = runCatching {
            PriceSource.valueOf(c.getString(c.getColumnIndexOrThrow("source")))
          }.getOrDefault(PriceSource.FAST_HTML),
          checkedAt = c.getLong(c.getColumnIndexOrThrow("checked_at")),
        )
      }
    }
    return list
  }

  fun getRecentSparklines(limitPerProduct: Int = 16): Map<Long, List<Double>> {
    val result = mutableMapOf<Long, MutableList<Double>>()
    readableDatabase.rawQuery(
      "SELECT product_id, price FROM price_history ORDER BY checked_at ASC",
      null,
    ).use { c ->
      while (c.moveToNext()) {
        val pid = c.getLong(0)
        val price = c.getDouble(1)
        val bucket = result.getOrPut(pid) { mutableListOf() }
        bucket += price
      }
    }
    return result.mapValues { (_, list) ->
      if (list.size <= limitPerProduct) list else list.takeLast(limitPerProduct)
    }
  }

  fun insertAlertEvent(event: AlertEvent): Long {
    val values = ContentValues().apply {
      put("product_id", event.productId)
      put("product_title", event.productTitle)
      put("type", event.type.name)
      put("old_price", event.oldPrice)
      put("new_price", event.newPrice)
      put("currency_symbol", event.currencySymbol)
      put("message", event.message)
      put("triggered_at", event.triggeredAt)
      put("desktop_sent", if (event.desktopSent) 1 else 0)
    }
    return writableDatabase.insertOrThrow("alert_events", null, values)
  }

  fun getAlertEvents(limit: Int = 100): List<AlertEvent> {
    val list = mutableListOf<AlertEvent>()
    readableDatabase.rawQuery(
      "SELECT * FROM alert_events ORDER BY triggered_at DESC LIMIT ?",
      arrayOf(limit.toString()),
    ).use { c ->
      while (c.moveToNext()) {
        list += AlertEvent(
          id = c.getLong(c.getColumnIndexOrThrow("id")),
          productId = c.getLong(c.getColumnIndexOrThrow("product_id")),
          productTitle = c.getString(c.getColumnIndexOrThrow("product_title")),
          type = runCatching {
            AlertType.valueOf(c.getString(c.getColumnIndexOrThrow("type")))
          }.getOrDefault(AlertType.PRICE_DROP),
          oldPrice = c.getDouble(c.getColumnIndexOrThrow("old_price")),
          newPrice = c.getDouble(c.getColumnIndexOrThrow("new_price")),
          currencySymbol = c.getString(c.getColumnIndexOrThrow("currency_symbol")),
          message = c.getString(c.getColumnIndexOrThrow("message")),
          triggeredAt = c.getLong(c.getColumnIndexOrThrow("triggered_at")),
          desktopSent = c.getInt(c.getColumnIndexOrThrow("desktop_sent")) == 1,
        )
      }
    }
    return list
  }

  fun clearAlerts() {
    writableDatabase.delete("alert_events", null, null)
  }

  private fun TrackedProduct.toValues(): ContentValues = ContentValues().apply {
    put("title", title)
    put("url", url)
    put("store_host", storeHost)
    put("image_url", imageUrl)
    put("currency_symbol", currencySymbol)
    put("current_price", currentPrice)
    put("initial_price", initialPrice)
    put("lowest_price", lowestPrice)
    put("highest_price", highestPrice)
    if (targetPrice != null) put("target_price", targetPrice) else putNull("target_price")
    put("drop_threshold_percent", dropThresholdPercent)
    put("notify_on_drop", if (notifyOnDrop) 1 else 0)
    put("notify_on_increase", if (notifyOnIncrease) 1 else 0)
    put("notify_on_target", if (notifyOnTarget) 1 else 0)
    put("notify_on_stock", if (notifyOnStock) 1 else 0)
    put("in_stock", if (inStock) 1 else 0)
    put("primary_selector", primarySelector)
    put("fallback_selectors", json.encodeToString(fallbackSelectors))
    put("anchor_text", anchorText)
    put("check_interval_minutes", checkIntervalMinutes)
    put("last_checked_at", lastCheckedAt)
    put("last_error", lastError)
    put("consecutive_failures", consecutiveFailures)
    put("status", status.name)
    put("created_at", createdAt)
  }

  private fun Cursor.toProduct(): TrackedProduct {
    val targetIdx = getColumnIndexOrThrow("target_price")
    val fallbacksRaw = getString(getColumnIndexOrThrow("fallback_selectors"))
    val fallbacks = runCatching { json.decodeFromString<List<String>>(fallbacksRaw) }
      .getOrDefault(emptyList())
    return TrackedProduct(
      id = getLong(getColumnIndexOrThrow("id")),
      title = getString(getColumnIndexOrThrow("title")),
      url = getString(getColumnIndexOrThrow("url")),
      storeHost = getString(getColumnIndexOrThrow("store_host")),
      imageUrl = getString(getColumnIndexOrThrow("image_url")),
      currencySymbol = getString(getColumnIndexOrThrow("currency_symbol")),
      currentPrice = getDouble(getColumnIndexOrThrow("current_price")),
      initialPrice = getDouble(getColumnIndexOrThrow("initial_price")),
      lowestPrice = getDouble(getColumnIndexOrThrow("lowest_price")),
      highestPrice = getDouble(getColumnIndexOrThrow("highest_price")),
      targetPrice = if (isNull(targetIdx)) null else getDouble(targetIdx),
      dropThresholdPercent = getDouble(getColumnIndexOrThrow("drop_threshold_percent")),
      notifyOnDrop = getInt(getColumnIndexOrThrow("notify_on_drop")) == 1,
      notifyOnIncrease = getInt(getColumnIndexOrThrow("notify_on_increase")) == 1,
      notifyOnTarget = getInt(getColumnIndexOrThrow("notify_on_target")) == 1,
      notifyOnStock = getInt(getColumnIndexOrThrow("notify_on_stock")) == 1,
      inStock = getInt(getColumnIndexOrThrow("in_stock")) == 1,
      primarySelector = getString(getColumnIndexOrThrow("primary_selector")),
      fallbackSelectors = fallbacks,
      anchorText = getString(getColumnIndexOrThrow("anchor_text")),
      checkIntervalMinutes = getInt(getColumnIndexOrThrow("check_interval_minutes")),
      lastCheckedAt = getLong(getColumnIndexOrThrow("last_checked_at")),
      lastError = getString(getColumnIndexOrThrow("last_error")),
      consecutiveFailures = getColumnIndex("consecutive_failures").let { idx ->
        if (idx >= 0) getInt(idx) else 0
      },
      status = runCatching {
        TrackingStatus.valueOf(getString(getColumnIndexOrThrow("status")))
      }.getOrDefault(TrackingStatus.ACTIVE),
      createdAt = getLong(getColumnIndexOrThrow("created_at")),
    )
  }

  companion object {
    private const val DATABASE_NAME = "pricedrop.db"
    private const val DATABASE_VERSION = 2
  }
}
