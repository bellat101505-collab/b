package com.bloxy.game

import kotlin.math.floor
import kotlin.random.Random

/**
 * Side-view 2D world made of 16-column chunks. Each chunk stores WORLD_HEIGHT
 * blocks per column. Chunks are generated lazily as the player explores.
 */
class World(val seed: Long) {

    companion object {
        const val CHUNK_W = 16
        const val WORLD_HEIGHT = 128
        const val SEA_LEVEL = 44
        const val SNOW_LINE = 92
    }

    private val chunks = HashMap<Int, ByteArray>()
    private val rng = Random(seed)

    // ----- Coordinate helpers ------------------------------------------------

    private fun chunkIndex(x: Int): Int = floorDiv(x, CHUNK_W)

    private fun floorDiv(a: Int, b: Int): Int = floor(a.toDouble() / b).toInt()

    private fun localX(x: Int): Int = x - chunkIndex(x) * CHUNK_W

    private fun index(lx: Int, y: Int): Int = lx * WORLD_HEIGHT + y

    private fun chunk(cx: Int): ByteArray = chunks.getOrPut(cx) { generateChunk(cx) }

    // ----- Public block access ----------------------------------------------

    fun get(x: Int, y: Int): Byte {
        if (y < 0 || y >= WORLD_HEIGHT) return Block.AIR
        val c = chunk(chunkIndex(x))
        return c[index(localX(x), y)]
    }

    fun set(x: Int, y: Int, id: Byte) {
        if (y < 0 || y >= WORLD_HEIGHT) return
        val c = chunk(chunkIndex(x))
        c[index(localX(x), y)] = id
    }

    /** Highest non-air block in the column, or -1 if none. */
    fun surfaceY(x: Int): Int {
        for (y in WORLD_HEIGHT - 1 downTo 0) {
            val b = get(x, y)
            if (b != Block.AIR && b != Block.WATER) return y
        }
        return -1
    }

    /** Returns a standing spot near the origin. */
    fun spawnPoint(): Pair<Int, Int> {
        val x = 0
        return x to surfaceY(x) + 1
    }

    /** Ensures chunks covering [minX, maxX] are generated. */
    fun ensureLoaded(minX: Int, maxX: Int) {
        for (cx in chunkIndex(minX)..chunkIndex(maxX)) chunk(cx)
    }

    /**
     * Random tick over loaded columns. Used for crop growth. Cheap: only a
     * handful of random positions per call.
     */
    fun randomTick(minX: Int, maxX: Int, samples: Int, tickRng: Random) {
        for (i in 0 until samples) {
            val x = tickRng.nextInt(minX, maxX + 1)
            val y = tickRng.nextInt(0, WORLD_HEIGHT)
            val b = get(x, y)
            if (Block.isCrop(b) && b != Block.WHEAT_RIPE && tickRng.nextInt(4) == 0) {
                set(x, y, Block.nextCropStage(b))
            }
        }
    }

    /** Copies every generated chunk for saving. Unloaded chunks regenerate from the seed. */
    fun snapshotChunks(): Map<Int, ByteArray> = chunks.mapValues { it.value.copyOf() }

    /** Replaces generated chunks with saved ones. */
    fun restoreChunks(saved: Map<Int, ByteArray>) {
        chunks.clear()
        chunks.putAll(saved)
    }

    // ----- Generation --------------------------------------------------------

