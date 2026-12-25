package com.example.admin.data

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class AdminAdScriptItem(
  val id: String = "scr_${UUID.randomUUID().toString().take(8)}",
  val title: String = "",
  val enabled: Boolean = true,
  val scriptCode: String = "",
)

class AdminAdScriptLocalCache(@Suppress("UNUSED_PARAMETER") context: Context) {
  private val _scripts = MutableStateFlow<List<AdminAdScriptItem>>(emptyList())
  val scripts: StateFlow<List<AdminAdScriptItem>> = _scripts.asStateFlow()

  fun saveLocal(list: List<AdminAdScriptItem>) {
    _scripts.value = list
  }
}
