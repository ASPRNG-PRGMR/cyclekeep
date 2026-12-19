package dev.noobiegg.cyclekeep

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReleaseUpdatesTest {
    private fun release(tag: String = "v0.2.2", digest: String = "sha256:" + "a".repeat(64)): JSONObject {
        val version = tag.removePrefix("v")
        val asset = JSONObject().put("name", "cyclekeep-$version.apk").put("state", "uploaded")
            .put("size", 12345).put("digest", digest)
            .put("browser_download_url", "https://github.com/ASPRNG-PRGMR/cyclekeep/releases/download/$tag/cyclekeep-$version.apk")
        return JSONObject().put("tag_name", tag).put("draft", false).put("prerelease", false)
            .put("assets", JSONArray().put(asset))
    }

    @Test fun skipsIntermediateReleasesAndRefreshesAnOlderOffer() {
        var published = "v0.2.8"
        val fetch = { release(published).toString() }
        assertEquals("0.2.8", ReleaseUpdates.latest("0.2.7", fetch)?.version)
        published = "v0.2.10"
        val latest = ReleaseUpdates.latest("0.2.7", fetch)!!
        assertEquals("0.2.10", latest.version)
        assertTrue(latest.apkUrl.endsWith("/v0.2.10/cyclekeep-0.2.10.apk"))
        assertEquals(latest, ReleaseUpdates.latest("0.2.9", fetch))
        assertNull(ReleaseUpdates.latest("0.2.10", fetch))
    }

    @Test fun onlyRecentUpToDateChecksSuppressAutomaticRefresh() {
        assertFalse(ReleaseUpdates.canSkipCheck("0.2.7", null, 100))
        assertFalse(ReleaseUpdates.canSkipCheck("0.2.7", "0.2.6", 100))
        assertTrue(ReleaseUpdates.canSkipCheck("0.2.7", "0.2.7", 100))
        assertFalse(ReleaseUpdates.canSkipCheck("0.2.7", "0.2.7", 86_400_000))
        assertFalse(ReleaseUpdates.canSkipCheck("0.2.7", "0.2.7", -1))
    }

    @Test fun acceptsOnlyNewerPublishedApkWithValidDigest() {
        val update = ReleaseUpdates.parse(release().toString(), "0.2.1")!!
        assertEquals("0.2.2", update.version)
        assertEquals("a".repeat(64), update.sha256)
        assertNull(ReleaseUpdates.parse(release("v0.2.1").toString(), "0.2.1"))
        assertNull(ReleaseUpdates.parse(release("v0.1.9").toString(), "0.2.1"))
        assertNotNull(ReleaseUpdates.parse(release("v0.3.0").toString(), "0.2.1"))
    }

    @Test fun rejectsPrereleaseMissingApkAndUntrustedAssetMetadata() {
        assertNull(ReleaseUpdates.parse(release().put("prerelease", true).toString(), "0.2.1"))
        assertNull(ReleaseUpdates.parse(release().put("assets", JSONArray()).toString(), "0.2.1"))
        assertNull(ReleaseUpdates.parse(release(digest = "sha256:bad").toString(), "0.2.1"))
        assertNull(ReleaseUpdates.parse(release().also { it.getJSONArray("assets").getJSONObject(0).put("size", 0) }.toString(), "0.2.1"))
        assertNull(ReleaseUpdates.parse(release().also { it.getJSONArray("assets").getJSONObject(0).put("browser_download_url", "https://evil.invalid/app.apk") }.toString(), "0.2.1"))
    }
}
