package com.bloxy.game

import android.graphics.RectF

/** Creative-mode item picker: every placeable block, then every non-block item. */
object Palette {

    const val COLS = 7

    val entries: List<Int> = buildList {
        for (id in 1 until Block.COUNT) {
            if (Item.placesAs(id) != null) add(id)
        }
        addAll(Item.ALL)
    }

    /** Grid cell for entry [index], laid out inside the crafting panel. */
    fun cellRect(g: GameView, index: Int): RectF {
        val p = g.craftPanel
        val pad = 24f
        val cell = (p.width() - pad * 2f) / COLS
        val col = index % COLS
        val row = index / COLS
        val left = p.left + pad + col * cell
        val top = p.top + 80f + row * cell
        return RectF(left + 6f, top + 6f, left + cell - 6f, top + cell - 6f)
    }
}
