/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.updater

/**
 * Metadata for an available Icefox release published on GitHub Releases.
 */
data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val checksumsUrl: String?,
)

/**
 * Result of checking GitHub Releases for a newer Icefox build.
 */
sealed class UpdateCheckResult {
    /** A newer compatible APK release is available. */
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult()

    /** The installed version is already up to date. */
    data object UpToDate : UpdateCheckResult()

    /** Checking for updates failed (network, HTTP, or parse error). */
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Semantic version comparison utilities for Icefox release tags.
 */
object UpdateVersionComparator {

    /**
     * Strips any leading `'v'`/`'V'` prefix and pre-release/build suffixes (`-rc1`, `+build`).
     */
    fun normalize(version: String): String =
        version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()

    /**
     * Returns `true` if [remoteVersion] is strictly newer than [currentVersion].
     */
    fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = normalize(remoteVersion).split('.').mapNotNull { it.toIntOrNull() }
        val currentParts = normalize(currentVersion).split('.').mapNotNull { it.toIntOrNull() }
        if (remoteParts.isEmpty() || currentParts.isEmpty()) {
            return false
        }

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }
}
