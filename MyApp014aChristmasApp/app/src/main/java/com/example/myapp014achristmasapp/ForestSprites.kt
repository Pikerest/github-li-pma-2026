package com.example.myapp014achristmasapp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

internal object ForestSprites {
    const val SCALE = 2

    private const val INK = 0xFF152E36.toInt()
    private const val SNOW = 0xFFDFEEEA.toInt()
    private const val SNOW_SHADE = 0xFFA8C4C9.toInt()
    private const val WOOD = 0xFF78533E.toInt()
    private const val BARK = 0xFF4F3A33.toInt()
    private const val GOLD = 0xFFFFCF80.toInt()
    private const val RED = 0xFFC6534E.toInt()
    private const val DARK_RED = 0xFF793D48.toInt()

    val pine = tree(false)
    val festivePine = tree(true)

    val lumberjack = sprite(36, 32) {
        shape(INK, 11, 13, 23, 13, 28, 17, 29, 22, 26, 25, 26, 32, 10, 32, 10, 25, 6, 25, 6, 19)
        shape(RED, 12, 14, 23, 14, 27, 18, 27, 23, 24, 23, 24, 29, 12, 29, 12, 23, 8, 23, 8, 19)
        rect(DARK_RED, 11, 17, 2, 6)
        rect(DARK_RED, 22, 16, 2, 8)
        rect(DARK_RED, 15, 20, 3, 5)
        rect(0xFFE78369.toInt(), 9, 18, 2, 2)
        rect(0xFFE78369.toInt(), 19, 17, 2, 2)
        rect(0xFFE78369.toInt(), 14, 25, 2, 2)
        rect(INK, 12, 25, 12, 3)
        rect(GOLD, 17, 25, 3, 2)
        rect(0xFF3B5266.toInt(), 12, 29, 12, 2)

        shape(INK, 9, 12, 9, 5, 12, 2, 22, 2, 26, 6, 27, 11, 24, 16, 13, 16)
        shape(DARK_RED, 10, 8, 10, 6, 13, 3, 22, 3, 25, 7, 25, 8)
        rect(RED, 13, 4, 9, 2)
        rect(0xFFF2DAC0.toInt(), 9, 8, 17, 2)
        shape(0xFFE8AE86.toInt(), 11, 10, 24, 10, 24, 13, 21, 15, 14, 15, 11, 13)
        rect(BARK, 13, 11, 2, 1)
        rect(BARK, 21, 11, 2, 1)
        rect(0xFFC78065.toInt(), 17, 11, 3, 2)
        shape(WOOD, 13, 13, 17, 13, 19, 14, 22, 13, 24, 13, 22, 16, 14, 16)

        shape(INK, 24, 25, 29, 16, 29, 13, 36, 13, 36, 19, 32, 21, 28, 26)
        shape(WOOD, 25, 24, 31, 16, 33, 17, 28, 25)
        shape(SNOW_SHADE, 30, 14, 35, 14, 35, 19, 33, 20, 30, 18)
        rect(SNOW, 34, 15, 1, 4)
        rect(0xFFE8AE86.toInt(), 26, 22, 3, 2)
    }

    val stump = sprite(30, 20) {
        shape(INK, 0, 7, 4, 2, 10, 0, 22, 0, 28, 4, 29, 8, 27, 10, 27, 15, 30, 17, 28, 20, 2, 20, 0, 18, 4, 14, 4, 10)
        shape(BARK, 4, 8, 26, 8, 26, 15, 28, 18, 2, 18, 6, 14, 6, 10)
        rect(WOOD, 7, 9, 4, 8)
        rect(WOOD, 14, 9, 3, 9)
        rect(WOOD, 21, 9, 3, 7)
        shape(0xFFE5B88D.toInt(), 2, 7, 5, 3, 11, 1, 21, 1, 26, 4, 28, 7, 25, 10, 7, 10)
        shape(WOOD, 6, 6, 10, 3, 21, 3, 24, 5, 23, 7, 17, 9, 10, 8)
        rect(0xFFE5B88D.toInt(), 10, 5, 11, 2)
        rect(BARK, 23, 6, 4, 1)
        rect(SNOW, 5, 3, 4, 2)
        rect(SNOW_SHADE, 3, 5, 4, 1)
    }

