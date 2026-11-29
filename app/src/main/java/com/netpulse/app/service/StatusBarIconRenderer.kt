package com.netpulse.app.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Renders a two-line compact speed label (number on top, unit such as `KB/s`
 * below) into a 96×96 px white-on-transparent [Bitmap] for the status bar icon.
 *
 * Uses nearly the full 96×96 px canvas height and ExtraBold + stroked strokes
 * so digits and units remain large, thick, and legible when Android scales
 * the notification icon down to status-bar size (~24 dp).
 */
@Singleton
class StatusBarIconRenderer @Inject constructor() {

    companion object {
        private const val BITMAP_SIZE = 96
        private const val MAX_TEXT_WIDTH = 90f
        private const val BASE_NUMBER_SIZE = 74f
        private const val BASE_UNIT_SIZE = 38f
        private const val LINE_GAP_PX = 6f
    }

    private val workBitmap = Bitmap.createBitmap(BITMAP_SIZE, BITMAP_SIZE, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(workBitmap)
    private val numBounds = Rect()
    private val unitBounds = Rect()

    private val boldTypeface: Typeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Typeface.create(Typeface.SANS_SERIF, 800, false)
    } else {
        Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color       = Color.WHITE
        typeface    = boldTypeface
        textAlign   = Paint.Align.CENTER
        textSize    = BASE_NUMBER_SIZE
        style       = Paint.Style.FILL_AND_STROKE
        strokeWidth = 1.5f
        strokeJoin  = Paint.Join.ROUND
        strokeCap   = Paint.Cap.ROUND
    }

    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color       = Color.WHITE
        typeface    = boldTypeface
        textAlign   = Paint.Align.CENTER
        textSize    = BASE_UNIT_SIZE
        textScaleX  = 0.90f
        style       = Paint.Style.FILL_AND_STROKE
        strokeWidth = 0.9f
        strokeJoin  = Paint.Join.ROUND
        strokeCap   = Paint.Cap.ROUND
    }

    fun render(numberText: String, unitText: String): Bitmap {
        workBitmap.eraseColor(Color.TRANSPARENT)

        // Auto-fit text sizes horizontally so wider strings (e.g. "850" / "Mbps") never clip
        numberPaint.textSize = BASE_NUMBER_SIZE
        val numWidth = numberPaint.measureText(numberText)
        if (numWidth > MAX_TEXT_WIDTH) {
            numberPaint.textSize = BASE_NUMBER_SIZE * (MAX_TEXT_WIDTH / numWidth)
        }

        unitPaint.textSize = BASE_UNIT_SIZE
        val unitWidth = unitPaint.measureText(unitText)
        if (unitWidth > MAX_TEXT_WIDTH) {
            unitPaint.textSize = BASE_UNIT_SIZE * (MAX_TEXT_WIDTH / unitWidth)
        }

        numberPaint.getTextBounds(numberText, 0, numberText.length, numBounds)
        unitPaint.getTextBounds(unitText, 0, unitText.length, unitBounds)

        val numH = numBounds.height().toFloat().coerceAtLeast(1f)
        val unitH = unitBounds.height().toFloat().coerceAtLeast(1f)

        val totalH = numH + LINE_GAP_PX + unitH
        val blockTop = ((BITMAP_SIZE - totalH) / 2f).coerceAtLeast(2f)

        val cx = BITMAP_SIZE / 2f
        val numBaseline = blockTop - numBounds.top
        val unitBaseline = blockTop + numH + LINE_GAP_PX - unitBounds.top

        canvas.drawText(numberText, cx, numBaseline, numberPaint)
        canvas.drawText(unitText, cx, unitBaseline, unitPaint)

        return workBitmap.copy(Bitmap.Config.ARGB_8888, false)
    }
}
