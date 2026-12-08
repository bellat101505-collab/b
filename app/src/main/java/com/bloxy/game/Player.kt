package com.bloxy.game

import kotlin.math.floor

/**
 * Player with simple AABB physics. [x] is the center of the feet, [y] is the
 * bottom of the body. Units are tiles.
 */
class Player(var x: Float, var y: Float) {

    companion object {
        const val WIDTH = 0.8f
        const val HEIGHT = 1.8f
        const val MOVE_SPEED = 5.5f
        const val JUMP_SPEED = 10.5f
        const val GRAVITY = 30f
        const val MAX_FALL = 22f
        const val FLY_RISE = 9f
        const val FLY_DRIFT = -3f
        const val REACH = 5f
        const val MAX_HEALTH = 20
    }

    var vx = 0f
    var vy = 0f
    var onGround = false
    var health = MAX_HEALTH
    var facingRight = true

    /** Creative flight. Gravity is off while flying. */
    var flying = false

    /** Set each frame by the game: true while the jump button is held (used for flight). */
    var flyUp = false

    /** Blocks fallen before the last landing. GameView reads it, applies damage, then clears it. */
    var landedFall = 0f

    /** -1 left, 0 none, +1 right. Set from input each frame. */
    var moveDir = 0
    var jumpRequested = false

    private var peakY = y

    fun damage(amount: Int) {
        health = (health - amount).coerceAtLeast(0)
    }

    fun heal(amount: Int) {
        health = (health + amount).coerceAtMost(MAX_HEALTH)
    }

    fun update(dt: Float, world: World) {
        vx = moveDir * MOVE_SPEED
        if (moveDir != 0) facingRight = moveDir > 0

        if (flying) {
            onGround = false
            vy = if (flyUp) FLY_RISE else FLY_DRIFT
        } else {
            if (jumpRequested && onGround) {
                vy = JUMP_SPEED
                onGround = false
            }
            vy = (vy - GRAVITY * dt).coerceAtLeast(-MAX_FALL)
        }
        jumpRequested = false

        // Move on each axis separately so sliding along walls works.
        moveAxis(world, vx * dt, 0f)
        val wasFalling = vy < 0f
        val hitY = moveAxis(world, 0f, vy * dt)
        if (hitY) {
            if (wasFalling && !flying) {
                landedFall = (peakY - y).coerceAtLeast(0f)
                onGround = true
            }
            vy = 0f
        } else {
            onGround = false
        }

        // Track the highest point since last standing, for fall damage.
        if (onGround || flying) {
            peakY = y
        } else if (y > peakY) {
            peakY = y
        }
    }

    /** Returns true if movement on this axis was blocked. */
    private fun moveAxis(world: World, dx: Float, dy: Float): Boolean {
        val nx = x + dx
        val ny = y + dy
        if (!collides(world, nx, ny)) {
            x = nx
            y = ny
            return false
        }
        // Step back to the nearest free position along this axis.
        if (dx != 0f) {
            val step = if (dx > 0) 0.01f else -0.01f
            var px = x
            while (!collides(world, px + step, y) && (px + step - x) * step < absF(dx)) px += step
            x = px
        }
        if (dy != 0f) {
            val step = if (dy > 0) 0.01f else -0.01f
            var py = y
            while (!collides(world, x, py + step) && (py + step - y) * step < absF(dy)) py += step
            y = py
        }
        return true
    }

    private fun absF(v: Float): Float = if (v < 0) -v else v

    private fun collides(world: World, cx: Float, cy: Float): Boolean {
        val left = floor(cx - WIDTH / 2f + 0.001f).toInt()
        val right = floor(cx + WIDTH / 2f - 0.001f).toInt()
        val bottom = floor(cy + 0.001f).toInt()
        val top = floor(cy + HEIGHT - 0.001f).toInt()
        for (bx in left..right) {
            for (by in bottom..top) {
                if (!Block.isPassable(world.get(bx, by))) return true
            }
        }
        return false
    }

    fun inReach(tx: Int, ty: Int): Boolean {
        val dx = tx + 0.5f - x
        val dy = ty + 0.5f - (y + HEIGHT / 2f)
        return dx * dx + dy * dy <= REACH * REACH
    }
}