    val snowball = sprite(26, 24) {
        shape(INK, 9, 0, 17, 0, 22, 3, 26, 9, 26, 15, 22, 21, 17, 24, 9, 24, 4, 21, 0, 15, 0, 9, 4, 3)
        shape(SNOW_SHADE, 9, 1, 17, 1, 21, 4, 25, 9, 25, 15, 21, 20, 17, 23, 9, 23, 5, 20, 1, 15, 1, 9, 5, 4)
        shape(SNOW, 9, 1, 17, 1, 21, 4, 23, 8, 21, 13, 17, 16, 8, 17, 3, 14, 1, 9, 5, 4)
        rect(0xFFF5FCF4.toInt(), 8, 4, 7, 2)
        rect(0xFFF5FCF4.toInt(), 6, 6, 3, 3)
        rect(SNOW_SHADE, 9, 10, 5, 1)
        rect(SNOW_SHADE, 15, 7, 4, 2)
        rect(SNOW, 17, 18, 3, 2)
        rect(0xFF8DAFB8.toInt(), 9, 20, 6, 2)
    }

    private fun tree(festive: Boolean) = sprite(34, if (festive) 40 else 38) {
        val top = if (festive) 5 else 3
        val green = if (festive) 0xFF50896B.toInt() else 0xFF3E7166.toInt()
        val light = if (festive) 0xFF7AA681.toInt() else 0xFF5C8F7F.toInt()
        val shade = 0xFF2E594F.toInt()
        layer(top) {
            rect(INK, 13, 25, 8, 10)
            rect(WOOD, 14, 25, 6, 9)
            rect(0xFFA47853.toInt(), 15, 28, 2, 5)
            shape(INK, 17, 0, 25, 10, 22, 10, 29, 19, 25, 19, 33, 28, 31, 30, 3, 30, 1, 28, 9, 19, 5, 19, 12, 10, 9, 10)
            shape(green, 17, 2, 23, 9, 20, 9, 27, 18, 23, 18, 31, 28, 3, 28, 11, 18, 7, 18, 14, 9, 11, 9)
            shape(shade, 17, 4, 23, 9, 20, 9, 27, 18, 23, 18, 31, 28, 22, 28, 17, 22, 18, 19, 15, 16, 17, 13, 14, 10)
            shape(light, 16, 4, 17, 6, 13, 10, 12, 9)
            shape(light, 14, 12, 16, 13, 11, 18, 8, 18)
            shape(light, 11, 21, 14, 21, 9, 27, 5, 27)
            rect(SNOW_SHADE, 11, 8, 6, 2)
            rect(SNOW, 13, 7, 3, 1)
            rect(SNOW_SHADE, 8, 16, 8, 2)
            rect(SNOW, 9, 15, 4, 1)
            rect(SNOW_SHADE, 5, 25, 7, 2)
            rect(SNOW, 7, 24, 3, 1)
            rect(light, 21, 23, 3, 1)
            rect(green, 25, 25, 2, 1)
            if (festive) {
                rect(GOLD, 20, 9, 3, 3)
                rect(RED, 11, 13, 3, 3)
                rect(GOLD, 22, 17, 3, 3)
                rect(GOLD, 14, 22, 3, 3)
                rect(RED, 25, 24, 3, 3)
                rect(SNOW, 20, 9, 1, 1)
                rect(SNOW, 11, 13, 1, 1)
                rect(SNOW, 22, 17, 1, 1)
                rect(SNOW, 14, 22, 1, 1)
                rect(SNOW, 25, 24, 1, 1)
            }
        }
        if (festive) {
            rect(GOLD, 16, 0, 2, 7)
            rect(GOLD, 13, 2, 8, 2)
            rect(0xFFFFF1C3.toInt(), 16, 2, 2, 2)
        }
    }

    private fun sprite(width: Int, height: Int, draw: PixelCanvas.() -> Unit): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            PixelCanvas(Canvas(bitmap)).draw()
        }

    private class PixelCanvas(private val canvas: Canvas) {
        private val paint = Paint()

        fun rect(color: Int, x: Int, y: Int, width: Int, height: Int) {
            paint.color = color
            canvas.drawRect(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat(), paint)
        }

        fun shape(color: Int, vararg points: Int) {
            val path = Path()
            path.moveTo(points[0].toFloat(), points[1].toFloat())
            for (index in 2 until points.size step 2) {
                path.lineTo(points[index].toFloat(), points[index + 1].toFloat())
            }
            path.close()
            paint.color = color
            canvas.drawPath(path, paint)
        }

        fun layer(y: Int, draw: PixelCanvas.() -> Unit) {
            canvas.save()
            canvas.translate(0f, y.toFloat())
            draw()
            canvas.restore()
        }
    }
}
