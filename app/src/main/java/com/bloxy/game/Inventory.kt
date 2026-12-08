package com.bloxy.game

/**
 * Items share an ID space with blocks. Block IDs are 0..Block.COUNT-1; item IDs
 * start at 100 so the two never collide.
 */
object Item {
    // Crops and farming
    const val WHEAT = 100
    const val WHEAT_SEEDS = 101
    const val WOODEN_HOE = 102

    // Food
    const val RAW_BEEF = 103
    const val COOKED_BEEF = 107
    const val RAW_PORK = 108
    const val COOKED_PORK = 109
    const val RAW_CHICKEN = 110
    const val COOKED_CHICKEN = 111

    // Materials
    const val STICK = 104
    const val COAL = 105
    const val IRON_INGOT = 106
    const val WOOL = 112
    const val FEATHER = 113
    const val LEATHER = 114

    // Tools
    const val WOODEN_PICKAXE = 115
    const val STONE_PICKAXE = 116
    const val IRON_PICKAXE = 117
    const val WOODEN_AXE = 118
    const val STONE_AXE = 119
    const val WOODEN_SHOVEL = 120
    const val STONE_SHOVEL = 121

    /** Every non-block item, in the order the creative palette shows them. */
    val ALL: List<Int> = listOf(
        WHEAT, WHEAT_SEEDS, WOODEN_HOE,
        STICK, COAL, IRON_INGOT,
        RAW_BEEF, RAW_PORK, RAW_CHICKEN, COOKED_BEEF, COOKED_PORK, COOKED_CHICKEN,
        WOOL, FEATHER, LEATHER,
        WOODEN_PICKAXE, STONE_PICKAXE, IRON_PICKAXE,
        WOODEN_AXE, STONE_AXE, WOODEN_SHOVEL, STONE_SHOVEL,
    )

    fun name(id: Int): String = when (id) {
        WHEAT -> "Wheat"
        WHEAT_SEEDS -> "Wheat Seeds"
        WOODEN_HOE -> "Wooden Hoe"
        RAW_BEEF -> "Raw Beef"
        COOKED_BEEF -> "Cooked Beef"
        RAW_PORK -> "Raw Porkchop"
        COOKED_PORK -> "Cooked Porkchop"
        RAW_CHICKEN -> "Raw Chicken"
        COOKED_CHICKEN -> "Cooked Chicken"
        STICK -> "Stick"
        COAL -> "Coal"
        IRON_INGOT -> "Iron Ingot"
        WOOL -> "Wool"
        FEATHER -> "Feather"
        LEATHER -> "Leather"
        WOODEN_PICKAXE -> "Wooden Pickaxe"
        STONE_PICKAXE -> "Stone Pickaxe"
        IRON_PICKAXE -> "Iron Pickaxe"
        WOODEN_AXE -> "Wooden Axe"
        STONE_AXE -> "Stone Axe"
        WOODEN_SHOVEL -> "Wooden Shovel"
        STONE_SHOVEL -> "Stone Shovel"
        else -> Block.name(id.toByte())
    }

    /** Display color for items drawn as flat swatches. */
    fun color(id: Int): Int = when (id) {
        WHEAT -> 0xFFE8C34A.toInt()
        WHEAT_SEEDS -> 0xFF7FA84A.toInt()
        WOODEN_HOE, WOODEN_PICKAXE, WOODEN_AXE, WOODEN_SHOVEL -> 0xFFB48A4E.toInt()
        STONE_PICKAXE, STONE_AXE, STONE_SHOVEL -> 0xFF8A8A8A.toInt()
        IRON_PICKAXE, IRON_INGOT -> 0xFFD9D9D9.toInt()
        RAW_BEEF -> 0xFFC0504D.toInt()
        COOKED_BEEF -> 0xFF8A4A2A.toInt()
        RAW_PORK -> 0xFFF0A0A8.toInt()
        COOKED_PORK -> 0xFFB06A5A.toInt()
        RAW_CHICKEN -> 0xFFF4E4D0.toInt()
        COOKED_CHICKEN -> 0xFFC8903A.toInt()
        STICK -> 0xFF8B6A3E.toInt()
        COAL -> 0xFF202020.toInt()
        WOOL -> 0xFFF4F4F4.toInt()
        FEATHER -> 0xFFFFFFFF.toInt()
        LEATHER -> 0xFF9A6A3A.toInt()
        else -> 0xFFFF00FF.toInt()
    }

