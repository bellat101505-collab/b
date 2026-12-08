package com.bloxy.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

/**
 * Main game surface. Owns world state, handles touch input, runs the update
 * step, autosaves, and hands drawing to [Renderer].
 *
 * Starts on a title screen. A world exists only after New World or a Load.
 * Survival: food, health, fall damage, tool tiers, respawn. Creative: no damage,
 * free placing, flight, and the Items palette.
 */
class GameView(context: Context) : View(context) {

    companion object {
        const val AUTOSAVE_INTERVAL = 90f
        const val MAX_ANIMALS = 12
    }

    private val saves = SaveManager(context)
    lateinit var world: World
    lateinit var player: Player
    val animals = mutableListOf<Animal>()
    val inventory = Inventory()
    private val renderer = Renderer()
    private val rnd = Random(System.nanoTime())

    var mode = GameMode.SURVIVAL
    var food = Stats.MAX_FOOD
    private var foodTimer = 0f
    private var regenTimer = 0f

    /** False while on the title screen with no world loaded. */
    var inGame = false
    var menuOpen = false
    var menuElements: List<MenuElement> = emptyList()

    /** Menu is visible on the title screen always, and in game when paused. */
    val showMenu: Boolean get() = menuOpen || !inGame

    /** Screen pixels per tile. Set from the view height in onSizeChanged. */
    var tile = 64f
    var camX = 0f
    var camY = 0f
    var craftOpen = false
    var paletteOpen = false
    var message: String? = null
    private var messageTimer = 0f

    // Layout rectangles (screen pixels), computed in onSizeChanged.
    val hotbarRects = Array(Inventory.SLOTS) { RectF() }
    val leftBtn = RectF()
    val rightBtn = RectF()
    val jumpBtn = RectF()
    val flyBtn = RectF()
    val craftBtn = RectF()
    val menuBtn = RectF()
    val craftPanel = RectF()

    private val held = HashMap<Int, Int>()          // pointerId -> direction (-1 / +1)
    private val jumpHeld = HashSet<Int>()           // pointers currently on the jump button
    private val tapCandidates = HashMap<Int, Pair<Float, Float>>() // pointerId -> start x,y

    private var lastNanos = 0L
    private var animalSpawnTimer = 0f
    private var autosaveTimer = AUTOSAVE_INTERVAL

    init {
        isFocusable = true
    }

    // ----- Worlds and saves --------------------------------------------------

    fun startNewWorld(newMode: GameMode, seed: Long = System.currentTimeMillis()) {
        world = World(seed)
        val (sx, sy) = world.spawnPoint()
        player = Player(sx + 0.5f, sy.toFloat())
        mode = newMode
        food = Stats.MAX_FOOD
        animals.clear()
        inventory.clear()
        giveStarterKit()
        snapToCamera()
        enterGame()
        showMessage(if (newMode == GameMode.CREATIVE) "New creative world" else "New survival world")
    }

    private fun giveStarterKit() {
        if (mode == GameMode.CREATIVE) {
            // Creative: a full hotbar of building blocks, all stacked and never used up.
            Palette.entries.take(Inventory.SLOTS).forEachIndexed { i, id ->
                inventory.slots[i] = Inventory.Stack(id, Inventory.MAX_STACK)
            }
            return
        }
        inventory.add(Item.WOODEN_PICKAXE, 1)
        inventory.add(Item.WOODEN_AXE, 1)
        inventory.add(Item.WOODEN_SHOVEL, 1)
        inventory.add(Item.WOODEN_HOE, 1)
        inventory.add(Item.WHEAT_SEEDS, 8)
        inventory.add(Block.OAK_PLANKS.toInt(), 16)
        inventory.add(Block.COBBLESTONE.toInt(), 16)
        inventory.add(Block.TORCH.toInt(), 4)
        inventory.add(Block.CRAFTING_TABLE.toInt(), 1)
    }

    private fun snapToCamera() {
        camX = player.x
        camY = player.y + Player.HEIGHT / 2f
    }

    private fun enterGame() {
        inGame = true
        menuOpen = false
        craftOpen = false
        paletteOpen = false
        autosaveTimer = AUTOSAVE_INTERVAL
        refreshMenu()
    }

