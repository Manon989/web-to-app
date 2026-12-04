package com.webtoapp.core.webview

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.rememberUpdatedState
import com.webtoapp.core.engine.BrowserSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

// All callers run on the UI thread. Weak keys avoid retaining an Activity.
internal object GeckoRenderInteraction {
    private val quietAfter = java.util.WeakHashMap<View, Long>()

    fun note(view: View, quietMillis: Long = 600L) {
        val root = view.rootView
        val until = android.os.SystemClock.uptimeMillis() + quietMillis
        quietAfter[root] = maxOf(quietAfter[root] ?: 0L, until)
    }

    fun isQuiet(view: View): Boolean =
        android.os.SystemClock.uptimeMillis() >= (quietAfter[view.rootView] ?: 0L)
}

// Sample only the rendered Gecko surface, not the surrounding Android chrome.
// No JavaScript injection, viewport changes, or page reloads are required.
@Composable
internal fun GeckoRenderedEdgeColors(
    surface: BrowserSurface?,
    enabled: Boolean,
    onColors: (PageEdgeColors) -> Unit
) {
    val callback = rememberUpdatedState(onColors)
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    val resumed = remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed.value = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(surface, enabled, resumed.value) {
        if (!resumed.value || !enabled || surface == null || !surface.isGecko ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@LaunchedEffect
        var previous: PageEdgeColors? = null
        while (isActive) {
            val view = surface.view
            if (!GeckoRenderInteraction.isQuiet(view)) {
                // Wait for touch/fling to finish without doing any GPU readback.
                delay(120L)
                continue
            }
            if (view.isAttachedToWindow && view.isShown && view.hasWindowFocus()) {
                val child = findSurface(view)
                if (child != null) {
                    val top = sampleStrip(child, false)
                    if (!GeckoRenderInteraction.isQuiet(view)) {
                        delay(120L)
                        continue
                    }
                    val bottom = sampleStrip(child, true)
                    if (!isActive || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
                    if (!GeckoRenderInteraction.isQuiet(view)) {
                        delay(120L)
                        continue
                    }
                    if (top != null || bottom != null) {
                        val colors = PageEdgeColors(
                            top ?: previous?.top,
                            bottom ?: previous?.bottom
                        )
                        if (colors != previous) {
                            previous = colors
                            callback.value(colors)
                        }
                    }
                }
            }
            // Only small strips are copied, and never more than once per second.
            delay(1000L)
        }
    }
}

private fun findSurface(view: View): SurfaceView? {
    if (view is SurfaceView && view.isShown && view.holder.surface.isValid) return view
    if (view is ViewGroup) {
        for (i in 0 until view.childCount) {
            findSurface(view.getChildAt(i))?.let { return it }
        }
    }
    return null
}

@RequiresApi(Build.VERSION_CODES.O)
private suspend fun sampleStrip(view: SurfaceView, bottom: Boolean): String? =
    suspendCancellableCoroutine { continuation ->
        val frame = view.holder.surfaceFrame
        val width = frame.width()
        val height = frame.height()
        val handler = view.handler
        if (width < 10 || height < 2 || handler == null || !view.holder.surface.isValid) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }
        val stripHeight = (20 * view.resources.displayMetrics.density).toInt().coerceIn(1, height)
        val margin = width / 10
        val rect = Rect(margin, if (bottom) height - stripHeight else 0,
            width - margin, if (bottom) height else stripHeight)
        val bitmap = Bitmap.createBitmap(24, 8, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(view, rect, bitmap, { result ->
                val color = try {
                    if (result == PixelCopy.SUCCESS) {
                        val pixels = IntArray(bitmap.width * bitmap.height)
                        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                        representativeRenderedPageColor(pixels) ?: averageOpaqueColor(pixels)
                    } else null
                } finally {
                    bitmap.recycle()
                }
                if (continuation.isActive) continuation.resume(color)
            }, handler)
        } catch (_: IllegalArgumentException) {
            bitmap.recycle()
            if (continuation.isActive) continuation.resume(null)
        }
    }

private fun averageOpaqueColor(pixels: IntArray): String? {
    val opaque = pixels.filter { it ushr 24 == 255 }
    if (opaque.isEmpty()) return null
    val r = opaque.map { (it ushr 16) and 255 }.average().toInt()
    val g = opaque.map { (it ushr 8) and 255 }.average().toInt()
    val b = opaque.map { it and 255 }.average().toInt()
    return String.format(java.util.Locale.ROOT, "#%02X%02X%02X", r, g, b)
}