    private fun generateChunk(cx: Int): ByteArray {
        val data = ByteArray(CHUNK_W * WORLD_HEIGHT)
        val baseX = cx * CHUNK_W
        for (lx in 0 until CHUNK_W) {
            val wx = baseX + lx
            val h = heightAt(wx)
            val surfaceBlock = surfaceBlockAt(wx, h)

            for (y in 0 until WORLD_HEIGHT) {
                val id = when {
                    y == 0 -> Block.BEDROCK
                    y < h - 6 -> stoneOrOre(wx, y)
                    y < h - 1 -> if (surfaceBlock == Block.SAND) Block.SAND else Block.DIRT
                    y == h -> surfaceBlock
                    y <= SEA_LEVEL -> Block.WATER
                    else -> Block.AIR
                }
                data[index(lx, y)] = id
            }
        }

        // Decorations are placed after the base terrain so trees can overhang chunks.
        for (lx in 0 until CHUNK_W) {
            val wx = baseX + lx
            val h = heightAt(wx)
            if (surfaceBlockAt(wx, h) == Block.GRASS && h > SEA_LEVEL) {
                val roll = Random(hash(wx, 7919L)).nextInt(100)
                if (roll < 8) plantTree(data, baseX, wx, h)
                else if (roll < 30) data[index(lx, h + 1)] = Block.TALL_GRASS
            }
        }
        return data
    }

    private fun plantTree(data: ByteArray, baseX: Int, wx: Int, groundY: Int) {
        val trunk = 4 + Random(hash(wx, 31L)).nextInt(3)
        for (i in 1..trunk) {
            setInChunk(data, baseX, wx, groundY + i, Block.WOOD_LOG)
        }
        val top = groundY + trunk
        for (dy in -2..1) {
            val radius = if (dy >= 0) 1 else 2
            for (dx in -radius..radius) {
                if (dx == 0 && dy <= 0) continue
                if (Random(hash(wx + dx, (top + dy).toLong())).nextInt(10) < 9) {
                    setInChunk(data, baseX, wx + dx, top + dy, Block.LEAVES)
                }
            }
        }
        setInChunk(data, baseX, wx, top + 2, Block.LEAVES)
    }

    /** Writes into a chunk only if the target column belongs to it. */
    private fun setInChunk(data: ByteArray, baseX: Int, wx: Int, y: Int, id: Byte) {
        val lx = wx - baseX
        if (lx < 0 || lx >= CHUNK_W || y < 0 || y >= WORLD_HEIGHT) return
        if (data[index(lx, y)] == Block.AIR || id != Block.LEAVES) {
            data[index(lx, y)] = id
        }
    }

    private fun surfaceBlockAt(wx: Int, h: Int): Byte = when {
        h >= SNOW_LINE -> Block.SNOW
        h <= SEA_LEVEL + 1 -> Block.SAND
        else -> Block.GRASS
    }

    private fun stoneOrOre(wx: Int, y: Int): Byte {
        val r = Random(hash(wx * 31 + y, seed)).nextInt(1000)
        return when {
            y < 20 && r < 14 -> Block.IRON_ORE
            y < 60 && r < 22 -> Block.COAL_ORE
            r < 40 -> Block.GRAVEL
            else -> Block.STONE
        }
    }

    /** Smooth terrain height between SEA_LEVEL-10 and SNOW_LINE+6. */
    fun heightAt(x: Int): Int {
        val a = valueNoise(x / 48.0) * 0.6
        val b = valueNoise(x / 16.0 + 100.0) * 0.3
        val c = valueNoise(x / 6.0 + 500.0) * 0.1
        val n = (a + b + c).coerceIn(0.0, 1.0)
        val lo = SEA_LEVEL - 10
        val hi = SNOW_LINE + 6
        return (lo + n * (hi - lo)).toInt()
    }

    // ----- Noise helpers -----------------------------------------------------

    private fun valueNoise(t: Double): Double {
        val i = floor(t).toLong()
        val f = t - i
        val s = f * f * (3 - 2 * f)
        val a = lattice(i)
        val b = lattice(i + 1)
        return a + (b - a) * s
    }

    private fun lattice(i: Long): Double {
        val h = mix(i * 0x9E3779B97F4A7C15uL.toLong() + seed)
        return (h ushr 11).toDouble() / (1L shl 53).toDouble()
    }

    private fun hash(a: Int, b: Long): Long = mix(a.toLong() * 0x632BE59BD9B4E019L + b + seed)
    private fun hash(a: Int, b: Int): Long = hash(a, b.toLong())

    private fun mix(z0: Long): Long {
        var z = z0
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }
}
