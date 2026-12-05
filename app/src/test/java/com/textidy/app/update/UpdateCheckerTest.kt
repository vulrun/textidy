package com.textidy.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test fun apiUrlFromRepository() {
        val api = "https://api.github.com/repos/someone/textidy/releases/latest"
        assertEquals(api, UpdateChecker.apiUrl("https://github.com/someone/textidy"))
        assertEquals(api, UpdateChecker.apiUrl("https://github.com/someone/textidy/"))
        assertEquals(api, UpdateChecker.apiUrl("https://github.com/someone/textidy.git"))
    }

    @Test fun noApiUrlOutsideGitHub() {
        assertNull(UpdateChecker.apiUrl(""))
        assertNull(UpdateChecker.apiUrl("https://gitlab.com/someone/textidy"))
        assertNull(UpdateChecker.apiUrl("http://github.com/someone/textidy"))
        assertNull(UpdateChecker.apiUrl("https://github.com/someone"))
    }

    @Test fun parsesRelease() {
        val json = """
            {"url":"https://api.github.com/repos/someone/textidy/releases/1",
             "html_url":"https://github.com/someone/textidy/releases/tag/v0.4.1",
             "id":1,"author":{"login":"someone","html_url":"https://github.com/someone"},
             "tag_name":"v0.4.1","name":"Textidy 0.4.1","draft":false}
        """.trimIndent()
        assertEquals(Release("0.4.1", "https://github.com/someone/textidy/releases/tag/v0.4.1"), UpdateChecker.parse(json))
    }

    @Test fun authorPageIsNotTheReleasePage() {
        val json = """{"author":{"html_url":"https://github.com/someone"},"tag_name":"v1.0.0"}"""
        assertNull(UpdateChecker.parse(json))
    }

    @Test fun newerVersions() {
        assertTrue(UpdateChecker.isNewer("0.4.1", "0.4.0"))
        assertTrue(UpdateChecker.isNewer("0.10.0", "0.9.3"))
        assertTrue(UpdateChecker.isNewer("1.0.0", "0.99.99"))
        assertTrue(UpdateChecker.isNewer("0.4.1", "0.4.0-debug"))
    }

    @Test fun sameOrOlderVersions() {
        assertFalse(UpdateChecker.isNewer("0.4.0", "0.4.0"))
        assertFalse(UpdateChecker.isNewer("0.4.0", "0.4.0-debug"))
        assertFalse(UpdateChecker.isNewer("0.3.9", "0.4.0"))
        assertFalse(UpdateChecker.isNewer("0.4", "0.4.0"))
    }
}
