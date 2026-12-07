package app.bananamaps.perf

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import kotlin.math.ceil

/**
 * Fixed-size ring buffer of frame durations (ms) with nearest-rank percentiles.
 * Allocation-free on the record path so it can run on every frame.
 */
class FrameStats(private val capacity: Int) {
    private val values = DoubleArray(capacity)
    private val aux = DoubleArray(capacity)
    private var count = 0
    private var head = 0
    @Volatile var total: Long = 0
        private set

    @Synchronized
    fun record(ms: Double, auxMs: Double = 0.0) {
        values[head] = ms
        aux[head] = auxMs
        head = (head + 1) % capacity
        if (count < capacity) count++
        total++
    }

    @Synchronized
    fun snapshot(): Summary {
        if (count == 0) return Summary(0, 0.0, 0.0, 0.0, 0.0, 0)
        val sorted = values.copyOf(count).also { it.sort() }
        return Summary(
            count = count,
            p50 = percentile(sorted, 0.50),
            p95 = percentile(sorted, 0.95),
            p99 = percentile(sorted, 0.99),
            max = sorted.last(),
            over = 0,
        )
    }

    /** Frames whose duration exceeded [budgetMs] in the current window. */
    @Synchronized
    fun overBudget(budgetMs: Double): Int {
        var n = 0
        for (i in 0 until count) if (values[i] > budgetMs) n++
        return n
    }

    @Synchronized
    fun reset() { count = 0; head = 0 }

    data class Summary(val count: Int, val p50: Double, val p95: Double, val p99: Double, val max: Double, val over: Int)

    companion object {
        /** Nearest-rank percentile on a sorted array: x[⌈p·n⌉ − 1]. */
        fun percentile(sorted: DoubleArray, p: Double): Double {
            if (sorted.isEmpty()) return 0.0
            val rank = ceil(p * sorted.size).toInt().coerceIn(1, sorted.size)
            return sorted[rank - 1]
        }
    }
}

/**
 * UI-thread + RenderThread frame timing for the app window via [Window.OnFrameMetricsAvailableListener]
 * (TOTAL_DURATION covers input → draw → sync → GPU command issue). Map GL frames are measured
 * separately from MapLibre's own render statistics, because the TextureView's GL thread is
 * independent of the UI thread.
 */
class WindowFrameMonitor(private val stats: FrameStats) {
    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private val handler = Handler(Looper.getMainLooper())

    fun start(activity: Activity) {
        if (listener != null) return
        val l = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000.0
            val gpu = if (android.os.Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.GPU_DURATION) / 1_000_000.0 else 0.0
            stats.record(total, gpu)
        }
        activity.window.addOnFrameMetricsAvailableListener(l, handler)
        listener = l
    }

    fun stop(activity: Activity) {
        listener?.let { activity.window.removeOnFrameMetricsAvailableListener(it) }
        listener = null
    }
}
