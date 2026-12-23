package com.setupadprebidreactnative

import org.prebid.mobile.api.data.SdkType

/** Tracks failures of the configured sources in one load cycle. */
internal class SourceFailureTracker {
  private val failures = mutableMapOf<SdkType, String>()
  private var expectedSources = emptySet<SdkType>()
  private var hasBeenReset = false

  fun reset(sources: Set<SdkType>) {
    failures.clear()
    expectedSources = sources
    hasBeenReset = true
  }

  fun clear() = failures.clear()

  /** Returns an error only when no source can fill the ad. */
  fun record(sdk: SdkType?, error: String): String? {
    check(hasBeenReset) { "Call reset() before recording source failures" }
    if (sdk == null) {
      clear()
      return error
    }
    if (sdk !in expectedSources) return null
    failures[sdk] = error
    if (!failures.keys.containsAll(expectedSources)) return null
    val finalError = failures.values.joinToString("; ")
    clear()
    return finalError
  }
}
