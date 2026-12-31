package org.rsmod.tools.mcp.recordings

import java.nio.file.Files
import java.nio.file.Path

internal data class DecodedRecording(
    val revision: Int,
    val world: Int,
    val ticks: Int,
    val transcript: String,
)

internal object RecordingDecoder {
    fun decode(bin: Path): DecodedRecording {
        val data = Files.readAllBytes(bin)
        val buf = RecordingBuf(data)
        val header = readHeader(buf)
        val table = RecordingProtTables.of(header.revision)
        val out = StringBuilder()
        val varps = IntArray(VARP_COUNT)
        val varbits = RecordingVarbits.load()
        var tick = 0
        var wroteTick = false
        fun line(text: String) {
            if (!wroteTick) {
                out.append('[').append(tick).append("]\n")
                wroteTick = true
            }
            out.append("    ").append(text).append('\n')
        }
        while (buf.remaining() > 0) {
            val packed = buf.gMidiVarLen()
            val s2c = packed and 1 == 1
            val opcode =
                if (s2c) {
                    val first = buf.g1()
                    if (first >= 128) ((first - 128) shl 8) + buf.g1() else first
                } else {
                    buf.g1()
                }
            val prot =
                (if (s2c) table.server[opcode] else table.client[opcode])
                    ?: error("Unknown ${if (s2c) "server" else "client"} opcode $opcode in $bin")
            var size = prot.size
            if (size == VAR_BYTE) {
                size = buf.g1()
            } else if (size == VAR_SHORT) {
                size = buf.g2()
            }
            check(size >= 0 && buf.remaining() >= size) {
                "Packet ${prot.name} size $size overruns $bin"
            }
            val payload = buf.slice(size)
            if (!s2c) {
                continue
            }
            if (prot.name == "server_tick_end") {
                tick++
                wroteTick = false
                continue
            }
            decodeServer(header.revision, prot.name, payload, varps, varbits, ::line)
        }
        return DecodedRecording(header.revision, header.world, tick, out.toString())
    }

