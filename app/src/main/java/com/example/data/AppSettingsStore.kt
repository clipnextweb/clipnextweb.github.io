package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class YourIdMonetizationConfig(
  val enabled: Boolean = true,
  val metaTagCode: String = "",
  val monetagMeta: String = "",
  val adsterraMeta: String = "",
  val username: String = "",
)

data class AppSettings(
  val isDarkMode: Boolean = false,
  val autoPlayOnWatch: Boolean = true,
  val dataSaverMode: Boolean = false,
  val notificationsEnabled: Boolean = true,
  val yourIdMonetization: YourIdMonetizationConfig = YourIdMonetizationConfig(),
)

class AppSettingsStore(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _settings = MutableStateFlow(readFromPrefs())
  val settings: StateFlow<AppSettings> = _settings.asStateFlow()

  private fun readFromPrefs(): AppSettings {
    val legacyMeta = prefs.getString(KEY_USER_META_TAG_CODE, "").orEmpty()
    val savedMonetag = prefs.getString(KEY_USER_MONETAG_META, "").orEmpty()
    val savedAdsterra = prefs.getString(KEY_USER_ADSTERRA_META, "").orEmpty()
    val savedUsername = prefs.getString(KEY_USER_PUBLIC_HANDLE, "").orEmpty()
    val resolvedCombined =
      listOf(savedMonetag, savedAdsterra).filter { it.isNotBlank() }.joinToString("\n")
        .ifBlank { legacyMeta }
    return AppSettings(
      isDarkMode = prefs.getBoolean(KEY_DARK_MODE, false),
      autoPlayOnWatch = prefs.getBoolean(KEY_AUTOPLAY_WATCH, true),
      dataSaverMode = prefs.getBoolean(KEY_DATA_SAVER, false),
      notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, true),
      yourIdMonetization =
        YourIdMonetizationConfig(
          enabled = prefs.getBoolean(KEY_USER_MONETIZATION_ENABLED, true),
          metaTagCode = resolvedCombined,
          monetagMeta = savedMonetag,
          adsterraMeta = savedAdsterra,
          username = savedUsername,
        ),
    )
  }

  fun setDarkMode(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    _settings.value = _settings.value.copy(isDarkMode = enabled)
  }

  fun setAutoPlayOnWatch(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_AUTOPLAY_WATCH, enabled).apply()
    _settings.value = _settings.value.copy(autoPlayOnWatch = enabled)
  }

  fun setDataSaverMode(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_DATA_SAVER, enabled).apply()
    _settings.value = _settings.value.copy(dataSaverMode = enabled)
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
    _settings.value = _settings.value.copy(notificationsEnabled = enabled)
  }

  fun ensurePublicUsername(userId: String, displayName: String): String {
    val existing = prefs.getString(KEY_USER_PUBLIC_HANDLE, "").orEmpty()
    if (MetaTagValidator.isValidUsername(existing)) return existing
    val generated = MetaTagValidator.buildUsernameCandidate(displayName, userId)
    prefs.edit().putString(KEY_USER_PUBLIC_HANDLE, generated).apply()
    _settings.value =
      _settings.value.copy(
        yourIdMonetization = _settings.value.yourIdMonetization.copy(username = generated)
      )
    return generated
  }

  fun saveMetaVerification(
    username: String,
    monetagMeta: String,
    adsterraMeta: String,
  ) {
    val cleanUsername = username.trim().take(30)
    val cleanMonetag = monetagMeta.trim().take(MetaTagValidator.MAX_META_TAG_LENGTH)
    val cleanAdsterra = adsterraMeta.trim().take(MetaTagValidator.MAX_META_TAG_LENGTH)
    val combined =
      listOf(cleanMonetag, cleanAdsterra).filter { it.isNotBlank() }.joinToString("\n")
    prefs
      .edit()
      .putBoolean(KEY_USER_MONETIZATION_ENABLED, true)
      .putString(KEY_USER_PUBLIC_HANDLE, cleanUsername)
      .putString(KEY_USER_MONETAG_META, cleanMonetag)
      .putString(KEY_USER_ADSTERRA_META, cleanAdsterra)
      .putString(KEY_USER_META_TAG_CODE, combined)
      .apply()
    _settings.value =
      _settings.value.copy(
        yourIdMonetization =
          YourIdMonetizationConfig(
            enabled = true,
            metaTagCode = combined,
            monetagMeta = cleanMonetag,
            adsterraMeta = cleanAdsterra,
            username = cleanUsername.ifBlank { _settings.value.yourIdMonetization.username },
          )
      )
  }

  fun deleteMetaVerification() {
    prefs
      .edit()
      .putBoolean(KEY_USER_MONETIZATION_ENABLED, true)
      .remove(KEY_USER_MONETAG_META)
      .remove(KEY_USER_ADSTERRA_META)
      .remove(KEY_USER_META_TAG_CODE)
      .apply()
    _settings.value =
      _settings.value.copy(
        yourIdMonetization =
          _settings.value.yourIdMonetization.copy(
            enabled = true,
            metaTagCode = "",
            monetagMeta = "",
            adsterraMeta = "",
          )
      )
  }

  fun saveYourIdMetaTag(metaTagCode: String) {
    saveMetaVerification(
      username = _settings.value.yourIdMonetization.username,
      monetagMeta = metaTagCode,
      adsterraMeta = "",
    )
  }

  fun deleteYourIdMetaTag() {
    deleteMetaVerification()
  }

  private companion object {
    const val PREFS_NAME = "clipnest_app_settings"
    const val KEY_DARK_MODE = "dark_mode"
    const val KEY_AUTOPLAY_WATCH = "autoplay_watch"
    const val KEY_DATA_SAVER = "data_saver"
    const val KEY_NOTIFICATIONS = "notifications_enabled"
    const val KEY_USER_MONETIZATION_ENABLED = "user_monetization_enabled"
    const val KEY_USER_META_TAG_CODE = "user_meta_tag_code"
    const val KEY_USER_MONETAG_META = "user_monetag_meta"
    const val KEY_USER_ADSTERRA_META = "user_adsterra_meta"
    const val KEY_USER_PUBLIC_HANDLE = "user_public_handle"
  }
}
