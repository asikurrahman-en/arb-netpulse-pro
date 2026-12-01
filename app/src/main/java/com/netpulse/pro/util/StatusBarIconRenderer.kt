package com.netpulse.pro.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

object StatusBarIconRenderer {

    fun createSpeedBitmap(value: String, unit: String): Bitmap {
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = when {
                value.length >= 4 -> 42f
                value.length == 3 -> 48f
                else -> 54f
            }
        }

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 30f
        }

        val centerX = size / 2f
        canvas.drawText(value, centerX, 50f, valuePaint)
        canvas.drawText(unit, centerX, 88f, unitPaint)

        return bitmap
    }
}
