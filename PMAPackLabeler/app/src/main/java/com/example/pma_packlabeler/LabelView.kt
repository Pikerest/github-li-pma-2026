package com.example.pma_packlabeler

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View

// přečte ZPL a nakreslí ho na Canvas
class LabelView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private sealed interface Item
    private data class Text(val x: Float, val y: Float, val height: Float, val text: String) : Item
    private data class Barcode(val x: Float, val y: Float, val height: Float, val module: Float, val widths: List<Int>, val text: String?) : Item
    private data class Box(val x: Float, val y: Float, val width: Float, val height: Float, val thickness: Float) : Item

    private var items: List<Item> = emptyList()
    private var labelHeight = MIN_HEIGHT

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.LTGRAY; style = Paint.Style.STROKE; strokeWidth = 2f }
    private val font = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }

    var zpl: String? = null
        set(value) {
            if (value == field) return
            field = value
            items = value?.let(::parse).orEmpty()
            labelHeight = maxOf(MIN_HEIGHT, (items.maxOfOrNull(::bottom) ?: 0f) + MARGIN)
            contentDescription = items.filterIsInstance<Text>().joinToString("\n") { it.text }
            requestLayout()
            invalidate()
        }

    // Rozklad ZPL
    private fun parse(zpl: String): List<Item> {
        val result = mutableListOf<Item>()
        var x = 0f
        var y = 0f
        var defaultFont = 30f
        var fieldFont: Float? = null
        var module = 2f
        var barcode: Pair<Float, Boolean>? = null
        COMMAND.findAll(zpl).forEach { match ->
            val (command, args) = match.destructured
            val p = args.split(',').map { it.trim() }
            fun num(i: Int) = p.getOrNull(i)?.toFloatOrNull()
            when {
                command == "CF" -> defaultFont = num(1) ?: defaultFont
                command == "BY" -> module = num(0) ?: module
                command == "FO" -> { x = num(0) ?: 0f; y = num(1) ?: 0f }
                command.startsWith("A") -> fieldFont = num(1)
                command == "BC" -> barcode = (num(1) ?: 50f) to (p.getOrNull(2) != "N")
                command == "GB" -> result += Box(x, y, num(0) ?: 1f, num(1) ?: 1f, num(2) ?: 1f)
                command == "FD" -> result += barcode?.let { (height, readable) ->
                    Barcode(x, y, height, module, code128(args), args.takeIf { readable })
                } ?: Text(x, y, fieldFont ?: defaultFont, args)
                command == "FS" -> { fieldFont = null; barcode = null }
            }
        }
        return result
    }

    private fun bottom(item: Item) = when (item) {
        is Text -> item.y + item.height
        is Barcode -> item.y + item.height + if (item.text != null) BARCODE_TEXT + 6f else 0f
        is Box -> item.y + item.height
    }

    // Výška z obsahu, šířka podle obrazovky
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(width, (width * labelHeight / LABEL_WIDTH).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val radius = 8 * resources.displayMetrics.density
        canvas.drawRoundRect(1f, 1f, width - 1f, height - 1f, radius, radius, paper)
        canvas.drawRoundRect(1f, 1f, width - 1f, height - 1f, radius, radius, edge)
        canvas.save()
        canvas.scale(width / LABEL_WIDTH, width / LABEL_WIDTH)
        items.forEach { item ->
            when (item) {
                is Text -> {
                    font.textSize = item.height
                    canvas.drawText(item.text, item.x, item.y - font.ascent(), font)
                }
                is Barcode -> {
                    var left = item.x
                    item.widths.forEachIndexed { i, modules ->
                        val w = modules * item.module
                        if (i % 2 == 0) canvas.drawRect(left, item.y, left + w, item.y + item.height, ink)
                        left += w
                    }
                    item.text?.let {
                        font.textSize = BARCODE_TEXT
                        val center = (item.x + left) / 2 - font.measureText(it) / 2
                        canvas.drawText(it, center, item.y + item.height + 4f - font.ascent(), font)
                    }
                }
                is Box -> {
                    ink.style = Paint.Style.STROKE
                    ink.strokeWidth = item.thickness
                    val half = item.thickness / 2
                    canvas.drawRect(item.x + half, item.y + half, item.x + item.width - half, item.y + item.height - half, ink)
                    ink.style = Paint.Style.FILL
                }
            }
        }
        canvas.restore()
    }

    private companion object {
        const val LABEL_WIDTH = 812f // štítek 4"
        const val MIN_HEIGHT = 200f
        const val MARGIN = 30f
        const val BARCODE_TEXT = 24f
        val COMMAND = Regex("""\^(A.|[A-Z]{2})([^^]*)""")

        // Code 128: šířky čar a mezer pro hodnoty 0–105, stop znak zvlášť.
        val PATTERNS = ("212222 222122 222221 121223 121322 131222 122213 122312 132212 221213 221312 231212 112232 122132 " +
            "122231 113222 123122 123221 223211 221132 221231 213212 223112 312131 311222 321122 321221 312212 322112 322211 " +
            "212123 212321 232121 111323 131123 131321 112313 132113 132311 211313 231113 231311 112133 112331 132131 113123 " +
            "113321 133121 313121 211331 231131 213113 213311 213131 311123 311321 331121 312113 312311 332111 314111 221411 " +
            "431111 111224 111422 121124 121421 141122 141221 112214 112412 122114 122411 142112 142211 241211 221114 413111 " +
            "241112 134111 111242 121142 121241 114212 124112 124211 411212 421112 421211 212141 214121 412121 111143 111341 " +
            "131141 114113 114311 411113 411311 113141 114131 311141 411131 211412 211214 211232").split(' ')
        val STOP = listOf(2, 3, 3, 1, 1, 1, 2)

        // Code ASCII 32–127
        fun code128(data: String): List<Int> {
            val values = data.map { (it.code - 32).coerceIn(0, 95) }
            val check = (104 + values.withIndex().sumOf { (i, v) -> (i + 1) * v }) % 103
            return (listOf(104) + values + check).flatMap { value -> PATTERNS[value].map { it - '0' } } + STOP
        }
    }
}
