package com.twinlore.app.services

import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import android.widget.Toast
import com.twinlore.app.BuildConfig
import com.twinlore.app.R
import java.io.File

/** Hosts screenshot permission UI for the app and its folded overlay. */
class ScreenCaptureConsentActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.DEBUG && intent.getBooleanExtra(EXTRA_NEEDS_ACCESSIBILITY, false)) {
            showAccessibilityPrompt()
            return
        }
        // Only on a first creation. A recreation - a rotation, a fold, a
        // configuration change behind the sheet - already has one sheet up,
        // and asking again would stack a second over it whose result the
        // first activity instance would never see.
        if (savedInstanceState != null) return
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        runCatching {
            startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CONSENT)
        }.onFailure { finish() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CONSENT) {
            finish()
            return
        }
        if (resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenCaptureService.EXTRA_DATA, data)
                putExtra(ScreenCaptureService.EXTRA_SAVE_DIR, intent.getStringExtra(EXTRA_SAVE_DIR))
                putExtra(
                    ScreenCaptureService.EXTRA_REQUEST_TAG,
                    intent.getStringExtra(EXTRA_REQUEST_TAG),
                )
            }
            runCatching { startForegroundService(service) }
        }
        // Either way. A refused consent is an answer, not an error, and there is
        // nothing for this activity to say about it: the panel is still up.
        finish()
        // No animation, or the trampoline announces itself as a screen that
        // came and went over the game.
        overridePendingTransition(0, 0)
    }

    private fun showAccessibilityPrompt() {
        AlertDialog.Builder(this)
            .setTitle(R.string.display_screenshot_service)
            .setMessage(R.string.display_screenshot_permission)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.display_screenshot_open_settings) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setOnDismissListener { finish() }
            .show()
    }

    companion object {
        private const val REQUEST_CONSENT = 4801
        private const val EXTRA_SAVE_DIR = "consent.saveDir"
        private const val EXTRA_REQUEST_TAG = "consent.requestTag"
        private const val EXTRA_NEEDS_ACCESSIBILITY = "consent.needsAccessibility"

        /** Resolves the other display for release builds. Debug capture always uses MediaProjection. */
        fun capture(context: Context, sourceDisplayId: Int, requestTag: String) {
            // Some test packages omit the entire capture feature.
            val component = android.content.ComponentName(context, ScreenCaptureConsentActivity::class.java)
            try {
                context.packageManager.getActivityInfo(component, 0)
            } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
                android.widget.Toast.makeText(context, "Screenshots unavailable in this build", android.widget.Toast.LENGTH_SHORT).show()
                ScreenCaptureAccessibilityService.notifyCaptureFailed(context, requestTag)
                return
            }
            val saveDir = File(context.cacheDir, "screenshots")
            val targetDisplayId = if (BuildConfig.DEBUG) null else {
                context.getSystemService(DisplayManager::class.java)?.let { displayManager ->
                    otherDisplayId(displayManager.displays, sourceDisplayId)
                }
            }

            if (targetDisplayId != null &&
                ScreenCaptureAccessibilityService.captureIfEnabled(targetDisplayId, saveDir, requestTag)
            ) {
                return
            }

            if (targetDisplayId == null && ScreenCaptureService.isRunning) {
                val service = Intent(context, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_CAPTURE
                    putExtra(ScreenCaptureService.EXTRA_SAVE_DIR, saveDir.absolutePath)
                    putExtra(ScreenCaptureService.EXTRA_REQUEST_TAG, requestTag)
                }
                runCatching { context.startForegroundService(service) }
                return
            }

            // The overlay has no task. Clear the consent task so an old sheet
            // abandoned with Home cannot deliver a second capture later.
            val consent = Intent(context, ScreenCaptureConsentActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
                addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                putExtra(EXTRA_SAVE_DIR, saveDir.absolutePath)
                putExtra(EXTRA_REQUEST_TAG, requestTag)
                putExtra(EXTRA_NEEDS_ACCESSIBILITY, targetDisplayId != null)
            }
            if (targetDisplayId != null) {
                ScreenCaptureAccessibilityService.notifyCaptureFailed(context, requestTag)
                val options = ActivityOptions.makeBasic().apply { launchDisplayId = sourceDisplayId }
                runCatching { context.startActivity(consent, options.toBundle()) }
                    .onFailure {
                        Toast.makeText(context, R.string.display_screenshot_failed, Toast.LENGTH_SHORT).show()
                    }
            } else {
                runCatching { context.startActivity(consent) }
            }
        }

        internal fun otherDisplayId(displays: Array<Display>, sourceDisplayId: Int): Int? =
            displays.asSequence()
                // The app can see its own private MediaProjection display.
                .filter { it.isValid && (it.flags and Display.FLAG_PRIVATE) == 0 }
                .map { it.displayId }
                .filter { it != sourceDisplayId }
                .minOrNull()
    }
}
