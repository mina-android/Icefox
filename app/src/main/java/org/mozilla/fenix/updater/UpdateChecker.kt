/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.updater

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.fenix.BuildConfig
import java.net.HttpURLConnection
import java.net.URL

/**
 * Queries GitHub Releases for the latest Icefox release matching the device's ABI.
 */
object UpdateChecker {

    internal const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/mina-android/Icefox/releases/latest"
    internal const val CHECKSUMS_ASSET_NAME = "SHA256SUMS.txt"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private val SUPPORTED_RELEASE_ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86_64")

    private data class ReleaseAsset(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long,
    )

    /**
     * Checks GitHub Releases on [Dispatchers.IO] and compares against [currentVersion].
     */
    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
        deviceAbis: Array<String> = Build.SUPPORTED_ABIS,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Icefox/${BuildConfig.VERSION_NAME}")
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                connection.disconnect()
                return@withContext UpdateCheckResult.Error("HTTP $responseCode")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            parseReleaseJson(body, currentVersion, deviceAbis)
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: e.javaClass.simpleName)
        }
    }

    internal fun parseReleaseJson(
        jsonBody: String,
        currentVersion: String,
        deviceAbis: Array<String>,
    ): UpdateCheckResult {
        val json = JSONObject(jsonBody)
        if (json.optBoolean("draft", false)) {
            return UpdateCheckResult.UpToDate
        }

        val tagName = json.optString("tag_name", "").trim()
        if (tagName.isEmpty()) {
            return UpdateCheckResult.Error("Missing tag_name")
        }

        val remoteVersion = UpdateVersionComparator.normalize(tagName)
        if (!UpdateVersionComparator.isNewer(remoteVersion, currentVersion)) {
            return UpdateCheckResult.UpToDate
        }

        val assetsArray = json.optJSONArray("assets") ?: JSONArray()
        val assets = buildList {
            for (i in 0 until assetsArray.length()) {
                val obj = assetsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "")
                val url = obj.optString("browser_download_url", "")
                val size = obj.optLong("size", -1L)
                if (name.isNotEmpty() && url.isNotEmpty()) {
                    add(ReleaseAsset(name = name, downloadUrl = url, sizeBytes = size))
                }
            }
        }

        val apkAsset = selectApkForDevice(assets, deviceAbis)
            ?: return UpdateCheckResult.Error("No compatible APK asset found for device ABI")

        val checksumsUrl = assets.firstOrNull {
            it.name.equals(CHECKSUMS_ASSET_NAME, ignoreCase = true)
        }?.downloadUrl

        return UpdateCheckResult.UpdateAvailable(
            UpdateInfo(
                versionName = remoteVersion,
                tagName = tagName,
                releaseNotes = json.optString("body", "").trim(),
                htmlUrl = json.optString("html_url", "https://github.com/mina-android/Icefox/releases"),
                apkAssetName = apkAsset.name,
                apkDownloadUrl = apkAsset.downloadUrl,
                apkSizeBytes = apkAsset.sizeBytes,
                checksumsUrl = checksumsUrl,
            ),
        )
    }

    private fun selectApkForDevice(
        assets: List<ReleaseAsset>,
        deviceAbis: Array<String>,
    ): ReleaseAsset? {
        val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        for (abi in deviceAbis) {
            if (abi !in SUPPORTED_RELEASE_ABIS) continue
            val match = apkAssets.firstOrNull { it.name.contains(abi, ignoreCase = true) }
            if (match != null) return match
        }
        return apkAssets.firstOrNull { it.name.contains("universal", ignoreCase = true) }
    }

    /**
     * Parses a `SHA256SUMS.txt` file and returns the lowercase SHA-256 hex digest for [assetName],
     * or `null` if not found.
     */
    internal fun parseExpectedSha256(checksumsText: String, assetName: String): String? {
        for (rawLine in checksumsText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith('#')) continue
            val parts = line.split(Regex("\\s+"), limit = 2)
            if (parts.size != 2) continue
            val hash = parts[0].lowercase()
            val file = parts[1].trimStart('*').substringAfterLast('/')
            if (file == assetName && hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }) {
                return hash
            }
        }
        return null
    }
}
