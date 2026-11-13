package me.spica.spicaweather3.ui.widget.rain

import android.graphics.Bitmap
import org.jbox2d.collision.shapes.PolygonShape
import org.jbox2d.common.Vec2
import org.jbox2d.dynamics.Body
import org.jbox2d.dynamics.BodyDef
import org.jbox2d.dynamics.FixtureDef
import org.jbox2d.dynamics.World

/** 每段文字独立持有局部坐标夹具，平移不重新读像素或创建夹具。仅在渲染线程使用。 */
internal class RainTextColliders(private val world: World, private val proportion: Float) {
    private class Entry(
        val bitmap: Bitmap,
        val generationId: Int,
        val body: Body,
        val mesh: RainTextMesh,
        var left: Float,
        var top: Float,
    )

    private val entries = LinkedHashMap<String, Entry>()
    private var applied: List<RainTextCollision>? = null
    private val position = Vec2()

    var surfaceSampleCount: Int = 0
        private set

    /** 使用同一份局部轮廓，文字平移时采样点和碰撞体一起移动。 */
    fun sampleSurface(index: Int, point: Vec2, normal: Vec2) {
        require(index in 0 until surfaceSampleCount)
        var remaining = index
        for (entry in entries.values) {
            if (remaining < entry.mesh.surfaces.size) {
                val sample = entry.mesh.surfaces[remaining]
                point.set((sample.x + entry.left) / proportion, (sample.y + entry.top) / proportion)
                normal.set(sample.nx, sample.ny)
                return
            }
            remaining -= entry.mesh.surfaces.size
        }
    }

    fun update(collisions: List<RainTextCollision>) {
        if (collisions === applied) return

        val iterator = entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (collisions.none { it.id == entry.key }) {
                world.destroyBody(entry.value.body)
                iterator.remove()
            }
        }

        for (collision in collisions) {
            val bitmap = collision.bitmap
            val old = entries[collision.id]
            if (old == null || old.bitmap !== bitmap || old.generationId != bitmap.generationId) {
                old?.let { world.destroyBody(it.body) }
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                val mesh = RainTextMesh.fromPixels(bitmap.width, bitmap.height, pixels)
                val body = createBody(mesh, collision.left, collision.top)
                entries[collision.id] = Entry(
                    bitmap, bitmap.generationId, body, mesh, collision.left, collision.top
                )
            } else if (old.left != collision.left || old.top != collision.top) {
                position.set(collision.left / proportion, collision.top / proportion)
                old.body.setTransform(position, 0f)
                old.left = collision.left
                old.top = collision.top
            }
        }
        surfaceSampleCount = entries.values.sumOf { it.mesh.surfaces.size }
        applied = collisions
    }

    private fun createBody(mesh: RainTextMesh, left: Float, top: Float): Body {
        val body = world.createBody(BodyDef().apply {
            position.set(left / proportion, top / proportion)
        })
        for (polygon in mesh.polygons) {
            val vertices = Array(polygon.size / 2) { i ->
                Vec2(polygon[i * 2] / proportion, polygon[i * 2 + 1] / proportion)
            }
            val shape = PolygonShape().apply { set(vertices, vertices.size) }
            body.createFixture(FixtureDef().apply {
                this.shape = shape
                friction = 0.8f
                restitution = 0.15f
                filter.maskBits = 0b01
                filter.groupIndex = 0b01
            })
        }
        // 空白位图同样缓存，避免每一帧重新尝试构建。
        return body
    }

}
