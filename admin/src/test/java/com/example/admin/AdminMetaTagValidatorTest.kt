package com.example.admin

import com.example.admin.data.AdminMetaTagValidator
import com.example.admin.data.AdminMetaValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminMetaTagValidatorTest {
  @Test
  fun acceptsValidNameAndHttpEquivTagsFromAnyCompany() {
    val monetag = AdminMetaTagValidator.validate("""  <meta name="monetag" content="m_991234" />  """)
    assertTrue(monetag is AdminMetaValidationResult.Valid)
    assertEquals(
      """<meta name="monetag" content="m_991234">""",
      (monetag as AdminMetaValidationResult.Valid).sanitizedTag,
    )

    val httpEquiv =
      AdminMetaTagValidator.validate("""<meta http-equiv="x-a-ads-verify" content="aads_xyz_77">""")
    assertTrue(httpEquiv is AdminMetaValidationResult.Valid)
    assertEquals(
      """<meta http-equiv="x-a-ads-verify" content="aads_xyz_77">""",
      (httpEquiv as AdminMetaValidationResult.Valid).sanitizedTag,
    )
  }

  @Test
  fun rejectsScriptsHandlersAndMalformedTags() {
    val payloads =
      listOf(
        "",
        "<script>alert(1)</script>",
        """<meta name="monetag" content="ok"><script>evil()</script>""",
        """<meta name="adsterra" content="123" onload="alert(1)">""",
        """<meta name="a-ads" content="javascript:alert(1)">""",
        """<meta content="missing_name_or_http_equiv">""",
        """<iframe src="https://evil.example"></iframe>""",
      )
    payloads.forEach { bad ->
      val result = AdminMetaTagValidator.validate(bad)
      assertTrue("Expected invalid for: $bad", result is AdminMetaValidationResult.Invalid)
    }
  }

  @Test
  fun deduplicatesIdenticalTagsWhileKeepingDistinctNetworks() {
    val result =
      AdminMetaTagValidator.dedupeAndValidateList(
        listOf(
          """<meta name="monetag" content="tok1">""",
          """<meta NAME="monetag" CONTENT="tok1" />""",
          """<meta http-equiv="x-adsterra" content="tok2">""",
        )
      )
    assertTrue(result.isSuccess)
    assertEquals(
      listOf(
        """<meta name="monetag" content="tok1">""",
        """<meta http-equiv="x-adsterra" content="tok2">""",
      ),
      result.getOrThrow(),
    )
  }
}
