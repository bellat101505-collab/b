package com.bloxy.game

/**
 * Survival: health and food can drop, falls hurt, and dying respawns you at spawn.
 * Creative: never takes damage, placing is free, you can fly, and every block and
 * item is available from the Items panel.
 */
enum class GameMode(val id: Int, val label: String) {
    SURVIVAL(0, "Survival"),
    CREATIVE(1, "Creative");

    companion object {
        fun fromId(id: Int): GameMode = entries.firstOrNull { it.id == id } ?: SURVIVAL
    }
}

/** Survival tuning values. */
object Stats {
    const val MAX_FOOD = 20
    const val FOOD_DRAIN_SECONDS = 40f
    const val REGEN_SECONDS = 4f
    const val BEEF_FOOD = 6
    const val FALL_SAFE_BLOCKS = 3f
}