    private fun decodeServer(
        revision: Int,
        name: String,
        buf: RecordingBuf,
        varps: IntArray,
        varbits: RecordingVarbits,
        line: (String) -> Unit,
    ) {
        when (name) {
            "message_game" -> {
                val type = buf.gSmart1or2()
                val named = buf.g1() == 1
                if (named) {
                    buf.gjstr()
                }
                val message = buf.gjstr().replace("\"", "'")
                line("[message_game] type=${chatType(type)}, message=\"$message\"")
            }
            "varp_small" -> {
                val (id, value) = readVarpSmall(revision, buf)
                emitVarp("varp_small", id, value, varps, varbits, line)
            }
            "varp_large" -> {
                val (id, value) = readVarpLarge(revision, buf)
                emitVarp("varp_large", id, value, varps, varbits, line)
            }
            "varp_reset" -> varps.fill(0)
            "update_stat_v2" -> {
                val (stat, xp, level) = readStat(revision, buf)
                line("[update_stat_v2] id=stat ($stat), xp=$xp, level=$level")
            }
            "update_inv_full" -> emitInv("update_inv_full", revision, buf, full = true, line)
            "update_inv_partial" ->
                emitInv("update_inv_partial", revision, buf, full = false, line)
            "if_opensub" -> {
                val (iface, dest) = readOpenSub(revision, buf)
                line("[if_opensub] id=interface ($iface), dest=$dest")
            }
            "if_opentop" -> {
                val iface =
                    when (revision) {
                        243 -> buf.g2Alt3()
                        else -> buf.g2Alt2()
                    }
                line("[if_opentop] id=interface ($iface)")
            }
            "if_closesub" -> line("[if_closesub] dest=${CombinedIface(buf.g4())}")
            "if_settext" -> {
                val combined =
                    if (revision == 242) CombinedIface(buf.g4Alt3()) else CombinedIface(buf.g4())
                val text = buf.gjstr().replace("\"", "'")
                line("[if_settext] com=$combined, text=\"$text\"")
            }
            "if_setnpchead" -> {
                val (npc, combined) =
                    when (revision) {
                        242 -> buf.g2Alt2() to CombinedIface(buf.g4())
                        241 -> {
                            val com = CombinedIface(buf.g4())
                            buf.g2Alt2() to com
                        }
                        else -> {
                            val com = CombinedIface(buf.g4())
                            buf.g2() to com
                        }
                    }
                line("[if_setnpchead] com=$combined, id=npc ($npc)")
            }
            "if_setobject" -> {
                val (obj, combined) = readSetObject(revision, buf)
                line("[if_setobject] com=$combined, id=obj ($obj)")
            }
            "if_setanim" -> {
                val (anim, combined) =
                    when (revision) {
                        242 -> {
                            val id = buf.g2Alt3()
                            id to CombinedIface(buf.g4Alt2())
                        }
                        241 -> CombinedIface(buf.g4()).let { buf.g2Alt3() to it }
                        else -> CombinedIface(buf.g4()).let { buf.g2Alt1() to it }
                    }
                line("[if_setanim] com=$combined, id=seq ($anim)")
            }
            "runclientscript" -> {
                val types = buf.gjstr()
                val args = ArrayList<String>(types.length)
                repeat(types.length) { args += "" }
                for (i in types.length - 1 downTo 0) {
                    args[i] =
                        when (types[i]) {
                            's' -> "\"${buf.gjstr().replace("\"", "'")}\""
                            'Ï' -> buf.g8().toString()
                            'W' -> {
                                val n = buf.gVarInt2()
                                (0 until n).joinToString(prefix = "[", postfix = "]") {
                                    val unsigned = buf.gVarInt2()
                                    ((unsigned ushr 1) xor -(unsigned and 1)).toString()
                                }
                            }
                            'X' -> {
                                val n = buf.gVarInt2()
                                (0 until n).joinToString(prefix = "[", postfix = "]") {
                                    "\"${buf.gjstr().replace("\"", "'")}\""
                                }
                            }
                            else -> buf.g4().toString()
                        }
                }
                val id = buf.g4()
                line("[runclientscript] id=clientscript ($id), args=${args.joinToString()}")
            }
            "rebuild_normal_v3", "rebuild_region_v2", "rebuild_worldentity_v2" -> {
                val (zoneX, zoneZ) = readRebuild(revision, name, buf)
                line("[$name] zoneX=$zoneX, zoneZ=$zoneZ")
            }
            "anim_specific" -> {
                val id =
                    when (revision) {
                        243 -> buf.g2Alt2()
                        242 -> buf.g2Alt3()
                        else -> buf.g2()
                    }
                line("[sequence] id=seq ($id)")
            }
            "npc_anim_specific" -> {
                val id =
                    when (revision) {
                        243 -> {
                            buf.g1Alt1()
                            buf.g2Alt1()
                            buf.g2Alt1()
                        }
                        242 -> {
                            buf.g1()
                            buf.g2Alt3()
                            buf.g2Alt2()
                        }
                        else -> {
                            buf.g1Alt3()
                            val anim = buf.g2Alt3()
                            buf.g2Alt2()
                            anim
                        }
                    }
                line("[sequence] id=seq ($id)")
            }
            "synth_sound" -> {
                val id = buf.g2()
                line("[synth_sound] id=synth ($id)")
            }
            "midi_song_v2" -> {
                val id =
                    when (revision) {
                        242 -> {
                            buf.g2Alt2()
                            buf.g2Alt3()
                            buf.g2Alt2()
                        }
                        else -> buf.g2Alt1()
                    }
                line("[midi_song_v2] id=midi ($id)")
            }
            "midi_jingle" -> line("[jingle] id=jingle (${buf.g2()})")
            "sound_area_v2" -> line("[sound_area_v2] id=synth (${buf.g2()})")
            "projanim_specific_v5" -> {
                val id = readProj(revision, buf)
                line("[projanim] id=spotanim ($id)")
            }
            "player_spotanim_specific_v2", "npc_spotanim_specific_v2" ->
                line("[spotanim_specific] packet=$name")
            else -> Unit
        }
    }

    private fun emitVarp(
        packet: String,
        id: Int,
        value: Int,
        varps: IntArray,
        varbits: RecordingVarbits,
        line: (String) -> Unit,
    ) {
        val old = if (id in varps.indices) varps[id] else 0
        if (id in varps.indices) {
            varps[id] = value
        }
        line("[$packet] id=varp ($id), old=$old, new=$value")
        for (change in varbits.changes(id, old, value)) {
            line("[varbit] id=varbit (${change.id}), old=${change.old}, new=${change.new}")
        }
    }

    private fun emitInv(
        packet: String,
        revision: Int,
        buf: RecordingBuf,
        full: Boolean,
        line: (String) -> Unit,
    ) {
        val combined = CombinedIface(buf.g4())
        val inv = buf.g2()
        line("[$packet] com=$combined, id=inv ($inv)")
        line("    [objs]")
        if (full) {
            val capacity = buf.g2()
            for (slot in 0 until capacity) {
                val (id, count) = readInvFullSlot(revision, buf)
                if (id != -1 || count != 0) {
                    line("        - slot=$slot, id=$id, count=$count")
                }
            }
        } else {
            while (buf.remaining() > 0) {
                val slot = buf.gSmart1or2()
                val raw = buf.g2()
                if (raw == 0) {
                    line("        - slot=$slot, id=-1, count=0")
                    continue
                }
                var count = buf.g1()
                if (count >= 0xFF) {
                    count = buf.g4()
                }
                line("        - slot=$slot, id=${raw - 1}, count=$count")
            }
        }
    }

    private fun readVarpSmall(revision: Int, buf: RecordingBuf): Pair<Int, Int> =
        when (revision) {
            241 -> buf.g1Alt3() to buf.g2Alt1()
            242 -> buf.g1() to buf.g2Alt3()
            else -> buf.g1Alt1() to buf.g2Alt3()
        }.let { (value, id) -> id to value }

    private fun readVarpLarge(revision: Int, buf: RecordingBuf): Pair<Int, Int> =
        when (revision) {
            241 -> {
                val id = buf.g2Alt3()
                id to buf.g4Alt3()
            }
            242 -> {
                val value = buf.g4Alt2()
                value to buf.g2()
            }
            else -> {
                val value = buf.g4Alt3()
                buf.g2Alt2() to value
            }
        }.let { (a, b) -> if (revision == 242) b to a else a to b }

    private fun readStat(revision: Int, buf: RecordingBuf): Triple<Int, Int, Int> =
        when (revision) {
            241 -> {
                val xp = buf.g4Alt1()
                buf.g1Alt1()
                val stat = buf.g1Alt2()
                val level = buf.g1Alt2()
                Triple(stat, xp, level)
            }
            242 -> {
                val xp = buf.g4Alt2()
                buf.g1()
                val stat = buf.g1Alt2()
                val level = buf.g1Alt3()
                Triple(stat, xp, level)
            }
            else -> {
                val stat = buf.g1Alt3()
                val xp = buf.g4()
                buf.g1Alt3()
                val level = buf.g1Alt2()
                Triple(stat, xp, level)
            }
        }

    private fun readInvFullSlot(revision: Int, buf: RecordingBuf): Pair<Int, Int> =
        when (revision) {
            241 -> {
                val raw = buf.g2Alt1()
                var count = buf.g1Alt3()
                if (count >= 255) {
                    count = buf.g4Alt2()
                }
                (if (raw == 0) -1 else raw - 1) to count
            }
            242 -> {
                var count = buf.g1Alt1()
                if (count >= 255) {
                    count = buf.g4Alt3()
                }
                val raw = buf.g2Alt3()
                (if (raw == 0) -1 else raw - 1) to count
            }
            else -> {
                var count = buf.g1Alt2()
                if (count >= 255) {
                    count = buf.g4()
                }
                val raw = buf.g2Alt3()
                (if (raw == 0) -1 else raw - 1) to count
            }
        }

    private fun readOpenSub(revision: Int, buf: RecordingBuf): Pair<Int, CombinedIface> =
        when (revision) {
            241 -> {
                val dest = CombinedIface(buf.g4Alt3())
                val iface = buf.g2Alt2()
                buf.g1Alt1()
                iface to dest
            }
            242 -> {
                val dest = CombinedIface(buf.g4Alt2())
                val iface = buf.g2Alt2()
                buf.g1()
                iface to dest
            }
            else -> {
                val iface = buf.g2()
                val dest = CombinedIface(buf.g4())
                buf.g1Alt3()
                iface to dest
            }
        }

    private fun readSetObject(revision: Int, buf: RecordingBuf): Pair<Int, CombinedIface> =
        when (revision) {
            241 -> {
                val obj = buf.g2Alt3()
                val combined = CombinedIface(buf.g4Alt2())
                buf.g4Alt2()
                obj to combined
            }
            242 -> {
                val obj = buf.g2Alt2()
                buf.g4()
                obj to CombinedIface(buf.g4Alt1())
            }
            else -> {
                buf.g4Alt3()
                val combined = CombinedIface(buf.g4Alt1())
                buf.g2Alt2() to combined
            }
        }

    private fun readRebuild(revision: Int, name: String, buf: RecordingBuf): Pair<Int, Int> {
        if (name != "rebuild_normal_v3") {
            return 0 to 0
        }
        return when (revision) {
            241 -> {
                val zoneZ = buf.g2()
                val zoneX = buf.g2Alt1()
                zoneX to zoneZ
            }
            242 -> {
                val zoneZ = buf.g2Alt2()
                buf.g2Alt3()
                val zoneX = buf.g2Alt3()
                zoneX to zoneZ
            }
            else -> {
                buf.g2Alt3()
                val zoneX = buf.g2Alt2()
                val zoneZ = buf.g2Alt3()
                zoneX to zoneZ
            }
        }
    }

    private fun readProj(revision: Int, buf: RecordingBuf): Int =
        when (revision) {
            241 -> {
                buf.g2()
                buf.g2Alt2()
            }
            242 -> {
                buf.g2Alt2()
                buf.g3Alt1()
                buf.g2Alt1()
            }
            else -> {
                buf.g4Alt1()
                buf.g4()
                buf.g1Alt1()
                buf.g3Alt2()
                buf.g2()
                buf.g2Alt3()
            }
        }

    private fun RecordingBuf.g3Alt1(): Int {
        val b0 = g1()
        val b1 = g1()
        val b2 = g1()
        return (b2 shl 16) or (b1 shl 8) or b0
    }

    private fun RecordingBuf.g3Alt2(): Int {
        val b2 = g1()
        val b1 = g1()
        val b0 = g1()
        return (b2 shl 16) or (b1 shl 8) or b0
    }

    private fun readHeader(buf: RecordingBuf): DecodedHeader {
        buf.g4()
        val revision = buf.g4()
        buf.g4()
        buf.g1()
        buf.g1()
        buf.g8()
        val world = buf.g2()
        buf.g4()
        buf.g1()
        buf.gjstr()
        buf.gjstr()
        buf.g2()
        val hash = buf.g2()
        buf.skip(hash)
        buf.gjstr()
        val master = buf.g4()
        buf.skip(master)
        return DecodedHeader(revision, world)
    }

    private data class DecodedHeader(val revision: Int, val world: Int)

    private fun chatType(type: Int): String =
        when (type) {
            114 -> "dialogue"
            115 -> "mesbox"
            else -> "game"
        }

    private const val VAR_BYTE = -1
    private const val VAR_SHORT = -2
    private const val VARP_COUNT = 8192
}

