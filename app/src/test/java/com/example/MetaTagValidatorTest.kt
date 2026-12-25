package com.example

import com.example.data.MetaTagValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaTagValidatorTest {

  @Test
  fun validMonetagAndAdsterraMetaTagsPass() {
    val monetag = """<meta name="monetag" content="9a8b7c6d5e4f3a2b1c">"""
    val adsterra = """<meta name="adsterra-site-verification" content="verify_token_123" />"""
    assertEquals(monetag, MetaTagValidator.validateMetaTag(monetag, "Monetag").getOrThrow())
    assertEquals(adsterra, MetaTagValidator.validateMetaTag(adsterra, "Adsterra").getOrThrow())
    assertEquals("", MetaTagValidator.validateMetaTag("   ", "Monetag").getOrThrow())
  }

  @Test
  fun scriptsEventHandlersAndSmuggledTagsAreBlocked() {
    val invalidInputs =
      listOf(
        """<script>alert(1)</script>""",
        """<meta name="monetag" content="abc"><script>alert(1)</script>""",
        """<meta name="monetag" content="abc" onload="alert(1)">""",
        """<meta name="monetag" content="javascript:alert(1)">""",
        """<meta name="monetag" content="abc" onclick="evil()">""",
        """<iframe src="https://evil.example"></iframe>""",
        """<svg onload="alert(1)">""",
        """plain text without tag""",
        """<meta content="missing_name_attribute">""",
        """<meta name="monetag">""",
      )
    invalidInputs.forEach { bad ->
      val res = MetaTagValidator.validateMetaTag(bad, "Monetag")
      assertTrue("Expected failure for: $bad", res.isFailure)
    }
  }

  @Test
  fun uniqueUsernameGenerationProducesCleanLowercaseHandles() {
    val u1 = MetaTagValidator.buildUsernameCandidate("Rahim Studio!", "uid_alice_123", attempt = 0)
    val u2 = MetaTagValidator.buildUsernameCandidate("Rahim Studio!", "uid_alice_123", attempt = 1)
    assertTrue(MetaTagValidator.isValidUsername(u1))
    assertTrue(MetaTagValidator.isValidUsername(u2))
    assertFalse(u1 == u2)
    assertEquals(
      "https://clipnest-e05a1.web.app/u/$u1",
      MetaTagValidator.buildPublicProfileUrl("https://clipnest-e05a1.web.app/", u1),
    )
  }
}
