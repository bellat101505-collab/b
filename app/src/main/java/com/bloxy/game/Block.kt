package com.bloxy.game

/** Which tool type is needed to mine a block efficiently. */
enum class ToolType(val label: String) {
    NONE("tool"),
    PICKAXE("pickaxe"),
    SHOVEL("shovel"),
    AXE("axe"),
}

/**
 * Block identifiers. Stored as bytes in chunks; 0 is always air.
 */
object Block {
    const val AIR: Byte = 0
    const val GRASS: Byte = 1
    const val DIRT: Byte = 2
    const val STONE: Byte = 3
    const val COBBLESTONE: Byte = 4
    const val WOOD_LOG: Byte = 5
    const val OAK_PLANKS: Byte = 6
    const val LEAVES: Byte = 7
    const val SAND: Byte = 8
    const val GLASS: Byte = 9
    const val COAL_ORE: Byte = 10
    const val IRON_ORE: Byte = 11
    const val BRICK: Byte = 12
    const val WATER: Byte = 13
    const val TORCH: Byte = 14
    const val CRAFTING_TABLE: Byte = 15
    const val FURNACE: Byte = 16
    const val CHEST: Byte = 17
    const val FARMLAND: Byte = 18
    const val WHEAT_STAGE0: Byte = 19
    const val WHEAT_STAGE1: Byte = 20
    const val WHEAT_STAGE2: Byte = 21
    const val WHEAT_RIPE: Byte = 22
    const val TALL_GRASS: Byte = 23
    const val BEDROCK: Byte = 24
    const val SNOW: Byte = 25
    const val GRAVEL: Byte = 26

    const val COUNT = 27

    private val names = arrayOf(
        "Air", "Grass Block", "Dirt", "Stone", "Cobblestone", "Oak Log", "Oak Planks",
        "Leaves", "Sand", "Glass", "Coal Ore", "Iron Ore", "Brick", "Water", "Torch",
        "Crafting Table", "Furnace", "Chest", "Farmland", "Wheat Seeds (stage 1)",
        "Wheat (stage 2)", "Wheat (stage 3)", "Ripe Wheat", "Tall Grass", "Bedrock",
        "Snow", "Gravel"
    )

    /** Blocks the player can break and collect. Bedrock and air are not collectable. */
    fun isBreakable(id: Byte): Boolean = id != AIR && id != BEDROCK && id != WATER

    /** Blocks that let the player walk through them. */
    fun isPassable(id: Byte): Boolean =
        id == AIR || id == WATER || id == TORCH || id == TALL_GRASS ||
            id == WHEAT_STAGE0 || id == WHEAT_STAGE1 || id == WHEAT_STAGE2 || id == WHEAT_RIPE

    /** Blocks that are see-through, used for face culling and sky lighting. */
    fun isTransparent(id: Byte): Boolean =
        id == AIR || id == GLASS || id == LEAVES || id == WATER || id == TORCH ||
            id == TALL_GRASS || id == WHEAT_STAGE0 || id == WHEAT_STAGE1 || id == WHEAT_STAGE2 || id == WHEAT_RIPE

    /** Whether the block is a crop that grows over time. */
    fun isCrop(id: Byte): Boolean = id in WHEAT_STAGE0..WHEAT_RIPE

    /** Block that a crop becomes after one growth tick. */
    fun nextCropStage(id: Byte): Byte = when (id) {
        WHEAT_STAGE0 -> WHEAT_STAGE1
        WHEAT_STAGE1 -> WHEAT_STAGE2
        WHEAT_STAGE2 -> WHEAT_RIPE
        else -> id
    }

    /** Tool type that mines this block quickly. Hand-breaking still works for tier 0 blocks. */
    fun toolFor(id: Byte): ToolType = when (id) {
        STONE, COBBLESTONE, COAL_ORE, IRON_ORE, BRICK, FURNACE -> ToolType.PICKAXE
        DIRT, GRASS, SAND, GRAVEL, SNOW -> ToolType.SHOVEL
        WOOD_LOG, OAK_PLANKS, CHEST, CRAFTING_TABLE -> ToolType.AXE
        else -> ToolType.NONE
    }

    /**
     * Minimum tool tier needed (survival only). 0 means anyone can break it by hand.
     * Tier 1 = wooden tools, tier 2 = stone tools.
     */
    fun minTier(id: Byte): Int = when (id) {
        IRON_ORE -> 2
        COAL_ORE, STONE, COBBLESTONE, BRICK, FURNACE -> 1
        else -> 0
    }

    fun requirementText(id: Byte): String {
        val tier = if (minTier(id) >= 2) "stone" else "wooden"
        return "Needs a $tier ${toolFor(id).label}"
    }

    /**
     * Item or block id given to the player when this block is broken.
     * 0 means nothing is dropped.
     */
    fun drop(id: Byte): Int = when (id) {
        GRASS -> DIRT.toInt()
        STONE -> COBBLESTONE.toInt()
        COAL_ORE -> Item.COAL
        LEAVES, TALL_GRASS -> 0
        WHEAT_RIPE, WHEAT_STAGE0, WHEAT_STAGE1, WHEAT_STAGE2 -> 0
        AIR, BEDROCK, WATER -> 0
        else -> id.toInt()
    }

    fun name(id: Byte): String = names.getOrElse(id.toInt()) { "Unknown" }
}
