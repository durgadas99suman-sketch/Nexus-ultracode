package com.example.control

import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ScreenCaptureStore {
    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val latestFrame = AtomicReference<String?>(null)
    private val lastFrameTime = AtomicReference<Long>(0L)

    fun setActive(active: Boolean) {
        _isActive.value = active
        if (!active) {
            latestFrame.set(null)
        }
    }

    fun updateBitmap(bitmap: Bitmap) {
        val now = System.currentTimeMillis()
        if (now - lastFrameTime.get() < 650L) return
        lastFrameTime.set(now)

        val maxDim = 720f
        val scale = minOf(maxDim / bitmap.width.coerceAtLeast(1), maxDim / bitmap.height.coerceAtLeast(1), 1f)
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, targetW, targetH, true) else bitmap

        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 62, stream)
        if (scaled !== bitmap) scaled.recycle()
        val encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        latestFrame.set(encoded)
    }

    fun latestJpegBase64(): String? = if (_isActive.value) latestFrame.get() else null
}
