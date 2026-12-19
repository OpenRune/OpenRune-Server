package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseThievingLvl
import org.rsmod.api.player.stat.thievingLvl
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * The Thieving room (the creature keeper's), from tsps `Thieving.ChambersOfXeric.js`.
 *
 * Wiki: opening a chest is tried every tick (39% at Thieving 1 to 61% at 99, +21% with a lockpick
 * or hair clip). Chests hold 1 to Thieving/25 grubs (2 at least from 95); three hold poison (1-3
 * to anyone beside), one holds psykk bats (one per raider, 5-25) once. The corrupted scavenger
 * needs 16 grubs per raider (30 solo); each grub put in the trough pays 115 points up to
 * max(4500, total Thieving / 6 x 150). Fed, it sleeps and leaves each raider a batch of
 * mushrooms, juice and cicely. rsprox captures: it eats an eighth of the trough every 3 ticks,
 * with headbar 7 for its hunger; hatched chests lock again 11-15 ticks later.
 */
class ThievingRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private enum class Chest {
        Grubs,
        Poison,
        Bats,
    }

    private val chests = HashMap<CoordGrid, Chest>()
    private val opened = HashSet<CoordGrid>()
    private var batsLeft = 1
    private var poisonLeft = POISON_CHESTS
    private var scavenger: Npc? = null
    private var blocked: List<CoordGrid> = emptyList()
    private var trough: BoundLocInfo? = null
    private var troughGrubs = 0
    private var needed = 0
    private var eaten = 0
    private var hunger = 0
    private var ticks = 0
    private var fed = false
    private var grubPoints = 0

    override fun load() {
        val room = record ?: return
        val (x, z) = SCAVENGERS[room.variant]
        scavenger = spawnNpc(SCAVENGER, tile(x, z, SIZE), scale = false)?.also { npc ->
            blocked = (0 until SIZE).flatMap { dx -> (0 until SIZE).map { dz -> npc.coords.translate(dx, dz) } }
            for (at in blocked) deps.collision.add(at.x, at.z, at.level, CollisionFlag.BLOCK_WALK)
        }
        needed = if (raid.scale == 1) SOLO_GRUBS else GRUBS_PER_RAIDER * raid.scale
        pointsCap = maxOf(MIN_POINTS_CAP, raid.players.sumOf { it.baseThievingLvl } / 6 * 150)
    }

    override fun combatPoints(): Int = 0

    override fun passRefusal(player: Player): String? =
        if (fed) null else "You need to feed the corrupted scavenger to pass to the next room."

    override fun tick() {
        val npc = scavenger ?: return
        if (fed) return
        val fill = maxOf(0, (HUNGER_WIDTH * (needed - eaten) + needed / 2) / maxOf(1, needed))
        npc.showHeadbar(Headbar.fromNoSource(HUNGER_BAR, HUNGER_BAR, fill, fill, 0, 0))
        if (ticks++ % EAT_EVERY != 0) return
        if (troughGrubs > 0) {
            val amount = maxOf(1, troughGrubs / TROUGH_SHARE)
            troughGrubs -= amount
            eaten += amount
            hunger = 0
            npc.anim(EAT_ANIM)
            if (troughGrubs <= 0) trough?.let { deps.locRepo.change(it, TROUGH, Int.MAX_VALUE) }
            if (eaten >= needed) {
                npc.showHeadbar(Headbar.fromNoSource(HUNGER_BAR, HUNGER_BAR, 0, 0, 0, 0))
                fallAsleep(npc)
            }
            return
        }
        hunger += EAT_EVERY
        if (hunger >= HUNGER_TICKS && eaten > 0) eaten--
    }

    private fun fallAsleep(npc: Npc) {
        fed = true
        complete()
        for (at in blocked) deps.collision.remove(at.x, at.z, at.level, CollisionFlag.BLOCK_WALK)
        val room = record ?: return
        val (bedX, bedZ) = BEDS[room.variant]
        later(1) {
            val left = npc.coords
            for (player in raiders()) {
                for ((obj, count) in CLEAR_REWARD) raids.objRepo.add(obj, left, SHARE_DURATION, receiver = player, count = count)
            }
            npc.walk(tile(bedX, bedZ, SIZE))
        }
        later(YAWN) {
            if (!npc.isSlotAssigned) return@later
            npc.say("Yawwwwwn!")
            npc.anim(YAWN_ANIM)
            soundAt(npc.coords, YAWN_SOUND, radius = 5, delay = 10)
        }
        later(ASLEEP) {
            val type = ServerCacheManager.getNpc(ASLEEP_NPC.asRSCM(RSCMType.NPC)) ?: return@later
            if (npc.isSlotAssigned) npc.transmog(type, Int.MAX_VALUE)
        }
        later(SNORE) { snore(npc) }
    }

    private fun snore(npc: Npc) {
        if (!npc.isSlotAssigned) return
        npc.spotanim(SNORE_GFX)
        soundAt(npc.coords, SNORE_SOUND, radius = 8)
        later(SNORE_EVERY) { snore(npc) }
    }

    fun deposit(access: ProtectedAccess, loc: BoundLocInfo) {
        if (fed) {
            access.mes("That's not going to help now.")
            return
        }
        val held = access.player.inv.count(GRUBS)
        if (held <= 0) {
            access.mes("You need some cavern grubs to feed the scavenger.")
            return
        }
        if (access.invDel(access.player.inv, GRUBS, held).failure) return
        val amount = minOf(GRUB_CAP, held)
        access.anim(DEPOSIT_ANIM)
        soundAt(access.player.coords, DEPOSIT_SOUND, radius = 5)
        troughGrubs += amount
        trough = loc
        later(1) { if (troughGrubs > 0) trough?.let { deps.locRepo.change(it, TROUGH_FULL, Int.MAX_VALUE) } }
        val points = maxOf(0, minOf(pointsCap - grubPoints, amount * POINTS_PER_GRUB))
        grubPoints += points
        if (points > 0) raids.addPoints(raid, access.player, points)
    }

    /** One opening attempt a tick until a chest opens, as the Wiki has it. */
    suspend fun openChest(access: ProtectedAccess, loc: BoundLocInfo) {
        val player = access.player
        while (true) {
            if (loc.coords in opened) {
                access.mes("The chest is already opened.")
                return
            }
            if (player.inv.isFull() && player.inv.count(GRUBS) <= 0) {
                access.mesbox("You wouldn't have space to take anything from the chest.")
                return
            }
            access.anim(OPEN_ANIM)
            val lockpick = LOCKPICKS.any { player.inv.count(it) > 0 }
            if (deps.random.of(0, CHANCE_SCALE - 1) < openChance(player.thievingLvl, lockpick)) {
                access.delay(1)
                open(access, loc)
                return
            }
            access.delay(1)
        }
    }

    private fun kindOf(at: CoordGrid): Chest =
        chests.getOrPut(at) {
            val left = maxOf(1, chestCount() - chests.size)
            val roll = deps.random.of(0, left - 1)
            when {
                roll < batsLeft -> Chest.Bats.also { batsLeft-- }
                roll < batsLeft + poisonLeft -> Chest.Poison.also { poisonLeft-- }
                else -> Chest.Grubs
            }
        }

    private fun chestCount(): Int = CHEST_COUNTS[record?.variant ?: 0]

    private suspend fun open(access: ProtectedAccess, loc: BoundLocInfo) {
        val player = access.player
        if (loc.coords in opened) return
        when (kindOf(loc.coords)) {
            Chest.Bats -> {
                opened += loc.coords
                deps.locRepo.change(loc, CHEST_OPEN, Int.MAX_VALUE)
                val bats = raid.scale.coerceIn(MIN_BATS, MAX_BATS)
                access.soundSynth(BATS_SOUND)
                access.mes("The chest contained some nicely cooked bats.")
                access.invAdd(player.inv, PSYKK_BAT, bats)
                chests[loc.coords] = Chest.Grubs
            }
            Chest.Poison -> {
                soundAt(loc.coords, OPEN_SOUND, radius = 5)
                for (raider in raiders()) {
                    if (distance(raider.coords, player.coords) <= 1) raider.typeless(deps.random.of(1, 3))
                }
                access.soundSynth(POISON_SOUND)
                graphicAt(loc.coords, POISON_GFX)
                lock(loc, CHEST_OPEN, POISON_RELOCK)
            }
            Chest.Grubs -> {
                soundAt(loc.coords, OPEN_SOUND, radius = 5)
                val held = player.inv.count(GRUBS)
                if (held >= GRUB_CAP) {
                    access.mesbox("You don't have space to take any more grubs from the chest.")
                    return
                }
                val amount = minOf(grubsFound(player.thievingLvl), GRUB_CAP - held)
                if (access.invAdd(player.inv, GRUBS, amount).failure) return
                access.mes("Some cavern grubs have hatched; you take them.")
                access.statAdvance(THIEVING, GRUB_XP.getOrElse(amount - 1) { GRUB_XP.last() })
                lock(loc, CHEST_HATCHED, deps.random.of(RELOCK_MIN, RELOCK_MAX))
            }
        }
    }

    private fun lock(loc: BoundLocInfo, into: String, ticks: Int) {
        opened += loc.coords
        deps.locRepo.change(loc, into, ticks)
        later(ticks) { opened -= loc.coords }
    }

    private fun grubsFound(level: Int): Int {
        val rolled = deps.random.of(0, level / 25)
        return maxOf(if (level >= 95) 2 else 1, rolled)
    }

    fun searchKeeper(access: ProtectedAccess) {
        val inv = access.player.inv
        if (inv.isFull()) {
            access.mes("You need some more free space to search the body.")
            return
        }
        if (inv.count(JOURNAL) > 0) {
            access.mes("You already have a journal.")
            return
        }
        if (access.invAdd(inv, JOURNAL).failure) return
        access.mes("You find the creature keeper's journal.")
    }

    companion object {
        const val CHEST_CLOSED = "loc.raids_thievingchest_closed"
        const val TROUGH = "loc.raids_thievingchest_foodtrough_empty"
        const val TROUGH_FULL = "loc.raids_thievingchest_foodtrough_full"
        const val KEEPER = "loc.raids_thievingchest_creaturekeeper"
        const val GRUBS = "obj.raids_thievingchest_grubs"
        val LOCKPICKS = listOf("obj.lockpick", "obj.kr_hairclip")
        private const val CHEST_OPEN = "loc.raids_thievingchest_open"
        private const val CHEST_HATCHED = "loc.raids_thievingchest_eggs_hatched"
        private const val SCAVENGER = "npc.raids_thievingchest_beast_active"
        private const val ASLEEP_NPC = "npc.raids_thievingchest_beast_sleeping"
        private const val JOURNAL = "obj.raids_thievingchest_book"
        private const val PSYKK_BAT = "obj.raids_bat6_cooked"
        private const val THIEVING = "stat.thieving"
        private const val SIZE = 2
        private const val GRUB_CAP = 28
        private const val POINTS_PER_GRUB = 115
        private const val MIN_POINTS_CAP = 4500
        private const val SOLO_GRUBS = 30
        private const val GRUBS_PER_RAIDER = 16
        private const val HUNGER_TICKS = 100
        private const val HUNGER_BAR = 7
        private const val HUNGER_WIDTH = 100
        private const val EAT_EVERY = 3
        private const val TROUGH_SHARE = 8
        private const val YAWN = 7
        private const val ASLEEP = 14
        private const val SNORE = 21
        private const val SNORE_EVERY = 8
        private const val POISON_CHESTS = 3
        private const val MIN_BATS = 5
        private const val MAX_BATS = 25
        private const val RELOCK_MIN = 11
        private const val RELOCK_MAX = 15
        private const val POISON_RELOCK = 10
        private const val SHARE_DURATION = 6000
        private const val CHANCE_SCALE = 10000
        private const val EAT_ANIM = "seq.raids_thievingchests_eat"
        private const val YAWN_ANIM = "seq.raids_thievingchests_tired"
        private const val OPEN_ANIM = "seq.human_openchest"
        private const val DEPOSIT_ANIM = "seq.human_pickuptable"
        private const val YAWN_SOUND = "synth.howl1"
        private const val SNORE_SOUND = "synth.troll_snore"
        private const val SNORE_GFX = "spotanim.troll_zeds"
        private const val POISON_GFX = "spotanim.shilomist"
        private const val OPEN_SOUND = "synth.chest_open"
        private const val POISON_SOUND = "synth.swamp_gas"
        private const val BATS_SOUND = "synth.found_gem"
        private const val DEPOSIT_SOUND = "synth.dream_squish_illusive"

        /**
         * rsprox captures (tsps) show 60 XP for 2 grubs and 73.3 for 3 on a 15x world; 1 grub's is
         * tsps's guess. Kept here at the base rate.
         */
        private val GRUB_XP = listOf(40.0 / 15, 60.0 / 15, 73.3 / 15, 73.3 / 15)

        private val CLEAR_REWARD =
            listOf("obj.raids_stinkhorn_mushroom" to 5, "obj.raids_endarkened_juice" to 5, "obj.raids_cicely" to 4)

        /** Cache: the chests in each version of the room. */
        private val CHEST_COUNTS = listOf(64, 66, 74)

        /** Cache tiles by version (tsps): the scavenger's south-west tile and its bed. */
        private val SCAVENGERS = listOf(3271 to 5390, 3318 to 5397, 3350 to 5397)
        private val BEDS = listOf(3271 to 5393, 3321 to 5397, 3350 to 5394)

        /** Wiki (Mod Ash): 39% at 1 to 61% at 99, +21% with a lockpick; out of [CHANCE_SCALE]. */
        fun openChance(level: Int, lockpick: Boolean): Int {
            val clamped = level.coerceIn(1, 99)
            return 3900 + (clamped - 1) * 2200 / 98 + if (lockpick) 2100 else 0
        }
    }
}
