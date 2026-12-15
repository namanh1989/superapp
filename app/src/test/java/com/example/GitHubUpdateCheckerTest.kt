package com.example

import com.example.printer.GitHubUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateCheckerTest {

    @Test
    fun `normalizeRepoSlug accepts owner_repo and full GitHub URLs`() {
        assertEquals("namanh/in-nhan-usb", GitHubUpdateChecker.normalizeRepoSlug("namanh/in-nhan-usb"))
        assertEquals(
            "namanh/in-nhan-usb",
            GitHubUpdateChecker.normalizeRepoSlug("https://github.com/namanh/in-nhan-usb/")
        )
        assertEquals(
            "namanh/in-nhan-usb",
            GitHubUpdateChecker.normalizeRepoSlug("https://github.com/namanh/in-nhan-usb.git")
        )
        assertNull(GitHubUpdateChecker.normalizeRepoSlug("invalid-slug"))
    }

    @Test
    fun `isNewerVersion compares semantic version numbers properly`() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.1", "1.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.0.1", "1.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.0", "1.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v0.9.5", "1.0"))
    }

    @Test
    fun `resolveUpdateSource distinguishes GitHub repos and direct JSON URLs`() {
        val gh = GitHubUpdateChecker.resolveUpdateSource("namanh/in-nhan-usb")
        assertTrue(gh is GitHubUpdateChecker.UpdateSource.GitHubRepo)
        assertEquals("namanh/in-nhan-usb", (gh as GitHubUpdateChecker.UpdateSource.GitHubRepo).slug)

        val json = GitHubUpdateChecker.resolveUpdateSource("https://superapp-ten-iota.vercel.app/version.json")
        assertTrue(json is GitHubUpdateChecker.UpdateSource.DirectJsonUrl)
        assertEquals(
            "https://superapp-ten-iota.vercel.app/version.json",
            (json as GitHubUpdateChecker.UpdateSource.DirectJsonUrl).url
        )
    }
}
