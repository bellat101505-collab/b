package com.bloxy.game

import android.graphics.RectF
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What a menu button does when tapped. */
sealed class MenuAction {
    object Resume : MenuAction()
    data class NewWorld(val mode: GameMode) : MenuAction()
    data class Save(val slot: Int) : MenuAction()
    data class Load(val slot: Int) : MenuAction()
}

/**
 * One drawable piece of the menu. Rows with a null [action] are plain labels;
 * the rest are buttons.
 */
data class MenuElement(
    val rect: RectF,
    val text: String,
    val action: MenuAction?,
    val enabled: Boolean,
)

/** Lays out the title and pause menu from the current save files. */
object Menu {

    private val dateFmt = SimpleDateFormat("d MMM HH:mm", Locale.getDefault())

    fun panelRect(g: GameView): RectF {
        val w = g.width.toFloat()
        val h = g.height.toFloat()
        val pw = minOf(w * 0.8f, 760f)
        return RectF((w - pw) / 2f, 60f, (w + pw) / 2f, h - 60f)
    }

    fun build(g: GameView): List<MenuElement> {
        val panel = panelRect(g)
        val out = ArrayList<MenuElement>()
        val rowH = 84f
        val gap = 12f
        var y = panel.top + 100f
        val left = panel.left + 24f
        val right = panel.right - 24f

        fun fullRow(): RectF {
            val r = RectF(left, y, right, y + rowH)
            y += rowH + gap
            return r
        }

        if (g.inGame) {
            out += MenuElement(fullRow(), "Resume", MenuAction.Resume, enabled = true)
        }
        out += MenuElement(fullRow(), "New Survival World", MenuAction.NewWorld(GameMode.SURVIVAL), enabled = true)
        out += MenuElement(fullRow(), "New Creative World", MenuAction.NewWorld(GameMode.CREATIVE), enabled = true)

        for (slot in 0 until SaveManager.MANUAL_SLOTS) {
            val row = fullRow()
            val info = g.saveInfo(slot)
            out += MenuElement(row, "Slot ${slot + 1}: ${describe(info)}", null, enabled = false)
            // Rightmost button first: Save, then Load to its left.
            out += buttonIn(row, 0, "Save", MenuAction.Save(slot), enabled = g.inGame)
            out += buttonIn(row, 1, "Load", MenuAction.Load(slot), enabled = info != null)
        }

        val autoRow = fullRow()
        val auto = g.saveInfo(SaveManager.AUTO_SLOT)
        out += MenuElement(autoRow, "Autosave: ${describe(auto)}", null, enabled = false)
        out += buttonIn(autoRow, 0, "Load", MenuAction.Load(SaveManager.AUTO_SLOT), enabled = auto != null)

        return out
    }

    /** Button sitting at [fromRight] positions from the row's right edge. */
    private fun buttonIn(row: RectF, fromRight: Int, label: String, action: MenuAction, enabled: Boolean): MenuElement {
        val width = 130f
        val spacing = 10f
        val right = row.right - 12f - fromRight * (width + spacing)
        val rect = RectF(right - width, row.top + 14f, right, row.bottom - 14f)
        return MenuElement(rect, label, action, enabled)
    }

    private fun describe(info: SaveInfo?): String =
        if (info == null) "Empty" else "${dateFmt.format(Date(info.savedAt))} - ${info.mode.label}"
}
