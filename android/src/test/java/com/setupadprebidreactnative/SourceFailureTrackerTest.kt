package com.setupadprebidreactnative

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.prebid.mobile.api.data.SdkType

class SourceFailureTrackerTest {
  @Test fun oneSourceFailureCanBeFollowedBySuccess() {
    val tracker = SourceFailureTracker()
    tracker.reset(setOf(SdkType.PREBID, SdkType.GAM))
    assertNull(tracker.record(SdkType.PREBID, "no bid"))
    tracker.clear()
    assertNull(tracker.record(SdkType.GAM, "no fill"))
  }

  @Test fun bothSourceFailuresProduceOneFinalError() {
    val tracker = SourceFailureTracker()
    tracker.reset(setOf(SdkType.PREBID, SdkType.GAM))
    assertNull(tracker.record(SdkType.PREBID, "no bid"))
    assertEquals("no bid; no fill", tracker.record(SdkType.GAM, "no fill"))
    assertNull(tracker.record(SdkType.PREBID, "next cycle"))
  }

  @Test fun unlabelledFailureIsAlreadyFinal() {
    val tracker = SourceFailureTracker()
    tracker.reset(setOf(SdkType.PREBID, SdkType.GAM))
    assertEquals("loader error", tracker.record(null, "loader error"))
  }

  @Test(expected = IllegalStateException::class)
  fun recordBeforeResetIsRejected() {
    SourceFailureTracker().record(SdkType.PREBID, "no bid")
  }

  @Test fun yangoFailureWaitsForAllConfiguredSources() {
    val tracker = SourceFailureTracker()
    tracker.reset(setOf(SdkType.PREBID, SdkType.GAM, SdkType.YANDEX))
    assertNull(tracker.record(SdkType.PREBID, "no bid"))
    assertNull(tracker.record(SdkType.GAM, "no fill"))
    assertEquals("no bid; no fill; yango error", tracker.record(SdkType.YANDEX, "yango error"))
  }

  @Test fun yangoWithoutGamProducesFinalErrorAfterPrebidFails() {
    val tracker = SourceFailureTracker()
    tracker.reset(setOf(SdkType.PREBID, SdkType.YANDEX))
    assertNull(tracker.record(SdkType.PREBID, "no bid"))
    assertEquals("no bid; yango error", tracker.record(SdkType.YANDEX, "yango error"))
  }
}
