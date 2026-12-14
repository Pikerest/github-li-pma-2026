package com.example.myapp014achristmasapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.example.myapp014achristmasapp.ForestSprites.SCALE
import kotlin.math.floor
import kotlin.math.roundToInt

class ForestBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val imagePaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }
    private val pixelPaint = Paint()
    private val displayBounds = RectF()
    private val spriteBounds = RectF()
    private val screen = Bitmap.createBitmap(SCREEN_WIDTH * SCALE, SCREEN_HEIGHT * SCALE, Bitmap.Config.ARGB_8888)
    private val pixels = Canvas(screen).apply { scale(SCALE.toFloat(), SCALE.toFloat()) }
    private var currentFrame: RunnerFrame? = null
    private var steeringPointer = -1

    var onSteer: ((Float) -> Unit)? = null

    fun render(frame: RunnerFrame) {
        currentFrame = frame
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = resolveSize(SCREEN_WIDTH + paddingLeft + paddingRight, widthMeasureSpec)
        val contentWidth = (width - paddingLeft - paddingRight).coerceAtLeast(0)
        val contentHeight = (contentWidth * SCREEN_HEIGHT.toFloat() / SCREEN_WIDTH).roundToInt()
        val height = resolveSize(contentHeight + paddingTop + paddingBottom, heightMeasureSpec)
        setMeasuredDimension(width, height)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val availableWidth = width - paddingLeft - paddingRight
        val availableHeight = height - paddingTop - paddingBottom
        if (availableWidth <= 0 || availableHeight <= 0) {
            displayBounds.setEmpty()
            return
        }
        val scale = minOf(availableWidth.toFloat() / SCREEN_WIDTH, availableHeight.toFloat() / SCREEN_HEIGHT)
        val scaledWidth = SCREEN_WIDTH * scale
        val scaledHeight = SCREEN_HEIGHT * scale
        val left = paddingLeft + (availableWidth - scaledWidth) / 2f
        val top = paddingTop + (availableHeight - scaledHeight) / 2f
        displayBounds.set(left, top, left + scaledWidth, top + scaledHeight)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val frame = currentFrame ?: return
        if (displayBounds.isEmpty) return

        drawTerrain(pixels, frame.distance)
        val playerX = TRACK_LEFT + frame.playerX.roundToInt()
        val chaserX = TRACK_LEFT + frame.chaserX.roundToInt()
        val chaserY = PLAYER_Y + 7 + (24 * frame.gap.coerceIn(0f, 1f)).roundToInt()
        val step = if (frame.running) (frame.distance / 3).toInt() % 3 - 1 else 0

        for (obstacle in frame.obstacles) {
            if (obstacle.y <= PLAYER_Y) drawObstacle(pixels, obstacle, frame.distance)
        }
        drawRunner(pixels, ForestSprites.festivePine, playerX, PLAYER_Y, step, true)
        for (obstacle in frame.obstacles) {
            if (obstacle.y > PLAYER_Y && obstacle.y <= chaserY) drawObstacle(pixels, obstacle, frame.distance)
        }
        drawRunner(pixels, ForestSprites.lumberjack, chaserX, chaserY, -step, false)
        for (obstacle in frame.obstacles) {
            if (obstacle.y > chaserY) drawObstacle(pixels, obstacle, frame.distance)
        }
        drawSnowfall(pixels, frame.distance)

        if (frame.hitFlash) {
            block(pixels, TRACK_LEFT, 0, TRACK_WIDTH, SCREEN_HEIGHT, 0x3FEF6556.toInt())
            block(pixels, TRACK_LEFT, 0, TRACK_WIDTH, 3, 0xCCF17F63.toInt())
            block(pixels, TRACK_LEFT, SCREEN_HEIGHT - 3, TRACK_WIDTH, 3, 0xCCF17F63.toInt())
        }
        canvas.drawBitmap(screen, null, displayBounds, imagePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val listener = onSteer ?: return super.onTouchEvent(event)
        if (displayBounds.isEmpty) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                steeringPointer = event.getPointerId(0)
                parent.requestDisallowInterceptTouchEvent(true)
                listener(steeringPosition(event.x))
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(steeringPointer)
                if (index >= 0) listener(steeringPosition(event.getX(index)))
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == steeringPointer) {
                    val remaining = if (event.actionIndex == 0) 1 else 0
                    steeringPointer = event.getPointerId(remaining)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                steeringPointer = -1
                parent.requestDisallowInterceptTouchEvent(false)
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                steeringPointer = -1
                parent.requestDisallowInterceptTouchEvent(false)
                return true
            }
            else -> return true
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun steeringPosition(touchX: Float): Float {
        val scale = displayBounds.width() / SCREEN_WIDTH
        return ((touchX - displayBounds.left - TRACK_LEFT * scale) / (TRACK_WIDTH * scale)).coerceIn(0f, 1f)
    }

    private fun drawTerrain(canvas: Canvas, distance: Float) {
        canvas.drawColor(0xFF253F48.toInt())
        val position = floor(distance).toInt()
        val bandSize = 23
        val firstBand = Math.floorMod(position, bandSize) - bandSize
        val origin = Math.floorDiv(position, bandSize)
        for (i in 0..8) {
            val band = i - origin
            val y = firstBand + i * bandSize
            for (section in 0..3) {
                val left = TRACK_LEFT - 3 + Math.floorMod(band * 17 + section * 5, 8)
                val right = TRACK_LEFT + TRACK_WIDTH + 3 - Math.floorMod(band * 29 + section * 3, 8)
                val height = if (section == 3) 5 else 6
                block(canvas, left - 2, y + section * 6, right - left + 4, height, 0xFF52747F.toInt())
                block(canvas, left, y + section * 6, right - left, height, 0xFF74949C.toInt())
            }
        }
        for (i in 0..8) {
            val band = i - origin
            val y = firstBand + i * bandSize
            for (j in 0..5) {
                val index = Math.floorMod(band * 73 + j * 41, 97)
                val x = TRACK_LEFT + 5 + Math.floorMod(index * 17 + j * 13, 88)
                val depth = Math.floorMod(index * 5, bandSize)
                val shade = if (index % 2 == 0) 0xFF88A6AB.toInt() else 0xFF617D87.toInt()
                block(canvas, x, y + depth, 1 + index % 5, 1, shade)
                if (index % 4 == 0) block(canvas, x + 1, y + depth + 1, 2, 1, 0xFF9BB5B6.toInt())
                if (index % 9 == 0) {
                    block(canvas, x + 2, y + depth - 3, 7, 2, 0xFF80A0A7.toInt())
                    block(canvas, x + 4, y + depth - 4, 3, 1, 0xFF80A0A7.toInt())
                }
            }
            block(canvas, 3, y + 14, 12, 2, 0xFF162F38.toInt())
            block(canvas, SCREEN_WIDTH - 15, y + 8, 12, 2, 0xFF162F38.toInt())
            val wobble = Math.floorMod(band * 7, 5)
            drawSprite(canvas, ForestSprites.pine, -6 + wobble, y - 3)
            drawSprite(canvas, ForestSprites.pine, SCREEN_WIDTH - 12 - wobble, y - 9)
        }
    }

    private fun drawObstacle(canvas: Canvas, obstacle: RunnerObstacle, distance: Float) {
        if (obstacle.y < -7f || obstacle.y > SCREEN_HEIGHT + 22f) return
        val x = TRACK_LEFT + obstacle.x.roundToInt()
        val y = obstacle.y.roundToInt()
        when (obstacle.kind) {
            ObstacleKind.PINE -> {
                block(canvas, x - 9, y + 1, 18, 3, 0x55304759)
                drawSprite(canvas, ForestSprites.pine, x - 8, y + 2 - ForestSprites.pine.height / SCALE)
            }
            ObstacleKind.STUMP -> {
                block(canvas, x - 8, y + 4, 16, 2, 0x55304759)
                drawSprite(canvas, ForestSprites.stump, x - 7, y - 5)
            }
            ObstacleKind.SNOWBALL -> {
                block(canvas, x - 8, y + 6, 16, 2, 0x55304759)
                drawSprite(canvas, ForestSprites.snowball, x - 6, y - 6)
                val rollMark = Math.floorMod((distance / 2f).toInt(), 9) - 4
                block(canvas, x + rollMark, y + 1, 2, 1, 0xFFB3CED9.toInt())
                block(canvas, x - 4, y - 10, 2, 1, 0xFFCBD9DB.toInt())
                block(canvas, x + 5, y - 9, 2, 1, 0xFF9CB6BD.toInt())
            }
        }
    }

    private fun drawRunner(canvas: Canvas, sprite: Bitmap, x: Int, y: Int, step: Int, player: Boolean) {
        val boots = 0xFF192A36.toInt()
        block(canvas, x - 9, y + 3, 18, 3, 0x66304759)
        block(canvas, x - 5, y - 2 + step, 3, 5, boots)
        block(canvas, x + 3, y - 2 - step, 3, 5, boots)
        block(canvas, x - 6, y + 2 + step, 4, 2, boots)
        block(canvas, x + 3, y + 2 - step, 4, 2, boots)
        if (player) {
            block(canvas, x - 2, y - 24, 5, 1, 0xFFFFDD88.toInt())
            block(canvas, x - 1, y - 26, 3, 1, 0x99FFDD88.toInt())
        }
        val left = x - sprite.width / (2 * SCALE)
        val top = y - sprite.height / SCALE + 1
        drawSprite(canvas, sprite, left, top)
    }

    private fun drawSprite(canvas: Canvas, sprite: Bitmap, x: Int, y: Int) {
        val left = x.toFloat()
        val top = y.toFloat()
        spriteBounds.set(left, top, left + sprite.width / SCALE, top + sprite.height / SCALE)
        canvas.drawBitmap(sprite, null, spriteBounds, imagePaint)
    }

    private fun drawSnowfall(canvas: Canvas, distance: Float) {
        for (i in 0..20) {
            val wind = (distance * 0.14f).toInt()
            val x = Math.floorMod(i * 35 + wind, SCREEN_WIDTH)
            val y = Math.floorMod(i * 53 + (distance * (0.50f + i % 3 * 0.13f)).toInt(), SCREEN_HEIGHT)
            block(canvas, x, y, if (i % 5 == 0) 2 else 1, 1, if (i % 3 == 0) 0x99E9F9F9.toInt() else 0x66D9F0F6)
        }
    }

    private fun block(canvas: Canvas, x: Int, y: Int, width: Int, height: Int, color: Int) {
        pixelPaint.color = color
        canvas.drawRect(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat(), pixelPaint)
    }

    companion object {
        private const val SCREEN_WIDTH = 120
        private const val SCREEN_HEIGHT = 164
        private const val TRACK_LEFT = 10
        private const val TRACK_WIDTH = 100
        private const val PLAYER_Y = 124
    }
}
