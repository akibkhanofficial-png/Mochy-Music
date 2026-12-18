package com.mochyy.mochymusic.modules.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebModuleArtworkTest {

    @Test
    fun acceptsHttpsArtworkFromModuleHostAndDeclaredDomains() {
        assertEquals(
            "https://cdn.example.com/covers/track.jpg",
            permittedWebImageUrl(
                "https://provider.example.com",
                listOf("cdn.example.com"),
                "https://cdn.example.com/covers/track.jpg",
            ),
        )
        assertEquals(
            "https://img.cdn.example.com/cover.jpg",
            permittedWebImageUrl(
                "https://provider.example.com",
                listOf("cdn.example.com"),
                "https://img.cdn.example.com/cover.jpg",
            ),
        )
        assertEquals(
            "https://provider.example.com/art.jpg",
            permittedWebImageUrl(
                "https://provider.example.com",
                emptyList(),
                "https://provider.example.com/art.jpg",
            ),
        )
    }

    @Test
    fun rejectsHttpUnlistedAndCredentialBearingArtworkUrls() {
        assertNull(
            permittedWebImageUrl(
                "https://provider.example.com",
                listOf("cdn.example.com"),
                "http://cdn.example.com/cover.jpg",
            ),
        )
        assertNull(
            permittedWebImageUrl(
                "https://provider.example.com",
                listOf("cdn.example.com"),
                "https://evil.example/cover.jpg",
            ),
        )
        assertNull(
            permittedWebImageUrl(
                "https://provider.example.com",
                listOf("cdn.example.com"),
                "https://user:pass@cdn.example.com/cover.jpg",
            ),
        )
    }

    @Test
    fun skipsInvalidCandidatesAndUsesFirstPermittedArtworkKey() {
        assertEquals(
            "https://cdn.example.com/cover.jpg",
            permittedWebImageUrl(
                "https://provider.example.com",
                listOf("cdn.example.com"),
                "http://cdn.example.com/bad.jpg",
                "https://evil.example/bad.jpg",
                "https://cdn.example.com/cover.jpg",
            ),
        )
    }

    @Test
    fun rejectsLookalikeHostsAndOverlongArtworkUrls() {
        assertNull(
            permittedWebImageUrl(
                "https://provider.example.com",
                listOf("cdn.example.com"),
                "https://cdn.example.com.evil.example/cover.jpg",
            ),
        )
        assertNull(
            permittedWebImageUrl(
                "https://provider.example.com",
                listOf("cdn.example.com"),
                "https://cdn.example.com/" + "a".repeat(2050),
            ),
        )
    }

    @Test
    fun acceptsCaseInsensitiveHostsAndRejectsMalformedBase() {
        assertEquals(
            "https://IMG.CDN.EXAMPLE.COM/cover.jpg",
            permittedWebImageUrl(
                "https://PROVIDER.EXAMPLE.COM",
                listOf("CDN.EXAMPLE.COM"),
                "https://IMG.CDN.EXAMPLE.COM/cover.jpg",
            ),
        )
        assertNull(
            permittedWebImageUrl(
                "not a valid base",
                listOf("cdn.example.com"),
                "https://cdn.example.com/cover.jpg",
            ),
        )
    }

}