    /** Builds a copy of everything needed to restore the current game. */
    private fun snapshot(): Snapshot = Snapshot(
        seed = world.seed,
        playerX = player.x,
        playerY = player.y,
        health = player.health,
        mode = mode,
        food = food,
        selected = inventory.selected,
        inventory = inventory.slots.map { s -> s?.let { Inventory.Stack(it.itemId, it.count) } },
        animals = animals.map { Triple(it.spec.id, it.x, it.y) },
        chunks = world.snapshotChunks(),
    )

    private fun applySnapshot(snap: Snapshot) {
        world = World(snap.seed).also { it.restoreChunks(snap.chunks) }
        player = Player(snap.playerX, snap.playerY).also { it.health = snap.health }
        mode = snap.mode
        food = snap.food
        inventory.clear()
        snap.inventory.forEachIndexed { i, s -> if (i < Inventory.SLOTS) inventory.slots[i] = s }
        inventory.selected = snap.selected
        animals.clear()
        snap.animals.forEach { (kind, x, y) -> animals.add(Animal(x, y, Animals.byId(kind))) }
        snapToCamera()
        enterGame()
    }

    fun saveSlot(slot: Int) {
        if (!inGame) return
        try {
            saves.save(slot, snapshot())
            showMessage("Saved to Slot ${slot + 1}")
        } catch (e: Exception) {
            showMessage("Save failed")
        }
        refreshMenu()
    }

    fun loadSlot(slot: Int) {
        val snap = try {
            saves.load(slot)
        } catch (e: Exception) {
            null
        }
        if (snap == null) {
            showMessage("Nothing saved in that slot")
            refreshMenu()
            return
        }
        applySnapshot(snap)
        showMessage("Loaded Slot ${slot + 1}")
    }

    /** Writes the autosave slot. Called on a timer and when the app goes to the background. */
    fun autosaveNow() {
        if (!inGame) return
        try {
            saves.save(SaveManager.AUTO_SLOT, snapshot())
        } catch (e: Exception) {
            // Autosave is best-effort; the next interval will retry.
        }
    }

    fun saveInfo(slot: Int): SaveInfo? = saves.info(slot)

    // ----- Menu --------------------------------------------------------------

    fun openMenu() {
        menuOpen = true
        craftOpen = false
        paletteOpen = false
        refreshMenu()
    }

    /** Rebuilds the menu from current save files. Called on open and after changes. */
    fun refreshMenu() {
        menuElements = Menu.build(this)
    }

    private fun performMenu(action: MenuAction) {
        when (action) {
            MenuAction.Resume -> menuOpen = false
            is MenuAction.NewWorld -> startNewWorld(action.mode)
            is MenuAction.Save -> saveSlot(action.slot)
            is MenuAction.Load -> loadSlot(action.slot)
        }
        if (showMenu) refreshMenu()
    }

    // ----- Layout ------------------------------------------------------------

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        tile = h / 14f

        val slot = minOf(h / 9f, 110f)
        val gap = 8f
        val total = Inventory.SLOTS * slot + (Inventory.SLOTS - 1) * gap
        val startX = (w - total) / 2f
        for (i in 0 until Inventory.SLOTS) {
            val l = startX + i * (slot + gap)
            hotbarRects[i].set(l, 16f, l + slot, 16f + slot)
        }

        val btn = minOf(w, h) * 0.18f
        val margin = 24f
        leftBtn.set(margin, h - btn - margin, margin + btn, h - margin)
        rightBtn.set(margin + btn + 16f, h - btn - margin, margin + 2 * btn + 16f, h - margin)
        jumpBtn.set(w - margin - btn, h - btn - margin, w - margin, h - margin)
        flyBtn.set(jumpBtn.left, jumpBtn.top - btn * 0.6f - 12f, jumpBtn.right, jumpBtn.top - 12f)

        craftBtn.set(w - margin - btn * 1.2f, 16f, w - margin, 16f + btn * 0.6f)
        menuBtn.set(margin, 16f, margin + btn * 1.0f, 16f + btn * 0.6f)
        val pw = minOf(w * 0.85f, 720f)
        craftPanel.set((w - pw) / 2f, 110f, (w + pw) / 2f, h - 110f)

