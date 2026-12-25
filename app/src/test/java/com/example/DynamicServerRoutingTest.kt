package com.example

import com.example.data.DynamicServerConfig
import com.example.data.DynamicServerRoutingPolicy
import com.example.data.VideoUploadTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicServerRoutingTest {
  private fun sampleServer(id: String, enabled: Boolean = true) =
    DynamicServerConfig(
      id = id,
      label = "Server $id",
      enabled = enabled,
      apiKey = "AIzaTestKey_$id",
      databaseUrl = "https://$id-default-rtdb.firebaseio.com",
      projectId = "proj-$id",
      appId = "1:12345:web:$id",
    )

  @Test
  fun validConfigRequiresCoreFirebaseFields() {
    val valid =
      DynamicServerConfig(
        id = "srv_1",
        label = "Server #1",
        enabled = true,
        apiKey = "AIzaTestKey",
        databaseUrl = "https://srv1-default-rtdb.firebaseio.com",
        projectId = "srv-1",
        appId = "1:12345:web:abc",
      )
    assertTrue(valid.isValidConfig())

    assertFalse(valid.copy(apiKey = "").isValidConfig())
    assertFalse(valid.copy(databaseUrl = "").isValidConfig())
    assertFalse(valid.copy(projectId = "").isValidConfig())
    assertFalse(valid.copy(appId = "").isValidConfig())
  }

  @Test
  fun fingerprintChangesWhenServerCredentialsChange() {
    val base =
      DynamicServerConfig(
        id = "srv_1",
        apiKey = "keyA",
        databaseUrl = "https://srv1.firebaseio.com",
        projectId = "proj-1",
        appId = "1:1:web:a",
      )
    val modified = base.copy(projectId = "proj-2", databaseUrl = "https://srv2.firebaseio.com")
    assertEquals(base.fingerprint(), base.copy().fingerprint())
    assertNotEquals(base.fingerprint(), modified.fingerprint())
  }

  @Test
  fun uploadTargetUsesDynamicServerOnlyWhenActiveDynamicServerExists() {
    val servers = listOf(sampleServer("s1", enabled = true), sampleServer("s2", enabled = false))
    assertEquals(VideoUploadTarget.DYNAMIC_SERVER_ONLY, DynamicServerRoutingPolicy.resolveUploadTarget(servers))
    assertEquals(1, DynamicServerRoutingPolicy.activeServers(servers).size)
  }

  @Test
  fun uploadTargetBlocksPrimaryLeakWhenDynamicServersConfiguredButAllDisabled() {
    val servers = listOf(sampleServer("s1", enabled = false), sampleServer("s2", enabled = false))
    assertEquals(
      VideoUploadTarget.BLOCKED_NO_ACTIVE_DYNAMIC_SERVER,
      DynamicServerRoutingPolicy.resolveUploadTarget(servers),
    )
    assertEquals(VideoUploadTarget.PRIMARY_FALLBACK, DynamicServerRoutingPolicy.resolveUploadTarget(emptyList()))
  }

  @Test
  fun roundRobinIndexRotatesEvenlyAcrossActiveServers() {
    assertEquals(0, DynamicServerRoutingPolicy.pickRoundRobinIndex(1L, 3))
    assertEquals(1, DynamicServerRoutingPolicy.pickRoundRobinIndex(2L, 3))
    assertEquals(2, DynamicServerRoutingPolicy.pickRoundRobinIndex(3L, 3))
    assertEquals(0, DynamicServerRoutingPolicy.pickRoundRobinIndex(4L, 3))
    assertEquals(1, DynamicServerRoutingPolicy.pickRoundRobinIndex(5L, 3))
  }
}
