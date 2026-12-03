package com.gravitypeople.core

/** Boîte rigide statique alignée sur les axes (unités monde). */
class Box(val x: Float, val y: Float, val w: Float, val h: Float)

/** Niveau 2D : rectangles solides + points d'apparition. Unités monde : 1 unité ≈ hauteur d'un personnage. */
class Level(val width: Float, val height: Float, val boxes: Array<Box>, val spawnX: FloatArray, val spawnY: Float) {
    fun isSolid(px: Float, py: Float): Boolean {
        for (i in boxes.indices) {
            val b = boxes[i]
            if (px >= b.x && px <= b.x + b.w && py >= b.y && py <= b.y + b.h) return true
        }
        return false
    }
}

object LevelFactory {
    const val WALL = 0.5f

    /** Bac à sable du prototype : une feuille avec sol, marches, obstacles et plateformes. */
    fun sandbox(width: Float, height: Float): Level {
        val f = height - WALL
        val list = ArrayList<Box>()
        list.add(Box(0f, f, width, WALL))
        list.add(Box(0f, 0f, width, WALL))
        list.add(Box(0f, 0f, WALL, height))
        list.add(Box(width - WALL, 0f, WALL, height))
        list.add(Box(0.5f, f - 0.45f, 1.7f, 0.45f))
        list.add(Box(0.5f, f - 0.9f, 0.9f, 0.45f))
        list.add(Box(3.7f, f - 1.4f, 0.4f, 1.4f))
        list.add(Box(6.3f, f - 0.55f, 0.7f, 0.55f))
        if (height > 11f) {
            list.add(Box(5.0f, f - 3.6f, width - 5.5f, 0.3f))
            list.add(Box(0.5f, f - 6.2f, 3.2f, 0.3f))
        }
        if (height > 15f) list.add(Box(width * 0.5f - 0.6f, f - 9f, 1.2f, 1.2f))
        return Level(width, height, list.toTypedArray(), floatArrayOf(2.9f, 5.0f, 5.7f, 7.6f, 8.6f), f - 0.44f)
    }
}
