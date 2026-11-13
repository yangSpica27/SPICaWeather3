package me.spica.spicaweather3.ui.widget.snow

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** 雪场延伸到视口两侧；横向循环保持高度，持续补充迎风侧的雪。 */
internal class SnowFieldBounds(
    private val width: Int,
    private val height: Int,
    val padding: Float = 32f,
) {
    private val span = width + padding * 2f

    init {
        require(width > 0 && height > 0 && padding > 0f)
    }

    fun randomX(random: Random): Float = -padding + random.nextFloat() * span

    fun initialY(random: Random): Float = random.nextFloat() * height

    fun spawnY(random: Random): Float = -padding * (1f + random.nextFloat())

    fun wrapX(x: Float): Float {
        if (x >= -padding && x < width + padding) return x
        val offset = (x + padding) % span
        return (if (offset < 0f) offset + span else offset) - padding
    }

    fun belowBottom(y: Float): Boolean = y > height + padding
}

/** 使用相对模拟时间，避免绝对毫秒时间转 Float 后丢失秒级变化。 */
internal fun snowWindAt(seconds: Double): Float =
    (sin(seconds * 0.6) * 1.5 + sin(seconds * 0.28) * 0.8 + cos(seconds * 0.15) * 0.5).toFloat()
