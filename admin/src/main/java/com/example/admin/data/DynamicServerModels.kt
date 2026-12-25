package com.example.admin.data

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class DynamicServerConfig(
  val id: String = "srv_${UUID.randomUUID().toString().take(8)}",
  val label: String = "",
  val enabled: Boolean = true,
  val apiKey: String = "",
  val authDomain: String = "",
  val databaseUrl: String = "",
  val projectId: String = "",
  val storageBucket: String = "",
  val messagingSenderId: String = "",
  val appId: String = "",
  val measurementId: String = "",
) {
  fun isValidConfig(): Boolean =
    apiKey.isNotBlank() &&
      databaseUrl.isNotBlank() &&
      projectId.isNotBlank() &&
      appId.isNotBlank()
}

fun parseFirebaseJsConfig(raw: String, existingId: String? = null, existingLabel: String = ""): DynamicServerConfig? {
  fun extractField(vararg names: String): String {
    for (name in names) {
      val regex = Regex("""['"]?$name['"]?\s*:\s*['"]([^'"]+)['"]""")
      val value = regex.find(raw)?.groupValues?.getOrNull(1)?.trim()
      if (!value.isNullOrEmpty()) return value
    }
    return ""
  }

  val apiKey = extractField("apiKey")
  val authDomain = extractField("authDomain")
  val databaseUrl = extractField("databaseURL", "databaseUrl")
  val projectId = extractField("projectId")
  val storageBucket = extractField("storageBucket")
  val messagingSenderId = extractField("messagingSenderId")
  val appId = extractField("appId")
  val measurementId = extractField("measurementId")

  if (apiKey.isEmpty() && projectId.isEmpty() && databaseUrl.isEmpty() && appId.isEmpty()) {
    return null
  }

  return DynamicServerConfig(
    id = existingId ?: "srv_${UUID.randomUUID().toString().take(8)}",
    label = existingLabel,
    enabled = true,
    apiKey = apiKey,
    authDomain = authDomain,
    databaseUrl = databaseUrl,
    projectId = projectId,
    storageBucket = storageBucket,
    messagingSenderId = messagingSenderId,
    appId = appId,
    measurementId = measurementId,
  )
}

class DynamicServerLocalCache(@Suppress("UNUSED_PARAMETER") context: Context) {
  private val _servers = MutableStateFlow<List<DynamicServerConfig>>(emptyList())
  val servers: StateFlow<List<DynamicServerConfig>> = _servers.asStateFlow()

  fun saveLocal(list: List<DynamicServerConfig>) {
    _servers.value = list
  }
}
