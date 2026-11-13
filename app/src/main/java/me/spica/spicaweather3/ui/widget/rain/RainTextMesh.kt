package me.spica.spicaweather3.ui.widget.rain

import kotlin.math.abs
import kotlin.math.sqrt

internal data class RainSurfaceSample(val x: Float, val y: Float, val nx: Float, val ny: Float)

/** 像素坐标下的字形网格和迎雨表面；只在文字位图变化时构建。 */
internal class RainTextMesh(
    val polygons: List<FloatArray>,
    val surfaces: List<RainSurfaceSample>,
) {
    companion object {
        fun fromPixels(width: Int, height: Int, pixels: IntArray): RainTextMesh {
            require(width > 0 && height > 0 && pixels.size == width * height)
            fun opaque(x: Int, y: Int) = pixels[y * width + x] ushr 24 >= 64

            val tops = IntArray(width) { -1 }
            for (x in 0 until width) {
                for (y in 0 until height) {
                    if (opaque(x, y)) {
                        tops[x] = y
                        break
                    }
                }
            }

            val polygons = ArrayList<FloatArray>()
            val step = (width / 90).coerceIn(3, 5)
            for (startX in 0 until width step step) {
                val endX = minOf(width, startX + step)
                var runStart = -1
                for (y in 0..height) {
                    val filled = y < height && (startX until endX).any { opaque(it, y) }
                    if (filled && runStart < 0) runStart = y
                    if (!filled && runStart >= 0) {
                        // 每条带保留独立的实心段，因此 0、6、8 等字形的孔洞仍然为空。
                        val top = runStart
                        val bottom = y
                        var left = startX
                        var right = endX - 1
                        fun occupiedColumn(x: Int) = (top until bottom).any { opaque(x, it) }
                        while (left < right && !occupiedColumn(left)) left++
                        while (right > left && !occupiedColumn(right)) right--
                        fun firstY(x: Int) = (top until bottom).first { opaque(x, it) }.toFloat()
                        fun lastY(x: Int) = (top until bottom).last { opaque(x, it) } + 1f
                        if (bottom - top >= 3) {
                            // 在像素边界插值，使相邻条带共用端点；整像素斜线也能得到斜面。
                            val leftTop = if (left > 0 && occupiedColumn(left - 1))
                                (firstY(left - 1) + firstY(left)) * 0.5f else firstY(left)
                            val leftBottom = if (left > 0 && occupiedColumn(left - 1))
                                (lastY(left - 1) + lastY(left)) * 0.5f else lastY(left)
                            val rightTop = if (right + 1 < width && occupiedColumn(right + 1))
                                (firstY(right) + firstY(right + 1)) * 0.5f else firstY(right)
                            val rightBottom = if (right + 1 < width && occupiedColumn(right + 1))
                                (lastY(right) + lastY(right + 1)) * 0.5f else lastY(right)
                            // 四边形的上下边跟随轮廓斜率，避免矩形阶梯把水滴托在水平小台面上。
                            polygons.add(floatArrayOf(
                                left.toFloat(), leftTop, right + 1f, rightTop,
                                right + 1f, rightBottom, left.toFloat(), leftBottom,
                            ))
                        }
                        runStart = -1
                    }
                }
            }

            val surfaces = ArrayList<RainSurfaceSample>()
            val sampleStep = (width / 70).coerceIn(3, 6)
            for (x in 0 until width step sampleStep) {
                val top = tops[x]
                if (top < 0 || top >= height - 2) continue
                // 在连续的上缘上拟合切线，滤掉位图抗锯齿和细条带带来的法线跳动。
                var slopeSum = 0f
                var distanceSum = 0f
                for (dx in -8..8) {
                    val otherX = x + dx
                    if (dx == 0 || otherX !in 0 until width) continue
                    val otherTop = tops[otherX]
                    if (otherTop < 0 || abs(otherTop - top) > 20) continue
                    slopeSum += dx * (otherTop - top).toFloat()
                    distanceSum += (dx * dx).toFloat()
                }
                val slope = if (distanceSum > 0f) slopeSum / distanceSum else 0f
                val length = sqrt(1f + slope * slope)
                val nx = slope / length
                val ny = -1f / length // Android 坐标向下为正，迎雨法线朝上。
                if (-ny >= 0.174f) surfaces.add(RainSurfaceSample(x + 0.5f, top.toFloat(), nx, ny))
            }
            return RainTextMesh(polygons, surfaces)
        }
    }
}
