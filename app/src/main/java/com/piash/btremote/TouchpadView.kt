package com.piash.btremote

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.hypot

class TouchpadView(
    ctx: Context,
    private val hm: HidManager,
    private val speed: () -> Float,
    private val natural: () -> Boolean,
    private val dark: Boolean
) : View(ctx) {

    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())

    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var moved = false
    private var maxPtr = 0
    private var longFired = false
    private var remX = 0f
    private var remY = 0f
    private var scrollAcc = 0f

    private val longRun = Runnable {
        if (!moved && maxPtr == 1) {
            longFired = true
            hm.click(2)
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) 0xFF263238.toInt() else 0xFFCFD8DC.toInt()
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) 0xFF546E7A.toInt() else 0xFF78909C.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) 0xFF90A4AE.toInt() else 0xFF455A64.toInt()
        textSize = 40f
        textAlign = Paint.Align.CENTER
    }

    override fun onDraw(c: Canvas) {
        val r = RectF(4f, 4f, width - 4f, height - 4f)
        c.drawRoundRect(r, 40f, 40f, fill)
        c.drawRoundRect(r, 40f, 40f, stroke)
        c.drawText("টাচপ্যাড", width / 2f, height / 2f - 10f, textPaint)
        textPaint.textSize = 28f
        c.drawText("ট্যাপ = ক্লিক  |  দুই আঙুল ট্যাপ = রাইট ক্লিক  |  দুই আঙুলে স্ক্রল", width / 2f, height / 2f + 40f, textPaint)
        textPaint.textSize = 40f
    }

    private fun avgY(e: MotionEvent): Float {
        var s = 0f
        for (i in 0 until e.pointerCount) s += e.getY(i)
        return s / e.pointerCount
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = e.x; lastY = e.y
                downX = e.x; downY = e.y
                downTime = e.eventTime
                moved = false
                maxPtr = 1
                longFired = false
                remX = 0f; remY = 0f; scrollAcc = 0f
                handler.postDelayed(longRun, 550)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (e.pointerCount > maxPtr) maxPtr = e.pointerCount
                handler.removeCallbacks(longRun)
                lastY = avgY(e)
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = if (e.actionIndex == 0) 1 else 0
                if (idx < e.pointerCount) {
                    lastX = e.getX(idx)
                    lastY = e.getY(idx)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (!moved && hypot(e.getX(0) - downX, e.getY(0) - downY) > slop) {
                    moved = true
                    handler.removeCallbacks(longRun)
                }
                if (e.pointerCount >= 2) {
                    val cy = avgY(e)
                    scrollAcc += cy - lastY
                    lastY = cy
                    val step = 22f
                    while (scrollAcc > step) {
                        hm.scroll(if (natural()) 1 else -1)
                        scrollAcc -= step
                    }
                    while (scrollAcc < -step) {
                        hm.scroll(if (natural()) -1 else 1)
                        scrollAcc += step
                    }
                } else if (moved && !longFired) {
                    val dx = (e.x - lastX) * speed() + remX
                    val dy = (e.y - lastY) * speed() + remY
                    val ix = dx.toInt()
                    val iy = dy.toInt()
                    remX = dx - ix
                    remY = dy - iy
                    if (ix != 0 || iy != 0) hm.move(ix, iy)
                    lastX = e.x
                    lastY = e.y
                } else {
                    lastX = e.x
                    lastY = e.y
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longRun)
                val dt = e.eventTime - downTime
                if (!moved && !longFired) {
                    if (maxPtr == 1 && dt < 300) {
                        hm.click(1)
                    } else if (maxPtr == 2 && dt < 400) {
                        hm.click(2)
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(longRun)
        }
        return true
    }
}
