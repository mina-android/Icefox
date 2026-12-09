/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun `isNewer compares semantic versions accurately`() {
        assertTrue(UpdateVersionComparator.isNewer("1.1.0", "1.0.1"))
        assertTrue(UpdateVersionComparator.isNewer("v1.2.0", "1.1.0"))
        assertTrue(UpdateVersionComparator.isNewer("1.10.0", "1.2.0"))
        assertTrue(UpdateVersionComparator.isNewer("2.0.0", "1.99.99"))

        assertFalse(UpdateVersionComparator.isNewer("1.1.0", "1.1.0"))
        assertFalse(UpdateVersionComparator.isNewer("v1.1.0", "1.1.0"))
        assertFalse(UpdateVersionComparator.isNewer("1.0.1", "1.1.0"))
        assertFalse(UpdateVersionComparator.isNewer("invalid", "1.1.0"))
    }

    @Test
    fun `parseReleaseJson selects matching ABI APK and checksums`() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "draft": false,
              "body": "Bug fixes and GeckoView update.",
              "html_url": "https://github.com/mina-android/Icefox/releases/tag/v1.2.0",
              "assets": [
                {
                  "name": "Icefox-v1.2.0-armeabi-v7a.apk",
                  "browser_download_url": "https://example.com/armeabi-v7a.apk",
                  "size": 100000
                },
                {
                  "name": "Icefox-v1.2.0-arm64-v8a.apk",
                  "browser_download_url": "https://example.com/arm64-v8a.apk",
                  "size": 120000
                },
                {
                  "name": "SHA256SUMS.txt",
                  "browser_download_url": "https://example.com/SHA256SUMS.txt",
                  "size": 256
                }
              ]
            }
        """.trimIndent()

        val result = UpdateChecker.parseReleaseJson(
            jsonBody = json,
            currentVersion = "1.1.0",
            deviceAbis = arrayOf("arm64-v8a", "armeabi-v7a"),
        )

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val info = (result as UpdateCheckResult.UpdateAvailable).info
        assertEquals("1.2.0", info.versionName)
        assertEquals("Icefox-v1.2.0-arm64-v8a.apk", info.apkAssetName)
        assertEquals("https://example.com/arm64-v8a.apk", info.apkDownloadUrl)
        assertEquals("https://example.com/SHA256SUMS.txt", info.checksumsUrl)
        assertEquals("Bug fixes and GeckoView update.", info.releaseNotes)
    }

    @Test
    fun `parseReleaseJson returns UpToDate when version is same or older`() {
        val json = """{"tag_name": "v1.1.0", "draft": false, "assets": []}"""
        val result = UpdateChecker.parseReleaseJson(
            jsonBody = json,
            currentVersion = "1.1.0",
            deviceAbis = arrayOf("arm64-v8a"),
        )
        assertEquals(UpdateCheckResult.UpToDate, result)
    }

    @Test
    fun `parseExpectedSha256 extracts digest for matching asset`() {
        val hashArm64 = "a".repeat(64)
        val hashArmV7 = "b".repeat(64)
        val checksums = """
            $hashArmV7  Icefox-v1.2.0-armeabi-v7a.apk
            $hashArm64 *./Icefox-v1.2.0-arm64-v8a.apk
        """.trimIndent()

        assertEquals(
            hashArm64,
            UpdateChecker.parseExpectedSha256(checksums, "Icefox-v1.2.0-arm64-v8a.apk"),
        )
        assertNull(UpdateChecker.parseExpectedSha256(checksums, "Icefox-v1.2.0-x86_64.apk"))
    }
}
