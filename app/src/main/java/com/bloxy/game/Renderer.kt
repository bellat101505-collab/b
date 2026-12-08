package com.bloxy.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.ceil
import kotlin.math.floor

/** Draws the world, entities, HUD, touch controls, and crafting panel. */
class Renderer {

    private val blockPaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }
    private val fill = Paint().apply { isAntiAlias = true }
    private val text = Paint().apply {
        isAntiAlias = true
        color = Color.WHITE
        textSize = 36f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val small = Paint(text).apply { textSize = 26f }
    private val stroke = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    fun draw(canvas: Canvas, g: GameView) {
        val w = g.width.toFloat()
        val h = g.height.toFloat()
        canvas.drawColor(Color.parseColor("#7EC8F0"))
        drawSun(canvas, w, h)
        if (g.inGame) {
            drawWorld(canvas, g, w, h)
            drawAnimals(canvas, g, w, h)
            drawPlayer(canvas, g, w, h)
            drawHud(canvas, g, w, h)
            drawControls(canvas, g)
            if (g.craftOpen) drawCraftPanel(canvas, g)
            if (g.paletteOpen) drawPalette(canvas, g)
        }
        g.message?.let { drawMessage(canvas, it, w, h) }
        if (g.showMenu) drawMenu(canvas, g)
    }

    // ----- Coordinate helpers ------------------------------------------------

    private fun sx(g: GameView, wx: Float, w: Float): Float = w / 2f + (wx - g.camX) * g.tile
    private fun sy(g: GameView, wy: Float, h: Float): Float = h / 2f - (wy - g.camY) * g.tile

    // ----- World -------------------------------------------------------------

    private fun drawSun(canvas: Canvas, w: Float, h: Float) {
        fill.color = Color.parseColor("#FFF3B0")
        canvas.drawCircle(w * 0.85f, h * 0.18f, minOf(w, h) * 0.07f, fill)
    }

    private fun drawWorld(canvas: Canvas, g: GameView, w: Float, h: Float) {
        val halfW = w / 2f / g.tile
        val halfH = h / 2f / g.tile
        val left = floor(g.camX - halfW).toInt() - 1
        val right = ceil(g.camX + halfW).toInt() + 1
        val bottom = floor(g.camY - halfH).toInt() - 1
        val top = ceil(g.camY + halfH).toInt() + 1

        val torches = ArrayList<Pair<Float, Float>>()

        for (x in left..right) {
            for (y in maxOf(0, bottom)..minOf(World.WORLD_HEIGHT - 1, top)) {
                val id = g.world.get(x, y)
                if (id == Block.AIR) continue
                if (id == Block.TORCH) torches.add(x + 0.5f to y + 0.5f)

                val l = sx(g, x.toFloat(), w)
                val r = sx(g, x + 1f, w)
                val t = sy(g, y + 1f, h)
                val b = sy(g, y.toFloat(), h)
                val dst = RectF(l, t, r, b)

                blockPaint.alpha = if (id == Block.WATER) 190 else 255
                canvas.drawBitmap(Textures.get(id), null, dst, blockPaint)
            }
        }

        // Soft glow around torches.
        for ((tx, ty) in torches) {
            fill.color = Color.argb(45, 255, 200, 90)
            canvas.drawCircle(sx(g, tx, w), sy(g, ty, h), g.tile * 3f, fill)
        }
    }

    private fun drawAnimals(canvas: Canvas, g: GameView, w: Float, h: Float) {
        for (a in g.animals) {
            val spec = a.spec
            val l = sx(g, a.x - a.width / 2f, w)
            val r = sx(g, a.x + a.width / 2f, w)
            val bodyT = sy(g, a.y + a.height, h)
            val bodyB = sy(g, a.y + a.height * 0.35f, h)
            val tile = g.tile
            fill.color = if (a.hurtFlash > 0f) Color.RED else spec.body
            canvas.drawRect(l, bodyT, r, bodyB, fill)
            fill.color = spec.patch
            canvas.drawRect(l + tile * 0.1f, bodyT + tile * 0.05f, l + tile * 0.4f, bodyT + tile * 0.3f, fill)
            // Head sits on the side the animal is facing.
            val dir = if (a.facingRight) 1f else -1f
            val headX = sx(g, a.x + dir * a.width * 0.55f, w)
            fill.color = spec.body
            canvas.drawRect(headX - tile * 0.2f, bodyT - tile * 0.12f, headX + tile * 0.2f, bodyT + tile * 0.28f, fill)
            // Legs
            fill.color = Color.parseColor("#3B2A1A")
            canvas.drawRect(l + tile * 0.05f, bodyB, l + tile * 0.2f, sy(g, a.y, h), fill)
            canvas.drawRect(r - tile * 0.2f, bodyB, r - tile * 0.05f, sy(g, a.y, h), fill)
        }
    }

    private fun drawPlayer(canvas: Canvas, g: GameView, w: Float, h: Float) {
        val p = g.player
        val l = sx(g, p.x - Player.WIDTH / 2f, w)
        val r = sx(g, p.x + Player.WIDTH / 2f, w)
        val feet = sy(g, p.y, h)
        val t = sy(g, p.y + Player.HEIGHT, h)
        val tile = g.tile
        val legTop = feet - tile * 0.8f
        val torsoTop = legTop - tile * 0.6f

        fill.color = Color.parseColor("#3A3F8C")
        canvas.drawRect(l + tile * 0.1f, legTop, l + tile * 0.4f, feet, fill)
        canvas.drawRect(r - tile * 0.4f, legTop, r - tile * 0.1f, feet, fill)
        fill.color = Color.parseColor("#2FA3C9")
        canvas.drawRect(l, torsoTop, r, legTop, fill)
        fill.color = Color.parseColor("#E0AC69")
        canvas.drawRect(l + tile * 0.05f, t + tile * 0.1f, r - tile * 0.05f, torsoTop - tile * 0.02f, fill)
        fill.color = Color.parseColor("#3B2A1A")
        canvas.drawRect(l + tile * 0.05f, t + tile * 0.05f, r - tile * 0.05f, t + tile * 0.3f, fill)
    }

    // ----- HUD ---------------------------------------------------------------

    private fun drawHud(canvas: Canvas, g: GameView, w: Float, h: Float) {
        // Hotbar
        for (i in g.hotbarRects.indices) {
            val r = g.hotbarRects[i]
            fill.color = Color.argb(150, 16, 16, 16)
            canvas.drawRoundRect(r, 10f, 10f, fill)

            val stack = g.inventory.slots[i]
            if (stack != null) {
                val inner = RectF(r.left + 8f, r.top + 8f, r.right - 8f, r.bottom - 8f)
                if (stack.itemId < Block.COUNT) {
                    blockPaint.alpha = 255
                    canvas.drawBitmap(Textures.get(stack.itemId.toByte()), null, inner, blockPaint)
                } else {
                    fill.color = Item.color(stack.itemId)
                    canvas.drawRoundRect(inner, 8f, 8f, fill)
                }
                if (stack.count > 1) {
                    canvas.drawText(stack.count.toString(), r.right - 14f - small.measureText(stack.count.toString()), r.bottom - 10f, small)
                }
            }

            stroke.color = if (i == g.inventory.selected) Color.parseColor("#FFD54F") else Color.parseColor("#66FFFFFF")
            stroke.strokeWidth = if (i == g.inventory.selected) 6f else 2f
            canvas.drawRoundRect(r, 10f, 10f, stroke)
        }

        // Selected item name
        g.inventory.selectedStack()?.let {
            canvas.drawText(Item.name(it.itemId), 16f, g.hotbarRects[0].bottom + 40f, small)
        }

        // Health
        val status = if (g.mode == GameMode.CREATIVE) {
            "Creative mode"
        } else {
            "HP ${g.player.health}/${Player.MAX_HEALTH}   Food ${g.food}/${Stats.MAX_FOOD}"
        }
        canvas.drawText(status, 16f, g.hotbarRects[0].bottom + 80f, small)

        // Menu button
        drawButton(canvas, g.menuBtn, "Menu")
        if (g.mode == GameMode.CREATIVE) {
            drawButton(canvas, g.flyBtn, if (g.player.flying) "FLY ON" else "FLY")
        }

        // Craft button
        fill.color = Color.argb(200, 90, 60, 30)
        canvas.drawRoundRect(g.craftBtn, 16f, 16f, fill)
        val label = if (g.mode == GameMode.CREATIVE) "Items" else "Craft"
        canvas.drawText(label, g.craftBtn.centerX() - text.measureText(label) / 2f, g.craftBtn.centerY() + 12f, text)
    }

    private fun drawControls(canvas: Canvas, g: GameView) {
        drawButton(canvas, g.leftBtn, "<")
        drawButton(canvas, g.rightBtn, ">")
        drawButton(canvas, g.jumpBtn, "JUMP")
    }

    private fun drawButton(canvas: Canvas, r: RectF, label: String) {
        fill.color = Color.argb(110, 255, 255, 255)
        canvas.drawRoundRect(r, 24f, 24f, fill)
        stroke.color = Color.argb(160, 255, 255, 255)
        stroke.strokeWidth = 3f
        canvas.drawRoundRect(r, 24f, 24f, stroke)
        canvas.drawText(label, r.centerX() - text.measureText(label) / 2f, r.centerY() + 12f, text)
    }

    private fun drawMessage(canvas: Canvas, msg: String, w: Float, h: Float) {
        val tw = text.measureText(msg)
        fill.color = Color.argb(170, 16, 16, 16)
        val pad = 24f
        canvas.drawRoundRect(RectF(w / 2f - tw / 2f - pad, h * 0.42f - 48f, w / 2f + tw / 2f + pad, h * 0.42f + 16f), 16f, 16f, fill)
        canvas.drawText(msg, w / 2f - tw / 2f, h * 0.42f, text)
    }

    // ----- Crafting panel ----------------------------------------------------

    private fun drawCraftPanel(canvas: Canvas, g: GameView) {
        fill.color = Color.argb(160, 0, 0, 0)
        canvas.drawRect(0f, 0f, g.width.toFloat(), g.height.toFloat(), fill)

        fill.color = Color.parseColor("#E6D2A8")
        canvas.drawRoundRect(g.craftPanel, 24f, 24f, fill)

        val dark = Paint(small).apply { color = Color.parseColor("#3B2A1A") }
        val nameP = Paint(text).apply {
            textSize = 30f
            color = Color.parseColor("#3B2A1A")
        }
        val titlePaint = Paint(text).apply { color = Color.parseColor("#3B2A1A") }
        val title = "Crafting"
        canvas.drawText(title, g.craftPanel.centerX() - titlePaint.measureText(title) / 2f, g.craftPanel.top + 50f, titlePaint)

        Recipes.all.forEachIndexed { i, recipe ->
            val row = g.recipeRow(i)
            val can = g.nearStation(recipe.station) && Recipes.canCraft(recipe, g.inventory)
            fill.color = if (can) Color.parseColor("#C6E8A0") else Color.parseColor("#D8C8A0")
            canvas.drawRoundRect(row, 12f, 12f, fill)
            canvas.drawText("${Item.name(recipe.result)} x${recipe.resultCount}", row.left + 12f, row.top + 30f, nameP)
            val ing = recipe.ingredients.joinToString(", ") { (id, amt) -> "${Item.name(id)} x$amt" }
            canvas.drawText(ing, row.left + 12f, row.bottom - 12f, dark)
        }

        val hint = "Crafting table or furnace nearby unlocks more recipes"
        canvas.drawText(hint, g.craftPanel.left + 24f, g.craftPanel.bottom - 20f, dark)
    }

    // ----- Creative items palette -------------------------------------------

    private fun drawPalette(canvas: Canvas, g: GameView) {
        fill.color = Color.argb(160, 0, 0, 0)
        canvas.drawRect(0f, 0f, g.width.toFloat(), g.height.toFloat(), fill)

        fill.color = Color.parseColor("#E6D2A8")
        canvas.drawRoundRect(g.craftPanel, 24f, 24f, fill)

        val title = "Creative Items - tap to take"
        val titlePaint = Paint(text).apply { color = Color.parseColor("#3B2A1A") }
        canvas.drawText(title, g.craftPanel.centerX() - titlePaint.measureText(title) / 2f, g.craftPanel.top + 50f, titlePaint)

        Palette.entries.forEachIndexed { i, id ->
            val r = Palette.cellRect(g, i)
            fill.color = Color.parseColor("#D8C8A0")
            canvas.drawRoundRect(r, 10f, 10f, fill)
            val inner = RectF(r.left + 8f, r.top + 8f, r.right - 8f, r.bottom - 8f)
            if (id < Block.COUNT) {
                blockPaint.alpha = 255
                canvas.drawBitmap(Textures.get(id.toByte()), null, inner, blockPaint)
            } else {
                fill.color = Item.color(id)
                canvas.drawRoundRect(inner, 8f, 8f, fill)
            }
        }
    }

    // ----- Title and pause menu ---------------------------------------------

    private fun drawMenu(canvas: Canvas, g: GameView) {
        val w = g.width.toFloat()
        val h = g.height.toFloat()
        fill.color = if (g.inGame) Color.argb(180, 0, 0, 0) else Color.argb(90, 0, 0, 0)
        canvas.drawRect(0f, 0f, w, h, fill)

        val panel = Menu.panelRect(g)
        fill.color = Color.parseColor("#E6D2A8")
        canvas.drawRoundRect(panel, 24f, 24f, fill)

        val dark = Paint(small).apply { color = Color.parseColor("#3B2A1A") }
        val titlePaint = Paint(text).apply {
            textSize = 64f
            color = Color.parseColor("#3B2A1A")
        }
        val title = if (g.inGame) "Paused" else "Bloxy"
        canvas.drawText(title, panel.centerX() - titlePaint.measureText(title) / 2f, panel.top + 64f, titlePaint)

        for (el in g.menuElements) {
            if (el.action == null) {
                canvas.drawText(el.text, el.rect.left + 16f, el.rect.centerY() + 10f, dark)
                continue
            }
            fill.color = if (el.enabled) Color.parseColor("#8A5A30") else Color.parseColor("#B8A88A")
            canvas.drawRoundRect(el.rect, 14f, 14f, fill)
            canvas.drawText(el.text, el.rect.centerX() - text.measureText(el.text) / 2f, el.rect.centerY() + 12f, text)
        }
    }
}
