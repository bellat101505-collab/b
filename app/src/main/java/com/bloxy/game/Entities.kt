package com.bloxy.game

import kotlin.random.Random

/** Base class for mobs. Coordinates are in block units; y is the bottom of the body. */
abstract class Mob(var x: Float, var y: Float, val width: Float, val height: Float) {
    var vx = 0f
    var vy = 0f
    var health = 10
    var facingRight = true
    var wanderTimer = 0f
    var dead = false
    var hurtFlash = 0f

    fun takeDamage(amount: Int) {
        health -= amount
        hurtFlash = 0.25f
        if (health <= 0) dead = true
    }
}

/** Static description of a passive animal. Add a new species by adding one of these. */
data class AnimalSpec(
    val id: Int,
    val label: String,
    val body: Int,
    val patch: Int,
    val maxHealth: Int,
    val width: Float,
    val height: Float,
    val speed: Float,
    /** Item id, minimum count, maximum count. */
    val drops: List<Triple<Int, Int, Int>>,
)

object Animals {
    val COW = AnimalSpec(
        id = 0, label = "Cow", body = 0xFFF4F1EA.toInt(), patch = 0xFF6B4A2B.toInt(),
        maxHealth = 10, width = 0.9f, height = 0.9f, speed = 0.8f,
        drops = listOf(Triple(Item.RAW_BEEF, 1, 2), Triple(Item.LEATHER, 0, 1)),
    )
    val PIG = AnimalSpec(
        id = 1, label = "Pig", body = 0xFFF2A6B0.toInt(), patch = 0xFFE08A98.toInt(),
        maxHealth = 8, width = 0.9f, height = 0.7f, speed = 1.0f,
        drops = listOf(Triple(Item.RAW_PORK, 1, 3)),
    )
    val SHEEP = AnimalSpec(
        id = 2, label = "Sheep", body = 0xFFF0F0F0.toInt(), patch = 0xFF9A9A9A.toInt(),
        maxHealth = 8, width = 0.9f, height = 0.8f, speed = 0.7f,
        drops = listOf(Triple(Item.WOOL, 1, 2)),
    )
    val CHICKEN = AnimalSpec(
        id = 3, label = "Chicken", body = 0xFFFFFFFF.toInt(), patch = 0xFFE8B02A.toInt(),
        maxHealth = 4, width = 0.5f, height = 0.6f, speed = 1.2f,
        drops = listOf(Triple(Item.RAW_CHICKEN, 1, 1), Triple(Item.FEATHER, 0, 2)),
    )

    val ALL: List<AnimalSpec> = listOf(COW, PIG, SHEEP, CHICKEN)

    fun byId(id: Int): AnimalSpec = ALL.getOrElse(id) { COW }
}

/** A passive animal that wanders and hops ledges. Never attacks. */
class Animal(x: Float, y: Float, val spec: AnimalSpec) : Mob(x, y, spec.width, spec.height) {

    init {
        health = spec.maxHealth
    }

    /** Rolls the species' drops into the inventory. */
    fun onKilled(inv: Inventory, rnd: Random) {
        for ((item, min, max) in spec.drops) {
            val n = if (max <= min) min else min + rnd.nextInt(max - min + 1)
            if (n > 0) inv.add(item, n)
        }
    }

    fun update(dt: Float, world: World, rnd: Random) {
        wanderTimer -= dt
        if (wanderTimer <= 0f) {
            wanderTimer = 1.5f + rnd.nextFloat() * 3f
            vx = when (rnd.nextInt(3)) {
                0 -> -spec.speed
                1 -> spec.speed
                else -> 0f
            }
            if (vx != 0f) facingRight = vx > 0f
        }

        val nextX = x + vx * dt
        val footY = y.toInt()
        val aheadX = (if (vx > 0f) nextX + width / 2f else nextX - width / 2f).toInt()
        val blockedAhead = !Block.isPassable(world.get(aheadX, footY))
        val canStep = Block.isPassable(world.get(aheadX, footY + 1)) &&
            Block.isPassable(world.get(aheadX, footY + 2))

        if (blockedAhead && canStep) {
            // Hop up onto a single-block ledge.
            x = nextX
            y = (footY + 1).toFloat()
        } else if (!blockedAhead) {
            x = nextX
        } else {
            vx = -vx
            facingRight = vx > 0f
        }

        // Gravity: fall until standing on something solid.
        val below = (y - 0.01f).toInt()
        if (Block.isPassable(world.get(x.toInt(), below))) {
            y -= 6f * dt
            if (y < below) y = below.toFloat()
        }

        if (hurtFlash > 0f) hurtFlash -= dt
    }
}
