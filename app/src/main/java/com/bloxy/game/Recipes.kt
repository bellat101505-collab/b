package com.bloxy.game

/**
 * A crafting recipe. [station] is the block that must be nearby (or [Recipes.HAND]
 * for the 2x2 inventory crafting that works anywhere).
 */
data class Recipe(
    val result: Int,
    val resultCount: Int,
    val ingredients: List<Pair<Int, Int>>, // (itemId or block id, amount)
    val station: Int,
)

object Recipes {

    /** Station value meaning no station needed. */
    const val HAND = 0

    private val table = Block.CRAFTING_TABLE.toInt()
    private val furnace = Block.FURNACE.toInt()
    private val planks = Block.OAK_PLANKS.toInt()
    private val cobble = Block.COBBLESTONE.toInt()

    val all: List<Recipe> = listOf(
        // Inventory crafting (anywhere)
        Recipe(planks, 4, listOf(Block.WOOD_LOG.toInt() to 1), HAND),
        Recipe(Item.STICK, 4, listOf(planks to 2), HAND),
        Recipe(Block.CRAFTING_TABLE.toInt(), 1, listOf(planks to 4), HAND),
        Recipe(Block.TORCH.toInt(), 4, listOf(Item.COAL to 1, planks to 1), HAND),

        // Crafting table
        Recipe(Block.CHEST.toInt(), 1, listOf(planks to 8), table),
        Recipe(furnace, 1, listOf(cobble to 8), table),
        Recipe(Item.WOODEN_HOE, 1, listOf(planks to 3, Item.STICK to 2), table),
        Recipe(Item.WOODEN_PICKAXE, 1, listOf(planks to 3, Item.STICK to 2), table),
        Recipe(Item.WOODEN_AXE, 1, listOf(planks to 3, Item.STICK to 2), table),
        Recipe(Item.WOODEN_SHOVEL, 1, listOf(planks to 1, Item.STICK to 2), table),
        Recipe(Item.STONE_PICKAXE, 1, listOf(cobble to 3, Item.STICK to 2), table),
        Recipe(Item.STONE_AXE, 1, listOf(cobble to 3, Item.STICK to 2), table),
        Recipe(Item.STONE_SHOVEL, 1, listOf(cobble to 1, Item.STICK to 2), table),
        Recipe(Item.IRON_PICKAXE, 1, listOf(Item.IRON_INGOT to 3, Item.STICK to 2), table),

        // Furnace
        Recipe(Block.GLASS.toInt(), 1, listOf(Block.SAND.toInt() to 2), furnace),
        Recipe(Block.BRICK.toInt(), 1, listOf(cobble to 4), furnace),
        Recipe(Item.IRON_INGOT, 1, listOf(Block.IRON_ORE.toInt() to 1), furnace),
        Recipe(Item.COOKED_BEEF, 1, listOf(Item.RAW_BEEF to 1), furnace),
        Recipe(Item.COOKED_PORK, 1, listOf(Item.RAW_PORK to 1), furnace),
        Recipe(Item.COOKED_CHICKEN, 1, listOf(Item.RAW_CHICKEN to 1), furnace),
    )

    fun canCraft(recipe: Recipe, inv: Inventory): Boolean =
        recipe.ingredients.all { (id, amt) -> inv.has(id, amt) }

    /** Crafts if possible. Returns true on success. Station checks are the caller's job. */
    fun craft(recipe: Recipe, inv: Inventory): Boolean {
        if (!canCraft(recipe, inv)) return false
        // Check there is room for the result before removing ingredients.
        val probe = Inventory()
        probe.slots.indices.forEach { probe.slots[it] = inv.slots[it]?.let { s -> Inventory.Stack(s.itemId, s.count) } }
        val leftover = probe.add(recipe.result, recipe.resultCount)
        if (leftover > 0) return false
        recipe.ingredients.forEach { (id, amt) -> inv.remove(id, amt) }
        inv.add(recipe.result, recipe.resultCount)
        return true
    }
}