    /** Tool category, or NONE for non-tools. */
    fun toolType(id: Int?): ToolType = when (id) {
        WOODEN_PICKAXE, STONE_PICKAXE, IRON_PICKAXE -> ToolType.PICKAXE
        WOODEN_AXE, STONE_AXE -> ToolType.AXE
        WOODEN_SHOVEL, STONE_SHOVEL -> ToolType.SHOVEL
        else -> ToolType.NONE
    }

    /** Tool tier: 1 wooden, 2 stone, 3 iron. 0 for non-tools. */
    fun toolTier(id: Int?): Int = when (id) {
        WOODEN_PICKAXE, WOODEN_AXE, WOODEN_SHOVEL -> 1
        STONE_PICKAXE, STONE_AXE, STONE_SHOVEL -> 2
        IRON_PICKAXE -> 3
        else -> 0
    }

    /** Hunger restored by eating this item. 0 if it isn't food. */
    fun foodValue(id: Int): Int = when (id) {
        RAW_BEEF, RAW_PORK -> 3
        RAW_CHICKEN -> 2
        COOKED_BEEF, COOKED_PORK -> 8
        COOKED_CHICKEN -> 6
        else -> 0
    }

    /** Items that can be placed into the world as a block (null for tools, food, and materials). */
    fun placesAs(id: Int): Byte? {
        if (id <= 0 || id >= Block.COUNT) return null
        return when (id.toByte()) {
            Block.AIR, Block.BEDROCK, Block.WATER, Block.WHEAT_STAGE0, Block.WHEAT_STAGE1,
            Block.WHEAT_STAGE2, Block.WHEAT_RIPE, Block.FARMLAND, Block.TALL_GRASS -> null
            else -> id.toByte()
        }
    }
}

/**
 * Stack-based inventory: a hotbar of [SLOTS] slots, each holding one item
 * type with a count. Stacks cap at [MAX_STACK].
 */
class Inventory {

    companion object {
        const val SLOTS = 9
        const val MAX_STACK = 64
    }

    data class Stack(var itemId: Int, var count: Int)

    val slots: Array<Stack?> = arrayOfNulls(SLOTS)
    var selected: Int = 0

    /** Adds items; returns how many did not fit. */
    fun add(itemId: Int, amount: Int = 1): Int {
        var left = amount
        // Fill existing stacks first
        for (i in 0 until SLOTS) {
            val s = slots[i] ?: continue
            if (s.itemId == itemId && s.count < MAX_STACK) {
                val space = MAX_STACK - s.count
                val put = minOf(space, left)
                s.count += put
                left -= put
                if (left == 0) return 0
            }
        }
        // Then empty slots
        for (i in 0 until SLOTS) {
            if (slots[i] == null) {
                val put = minOf(MAX_STACK, left)
                slots[i] = Stack(itemId, put)
                left -= put
                if (left == 0) return 0
            }
        }
        return left
    }

    fun count(itemId: Int): Int = slots.sumOf { if (it?.itemId == itemId) it.count else 0 }

    fun has(itemId: Int, amount: Int): Boolean = count(itemId) >= amount

    /** Removes items across stacks. Returns true if the full amount was removed. */
    fun remove(itemId: Int, amount: Int): Boolean {
        if (!has(itemId, amount)) return false
        var left = amount
        for (i in 0 until SLOTS) {
            val s = slots[i] ?: continue
            if (s.itemId != itemId) continue
            val take = minOf(s.count, left)
            s.count -= take
            left -= take
            if (s.count == 0) slots[i] = null
            if (left == 0) break
        }
        return true
    }

    fun clear() {
        slots.fill(null)
        selected = 0
    }

    fun selectedStack(): Stack? = slots[selected]

    /** Uses one of the selected item. Returns the item id if one was used. */
    fun consumeSelected(): Int? {
        val s = slots[selected] ?: return null
        val id = s.itemId
        s.count -= 1
        if (s.count <= 0) slots[selected] = null
        return id
    }
}
