/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.updater

import android.app.Activity
import android.content.Intent
import android.text.format.Formatter
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.VisibleForTesting
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Coordinates automatic (24h rate-limited) and manual Icefox update checks,
 * Material update dialogs, SHA-256 verified APK downloads, and installation.
 */
object UpdateManager {

    @VisibleForTesting
    internal val CHECK_INTERVAL_MS = TimeUnit.HOURS.toMillis(24)

    @Volatile
    private var hasCheckedAutomaticallyThisSession = false

    /**
     * Runs a silent background check on app launch if automatic checks are enabled and
     * at least 24 hours have elapsed since the previous check.
     */
    fun checkForUpdatesAutomatically(activity: FragmentActivity) {
        if (hasCheckedAutomaticallyThisSession) return
        val settings = activity.components.settings
        if (!settings.autoUpdateChecksEnabled) return

        val now = System.currentTimeMillis()
        if (now - settings.lastUpdateCheckTimestamp < CHECK_INTERVAL_MS) return

        hasCheckedAutomaticallyThisSession = true
        activity.lifecycleScope.launch {
            val result = UpdateChecker.checkForUpdate()
            if (result is UpdateCheckResult.UpdateAvailable || result is UpdateCheckResult.UpToDate) {
                settings.lastUpdateCheckTimestamp = System.currentTimeMillis()
            }
            if (result is UpdateCheckResult.UpdateAvailable &&
                result.info.versionName != settings.skippedUpdateVersion &&
                !activity.isFinishing &&
                !activity.isDestroyed
            ) {
                showUpdateAvailableDialog(activity, result.info)
            }
        }
    }

    /**
     * Triggers an immediate manual update check from the About screen, bypassing the
     * 24-hour rate limit and skipped-version filter.
     */
    fun checkForUpdatesManually(activity: FragmentActivity) {
        Toast.makeText(
            activity,
            activity.getString(R.string.updater_checking_for_updates),
            Toast.LENGTH_SHORT,
        ).show()

        activity.lifecycleScope.launch {
            val result = UpdateChecker.checkForUpdate()
            if (activity.isFinishing || activity.isDestroyed) return@launch

            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    activity.components.settings.lastUpdateCheckTimestamp = System.currentTimeMillis()
                    showUpdateAvailableDialog(activity, result.info)
                }
                is UpdateCheckResult.UpToDate -> {
                    activity.components.settings.lastUpdateCheckTimestamp = System.currentTimeMillis()
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.updater_up_to_date),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                is UpdateCheckResult.Error -> {
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.updater_check_failed, result.message),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    private fun showUpdateAvailableDialog(activity: FragmentActivity, info: UpdateInfo) {
        val density = activity.resources.displayMetrics.density
        val padH = (24 * density).toInt()
        val padV = (12 * density).toInt()

        val notesText = info.releaseNotes.ifBlank {
            activity.getString(R.string.updater_no_release_notes)
        }
        val sizeText = if (info.apkSizeBytes > 0) {
            Formatter.formatShortFileSize(activity, info.apkSizeBytes)
        } else {
            ""
        }
        val header = if (sizeText.isNotEmpty()) {
            activity.getString(R.string.updater_dialog_message_with_size, info.versionName, sizeText)
        } else {
            activity.getString(R.string.updater_dialog_message, info.versionName)
        }

        val messageView = TextView(activity).apply {
            text = "$header\n\n$notesText"
            setPadding(padH, padV, padH, padV)
        }
        val scrollView = ScrollView(activity).apply {
            addView(messageView)
        }

        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.updater_dialog_title, info.versionName))
            .setView(scrollView)
            .setPositiveButton(R.string.updater_action_update) { _, _ ->
                startDownloadAndInstall(activity, info)
            }
            .setNegativeButton(R.string.updater_action_later, null)
            .setNeutralButton(R.string.updater_action_skip) { _, _ ->
                activity.components.settings.skippedUpdateVersion = info.versionName
            }
            .show()
    }

    private fun startDownloadAndInstall(activity: FragmentActivity, info: UpdateInfo) {
        val density = activity.resources.displayMetrics.density
        val pad = (24 * density).toInt()

        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 100
            progress = 0
        }
        val statusText = TextView(activity).apply {
            text = activity.getString(R.string.updater_downloading_starting)
            gravity = Gravity.START
            setPadding(0, (12 * density).toInt(), 0, 0)
        }
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(progressBar)
            addView(statusText)
        }

        var downloadJob: Job? = null
        val progressDialog = AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.updater_downloading_title, info.versionName))
            .setView(container)
            .setCancelable(false)
            .setNegativeButton(android.R.string.cancel) { dialog, _ ->
                downloadJob?.cancel()
                dialog.dismiss()
            }
            .create()

        progressDialog.show()

        downloadJob = activity.lifecycleScope.launch {
            val result = ApkDownloader.downloadAndVerify(activity, info) { percent, downloaded, total ->
                if (!progressDialog.isShowing) return@downloadAndVerify
                if (percent >= 0) {
                    progressBar.isIndeterminate = false
                    progressBar.progress = percent
                    val dlStr = Formatter.formatShortFileSize(activity, downloaded)
                    val totalStr = Formatter.formatShortFileSize(activity, total)
                    statusText.text = activity.getString(
                        R.string.updater_downloading_progress,
                        percent,
                        dlStr,
                        totalStr,
                    )
                } else {
                    progressBar.isIndeterminate = true
                    statusText.text = Formatter.formatShortFileSize(activity, downloaded)
                }
            }

            if (progressDialog.isShowing) {
                progressDialog.dismiss()
            }
            if (activity.isFinishing || activity.isDestroyed) return@launch

            when (result) {
                is ApkDownloader.DownloadResult.Success -> {
                    promptOrInstallApk(activity, result.apkFile)
                }
                is ApkDownloader.DownloadResult.ChecksumMismatch -> {
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.updater_checksum_mismatch),
                        Toast.LENGTH_LONG,
                    ).show()
                }
                is ApkDownloader.DownloadResult.Error -> {
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.updater_download_failed, result.message),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    private fun promptOrInstallApk(activity: Activity, apkFile: File) {
        if (ApkDownloader.canInstallPackages(activity)) {
            ApkDownloader.installApk(activity, apkFile)
        } else {
            AlertDialog.Builder(activity)
                .setTitle(R.string.updater_permission_title)
                .setMessage(R.string.updater_permission_message)
                .setPositiveButton(R.string.updater_permission_open_settings) { _, _ ->
                    val intent: Intent = ApkDownloader.createInstallPermissionIntent(activity)
                    activity.startActivity(intent)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }
}
