package com.setupadprebidreactnative

import org.prebid.mobile.api.data.SdkType

/** Tracks failures of the configured sources in one load cycle. */
internal class SourceFailureTracker {
  private val failures = mutableMapOf<SdkType, String>()
  private var expectedSources = setOf(SdkType.PREBID, SdkType.GAM)

  fun reset(sources: Set<SdkType> = expectedSources) {
    failures.clear()
    expectedSources = sources
  }

  /** Returns an error only when no source can fill the ad. */
  fun record(sdk: SdkType?, error: String): String? {
    if (sdk == null) {
      reset()
      return error
    }
    if (sdk !in expectedSources) return null
    failures[sdk] = error
    if (!failures.keys.containsAll(expectedSources)) return null
    val finalError = failures.values.joinToString("; ")
    reset()
    return finalError
  }
}
