package com.example.data

sealed interface ResolvedAdSpec {
  data object None : ResolvedAdSpec

  data class WebView(
    val url: String = "",
    val html: String = "",
    val scriptOverride: String = "",
  ) : ResolvedAdSpec

  data class AdMobNative(
    val adUnitId: String,
  ) : ResolvedAdSpec
}

object DynamicAdResolver {
  private val ADMOB_UNIT_ID_REGEX = Regex("""^ca-app-pub-\d{10,}/\d{6,}$""")
  private val ADMOB_APP_ID_REGEX = Regex("""^ca-app-pub-\d{10,}~\d{6,}$""")

  fun isAdMobAdUnitId(rawInput: String?): Boolean {
    val clean = rawInput?.trim().orEmpty()
    if (clean.isEmpty() || clean.contains('\n') || clean.contains('<')) return false
    return ADMOB_UNIT_ID_REGEX.matches(clean)
  }

  fun isAdMobAppId(rawInput: String?): Boolean {
    val clean = rawInput?.trim().orEmpty()
    if (clean.isEmpty() || clean.contains('\n') || clean.contains('<')) return false
    return ADMOB_APP_ID_REGEX.matches(clean)
  }

  fun resolveAdminSlotAd(
    config: AdSlotConfig?,
    overrideAdScript: String? = null,
  ): ResolvedAdSpec {
    if (config == null || !config.enabled) {
      return ResolvedAdSpec.None
    }
    val cleanOverride = overrideAdScript?.trim().orEmpty()
    return when (config.resolvedAdType()) {
      AdSlotType.ADMOB_NATIVE -> {
        val unitId = config.admobNativeUnitId.trim()
        when {
          unitId.isNotBlank() && !isAdMobAppId(unitId) ->
            ResolvedAdSpec.AdMobNative(adUnitId = unitId)
          isAdMobAdUnitId(cleanOverride) ->
            ResolvedAdSpec.AdMobNative(adUnitId = cleanOverride)
          else -> ResolvedAdSpec.None
        }
      }
      AdSlotType.WEBVIEW_ADSTERRA -> {
        val cleanUrl = config.adUrl.trim()
        val cleanHtml = config.adHtml.trim()
        when {
          isAdMobAdUnitId(cleanOverride) ->
            ResolvedAdSpec.AdMobNative(adUnitId = cleanOverride)
          cleanOverride.isBlank() && isAdMobAdUnitId(cleanUrl) ->
            ResolvedAdSpec.AdMobNative(adUnitId = cleanUrl)
          cleanOverride.isBlank() && cleanUrl.isBlank() && isAdMobAdUnitId(cleanHtml) ->
            ResolvedAdSpec.AdMobNative(adUnitId = cleanHtml)
          isAdMobAppId(cleanOverride) -> ResolvedAdSpec.None
          cleanOverride.isBlank() && isAdMobAppId(cleanUrl) -> ResolvedAdSpec.None
          cleanOverride.isBlank() && cleanUrl.isBlank() && isAdMobAppId(cleanHtml) ->
            ResolvedAdSpec.None
          cleanOverride.isBlank() && cleanUrl.isBlank() && cleanHtml.isBlank() ->
            ResolvedAdSpec.None
          else ->
            ResolvedAdSpec.WebView(
              url = cleanUrl,
              html = cleanHtml,
              scriptOverride = cleanOverride,
            )
        }
      }
    }
  }

  fun resolveUserVideoAd(
    monetizationEnabled: Boolean,
    rawUserAdInput: String?,
  ): ResolvedAdSpec {
    val trimmed = rawUserAdInput?.trim().orEmpty()
    if (!monetizationEnabled || trimmed.isBlank() || isAdMobAppId(trimmed)) {
      return ResolvedAdSpec.None
    }
    return if (isAdMobAdUnitId(trimmed)) {
      ResolvedAdSpec.AdMobNative(adUnitId = trimmed)
    } else {
      ResolvedAdSpec.WebView(scriptOverride = trimmed)
    }
  }
}
