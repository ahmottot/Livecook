package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.example.data.model.SimulationStatus
import com.example.data.model.TravelMode
import com.example.simulation.SimulationController
import kotlin.math.hypot
import kotlin.math.min

class FloatingJoystickOverlay(context: Context) {
    private val appContext = context.applicationContext
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var overlayView: JoystickOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    val isShowing: Boolean
        get() = overlayView != null

    fun show() {
        if (overlayView != null) return
        if (!Settings.canDrawOverlays(appContext)) return

        val density = appContext.resources.displayMetrics.density
        val widthPx = (168 * density).toInt()
        val heightPx = (224 * density).toInt()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (24 * density).toInt()
            y = (220 * density).toInt()
        }

        val view = JoystickOverlayView(
            context = appContext,
            onDragWindow = { dx, dy ->
                params.x += dx.toInt()
                params.y += dy.toInt()
                runCatching { windowManager.updateViewLayout(overlayView, params) }
            },
            onMinimizeToggled = { minimized ->
                params.width = if (minimized) (64 * density).toInt() else widthPx
                params.height = if (minimized) (64 * density).toInt() else heightPx
                runCatching { windowManager.updateViewLayout(overlayView, params) }
            },
            onClose = {
                SimulationController.setFloatingJoystickVisible(false)
                hide()
            }
        )

