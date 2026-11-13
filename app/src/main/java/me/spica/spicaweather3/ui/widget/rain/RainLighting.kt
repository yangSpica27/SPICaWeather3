package me.spica.spicaweather3.ui.widget.rain

import androidx.compose.runtime.Immutable

/** 与天气背景使用同一组环境色；渲染线程只读取不可变快照。 */
@Immutable
data class RainLighting(
    val topColor: Int = 0xFF0062E3.toInt(),
    val bottomColor: Int = 0xFF054184.toInt(),
    val isNight: Boolean = false,
    val hourOfDay: Int = 12,
) {
    companion object {
        val Default = RainLighting()
    }
}
