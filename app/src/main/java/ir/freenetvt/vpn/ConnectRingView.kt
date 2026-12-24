package ir.freenetvt.vpn

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat

class ConnectRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class RingState {
        IDLE_BLUE,
        CONNECTING_GREEN,
        CONNECTED_GREEN
    }

    private val colorBlue = ContextCompat.getColor(context, R.color.accent_cyan)
    private val colorGreen = ContextCompat.getColor(context, R.color.accent_green)
    private val colorTrackMatched = ContextCompat.getColor(context, R.color.surface_card)

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(5f)
        color = colorTrackMatched
    }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(5f)
        strokeCap = Paint.Cap.ROUND
        color = colorBlue
    }

    private val bounds = RectF()
    private var state = RingState.IDLE_BLUE
    private var sweepAngle = 360f
    private var startAngle = -90f

    private var spinAnimator: ValueAnimator? = null
    private var growAnimator: ValueAnimator? = null

    fun setIdleBlue() {
        stopAnimations()
        state = RingState.IDLE_BLUE
        sweepAngle = 360f
        startAngle = -90f
        arcPaint.color = colorBlue
        invalidate()
    }

    fun startConnectingAnimation(timeoutMillis: Long = 30_000L) {
        stopAnimations()
        val safeDuration = timeoutMillis.coerceAtLeast(1_000L)
        state = RingState.CONNECTING_GREEN
        arcPaint.color = colorGreen
        sweepAngle = 120f

        spinAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 1100L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                startAngle = -90f + (anim.animatedValue as Float)
                invalidate()
            }
            start()
        }

        growAnimator = ValueAnimator.ofFloat(120f, 352f).apply {
            duration = safeDuration
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                sweepAngle = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun setConnectedGreen() {
        stopAnimations()
        state = RingState.CONNECTED_GREEN
        sweepAngle = 360f
        startAngle = -90f
        arcPaint.color = colorGreen
        invalidate()
    }

    private fun stopAnimations() {
        spinAnimator?.cancel()
        growAnimator?.cancel()
        spinAnimator = null
        growAnimator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = arcPaint.strokeWidth / 2f + dp(2f)
        bounds.set(pad, pad, width - pad, height - pad)

        when (state) {
            RingState.IDLE_BLUE -> {
                canvas.drawArc(bounds, 0f, 360f, false, arcPaint)
            }
            RingState.CONNECTING_GREEN -> {
                canvas.drawArc(bounds, 0f, 360f, false, trackPaint)
                canvas.drawArc(bounds, startAngle, sweepAngle, false, arcPaint)
            }
            RingState.CONNECTED_GREEN -> {
                canvas.drawArc(bounds, 0f, 360f, false, arcPaint)
            }
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility != VISIBLE) {
            stopAnimations()
        }
    }

    override fun onDetachedFromWindow() {
        stopAnimations()
        super.onDetachedFromWindow()
    }

    private fun dp(value: Float): Float =
        value * resources.displayMetrics.density
}
