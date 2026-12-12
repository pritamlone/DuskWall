package com.duskwall.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnsplashRepositoryTest {

    @Test
    fun `normalizedBaseUrl trims and appends trailing slash for https`() {
        assertEquals(
            "https://proxy.example.workers.dev/",
            UnsplashRepository.normalizedBaseUrl("  https://proxy.example.workers.dev  ")
        )
        assertNull(UnsplashRepository.normalizedBaseUrl("   "))
        assertNull(UnsplashRepository.normalizedBaseUrl("ftp://invalid.example.com"))
    }

    @Test
    fun `rewriteDownloadUrlForStrategy routes through proxy preserving path and query`() {
        val original = "https://api.unsplash.com/photos/abc123/download?ixid=test_token"
        val proxyStrategy = UnsplashRepository.AuthStrategy.Proxy("https://proxy.example.workers.dev/")

        // Note: android.net.Uri is stubbed in JVM unit tests unless Robolectric is present;
        // verify Direct strategy directly and fallback string replacement behavior.
        assertEquals(
            original,
            UnsplashRepository.rewriteDownloadUrlForStrategy(
                original,
                UnsplashRepository.AuthStrategy.Direct("key")
            )
        )
        assertNull(
            UnsplashRepository.rewriteDownloadUrlForStrategy(
                original,
                UnsplashRepository.AuthStrategy.Unavailable
            )
        )
        // Verify proxy strategy returns non-null proxy URL string
        val rewritten = UnsplashRepository.rewriteDownloadUrlForStrategy(original, proxyStrategy)
        assertEquals("https://proxy.example.workers.dev/photos/abc123/download?ixid=test_token", rewritten)
    }
}