        refreshMenu()
    }

    /** Recipes are laid out in two columns so the whole list fits on screen. */
    fun recipeRow(i: Int): RectF {
        val rowH = 70f
        val gap = 6f
        val colW = (craftPanel.width() - 48f) / 2f
        val col = i % 2
        val row = i / 2
        val left = craftPanel.left + 16f + col * (colW + 16f)
        val top = craftPanel.top + 72f + row * (rowH + gap)
        return RectF(left, top, left + colW, top + rowH)
    }

    // ----- Game loop ---------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
        lastNanos = now

        if (inGame && !menuOpen) update(dt)
        renderer.draw(canvas, this)
        postInvalidateOnAnimation()
    }

    private fun update(dt: Float) {
        player.flyUp = jumpHeld.isNotEmpty()
        player.moveDir = held.values.sum().coerceIn(-1, 1)
        if (mode == GameMode.CREATIVE) {
            player.health = Player.MAX_HEALTH
        } else {
            player.flying = false
        }
        player.update(dt, world)
        applyLanding()
        updateSurvival(dt)

        // Keep chunks loaded around the player and grow crops near them.
        val px = floor(player.x).toInt()
        world.ensureLoaded(px - 32, px + 32)
        world.randomTick(px - 24, px + 24, 40, rnd)

        // Animals: move, handle death, despawn when far away.
        val it = animals.iterator()
        while (it.hasNext()) {
            val animal = it.next()
            if (animal.dead) {
                animal.onKilled(inventory, rnd)
                it.remove()
                continue
            }
            animal.update(dt, world, rnd)
            if (abs(animal.x - player.x) > 70f) it.remove()
        }

        // Spawn a random species on grass near the player.
        animalSpawnTimer -= dt
        if (animalSpawnTimer <= 0f) {
            animalSpawnTimer = 2.5f
            if (animals.size < MAX_ANIMALS) {
                val sx = (player.x + rnd.nextInt(-30, 31)).toInt()
                val sy = world.surfaceY(sx)
                if (sy > 0 && world.get(sx, sy) == Block.GRASS) {
                    val spec = Animals.ALL[rnd.nextInt(Animals.ALL.size)]
                    animals.add(Animal(sx + 0.5f, sy + 1f, spec))
                }
            }
        }

        // Smooth camera follow
        val k = (dt * 10f).coerceAtMost(1f)
        camX += (player.x - camX) * k
        camY += (player.y + Player.HEIGHT / 2f - camY) * k

        // Autosave on a timer
        autosaveTimer -= dt
        if (autosaveTimer <= 0f) {
            autosaveNow()
            autosaveTimer = AUTOSAVE_INTERVAL
        }

        if (messageTimer > 0f) {
            messageTimer -= dt
            if (messageTimer <= 0f) message = null
        }
    }

    /** Survival only: hurt the player for falls longer than the safe height. */
    private fun applyLanding() {
        val fall = player.landedFall
        player.landedFall = 0f
        if (mode == GameMode.SURVIVAL && fall > Stats.FALL_SAFE_BLOCKS) {
            player.damage((fall - Stats.FALL_SAFE_BLOCKS).toInt().coerceAtLeast(1))
        }
    }

    /** Survival only: food drains over time, health regenerates when fed, and starvation hurts. */
    private fun updateSurvival(dt: Float) {
        if (mode != GameMode.SURVIVAL) return

        foodTimer += dt
        if (foodTimer >= Stats.FOOD_DRAIN_SECONDS) {
            foodTimer = 0f
            if (food > 0) food--
        }

        regenTimer += dt
        if (food == 0) {
            if (regenTimer >= Stats.REGEN_SECONDS) {
                regenTimer = 0f
                player.damage(1)
            }
        } else if (food >= Stats.MAX_FOOD * 4 / 5 && player.health < Player.MAX_HEALTH) {
            if (regenTimer >= Stats.REGEN_SECONDS) {
                regenTimer = 0f
                player.heal(1)
            }
        } else {
            regenTimer = 0f
        }

        if (player.health <= 0) respawn()
    }

    private fun respawn() {
        val (sx, sy) = world.spawnPoint()
        player.x = sx + 0.5f
        player.y = sy.toFloat()
        player.vy = 0f
        player.health = Player.MAX_HEALTH
        food = Stats.MAX_FOOD / 2
        snapToCamera()
        showMessage("You died. Respawned at spawn.")
    }

    fun showMessage(text: String) {
        message = text
        messageTimer = 1.6f
    }

    // ----- Touch input -------------------------------------------------------

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                onPointerDown(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val id = e.getPointerId(i)
                    val start = tapCandidates[id] ?: continue
                    val dx = e.getX(i) - start.first
                    val dy = e.getY(i) - start.second
                    if (dx * dx + dy * dy > 24f * 24f) tapCandidates.remove(id)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                held.remove(id)
                jumpHeld.remove(id)
                if (tapCandidates.remove(id) != null && inGame && !showMenu) {
                    worldTap(e.getX(i), e.getY(i))
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                held.clear()
                jumpHeld.clear()
                tapCandidates.clear()
            }
        }
        invalidate()
        return true
    }

    private fun onPointerDown(id: Int, x: Float, y: Float) {
        if (showMenu) {
            val el = menuElements.firstOrNull { it.action != null && it.enabled && it.rect.contains(x, y) }
            if (el != null) performMenu(el.action!!)
            return
        }
        if (paletteOpen) {
            for (i in Palette.entries.indices) {
                if (Palette.cellRect(this, i).contains(x, y)) {
                    pickFromPalette(Palette.entries[i])
                    return
                }
            }
            if (!craftPanel.contains(x, y)) paletteOpen = false
            return
        }
        if (craftOpen) {
            if (craftPanel.contains(x, y)) {
                for (r in Recipes.all.indices) {
                    if (recipeRow(r).contains(x, y)) {
                        craftRecipe(r)
                        return
                    }
                }
            } else {
                craftOpen = false
            }
            return
        }
        for (i in hotbarRects.indices) {
            if (hotbarRects[i].contains(x, y)) {
                // Tapping the selected slot eats its food; tapping another slot selects it.
                if (i == inventory.selected) tryEat() else inventory.selected = i
                return
            }
        }
        when {
            menuBtn.contains(x, y) -> openMenu()
            craftBtn.contains(x, y) -> {
                if (mode == GameMode.CREATIVE) paletteOpen = true else craftOpen = true
            }
            mode == GameMode.CREATIVE && flyBtn.contains(x, y) -> player.flying = !player.flying
            leftBtn.contains(x, y) -> held[id] = -1
            rightBtn.contains(x, y) -> held[id] = 1
            jumpBtn.contains(x, y) -> {
                jumpHeld.add(id)
                player.jumpRequested = true
            }
            else -> tapCandidates[id] = x to y
        }
    }

    private fun pickFromPalette(id: Int) {
        inventory.slots[inventory.selected] = Inventory.Stack(id, Inventory.MAX_STACK)
        paletteOpen = false
        showMessage("Picked ${Item.name(id)}")
    }

    /** Survival: eat one food item from the selected slot. Returns true if the tap was handled. */
    private fun tryEat(): Boolean {
        if (mode != GameMode.SURVIVAL) return false
        val s = inventory.selectedStack() ?: return false
        val value = Item.foodValue(s.itemId)
        if (value == 0) return false
        if (food >= Stats.MAX_FOOD) {
            showMessage("Not hungry")
            return true
        }
        inventory.consumeSelected()
        food = (food + value).coerceAtMost(Stats.MAX_FOOD)
        showMessage("Ate ${Item.name(s.itemId)}")
        return true
    }

    private fun craftRecipe(index: Int) {
        val recipe = Recipes.all[index]
        if (!nearStation(recipe.station)) {
            showMessage("Stand near a ${Block.name(recipe.station.toByte())} to craft")
            return
        }
        if (Recipes.craft(recipe, inventory)) {
            showMessage("Crafted ${Item.name(recipe.result)}")
        } else {
            showMessage("Missing materials or inventory full")
        }
    }

    /** True if [station] is [Recipes.HAND], or the block is within a few tiles of the player. */
    fun nearStation(station: Int): Boolean {
        if (station == Recipes.HAND) return true
        val px = floor(player.x).toInt()
        val py = floor(player.y).toInt()
        for (dx in -4..4) for (dy in -3..3) {
            if (world.get(px + dx, py + dy).toInt() == station) return true
        }
        return false
    }

    fun nearCraftingTable(): Boolean = nearStation(Block.CRAFTING_TABLE.toInt())

    // ----- Interaction -------------------------------------------------------

    /** Converts a screen point to world tile coordinates. */
    fun screenToWorld(sx: Float, sy: Float): Pair<Float, Float> {
        val wx = camX + (sx - width / 2f) / tile
        val wy = camY - (sy - height / 2f) / tile
        return wx to wy
    }

    /** Survival spends the selected item when placing or planting. Creative never does. */
    private fun spendSelected() {
        if (mode == GameMode.SURVIVAL) inventory.consumeSelected()
    }

    private fun worldTap(sx: Float, sy: Float) {
        val (wx, wy) = screenToWorld(sx, sy)

        // Attacking an animal takes priority over block interaction.
        val animal = animals.firstOrNull {
            abs(it.x - wx) < it.width / 2f + 0.1f && wy >= it.y - 0.1f && wy <= it.y + it.height + 0.1f
        }
        if (animal != null) {
            if (player.inReach(floor(animal.x).toInt(), floor(animal.y).toInt())) {
                val sel = inventory.selectedStack()?.itemId
                animal.takeDamage(if (Item.toolType(sel) != ToolType.NONE) 4 else 2)
            } else {
                showMessage("Too far away")
            }
            return
        }

        val tx = floor(wx).toInt()
        val ty = floor(wy).toInt()
        if (!player.inReach(tx, ty)) {
            showMessage("Too far away")
            return
        }

        val target = world.get(tx, ty)
        val sel = inventory.selectedStack()?.itemId

        // Farming: hoe turns grass or dirt into farmland.
        if (sel == Item.WOODEN_HOE && (target == Block.GRASS || target == Block.DIRT) &&
            world.get(tx, ty + 1) == Block.AIR) {
            world.set(tx, ty, Block.FARMLAND)
            return
        }
        // Farming: seeds planted on farmland.
        if (sel == Item.WHEAT_SEEDS && target == Block.FARMLAND && world.get(tx, ty + 1) == Block.AIR) {
            world.set(tx, ty + 1, Block.WHEAT_STAGE0)
            spendSelected()
            return
        }

        // Breaking.
        if (target != Block.AIR && Block.isBreakable(target)) {
            if (mode == GameMode.SURVIVAL && !canMine(target, sel)) {
                showMessage(Block.requirementText(target))
                return
            }
            breakBlock(tx, ty, target)
            return
        }

        // Placing into empty space.
        val placeId = sel?.let { Item.placesAs(it) } ?: return
        if ((target == Block.AIR || target == Block.WATER) && !playerOverlaps(tx, ty)) {
            world.set(tx, ty, placeId)
            spendSelected()
        }
    }

    /** True if the held item is a tool that can mine this block. */
    private fun canMine(target: Byte, sel: Int?): Boolean {
        val tier = Block.minTier(target)
        if (tier == 0) return true
        return Item.toolType(sel) == Block.toolFor(target) && Item.toolTier(sel) >= tier
    }

    private fun breakBlock(tx: Int, ty: Int, id: Byte) {
        world.set(tx, ty, Block.AIR)
        when {
            id == Block.WHEAT_RIPE -> {
                inventory.add(Item.WHEAT, 1)
                inventory.add(Item.WHEAT_SEEDS, 1 + rnd.nextInt(2))
            }
            Block.isCrop(id) -> inventory.add(Item.WHEAT_SEEDS, 1)
            id == Block.FARMLAND -> world.set(tx, ty, Block.DIRT)
            id == Block.LEAVES -> {
                if (rnd.nextInt(10) == 0) inventory.add(Item.STICK, 1)
            }
            else -> {
                val drop = Block.drop(id)
                if (drop != 0) inventory.add(drop, 1)
            }
        }
    }

    /** True if the tile would sit inside the player's body. */
    private fun playerOverlaps(tx: Int, ty: Int): Boolean {
        val half = Player.WIDTH / 2f
        return player.x - half < tx + 1 && player.x + half > tx &&
            player.y < ty + 1 && player.y + Player.HEIGHT > ty
    }
}
