package com.example.data

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class DynamicServerConfig(
  val id: String = "",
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

  fun fingerprint(): String =
    "$apiKey|$databaseUrl|$projectId|$appId".hashCode().toUInt().toString(16)
}

enum class VideoUploadTarget {
  DYNAMIC_SERVER_ONLY,
  PRIMARY_FALLBACK,
  BLOCKED_NO_ACTIVE_DYNAMIC_SERVER,
}

object DynamicServerRoutingPolicy {
  fun activeServers(servers: List<DynamicServerConfig>): List<DynamicServerConfig> =
    servers.filter { it.enabled && it.isValidConfig() }

  fun resolveUploadTarget(allServers: List<DynamicServerConfig>): VideoUploadTarget {
    if (activeServers(allServers).isNotEmpty()) {
      return VideoUploadTarget.DYNAMIC_SERVER_ONLY
    }
    return if (allServers.isNotEmpty()) {
      VideoUploadTarget.BLOCKED_NO_ACTIVE_DYNAMIC_SERVER
    } else {
      VideoUploadTarget.PRIMARY_FALLBACK
    }
  }

  fun pickRoundRobinIndex(counterOneBased: Long, serverCount: Int): Int {
    if (serverCount <= 0) return 0
    return (((counterOneBased - 1L).coerceAtLeast(0L)) % serverCount).toInt()
  }
}

class DynamicServerArrayStore(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _servers = MutableStateFlow(readArray())
  val servers: StateFlow<List<DynamicServerConfig>> = _servers.asStateFlow()

  private val _assignedServerId = MutableStateFlow(prefs.getString(KEY_ASSIGNED_SERVER_ID, null))
  val assignedServerId: StateFlow<String?> = _assignedServerId.asStateFlow()

  val clientInstanceId: String by lazy {
    val existing = prefs.getString(KEY_CLIENT_INSTANCE_ID, null)
    if (!existing.isNullOrBlank()) {
      existing
    } else {
      val generated = UUID.randomUUID().toString()
      prefs.edit().putString(KEY_CLIENT_INSTANCE_ID, generated).apply()
      generated
    }
  }

  private fun readArray(): List<DynamicServerConfig> {
    val raw = prefs.getString(KEY_ARRAY_JSON, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.getJSONObject(i)
          val id = obj.optString("id").ifBlank { "srv_${i + 1}" }
          add(
            DynamicServerConfig(
              id = id,
              label = obj.optString("label"),
              enabled = obj.optBoolean("enabled", true),
              apiKey = obj.optString("apiKey"),
              authDomain = obj.optString("authDomain"),
              databaseUrl = obj.optString("databaseUrl"),
              projectId = obj.optString("projectId"),
              storageBucket = obj.optString("storageBucket"),
              messagingSenderId = obj.optString("messagingSenderId"),
              appId = obj.optString("appId"),
              measurementId = obj.optString("measurementId"),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun saveArray(
    list: List<DynamicServerConfig>,
    configVersion: Long = 0L,
    serverUpdatedAtMs: Long = 0L,
    timestampMs: Long = System.currentTimeMillis(),
  ) {
    val array = JSONArray()
    list.forEach { server ->
      array.put(
        JSONObject().apply {
          put("id", server.id)
          put("label", server.label)
          put("enabled", server.enabled)
          put("apiKey", server.apiKey)
          put("authDomain", server.authDomain)
          put("databaseUrl", server.databaseUrl)
          put("projectId", server.projectId)
          put("storageBucket", server.storageBucket)
          put("messagingSenderId", server.messagingSenderId)
          put("appId", server.appId)
          put("measurementId", server.measurementId)
        }
      )
    }
    prefs.edit()
      .putString(KEY_ARRAY_JSON, array.toString())
      .putLong(KEY_CACHE_TIMESTAMP_MS, timestampMs)
      .putLong(KEY_CONFIG_VERSION, configVersion)
      .putLong(KEY_SERVER_UPDATED_AT_MS, serverUpdatedAtMs)
      .apply()
    _servers.value = list

    val activeIds = list.filter { it.enabled && it.isValidConfig() }.map { it.id }.toSet()
    val currentAssigned = _assignedServerId.value
    if (currentAssigned != null && currentAssigned !in activeIds) {
      setAssignedServerId(null)
    }
  }

  fun lastTimestampMs(): Long = prefs.getLong(KEY_CACHE_TIMESTAMP_MS, 0L)

  fun lastConfigVersion(): Long = prefs.getLong(KEY_CONFIG_VERSION, 0L)

  fun lastServerUpdatedAtMs(): Long = prefs.getLong(KEY_SERVER_UPDATED_AT_MS, 0L)

  fun updateTimestampOnly(timestampMs: Long = System.currentTimeMillis()) {
    prefs.edit().putLong(KEY_CACHE_TIMESTAMP_MS, timestampMs).apply()
  }

  fun setAssignedServerId(serverId: String?) {
    if (serverId.isNullOrBlank()) {
      prefs.edit().remove(KEY_ASSIGNED_SERVER_ID).apply()
      _assignedServerId.value = null
    } else {
      prefs.edit().putString(KEY_ASSIGNED_SERVER_ID, serverId).apply()
      _assignedServerId.value = serverId
    }
  }

  private companion object {
    const val PREFS_NAME = "clipnest_user_dynamic_servers"
    const val KEY_ARRAY_JSON = "dynamic_servers_array_json"
    const val KEY_CACHE_TIMESTAMP_MS = "dynamic_servers_cache_ts"
    const val KEY_CONFIG_VERSION = "dynamic_servers_cfg_ver"
    const val KEY_SERVER_UPDATED_AT_MS = "dynamic_servers_srv_upd"
    const val KEY_ASSIGNED_SERVER_ID = "assigned_dynamic_server_id"
    const val KEY_CLIENT_INSTANCE_ID = "client_instance_id"
  }
}
