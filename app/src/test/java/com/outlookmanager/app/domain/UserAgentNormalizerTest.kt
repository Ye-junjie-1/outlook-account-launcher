package com.outlookmanager.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAgentNormalizerTest {

    private val webViewUa =
        "Mozilla/5.0 (Linux; Android 15; sdk_gphone64_x86_64 Build/AE3A.240806.005; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/124.0.6367.219 Mobile Safari/537.36"

    @Test
    fun stripsWebViewMarkers() {
        val ua = UserAgentNormalizer.normalize(webViewUa)
        assertFalse(ua.contains("; wv"))
        assertFalse(ua.contains("Version/4.0"))
        assertTrue(ua.contains("Chrome/124.0.6367.219 Mobile Safari/537.36"))
        assertEquals(
            "Mozilla/5.0 (Linux; Android 15; sdk_gphone64_x86_64 Build/AE3A.240806.005) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.6367.219 Mobile Safari/537.36",
            ua
        )
    }

    @Test
    fun idempotent() {
        val once = UserAgentNormalizer.normalize(webViewUa)
        assertEquals(once, UserAgentNormalizer.normalize(once))
    }
}