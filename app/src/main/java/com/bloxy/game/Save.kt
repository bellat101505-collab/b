package com.bloxy.game

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Header stored uncompressed at the start of each save file, so the title
 * screen can show slot details without decompressing the whole world.
 */
data class SaveInfo(
    val savedAt: Long,
    val seed: Long,
    val playerX: Float,
    val playerY: Float,
    val health: Int,
    val mode: GameMode,
    val food: Int,
    val version: Int,
)

/**
 * Everything needed to restore a game. Terrain is rebuilt from the seed plus saved chunks.
 * [animals] holds (species id, x, y) triples.
 */
data class Snapshot(
    val seed: Long,
    val playerX: Float,
    val playerY: Float,
    val health: Int,
    val mode: GameMode,
    val food: Int,
    val selected: Int,
    val inventory: List<Inventory.Stack?>,
    val animals: List<Triple<Int, Float, Float>>,
    val chunks: Map<Int, ByteArray>,
)

/**
 * Three manual save slots plus one autosave file, stored in app-private storage.
 *
 * File layout: an uncompressed header (magic, version, timestamp, seed, player
 * position, health, mode, food) followed by a gzip stream holding the inventory,
 * animals, and every generated chunk. Writes go to a .tmp file first, then get
 * renamed, so a crash mid-save cannot corrupt the previous save.
 *
 * Version 3 stores animal species. Version 2 saves load their cows as cows, and
 * version 1 saves load as Survival with full food.
 */
class SaveManager(context: Context) {

    companion object {
        const val MANUAL_SLOTS = 3
        const val AUTO_SLOT = 3
        private const val MAGIC = 0x424C5859 // "BLXY"
        private const val VERSION = 3
    }

    private val dir = File(context.filesDir, "saves").apply { mkdirs() }

    private fun fileFor(slot: Int): File =
        File(dir, if (slot == AUTO_SLOT) "autosave.bloxy" else "slot_${slot + 1}.bloxy")

    /** Reads only the header. Returns null if the slot is empty or unreadable. */
    fun info(slot: Int): SaveInfo? {
        val f = fileFor(slot)
        if (!f.exists()) return null
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(f))).use { readHeader(it) }
        } catch (e: IOException) {
            null
        }
    }

    fun save(slot: Int, snap: Snapshot) {
        val target = fileFor(slot)
        val tmp = File(dir, target.name + ".tmp")

        DataOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { out ->
            out.writeInt(MAGIC)
            out.writeShort(VERSION)
            out.writeLong(System.currentTimeMillis())
            out.writeLong(snap.seed)
            out.writeFloat(snap.playerX)
            out.writeFloat(snap.playerY)
            out.writeInt(snap.health)
            out.writeInt(snap.mode.id)
            out.writeInt(snap.food)

            val gz = GZIPOutputStream(out)
            val body = DataOutputStream(gz)
            body.writeInt(snap.selected)
            body.writeInt(Inventory.SLOTS)
            for (i in 0 until Inventory.SLOTS) {
                val s = snap.inventory.getOrNull(i)
                body.writeInt(s?.itemId ?: -1)
                body.writeInt(s?.count ?: 0)
            }
            body.writeInt(snap.animals.size)
            for ((kind, x, y) in snap.animals) {
                body.writeInt(kind)
                body.writeFloat(x)
                body.writeFloat(y)
            }
            body.writeInt(snap.chunks.size)
            for ((cx, data) in snap.chunks) {
                body.writeInt(cx)
                body.write(data)
            }
            body.flush()
            gz.finish()
        }

        if (target.exists() && !target.delete()) throw IOException("Could not replace old save")
        if (!tmp.renameTo(target)) throw IOException("Could not finalize save file")
    }

    /** Returns the saved game, or null if the slot is empty or the file is damaged. */
    fun load(slot: Int): Snapshot? {
        val f = fileFor(slot)
        if (!f.exists()) return null
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(f))).use { inp ->
                val header = readHeader(inp)
                val body = DataInputStream(GZIPInputStream(inp))

                val selected = body.readInt()
                val slotCount = body.readInt()
                val inventory = List(slotCount) {
                    val id = body.readInt()
                    val count = body.readInt()
                    if (id < 0) null else Inventory.Stack(id, count)
                }
                val animalCount = body.readInt()
                val animals = List(animalCount) {
                    // Version 2 stored only cows, as bare x/y pairs.
                    val kind = if (header.version >= 3) body.readInt() else 0
                    val x = body.readFloat()
                    val y = body.readFloat()
                    Triple(kind, x, y)
                }
                val chunkCount = body.readInt()
                val chunks = HashMap<Int, ByteArray>(chunkCount)
                repeat(chunkCount) {
                    val cx = body.readInt()
                    val data = ByteArray(World.CHUNK_W * World.WORLD_HEIGHT)
                    body.readFully(data)
                    chunks[cx] = data
                }

                Snapshot(
                    seed = header.seed,
                    playerX = header.playerX,
                    playerY = header.playerY,
                    health = header.health,
                    mode = header.mode,
                    food = header.food,
                    selected = selected,
                    inventory = inventory,
                    animals = animals,
                    chunks = chunks,
                )
            }
        } catch (e: IOException) {
            null
        }
    }

    private fun readHeader(inp: DataInputStream): SaveInfo {
        if (inp.readInt() != MAGIC) throw IOException("Not a Bloxy save file")
        val version = inp.readShort().toInt()
        if (version !in 1..VERSION) throw IOException("Unsupported save version $version")
        val savedAt = inp.readLong()
        val seed = inp.readLong()
        val x = inp.readFloat()
        val y = inp.readFloat()
        val health = inp.readInt()
        return if (version >= 2) {
            val mode = GameMode.fromId(inp.readInt())
            val food = inp.readInt()
            SaveInfo(savedAt, seed, x, y, health, mode, food, version)
        } else {
            SaveInfo(savedAt, seed, x, y, health, GameMode.SURVIVAL, Stats.MAX_FOOD, version)
        }
    }
}
