package com.pricedrop.app.worker

import com.pricedrop.app.data.model.TrackedProduct
import com.pricedrop.app.data.model.TrackingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulePolicyTest {

  private fun sampleProduct(
    intervalMinutes: Int = 60,
    lastCheckedAt: Long = 0L,
    status: TrackingStatus = TrackingStatus.ACTIVE,
  ) = TrackedProduct(
    id = 1L,
    title = "Sample",
    url = "https://www.flipkart.com/p/itm1",
    storeHost = "www.flipkart.com",
    currentPrice = 999.0,
    initialPrice = 1099.0,
    lowestPrice = 999.0,
    highestPrice = 1099.0,
    primarySelector = "AUTO",
    checkIntervalMinutes = intervalMinutes,
    lastCheckedAt = lastCheckedAt,
    status = status,
  )

  @Test
  fun effectiveIntervalMinutes_picksFastestActiveAndIgnoresPaused() {
    val pausedFast = sampleProduct(intervalMinutes = 15, status = TrackingStatus.PAUSED)
    val activeSlow = sampleProduct(intervalMinutes = 360, status = TrackingStatus.ACTIVE)
    assertEquals(60, SchedulePolicy.effectiveIntervalMinutes(60, listOf(pausedFast, activeSlow)))

    val activeFast = sampleProduct(intervalMinutes = 15, status = TrackingStatus.ACTIVE)
    assertEquals(15, SchedulePolicy.effectiveIntervalMinutes(60, listOf(activeSlow, activeFast)))

    val tooLow = sampleProduct(intervalMinutes = 5, status = TrackingStatus.ACTIVE)
    assertEquals(15, SchedulePolicy.effectiveIntervalMinutes(60, listOf(tooLow)))
  }

  @Test
  fun isProductDue_respectsFlexTolerancePausedAndForceAll() {
    val now = 1_000_000_000L

    // Checked 57 minutes ago for a 60m interval -> within 5m flex -> should be due
    val slightlyEarly = sampleProduct(
      intervalMinutes = 60,
      lastCheckedAt = now - (57 * 60_000L),
    )
    assertTrue(SchedulePolicy.isProductDue(slightlyEarly, now, forceAll = false))

    // Checked 40 minutes ago for a 60m interval -> not yet due
    val tooRecent = sampleProduct(
      intervalMinutes = 60,
      lastCheckedAt = now - (40 * 60_000L),
    )
    assertFalse(SchedulePolicy.isProductDue(tooRecent, now, forceAll = false))
    assertTrue(SchedulePolicy.isProductDue(tooRecent, now, forceAll = true))

    // Paused products are never checked even when forced
    val paused = sampleProduct(
      intervalMinutes = 15,
      lastCheckedAt = 0L,
      status = TrackingStatus.PAUSED,
    )
    assertFalse(SchedulePolicy.isProductDue(paused, now, forceAll = false))
    assertFalse(SchedulePolicy.isProductDue(paused, now, forceAll = true))
  }
}
