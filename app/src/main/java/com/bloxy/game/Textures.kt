package com.bloxy.game

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.random.Random

/**
 * Procedurally generated 16x16 block textures. Each block gets a base palette
 * and a noise pattern so the game ships with no image assets and the art
 * style is fully customizable from this one file.
 */
object Textures {

    const val SIZE = 16

    private val cache = HashMap<Byte, Bitmap>()

    fun get(id: Byte): Bitmap = cache.getOrPut(id) { build(id) }

    /** Base colors (ARGB) for each block. Tweak these to restyle the whole game. */
    private fun palette(id: Byte): IntArray = when (id) {
        Block.GRASS -> intArrayOf(0xFF5DAA3A.toInt(), 0xFF4E9330.toInt(), 0xFF6DBB48.toInt())
        Block.DIRT -> intArrayOf(0xFF7A5230.toInt(), 0xFF6B4628.toInt(), 0xFF89603A.toInt())
        Block.STONE -> intArrayOf(0xFF8A8A8A.toInt(), 0xFF7B7B7B.toInt(), 0xFF9C9C9C.toInt())
        Block.COBBLESTONE -> intArrayOf(0xFF6E6E6E.toInt(), 0xFF5C5C5C.toInt(), 0xFF808080.toInt())
        Block.WOOD_LOG -> intArrayOf(0xFF6B4A2B.toInt(), 0xFF5A3D22.toInt(), 0xFF7E5A35.toInt())
        Block.OAK_PLANKS -> intArrayOf(0xFFB48A4E.toInt(), 0xFFA27A42.toInt(), 0xFFC4965A.toInt())
        Block.LEAVES -> intArrayOf(0xFF3E8A2E.toInt(), 0xFF337524.toInt(), 0xFF4FA03A.toInt())
        Block.SAND -> intArrayOf(0xFFE3D08A.toInt(), 0xFFD5C27A.toInt(), 0xFFEFDF9C.toInt())
        Block.GLASS -> intArrayOf(0xFFB8E4F0.toInt(), 0xFFA6D8E8.toInt(), 0xFFCDEEF8.toInt())
        Block.COAL_ORE -> intArrayOf(0xFF8A8A8A.toInt(), 0xFF202020.toInt(), 0xFF303030.toInt())
        Block.IRON_ORE -> intArrayOf(0xFF8A8A8A.toInt(), 0xFFD9A77A.toInt(), 0xFFC4906A.toInt())
        Block.BRICK -> intArrayOf(0xFFA94F3A.toInt(), 0xFFC9C2B0.toInt(), 0xFF8E3F2E.toInt())
        Block.WATER -> intArrayOf(0xFF2F6FD6.toInt(), 0xFF2862C4.toInt(), 0xFF3A7CE0.toInt())
        Block.TORCH -> intArrayOf(0xFFFFC53A.toInt(), 0xFF6B4A2B.toInt(), 0xFFFFE07A.toInt())
        Block.CRAFTING_TABLE -> intArrayOf(0xFFA86E3A.toInt(), 0xFF6B4628.toInt(), 0xFF8A5A30.toInt())
        Block.FURNACE -> intArrayOf(0xFF7A7A7A.toInt(), 0xFF3A3A3A.toInt(), 0xFFE0622A.toInt())
        Block.CHEST -> intArrayOf(0xFFA6742F.toInt(), 0xFF7A5220.toInt(), 0xFFC08A3E.toInt())
        Block.FARMLAND -> intArrayOf(0xFF5A3A22.toInt(), 0xFF4A2E1A.toInt(), 0xFF6B4628.toInt())
        Block.WHEAT_STAGE0 -> intArrayOf(0xFF7FA84A.toInt(), 0xFF6A9040.toInt(), 0xFF93BC58.toInt())
        Block.WHEAT_STAGE1 -> intArrayOf(0xFF9CBB52.toInt(), 0xFF86A848.toInt(), 0xFFB0CC60.toInt())
        Block.WHEAT_STAGE2 -> intArrayOf(0xFFC2B94E.toInt(), 0xFFAAA040.toInt(), 0xFFD6CD62.toInt())
        Block.WHEAT_RIPE -> intArrayOf(0xFFE8C34A.toInt(), 0xFFD2AA3A.toInt(), 0xFFF5D96A.toInt())
        Block.TALL_GRASS -> intArrayOf(0xFF4E9330.toInt(), 0xFF3F7D28.toInt(), 0xFF5DAA3A.toInt())
        Block.BEDROCK -> intArrayOf(0xFF383838.toInt(), 0xFF2A2A2A.toInt(), 0xFF4A4A4A.toInt())
        Block.SNOW -> intArrayOf(0xFFF2F6F8.toInt(), 0xFFE2EAEE.toInt(), 0xFFFFFFFF.toInt())
        Block.GRAVEL -> intArrayOf(0xFF8F8A84.toInt(), 0xFF7C7770.toInt(), 0xFFA39E96.toInt())
        else -> intArrayOf(0xFFFF00FF.toInt())
    }