internal data class VarbitChange(val id: Int, val old: Int, val new: Int)

internal class RecordingVarbits(private val byVarp: Map<Int, List<VarbitDef>>) {
    fun changes(varp: Int, old: Int, new: Int): List<VarbitChange> {
        val defs = byVarp[varp] ?: return emptyList()
        return defs.mapNotNull { def ->
            val before = bits(old, def.start, def.end)
            val after = bits(new, def.start, def.end)
            if (before == after) null else VarbitChange(def.id, before, after)
        }
    }

    companion object {
        fun load(): RecordingVarbits =
            runCatching { loadCache() }.getOrElse { RecordingVarbits(emptyMap()) }

        private fun loadCache(): RecordingVarbits {
            val root = org.rsmod.tools.mcp.RepoPaths.resolveRoot()
            val revision = org.rsmod.tools.mcp.RepoPaths.revision(root)
            val cachePath = root.resolve(".data").resolve("cache").resolve("LIVE")
            if (!Files.isDirectory(cachePath)) {
                return RecordingVarbits(emptyMap())
            }
            val cache = dev.openrune.filesystem.Cache.load(cachePath)
            try {
                val provider = dev.openrune.OsrsCacheProvider(cache, revision)
                provider.init()
                val byVarp =
                    provider.varbits.values.groupBy({ it.varp }) { bit ->
                        VarbitDef(bit.id, bit.startBit, bit.endBit)
                    }
                return RecordingVarbits(byVarp)
            } finally {
                cache.close()
            }
        }

        private fun bits(value: Int, start: Int, end: Int): Int {
            val width = end - start + 1
            val mask = if (width >= 32) -1 else (1 shl width) - 1
            return (value shr start) and mask
        }
    }
}

internal data class VarbitDef(val id: Int, val start: Int, val end: Int)
