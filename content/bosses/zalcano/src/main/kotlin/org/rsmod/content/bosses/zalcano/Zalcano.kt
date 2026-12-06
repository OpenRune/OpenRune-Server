package org.rsmod.content.bosses.zalcano

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.config.refs.params
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.script.onPlayerAreaEntered
import org.rsmod.api.script.onPlayerAreaExited
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.bosses.zalcano.ZalcanoManager.AttackKind
import org.rsmod.content.bosses.zalcano.ZalcanoManager.Phase
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.mining.scripts.Mining
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private val ZALCANO_SKIP_ENTRY_WARNING =
    AttributeKey<Boolean>(persistenceKey = "zalcano_skip_entry_warning")
private val ZALCANO_MINING_ROCK = AttributeKey<CoordGrid>(temp = true)
private val ZALCANO_MINING_TILE = AttributeKey<CoordGrid>(temp = true)

class Zalcano
@Inject
constructor(
    private val arena: ZalcanoArena,
    private val manager: ZalcanoManager,
    private val loot: ZalcanoLoot,
    private val areaChecker: AreaChecker,
    private val launcher: ProtectedAccessLauncher,
    private val random: GameRandom,
    private val xpMods: XpModifiers,
    private val mapClock: MapClock,
) : PluginScript() {
    override fun ScriptContext.startup() {
        arena.initialize()
        onEvent<GameLifecycle.LateCycle> { manager.tick() }
        onPlayerAreaEntered(AREA) { manager.onAreaEnter(player) }
        onPlayerAreaExited(AREA) {
            manager.onAreaExit(player)
            stopMiningRock(player)
        }
        onPlayerLogin {
            if (areaChecker.inArea(AREA, player.coords)) {
                manager.onAreaEnter(player)
            }
        }
        onPlayerLogout { manager.onLogout(player) }

        val strong = ServerCacheManager.getNpc("npc.zalcano".asRSCM(RSCMType.NPC))
        val weak = ServerCacheManager.getNpc("npc.zalcano_weak".asRSCM(RSCMType.NPC))
        if (strong != null && weak != null) {
            onModifyNpcHit(strong) { manager.blockArmouredHit(hit) }
            onModifyNpcHit(weak) { manager.blockDownedHit(hit) }
        }

        onOpLoc1("loc.zalcano_furnace") { refineTephra(it.loc) }
        onOpLoc1("loc.zalcano_altar") { imbueTephra(it.loc) }
        onOpLoc1("loc.zalcano_rock_active") { startMiningRock(player, it.loc) }
        onOpLoc1("loc.zalcano_rock_partial") { startMiningRock(player, it.loc) }
        onOpLoc1("loc.zalcano_entrance") { channelPlatform(it.loc, PRISON_ARRIVAL) }
        onOpLoc1("loc.zalcano_exit") { channelPlatform(it.loc, PRIF_ARRIVAL) }
        onOpLoc1("loc.zalcano_barrier") { passBarrier(it.loc) }
        onOpLoc2("loc.zalcano_barrier") { peekBarrier(it.loc) }

        onOpNpc1("npc.zalcano") {
            player.faceNpc(it.npc)
            player.mes("You need to bring Zalcano down before you can do any damage to her.")
        }
        onOpNpc1("npc.zalcano_weak") { with(manager) { mineZalcano(it.npc) } }
        onPlayerSoftTimer(ROCK_MINING_TIMER) { mineRockTick(player) }
        onOpNpcU("npc.zalcano") { useTephraOnBoss(it.npc, it.objType.id, it.invSlot) }
        onOpNpcU("npc.zalcano_weak") { useTephraOnBoss(it.npc, it.objType.id, it.invSlot) }
        onOpNpcU("npc.zalcano_golem") {
            if (it.objType.id != IMBUED_TEPHRA.id || it.npc !== manager.golem) {
                return@onOpNpcU
            }
            if (!manager.canThrow(player) || !manager.inThrowRange(player, it.npc)) {
                return@onOpNpcU
            }
            if (invDel(inv, IMBUED_TEPHRA.internalName, 1, slot = it.invSlot).failure) {
                return@onOpNpcU
            }
            lastTephraMessage()
            manager.throwTephraAtGolem(player, it.npc)
        }

        onEvent<NpcStateEvents.Delete> {
            if (npc === manager.boss) {
                manager.onBossDelete(npc)
            } else {
                manager.onGolemDelete(npc)
            }
        }
        onEvent<NpcStateEvents.Respawn> {
            if (npc === manager.boss) {
                manager.onBossRespawn(npc)
            }
        }

        onCommand("zalcano") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Inspect or reset the Zalcano encounter"
            cheat {
                when (args.firstOrNull()?.lowercase()) {
                    null -> manager.debugState(player)
                    "reset" -> {
                        manager.resetEncounter()
                        player.mes("Zalcano encounter reset.")
                    }
                    "throw" -> {
                        val npc = manager.boss
                        if (npc == null) {
                            player.mes("Zalcano is not loaded.")
                            return@cheat
                        }
                        manager.throwTephra(player, npc, manager.isOnBlueSymbol(player))
                        player.mes("Threw tephra at Zalcano.")
                    }
                    "attack" -> {
                        val kind =
                            AttackKind.entries.firstOrNull {
                                it.name.equals(args.getOrNull(1), ignoreCase = true)
                            }
                        if (kind == null) {
                            player.mes(
                                "Usage: ::zalcano attack <rockfall|symbols|redball|golem|pebbles>",
                            )
                            return@cheat
                        }
                        manager.forceAttack(kind, player)
                        player.mes("Forced Zalcano attack: ${kind.name}.")
                    }
                    "armour" -> {
                        val value = args.getOrNull(1)?.toIntOrNull()
                        if (value == null) {
                            player.mes("Usage: ::zalcano armour <0..300>")
                            return@cheat
                        }
                        manager.debugSetArmour(value)
                        player.mes("Set Zalcano armour to $value.")
                    }
                    "hp" -> {
                        val value = args.getOrNull(1)?.toIntOrNull()
                        if (value == null) {
                            player.mes("Usage: ::zalcano hp <0..1000>")
                            return@cheat
                        }
                        manager.debugSetHitpoints(value)
                        player.mes("Set Zalcano hitpoints to $value.")
                    }
                    "mine" -> {
                        val npc = manager.boss
                        if (npc == null || manager.phase != Phase.Down) {
                            player.mes("Zalcano is not down.")
                            return@cheat
                        }
                        launcher.launch(player) { with(manager) { mineZalcano(npc) } }
                    }
                    "down" -> {
                        manager.debugKnockdown()
                        player.mes("Knocked Zalcano down.")
                    }
                    "rise" -> {
                        manager.debugRise()
                        player.mes("Stood Zalcano up.")
                    }
                    "shockwave" -> {
                        manager.debugShockwave()
                        player.mes("Triggered Zalcano's shockwave.")
                    }
                    "rock" -> {
                        manager.debugSwapRock()
                        player.mes("Swapped Zalcano's active rock.")
                    }
                    "loot" -> {
                        val obj =
                            when (args.getOrNull(1)?.lowercase()) {
                                "pet" -> "obj.zalcanopet"
                                "shard" -> "obj.zalcano_pickaxe_kit"
                                "seed" -> "obj.prif_tool_seed"
                                "onyx" -> "obj.uncut_onyx"
                                else -> {
                                    player.mes("Usage: ::zalcano loot <pet|shard|seed|onyx>")
                                    return@cheat
                                }
                            }
                        val count = args.getOrNull(2)?.toIntOrNull() ?: 1
                        loot.debugDrop(player, obj, count)
                        player.mes("Dropped $obj x$count.")
                    }
                    else ->
                        player.mes(
                            "Usage: ::zalcano [reset|throw|rock|down|rise|mine|hp <0..1000>|" +
                                "armour <0..300>|attack <rockfall|symbols|redball|golem|pebbles>|" +
                                "shockwave|loot <pet|shard|seed|onyx>]",
                        )
                }
            }
        }
    }

    private suspend fun ProtectedAccess.channelPlatform(loc: BoundLocInfo, dest: CoordGrid) {
        if (!isWithinDistance(loc, 1)) {
            return
        }
        if (dest == PRISON_ARRIVAL && !QuestRequirements.hasCompleted(player, SONG_OF_THE_ELVES)) {
            mes("You need to have completed Song of the Elves to enter Zalcano's prison.")
            return
        }
        telejump(dest, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.passBarrier(loc: BoundLocInfo) {
        if (!isWithinDistance(loc, 1)) {
            return
        }
        val north = player.coords.z < loc.coords.z
        if (north || player.attr[ZALCANO_SKIP_ENTRY_WARNING] == true) {
            telejump(if (north) BARRIER_SOUTH else BARRIER_NORTH, TeleportType.Exempt)
            return
        }
        mesbox(ENTRY_WARNING)
        val choice =
            choice3(
                ENTRY_YES,
                1,
                ENTRY_ALWAYS,
                2,
                ENTRY_NO,
                3,
                title = ENTRY_QUESTION,
            )
        when (choice) {
            1 -> telejump(BARRIER_NORTH, TeleportType.Exempt)
            2 -> {
                player.attr[ZALCANO_SKIP_ENTRY_WARNING] = true
                telejump(BARRIER_NORTH, TeleportType.Exempt)
            }
            3 -> return
        }
    }

    private suspend fun ProtectedAccess.peekBarrier(loc: BoundLocInfo) {
        if (!isWithinDistance(loc, 1)) {
            return
        }
        mesbox(manager.peekMessage())
    }

    private fun startMiningRock(player: Player, loc: BoundLocInfo) {
        if (!nearRock(player, loc.coords)) {
            return
        }
        val mining =
            player.attr[ZALCANO_MINING_ROCK] != null &&
                player.softTimerMap.remainingCycles(ROCK_MINING_TIMER, mapClock.cycle) > 0
        player.attr[ZALCANO_MINING_ROCK] = loc.coords
        if (mining) {
            return
        }
        player.attr[ZALCANO_MINING_TILE] = player.coords
        player.softTimer(ROCK_MINING_TIMER, 1)
    }

    private fun mineRockTick(player: Player) {
        val base = player.attr[ZALCANO_MINING_ROCK]
        val tile = player.attr[ZALCANO_MINING_TILE]
        if (
            base == null ||
            tile == null ||
            !player.isSlotAssigned ||
            player.isBusy2 ||
            player.coords != tile ||
            !nearRock(player, base)
        ) {
            stopMiningRock(player)
            return
        }
        if (player.inv.isFull()) {
            launcher.launch(player) { mesbox(FULL_TEPHRA_MESSAGE) }
            stopMiningRock(player)
            return
        }
        val pickaxe =
            Mining.findPickaxe(player)
                ?: run {
                    player.mes("You need a pickaxe to mine this rock.")
                    stopMiningRock(player)
                    return
                }
        val pickaxeType = ServerCacheManager.getItem(pickaxe.id) ?: return
        val animName =
            zalcanoMiningAnim(pickaxeType)
                ?: run {
                    player.mes("You need a pickaxe to mine this rock.")
                    stopMiningRock(player)
                    return
                }
        player.anim(animName)
        player.spam("You swing your pick at the rock.")
        val glowing = arena.isGlowing(base)
        val chance = if (glowing) GLOWING_TEPHRA_CHANCE else TEPHRA_CHANCE
        if (random.randomDouble() < chance) {
            val count = if (glowing && random.randomDouble() < GLOWING_EXTRA_CHANCE) 2 else 1
            var mined = 0
            repeat(count) {
                if (player.inv.isFull()) {
                    return@repeat
                }
                val added =
                    player.invAdd(
                        player.inv,
                        TEPHRA.internalName,
                        count = 1,
                        strict = false,
                    )
                if (added.failure) {
                    return@repeat
                }
                player.statAdvance(
                    "stat.mining",
                    ROCK_MINING_XP * xpMods.get(player, "stat.mining"),
                )
                mined++
            }
            if (mined > 0) {
                player.spam("You manage to mine some tephra.")
                if (random.of(TEPHRA_SHARD_RATE) == 0) {
                    player.invAdd(
                        player.inv,
                        CRYSTAL_SHARD,
                        count = random.of(1, 3),
                        strict = false,
                    )
                    player.mes("You get a crystal shard.")
                }
            }
            if (player.inv.isFull()) {
                launcher.launch(player) { mesbox(FULL_TEPHRA_MESSAGE) }
                stopMiningRock(player)
                return
            }
        }
        player.softTimer(ROCK_MINING_TIMER, Mining.pickaxeActionDelay(pickaxe, random))
    }

    private fun stopMiningRock(player: Player) {
        val mining = player.attr[ZALCANO_MINING_ROCK] != null
        player.attr.remove(ZALCANO_MINING_ROCK)
        player.attr.remove(ZALCANO_MINING_TILE)
        player.clearSoftTimer(ROCK_MINING_TIMER)
        if (mining) {
            player.resetAnim()
        }
    }

    private fun nearRock(player: Player, base: CoordGrid): Boolean =
        player.coords.level == base.level &&
            player.coords.x in base.x - 1..base.x + 3 &&
            player.coords.z in base.z - 1..base.z + 3

    private fun zalcanoMiningAnim(pickaxe: ItemServerType): String? =
        ZALCANO_MINING_ANIMS[pickaxe.internalName]
            ?: pickaxe.paramOrNull(params.skill_anim)?.internalName

    private suspend fun ProtectedAccess.refineTephra(loc: BoundLocInfo) {
        if (!isWithinDistance(loc, 1)) {
            return
        }
        var refined = false
        while (player.isSlotAssigned && isWithinDistance(loc, 1)) {
            if (invDel(inv, TEPHRA.internalName, 1).failure) {
                break
            }
            if (invAdd(inv, REFINED_TEPHRA.internalName, count = 1, strict = false).failure) {
                invAdd(inv, TEPHRA.internalName, count = 1, strict = false)
                mes("You don't have enough inventory space.")
                return
            }
            anim("seq.zalcano_furnace")
            spam("You heat the tephra in the furnace and smelt it down into a refined lump.")
            statAdvance("stat.smithing", 10.0)
            refined = true
            delay(1)
        }
        if (!refined) {
            mes("You have no tephra to refine.")
        }
    }

    private suspend fun ProtectedAccess.imbueTephra(loc: BoundLocInfo) {
        if (!isWithinDistance(loc, 1)) {
            return
        }
        var imbued = false
        while (player.isSlotAssigned && isWithinDistance(loc, 1)) {
            if (invDel(inv, REFINED_TEPHRA.internalName, 1).failure) {
                break
            }
            if (invAdd(inv, IMBUED_TEPHRA.internalName, count = 1, strict = false).failure) {
                invAdd(inv, REFINED_TEPHRA.internalName, count = 1, strict = false)
                mes("You don't have enough inventory space.")
                return
            }
            anim("seq.zalcano_runecraft")
            spam("You bind the altar's power into some refined tephra.")
            statAdvance("stat.runecrafting", 5.0)
            imbued = true
            delay(1)
        }
        if (!imbued) {
            mes("You have no refined tephra to imbue.")
        }
    }

    private suspend fun org.rsmod.api.player.protect.ProtectedAccess.useTephraOnBoss(
        npc: org.rsmod.game.entity.Npc,
        objId: Int,
        slot: Int,
    ) {
        if (npc !== manager.boss || objId != IMBUED_TEPHRA.id || manager.phase != Phase.Armoured) {
            return
        }
        if (!manager.canThrow(player) || !manager.inThrowRange(player, npc)) {
            return
        }
        if (invDel(inv, IMBUED_TEPHRA.internalName, 1, slot = slot).failure) {
            return
        }
        lastTephraMessage()
        manager.throwTephra(player, npc, manager.isOnBlueSymbol(player))
    }

    private fun ProtectedAccess.lastTephraMessage() {
        val remaining =
            invTotal(inv, IMBUED_TEPHRA.internalName) +
                invTotal(worn, IMBUED_TEPHRA.internalName)
        if (remaining == 0) {
            mes("That was your last one!")
        }
    }

    private companion object {
        private const val AREA = "area.zalcano_prison"
        private const val SONG_OF_THE_ELVES = "song_of_the_elves"

        private const val ENTRY_WARNING =
            "Zalcano's Prison is a dangerous environment and dying within will<br>" +
                "not be considered a safe death. Are you sure you wish to enter?"
        private const val ENTRY_QUESTION = "Are you sure you wish to enter?"
        private const val ENTRY_YES = "Yes."
        private const val ENTRY_ALWAYS = "Yes, and don't ask again."
        private const val ENTRY_NO = "No."

        private const val GLOWING_TEPHRA_CHANCE = 0.5
        private const val GLOWING_EXTRA_CHANCE = 0.3
        private const val TEPHRA_CHANCE = 0.12
        private const val TEPHRA_SHARD_RATE = 65
        private const val ROCK_MINING_XP = 35.2
        private const val ROCK_MINING_TIMER = "timer.zalcano_rock_mine"
        private const val FULL_TEPHRA_MESSAGE =
            "Your inventory is too full to hold any more tephra."
        private const val CRYSTAL_SHARD = "obj.prif_crystal_shard"

        private val ZALCANO_MINING_ANIMS =
            mapOf(
                "obj.bronze_pickaxe" to "seq.human_mining_zalcano_bronze_pickaxe",
                "obj.iron_pickaxe" to "seq.human_mining_zalcano_iron_pickaxe",
                "obj.steel_pickaxe" to "seq.human_mining_zalcano_steel_pickaxe",
                "obj.black_pickaxe" to "seq.human_mining_zalcano_black_pickaxe",
                "obj.mithril_pickaxe" to "seq.human_mining_zalcano_mithril_pickaxe",
                "obj.adamant_pickaxe" to "seq.human_mining_zalcano_adamant_pickaxe",
                "obj.rune_pickaxe" to "seq.human_mining_zalcano_rune_pickaxe",
                "obj.dragon_pickaxe" to "seq.human_mining_zalcano_dragon_pickaxe",
                "obj.dragon_pickaxe_pretty" to "seq.human_mining_zalcano_dragon_pickaxe_pretty",
                "obj.zalcano_pickaxe" to "seq.human_mining_zalcano_zalcano_pickaxe",
                "obj.infernal_pickaxe" to "seq.human_mining_zalcano_infernal_pickaxe",
                "obj.3a_pickaxe" to "seq.human_mining_zalcano_3a_pickaxe",
                "obj.crystal_pickaxe" to "seq.human_mining_zalcano_crystal_pickaxe",
            )

        private val PRISON_ARRIVAL = CoordGrid(3033, 6068)
        private val PRIF_ARRIVAL = CoordGrid(3283, 6058)
        private val BARRIER_NORTH = CoordGrid(3033, 6061)
        private val BARRIER_SOUTH = CoordGrid(3033, 6063)

        private val TEPHRA =
            ServerCacheManager.getItem("obj.zalcano_ore".asRSCM(RSCMType.OBJ))
                ?: error("Missing obj type: obj.zalcano_ore")

        private val REFINED_TEPHRA =
            ServerCacheManager.getItem("obj.zalcano_refined_ore".asRSCM(RSCMType.OBJ))
                ?: error("Missing obj type: obj.zalcano_refined_ore")

        private val IMBUED_TEPHRA =
            ServerCacheManager.getItem("obj.zalcano_imbued_ore".asRSCM(RSCMType.OBJ))
                ?: error("Missing obj type: obj.zalcano_imbued_ore")
    }
}