    private fun build(id: Byte): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val rnd = Random(id.toLong() * 7919L + 17L)
        val pal = palette(id)

        for (y in 0 until SIZE) {
            for (x in 0 until SIZE) {
                val roll = rnd.nextInt(100)
                var c = when {
                    roll < 60 -> pal[0]
                    roll < 85 -> pal[1]
                    else -> pal[2]
                }
                c = applyStyle(id, x, y, c, pal, rnd)
                bmp.setPixel(x, y, c)
            }
        }
        return bmp
    }

    /** Extra per-block shapes drawn on top of the base noise. */
    private fun applyStyle(id: Byte, x: Int, y: Int, base: Int, pal: IntArray, rnd: Random): Int {
        return when (id) {
            Block.GRASS -> if (y < 4) (if (rnd.nextInt(3) == 0) pal[2] else pal[0]) else pal[1].let { if (rnd.nextInt(4) == 0) pal[0] else base }
            Block.WOOD_LOG -> if (x in 3..4 || x in 10..11) darken(base, 0.15f) else base
            Block.OAK_PLANKS -> if (y % 4 == 3) darken(base, 0.25f) else base
            Block.BRICK -> if (y % 4 == 0 || (x + (y / 4) * 4) % 8 == 0) pal[1] else base
            Block.COBBLESTONE -> if ((x + y) % 7 == 0) darken(base, 0.2f) else base
            Block.GLASS -> if (x == 0 || y == 0 || x == 15 || y == 15) lighten(base, 0.2f) else base
            Block.COAL_ORE -> if (rnd.nextInt(10) == 0) pal[1] else base
            Block.IRON_ORE -> if (rnd.nextInt(8) == 0) pal[1] else base
            Block.WATER -> if (y % 5 == 0) lighten(base, 0.25f) else base
            Block.TORCH -> if (x in 7..8 && y > 6) pal[1] else if (x in 6..9 && y in 2..5) pal[0] else Color.TRANSPARENT
            Block.CRAFTING_TABLE -> if (y < 3 || (x % 8 == 0 && y > 2)) darken(base, 0.15f) else base
            Block.FURNACE -> if (x in 4..11 && y in 6..12) pal[2] else base
            Block.CHEST -> if (y == 7 || x == 0 || x == 15) darken(base, 0.25f) else base
            Block.FARMLAND -> if (y < 3) darken(pal[0], 0.1f) else base
            Block.WHEAT_STAGE0, Block.WHEAT_STAGE1, Block.WHEAT_STAGE2, Block.WHEAT_RIPE ->
                if (x == 7 || x == 8) (if (y > 8) pal[1] else base) else if (y > 12) pal[1] else Color.TRANSPARENT
            Block.TALL_GRASS -> if ((x + y * 2) % 5 == 0 && y > 4) pal[2] else if (y > 6) base else Color.TRANSPARENT
            Block.SNOW -> if (rnd.nextInt(6) == 0) pal[1] else base
            Block.GRAVEL -> if (rnd.nextInt(4) == 0) pal[2] else base
            else -> base
        }
    }

    private fun darken(c: Int, amt: Float): Int = blend(c, Color.BLACK, amt)
    private fun lighten(c: Int, amt: Float): Int = blend(c, Color.WHITE, amt)

    private fun blend(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt()
        val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt()
        val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
        return Color.argb(255, r, g, bl)
    }
}
