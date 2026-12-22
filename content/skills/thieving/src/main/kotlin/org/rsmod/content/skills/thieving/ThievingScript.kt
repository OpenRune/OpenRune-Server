package org.rsmod.content.skills.thieving

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import java.util.Locale
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.events.skilling.SkillingByproduct
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.hands
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.skillCanBeCaught
import org.rsmod.api.player.stat.skillNeedsSpace
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.table.thieving.ThievingPickpocketRow
import org.rsmod.api.table.thieving.ThievingStallRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.content.skills.thieving.ThievingEquipment.DARK_KEBBIT_FUR
import org.rsmod.content.skills.thieving.ThievingEquipment.DODGY_NECKLACE
import org.rsmod.content.skills.thieving.ThievingEquipment.GLOVES_OF_SILENCE
import org.rsmod.content.skills.thieving.ThievingEquipment.breakDodgyNecklace
import org.rsmod.content.skills.thieving.ThievingEquipment.degradeGlovesOfSilence
import org.rsmod.content.skills.thieving.ThievingEquipment.repairGlovesOfSilence
import org.rsmod.content.skills.thieving.ThievingEquipment.tryDodgyNecklace
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ThievingScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val dropRegistry: DropTableRegistry,
    private val petRewards: PetRewards,
    private val invisibleLevels: InvisibleLevels,
    private val clock: MapClock,
    private val config: ServerConfig,
) : PluginScript() {
    private val restockingUntil = HashMap<CoordGrid, Int>()
    private var lootTrackerEventId = 0

    override fun ScriptContext.startup() {
        for (stall in ThievingStallRow.all()) {
            val loc = stall.loc.internalName
            val table =
                dropRegistry.forLoc(loc) ?: error("No stall drop table registered for '$loc'.")
            onOpLoc2(loc) { stealFromStall(it.loc, stall, table) }
        }
        onOpLoc2(KELDAGRIM_CLOTHES_STALL) {
            mes("You don't really see anything you'd want to steal from this stall.")
        }
        StallTheft.bindOwners(ThievingStallRow.all())
        onPlayerLogin { if (StallTheft.isRefusing(player)) player.startLockoutTimer() }
        onPlayerSoftTimer(StallTheft.TIMER) {
            if (StallTheft.countDown(player)) player.startLockoutTimer()
        }
        val bound = HashSet<Int>()
        for (target in ThievingPickpocketRow.all()) {
            val table = target.dropTable()
            for (type in target.pickpocketTypes()) {
                if (bound.add(type.id)) {
                    onPickpocketOp(type, target, table)
                }
            }
        }
        onOpHeld3(GLOVES_OF_SILENCE) { mes(ThievingEquipment.glovesCondition(player)) }
        onOpWorn2(GLOVES_OF_SILENCE) { mes(ThievingEquipment.glovesCondition(player)) }
        onOpHeldU(DARK_KEBBIT_FUR, GLOVES_OF_SILENCE) { repairGlovesOfSilence(it.secondSlot) }
        onOpHeld3(DODGY_NECKLACE) { mes(ThievingEquipment.dodgyCondition(player)) }
        onOpHeld4(DODGY_NECKLACE) { breakDodgyNecklace(it.slot) }
        onOpWorn2(DODGY_NECKLACE) { mes(ThievingEquipment.dodgyCondition(player)) }
        for (target in ThievingPickpocketRow.all().distinctBy { it.pouchObj }) {
            val pouch = target.pouchObj ?: continue
            onOpHeld1(pouch) { openPouches(pouch, target.pouchCoins, all = true) }
            onOpHeld2(pouch) { openPouches(pouch, target.pouchCoins, all = false) }
        }
    }

    private fun ThievingPickpocketRow.dropTable(): ThievingDropTable =
        dropRegistry.forPickpocket(lootTable)
            ?: error("No pickpocket drop table registered for '$lootTable'.")

    private fun ScriptContext.onPickpocketOp(
        type: NpcServerType,
        target: ThievingPickpocketRow,
        table: ThievingDropTable,
    ) {
        when (target.op) {
            1 ->
                onProtectedEvent<NpcEvents.Op1>(type.id) {
                    pickpocket(it.npc, it.type, target, table)
                }
            3 ->
                onProtectedEvent<NpcEvents.Op3>(type.id) {
                    pickpocket(it.npc, it.type, target, table)
                }
            else -> error("Unsupported pickpocket op${target.op} for ${target.lootTable}.")
        }
    }

    private suspend fun ProtectedAccess.stealFromStall(
        loc: BoundLocInfo,
        stall: ThievingStallRow,
        table: ThievingDropTable,
    ) {
        if (player.isFrozen) return
        arriveDelay()
        faceLoc(loc)
        if (stat(THIEVING) < stall.level) {
            mes("You need to be level ${stall.level} to steal from this stall.")
            return
        }
        if (!stocked(loc, stall)) return
        val loot =
            player.rollDrops(table).map { (drop, obj) -> LootDrop(obj, drop.rollCount(random)) }
        if (!player.addLoot(inv, loot, commit = false) && player.skillNeedsSpace(THIEVING)) {
            mes(NO_SPACE)
            return
        }
        stall.attemptMessage?.let { mes(it, ChatType.Spam) }
        val spotter = if (player.skillCanBeCaught(THIEVING)) findSpotter(stall) else null
        if (spotter != null) {
            caughtAtStall(spotter, stall)
            return
        }
        anim(STALL_SEQ)
        soundSynth(PICK_SYNTH)
        delay(1)
        // Another thief can empty the stall during that tick; only the first one gets paid.
        if (!stocked(loc, stall)) return
        val source = SkillingProductSource.StallThieving(loc)
        val awarded = awardLoot(loot, stall.experience, source) ?: return
        for (drop in awarded.loot) {
            CollectionLog.grant(player, drop.obj, drop.count)
            mes("You steal ${describe(drop.obj, drop.count)}.", ChatType.Spam)
        }
        trackStallLoot(loc, awarded.loot)
        refuseOwners(stall)
        petRewards.rollSkillingPet(player, ROCKY, THIEVING, stall.rockyChance)
        if (awarded.depletes) {
            restock(loc, stall)
        }
        repeatStallTheft(loc, stall)
    }

    /**
     * Re-opens the stall the player is standing at, timed to its restock: an emptied stall cannot
     * be robbed again, and its stocked loc is not even there to click while it is out. Nothing
     * routes, since they never left. Being spotted, filling up or walking away all return before
     * this and end the run.
     */
    private suspend fun ProtectedAccess.repeatStallTheft(
        loc: BoundLocInfo,
        stall: ThievingStallRow,
    ) {
        if (!config.gameplay.autoStallTheft) return
        delay(stall.restockTicks + 1)
        opLoc2(loc)
    }

    private class Awarded(val loot: List<LootDrop>, val depletes: Boolean)

    private fun ProtectedAccess.awardLoot(
        loot: List<LootDrop>,
        experience: Double,
        source: SkillingProductSource,
    ): Awarded? {
        val main = loot.firstOrNull()
        if (main == null) {
            statAdvance(THIEVING, experience)
            return Awarded(emptyList(), depletes = true)
        }
        val product =
            SkillingProduct(
                player = player,
                skill = THIEVING,
                item = main.obj,
                count = main.count,
                experience = experience,
                source = source,
                byproducts = loot.drop(1).map { SkillingByproduct(it.obj, it.count) },
            )
        if (!awardThieved(product)) return null
        val awarded =
            listOf(LootDrop(product.item, product.count)) +
                product.byproducts.map { LootDrop(it.item, it.count) }
        return Awarded(awarded, product.depletes)
    }

    private fun ProtectedAccess.awardThieved(product: SkillingProduct): Boolean {
        val result = awardSkillingProduct(product)
        if (result == SkillingAwardResult.InventoryFull) {
            mes(NO_SPACE)
        }
        return result == SkillingAwardResult.Success
    }

    private fun ProtectedAccess.findSpotter(stall: ThievingStallRow): Npc? {
        val owners = stall.owners.mapTo(HashSet()) { it.id }
        val guards = stall.guards.mapTo(HashSet()) { it.id }
        return npcRepo
            .findAll(ZoneKey.from(player.coords), zoneRadius = 1)
            .filter { it.coords.level == player.coords.level }
            .filter { it.coords.chebyshevDistance(player.coords) <= SPOT_RANGE }
            .filter { npc ->
                when (npc.type.id) {
                    in owners -> lineOfSight(npc.coords, player.coords)
                    in guards -> lineOfWalk(player.coords, npc.coords)
                    else -> false
                }
            }
            .minByOrNull { it.coords.chebyshevDistance(player.coords) }
    }

    private fun ProtectedAccess.caughtAtStall(spotter: Npc, stall: ThievingStallRow) {
        spotter.say(CAUGHT_SHOUT)
        val guards = stall.guards.mapTo(HashSet()) { it.id }
        val guard =
            if (spotter.type.id in guards) {
                spotter
            } else {
                npcRepo
                    .findAll(ZoneKey.from(player.coords), zoneRadius = 1)
                    .filter { it.type.id in guards }
                    .minByOrNull { it.coords.chebyshevDistance(player.coords) }
            }
        guard?.opPlayer2(player, aiPlayerInteractions)
    }

    private fun ProtectedAccess.refuseOwners(stall: ThievingStallRow) {
        if (stall.owners.isEmpty()) return
        StallTheft.lock(player, stall)
        player.startLockoutTimer()
    }

    private fun Player.startLockoutTimer() {
        if (softTimerMap.remainingCycles(StallTheft.TIMER, clock.cycle) == 0) {
            softTimer(StallTheft.TIMER, StallTheft.MINUTE_TICKS)
        }
    }

    private fun ProtectedAccess.stocked(loc: BoundLocInfo, stall: ThievingStallRow): Boolean =
        if (stall.emptyLoc != null) {
            locRepo.findLoc(loc.coords, stall.loc.internalName)
        } else {
            restockingUntil.getOrDefault(loc.coords, 0) <= mapClock
        }

    private fun ProtectedAccess.restock(loc: BoundLocInfo, stall: ThievingStallRow) {
        val emptyLoc = stall.emptyLoc
        if (emptyLoc != null) {
            locRepo.change(loc, emptyLoc.internalName, stall.restockTicks)
        } else {
            restockingUntil[loc.coords] = mapClock + stall.restockTicks
        }
    }

    private suspend fun ProtectedAccess.pickpocket(
        npc: Npc,
        type: NpcServerType,
        target: ThievingPickpocketRow,
        table: ThievingDropTable,
    ) {
        if (player.isFrozen) {
            mes("You're still stunned.", ChatType.Spam)
            return
        }
        val owner = pocketOwner(type, target)
        if (stat(THIEVING) < target.level) {
            mes("You need to be level ${target.level} to pickpocket $owner.")
            return
        }
        if (type.canBeKnockedOut) {
            if (npc.isUnconscious) {
                pickpocketUnconscious(npc, type, target, owner)
                return
            }
            if (npc.isFightingBack) {
                mes("You can't pickpocket $owner during combat.")
                return
            }
            npc.calmDown()
        }
        val pouch = target.pouchObj
        if (pouch != null && inv.count(pouch) >= ThievingEquipment.pouchLimit(player)) {
            mes("You need to empty your coin pouches before you can continue pickpocketing.")
            return
        }
        val double = random.of(100) < ThievingEquipment.rogueDoubleChance(player)
        val loot = rollPickpocketLoot(table, target, double)
        val subject = type.internalName
        if (
            !player.addLoot(inv, loot, commit = false) &&
                player.skillNeedsSpace(THIEVING, subject)
        ) {
            mes(NO_SPACE)
            return
        }
        faceEntitySquare(npc)
        mes("You attempt to pick $owner's pocket.", ChatType.Spam)
        delay(1)
        if (!npc.isSlotAssigned) return
        val rates = ThievingEquipment.rates(player, target.successLow, target.successHigh)
        val knockOutOnly = target.successHigh == 0
        val stolen =
            !knockOutOnly && statRandom(THIEVING, rates.low, rates.high, invisibleLevels, subject)
        if (!stolen) {
            if (rates.glovesApplied) {
                degradeGlovesOfSilence()
            }
            failPickpocket(npc, target, owner)
            return
        }
        val source = SkillingProductSource.Pickpocketing(npc)
        val awarded = awardLoot(loot, target.experience, source) ?: return
        awarded.loot.forEach { CollectionLog.grant(player, it.obj, it.count) }
        mes("You pick $owner's pocket.", ChatType.Spam)
        anim(PICKPOCKET_SEQ)
        trackPickpocketLoot(type, awarded.loot)
        if (double) {
            mes("Your rogue clothing allows you to steal twice as much loot!", ChatType.Spam)
        }
        if (target.hotPocketDamage > 0 && player.hands?.isType(ICE_GLOVES) != true) {
            queueHit(delay = 1, type = HitType.Typeless, damage = target.hotPocketDamage)
        }
        petRewards.rollSkillingPet(player, ROCKY, THIEVING, target.rockyChance)
        repeatPickpocket(npc, target)
    }

    private suspend fun ProtectedAccess.pickpocketUnconscious(
        npc: Npc,
        type: NpcServerType,
        target: ThievingPickpocketRow,
        owner: String,
    ) {
        faceEntitySquare(npc)
        anim(PICK_UNCONSCIOUS_SEQ)
        delay(1)
        if (!npc.isSlotAssigned) return
        val coins = LootDrop(COINS, random.of(target.pouchCoins))
        val double = random.of(100) < ThievingEquipment.rogueDoubleChance(player)
        val loot = if (double) coins.doubled(pouch = null) { 0 } else listOf(coins)
        val source = SkillingProductSource.Pickpocketing(npc)
        val awarded = awardLoot(loot, target.experience, source) ?: return
        mes("You pick $owner's pocket.", ChatType.Spam)
        trackPickpocketLoot(type, awarded.loot)
        if (double) {
            mes("Your rogue clothing allows you to steal twice as much loot!", ChatType.Spam)
        }
        petRewards.rollSkillingPet(player, ROCKY, THIEVING, target.rockyChance)
        publish(PlayerActivityEvent(player, "unconscious_pickpocket:${type.name}"))
        if (npc.isUnconscious) repeatPickpocket(npc, target)
    }

    /**
     * Re-issues the op the player used, so the engine walks them back to the target and runs this
     * handler again two ticks after the last theft. Every refusal above returns before this, which
     * is what ends the run: a stun, a full inventory, a pouch cap or the target leaving.
     */
    private fun ProtectedAccess.repeatPickpocket(npc: Npc, target: ThievingPickpocketRow) {
        if (!config.gameplay.autoPickpocket || !npc.isSlotAssigned) return
        if (target.op == 1) opNpc1(npc) else opNpc3(npc)
    }

    private fun ProtectedAccess.rollPickpocketLoot(
        table: ThievingDropTable,
        target: ThievingPickpocketRow,
        double: Boolean,
    ): List<LootDrop> {
        val loot = mutableListOf<LootDrop>()
        for ((drop, obj) in player.rollDrops(table)) {
            val rolled = LootDrop(obj, drop.rollCount(random))
            loot +=
                if (double && drop.clue == null) {
                    rolled.doubled(target.pouchObj) {
                        target.rogueBonusCoins ?: random.of(target.pouchCoins)
                    }
                } else {
                    listOf(rolled)
                }
        }
        return loot
    }

    private fun ProtectedAccess.trackPickpocketLoot(type: NpcServerType, loot: List<LootDrop>) {
        val eventId = nextLootTrackerEventId()
        val npcId = type.id
        ClientScripts.lootTrackerAddNpcSource(player, npcId, eventId, THIEVING_LOOT_SOURCE)
        soundSynth(PICK_SYNTH)
        for (drop in loot) {
            val obj = drop.obj.asRSCM(RSCMType.OBJ)
            ClientScripts.lootTrackerAddLoot(player, npcId, eventId, obj, drop.count)
        }
    }

    private fun ProtectedAccess.trackStallLoot(loc: BoundLocInfo, loot: List<LootDrop>) {
        val eventId = nextLootTrackerEventId()
        ClientScripts.lootTrackerAddLocSource(player, loc.id, eventId, THIEVING_LOOT_SOURCE)
        for (drop in loot) {
            val obj = drop.obj.asRSCM(RSCMType.OBJ)
            ClientScripts.lootTrackerAddLocLoot(player, loc.id, eventId, obj, drop.count)
        }
    }

    private fun nextLootTrackerEventId(): Int {
        lootTrackerEventId = if (lootTrackerEventId == Int.MAX_VALUE) 1 else lootTrackerEventId + 1
        return lootTrackerEventId
    }

    private fun ProtectedAccess.openPouches(pouch: String, coins: IntRange, all: Boolean) {
        val count = if (all) inv.count(pouch) else 1
        if (count == 0) return
        val total = (1..count).sumOf { random.of(coins).toLong() }
        if (total > Int.MAX_VALUE) {
            mes(NO_SPACE)
            return
        }
        val product =
            SkillingProduct(
                player = player,
                skill = THIEVING,
                item = COINS,
                count = total.toInt(),
                grantsExperience = false,
                source = SkillingProductSource.CoinPouchOpening(pouch),
                inputs = listOf(SkillingInput(pouch, count)),
            )
        if (!awardThieved(product)) return
        val message =
            if (all) {
                val amount = String.format(Locale.US, "%,d", total)
                "You open all of the pouches and receive a total of $amount coins."
            } else {
                "You open the coin pouch."
            }
        mes(message, ChatType.Spam)
        soundSynth(COINS_SYNTH)
    }

    private suspend fun ProtectedAccess.failPickpocket(
        npc: Npc,
        target: ThievingPickpocketRow,
        owner: String,
    ) {
        mes("You fail to pick $owner's pocket.", ChatType.Spam)
        if (player.vars[SHADOW_VEIL_ACTIVE] == 1 && random.of(100) < SHADOW_VEIL_CHANCE) {
            mes("Your attempt to steal goes unnoticed.", ChatType.Spam)
            return
        }
        if (tryDodgyNecklace()) return
        npc.say(target.caughtShout)
        npc.facePlayer(player)
        try {
            stun(target.stunTicks)
            delay(1)
            spotanim(STUN_SPOTANIM, height = STUN_SPOTANIM_HEIGHT)
            anim(STUN_BLOCK_SEQ)
            soundSynth(STUN_SYNTH)
            queueHit(
                source = npc,
                delay = 1,
                type = HitType.Typeless,
                damage = random.of(target.stunDamage),
            )
            delay(1)
            mes("You've been stunned!", ChatType.Spam)
        } finally {
            if (npc.faceEntity.playerSlot == player.slotId) {
                npc.resetFaceEntity()
            }
        }
    }

    private fun ProtectedAccess.stun(ticks: Int) {
        player.frozen = true
        player.routeDestination.clear()
        // The freeze starts a tick before the stun spotanim; stun times count from the spotanim.
        player.timer(FREEZE_TIMER, ticks + 1)
    }

    private fun describe(obj: String, count: Int): String {
        val name = ServerCacheManager.getItem(obj)?.name ?: obj
        val lower = name.replaceFirstChar { it.lowercase() }
        if (count > 1) return "$count x $lower"
        val article = if (lower.first() in "aeiou") "an" else "a"
        return "$article $lower"
    }

    private companion object {
        const val THIEVING = "stat.thieving"
        const val SPOT_RANGE = 5
        const val KELDAGRIM_CLOTHES_STALL = "loc.dwarf_market_clothes"
        const val SHADOW_VEIL_ACTIVE = "varbit.arceuus_shadow_veil_active"
        const val SHADOW_VEIL_CHANCE = 15
        const val CAUGHT_SHOUT = "Hey! Get your hands off there!"
        const val STALL_SEQ = "seq.human_pickuptable"
        const val PICKPOCKET_SEQ = "seq.human_pickpocket"
        const val PICK_UNCONSCIOUS_SEQ = "seq.human_pickupfloor"
        const val PICK_SYNTH = "synth.pick"
        const val COINS_SYNTH = "synth.coins"
        const val THIEVING_LOOT_SOURCE = 6
        const val STUN_SPOTANIM = "spotanim.stunned_thieving"
        const val STUN_SPOTANIM_HEIGHT = 124
        const val STUN_BLOCK_SEQ = "seq.human_unarmedblock"
        const val STUN_SYNTH = "synth.stunned"
        const val FREEZE_TIMER = "timer.combat_freeze"
        const val COINS = "obj.coins"
        const val NO_SPACE = "You don't have enough inventory space."
        const val ROCKY = "obj.skillpetthieving"
        const val ICE_GLOVES = "obj.ice_gloves"
    }
}