        runCatching {
            windowManager.addView(view, params)
            overlayView = view
            layoutParams = params
        }
    }

    fun refresh() {
        overlayView?.invalidate()
    }

    fun hide() {
        val view = overlayView ?: return
        runCatching { windowManager.removeView(view) }
        overlayView = null
        layoutParams = null
    }

    @SuppressLint("ViewConstructor")
    private class JoystickOverlayView(
        context: Context,
        private val onDragWindow: (Float, Float) -> Unit,
        private val onMinimizeToggled: (Boolean) -> Unit,
        private val onClose: () -> Unit
    ) : View(context) {

        private val density = resources.displayMetrics.density
        private var minimized = false

        private var knobOffsetX = 0f
        private var knobOffsetY = 0f

        private var dragStartRawX = 0f
        private var dragStartRawY = 0f
        private var activeGesture = GestureMode.NONE
        private var dragMoved = false

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(232, 11, 16, 27)
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 34, 211, 238)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * density
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(70, 34, 211, 238)
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
        }
        private val ringFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 20, 28, 43)
            style = Paint.Style.FILL
        }
        private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 211, 238)
            style = Paint.Style.FILL
        }
        private val knobGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(80, 34, 211, 238)
            style = Paint.Style.FILL
        }
        private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 39, 59)
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            textSize = 11.5f * density
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            textSize = 9.5f * density
            textAlign = Paint.Align.CENTER
        }

        private val cardRect = RectF()
        private val minBtnRect = RectF()
        private val closeBtnRect = RectF()
        private val speedBtnRect = RectF()
        private val pauseBtnRect = RectF()

        private var padCenterX = 0f
        private var padCenterY = 0f
        private var padRadius = 0f

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            if (minimized) {
                val cx = w / 2f
                val cy = h / 2f
                val r = min(w, h) / 2f - 2f * density
                canvas.drawCircle(cx, cy, r, bgPaint)
                canvas.drawCircle(cx, cy, r, borderPaint)
                canvas.drawCircle(cx, cy, 10f * density, knobPaint)
                return
            }

            cardRect.set(2f * density, 2f * density, w - 2f * density, h - 2f * density)
            val corner = 22f * density
            canvas.drawRoundRect(cardRect, corner, corner, bgPaint)
            canvas.drawRoundRect(cardRect, corner, corner, borderPaint)

            // Header bar buttons
            val headerY = 22f * density
            minBtnRect.set(10f * density, 8f * density, 38f * density, 34f * density)
            closeBtnRect.set(w - 38f * density, 8f * density, w - 10f * density, 34f * density)

            canvas.drawRoundRect(minBtnRect, 8f * density, 8f * density, pillPaint)
            canvas.drawRoundRect(closeBtnRect, 8f * density, 8f * density, pillPaint)
            canvas.drawText("–", minBtnRect.centerX(), headerY + 4f * density, textPaint)
            canvas.drawText("×", closeBtnRect.centerX(), headerY + 4f * density, textPaint)
            canvas.drawText("JOYSTICK", w / 2f, headerY + 2f * density, subTextPaint)

            // Analog joystick ring
            padCenterX = w / 2f
            padCenterY = 104f * density
            padRadius = 52f * density
            canvas.drawCircle(padCenterX, padCenterY, padRadius, ringFillPaint)
            canvas.drawCircle(padCenterX, padCenterY, padRadius, ringPaint)
            canvas.drawCircle(padCenterX, padCenterY, padRadius * 0.45f, ringPaint)

            // Cardinal letters
            canvas.drawText("N", padCenterX, padCenterY - padRadius + 13f * density, subTextPaint)
            canvas.drawText("S", padCenterX, padCenterY + padRadius - 5f * density, subTextPaint)

            val knobX = padCenterX + knobOffsetX
            val knobY = padCenterY + knobOffsetY
            canvas.drawCircle(knobX, knobY, 24f * density, knobGlowPaint)
            canvas.drawCircle(knobX, knobY, 17f * density, knobPaint)

            // Footer controls: speed & play/pause
            val state = SimulationController.state.value
            val btnTop = h - 42f * density
            val btnBottom = h - 10f * density
            speedBtnRect.set(12f * density, btnTop, w / 2f - 4f * density, btnBottom)
            pauseBtnRect.set(w / 2f + 4f * density, btnTop, w - 12f * density, btnBottom)

            canvas.drawRoundRect(speedBtnRect, 12f * density, 12f * density, pillPaint)
            canvas.drawRoundRect(pauseBtnRect, 12f * density, 12f * density, pillPaint)

            canvas.drawText(
                "${state.travelMode.shortBadge} ${state.customSpeedKmh.toInt()}k",
                speedBtnRect.centerX(),
                speedBtnRect.centerY() + 4f * density,
                textPaint
            )

            val playLabel = if (state.simulationStatus == SimulationStatus.PLAYING_ROUTE) "PAUSE" else "PLAY"
            canvas.drawText(
                playLabel,
                pauseBtnRect.centerX(),
                pauseBtnRect.centerY() + 4f * density,
                textPaint
            )
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartRawX = event.rawX
                    dragStartRawY = event.rawY
                    dragMoved = false

                    if (minimized) {
                        activeGesture = GestureMode.DRAG_MINIMIZED
                        return true
                    }

                    val x = event.x
                    val y = event.y
                    val distFromPad = hypot((x - padCenterX).toDouble(), (y - padCenterY).toDouble())
                    activeGesture = when {
                        minBtnRect.contains(x, y) -> GestureMode.BTN_MINIMIZE
                        closeBtnRect.contains(x, y) -> GestureMode.BTN_CLOSE
                        speedBtnRect.contains(x, y) -> GestureMode.BTN_SPEED
                        pauseBtnRect.contains(x, y) -> GestureMode.BTN_PAUSE
                        distFromPad <= padRadius + 10f * density -> GestureMode.JOYSTICK
                        else -> GestureMode.DRAG_WINDOW
                    }
                    if (activeGesture == GestureMode.JOYSTICK) {
                        updateKnob(x, y)
                    }
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val deltaRawX = event.rawX - dragStartRawX
                    val deltaRawY = event.rawY - dragStartRawY
                    if (hypot(deltaRawX.toDouble(), deltaRawY.toDouble()) > 6f * density) {
                        dragMoved = true
                    }
                    when (activeGesture) {
                        GestureMode.JOYSTICK -> updateKnob(event.x, event.y)
                        GestureMode.DRAG_WINDOW, GestureMode.DRAG_MINIMIZED -> {
                            onDragWindow(deltaRawX, deltaRawY)
                            dragStartRawX = event.rawX
                            dragStartRawY = event.rawY
                        }
                        else -> Unit
                    }
                    return true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    when (activeGesture) {
                        GestureMode.JOYSTICK -> {
                            knobOffsetX = 0f
                            knobOffsetY = 0f
                            SimulationController.updateJoystickVector(0f, 0f)
                            invalidate()
                        }
                        GestureMode.DRAG_MINIMIZED -> {
                            if (!dragMoved) {
                                minimized = false
                                onMinimizeToggled(false)
                                invalidate()
                            }
                        }
                        GestureMode.BTN_MINIMIZE -> {
                            minimized = true
                            onMinimizeToggled(true)
                            invalidate()
                        }
                        GestureMode.BTN_CLOSE -> onClose()
                        GestureMode.BTN_SPEED -> {
                            val modes = TravelMode.entries
                            val nextIdx = (modes.indexOf(SimulationController.state.value.travelMode) + 1) % modes.size
                            SimulationController.setTravelMode(modes[nextIdx])
                            invalidate()
                        }
                        GestureMode.BTN_PAUSE -> {
                            val st = SimulationController.state.value.simulationStatus
                            if (st == SimulationStatus.PLAYING_ROUTE) {
                                SimulationController.pauseRoute()
                            } else if (st == SimulationStatus.PAUSED) {
                                SimulationController.resumeRoute()
                            } else if (SimulationController.state.value.waypoints.size >= 2) {
                                SimulationController.startRoute()
                            }
                            invalidate()
                        }
                        else -> Unit
                    }
                    activeGesture = GestureMode.NONE
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun updateKnob(touchX: Float, touchY: Float) {
            val maxR = (padRadius - 12f * density).coerceAtLeast(10f)
            val dx = touchX - padCenterX
            val dy = touchY - padCenterY
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (dist > maxR) {
                knobOffsetX = (dx / dist) * maxR
                knobOffsetY = (dy / dist) * maxR
            } else {
                knobOffsetX = dx
                knobOffsetY = dy
            }
            // Screen Y points down; North (+Y in Geo) is negative screen Y
            val normX = (knobOffsetX / maxR).coerceIn(-1f, 1f)
            val normY = (-knobOffsetY / maxR).coerceIn(-1f, 1f)
            SimulationController.updateJoystickVector(normX, normY)
            invalidate()
        }

        private enum class GestureMode {
            NONE,
            JOYSTICK,
            DRAG_WINDOW,
            DRAG_MINIMIZED,
            BTN_MINIMIZE,
            BTN_CLOSE,
            BTN_SPEED,
            BTN_PAUSE
        }
    }
}
