package com.twinlore.app.services

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.twinlore.app.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

/** Takes one screenshot on request using Android's logical display ID. */
class ScreenCaptureAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        activeService = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (activeService === this) activeService = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (activeService === this) activeService = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    private fun captureDisplay(displayId: Int, saveDir: File, requestTag: String) {
        try {
            takeScreenshot(displayId, Dispatchers.IO.asExecutor(), object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    try {
                        val bitmap = result.hardwareBuffer.use { buffer ->
                            val hardwareBitmap = checkNotNull(Bitmap.wrapHardwareBuffer(buffer, result.colorSpace))
                            try {
                                checkNotNull(hardwareBitmap.copy(Bitmap.Config.ARGB_8888, false))
                            } finally {
                                hardwareBitmap.recycle()
                            }
                        }
                        val file = try {
                            saveScreenshot(bitmap, saveDir)
                        } finally {
                            bitmap.recycle()
                        }
                        sendBroadcast(Intent(ScreenCaptureService.ACTION_SCREENSHOT_TAKEN).apply {
                            putExtra(ScreenCaptureService.EXTRA_FILE_PATH, file.absolutePath)
                            putExtra(ScreenCaptureService.EXTRA_REQUEST_TAG, requestTag)
                            setPackage(packageName)
                        })
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not save screenshot of display $displayId", e)
                        reportFailure(requestTag)
                    }
                }

                override fun onFailure(errorCode: Int) {
                    Log.w(TAG, "Could not capture display $displayId (error $errorCode)")
                    reportFailure(requestTag)
                }
            })
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not request screenshot of display $displayId", e)
            reportFailure(requestTag)
        }
    }

    private fun saveScreenshot(bitmap: Bitmap, saveDir: File): File {
        check(saveDir.isDirectory || saveDir.mkdirs() || saveDir.isDirectory)
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss.SSS", Locale.US).format(Date())
        var file = File(saveDir, "${timestamp}_Screenshot.png")
        var suffix = 2
        while (!file.createNewFile()) {
            file = File(saveDir, "${timestamp}_Screenshot_${suffix++}.png")
        }
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    private fun reportFailure(requestTag: String) {
        notifyCaptureFailed(this, requestTag)
        mainExecutor.execute {
            Toast.makeText(this, R.string.display_screenshot_failed, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val TAG = "DisplayScreenshot"
        const val ACTION_CAPTURE_FAILED = "com.twinlore.app.DISPLAY_SCREENSHOT_FAILED"

        private var activeService: ScreenCaptureAccessibilityService? = null

        /** Called from the main thread, like the service's connection callbacks. */
        fun captureIfEnabled(displayId: Int, saveDir: File, requestTag: String): Boolean {
            val service = activeService ?: return false
            service.captureDisplay(displayId, saveDir, requestTag)
            return true
        }

        fun notifyCaptureFailed(context: Context, requestTag: String) {
            context.sendBroadcast(Intent(ACTION_CAPTURE_FAILED).apply {
                putExtra(ScreenCaptureService.EXTRA_REQUEST_TAG, requestTag)
                setPackage(context.packageName)
            })
        }
    }
}
