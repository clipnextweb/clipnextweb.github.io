package com.example.admin

import com.example.admin.data.AdminConfigVersionMeta
import com.example.admin.data.AdminConfigVersionPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class AdminConfigVersionTest {

  @Test
  fun configVersion_incrementsMonotonicallyOnAdminMutations() {
    assertEquals(1L, AdminConfigVersionPolicy.nextVersion(0L))
    assertEquals(6L, AdminConfigVersionPolicy.nextVersion(5L))
    assertEquals(1L, AdminConfigVersionPolicy.nextVersion(-3L))

    val defaultMeta = AdminConfigVersionMeta()
    assertEquals(0L, defaultMeta.configVersion)
    assertEquals(0L, defaultMeta.updatedAt)
  }
}
