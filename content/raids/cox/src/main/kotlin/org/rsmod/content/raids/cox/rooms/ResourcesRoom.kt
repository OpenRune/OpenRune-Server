package org.rsmod.content.raids.cox.rooms

import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.baseHunterLvl
import org.rsmod.api.player.stat.farmingLvl
import org.rsmod.api.player.stat.fishingLvl
import org.rsmod.api.player.stat.hunterLvl
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.layout.CoxRoomType
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.type.getOrNull
import org.rsmod.map.CoordGrid

/**
 * The resource rooms, from tsps `Resources.ChambersOfXeric.js`: fishing (with its cave snake) in
 * room A, bats in room B and herb patches in both.
 *
 * Wiki: fish need a fishing rod and cave worms; one of the three spots hides a cave snake that
 * bites and steals food, and it moves now and then. Bats need a butterfly net, or 99 Hunter.
 * Herbs (golpar 27, buchu 39, noxifer 55 Farming; 4/6/12 XP to plant, 10/15/30 to pick) grow in
 * 30 seconds and come out grimy. Not on the Wiki (tsps' guesses, to check in game): the snake
 * moves every 50 ticks or after 10 rises and bites 3-6; catch chances; the patch's three lives.
 */
class ResourcesRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private class Patch(val herb: Herb, var loc: LocInfo, var stage: Int = 0, var lives: Int = PATCH_LIVES)

    private val patches = HashMap<CoordGrid, Patch>()
    private val planting = HashSet<CoordGrid>()
    private var spotIndex = 0
    private var fishingSpot: CoordGrid? = null
    private var snakeSpot: CoordGrid? = null
    private var ticks = 0
    private var rises = 0
    private var snake: Npc? = null
    private var batType: Bat = BATS.first()

    override fun load() {
        val room = record ?: return
        if (room.type == CoxRoomType.ResourcesB) loadBats() else moveSnake(deps.random.of(0, 2))
    }

    override fun combatPoints(): Int = 0

    private fun loadBats() {
        val room = record ?: return
        val hunter = raid.players.maxOfOrNull { it.baseHunterLvl } ?: 1
        val allowed = BATS.filter { it.level <= hunter }.takeLast(3).ifEmpty { listOf(BATS.first()) }
        batType = allowed[deps.random.of(0, allowed.size - 1)]
        val spots = BAT_SPOTS[room.variant]
        repeat(minOf(3, 2 + raid.scale / 8)) {
            val (x, z) = spots[deps.random.of(0, spots.size - 1)]
            spawnNpc(batType.npc, tile(x, z), scale = false)
        }
    }

    private fun moveSnake(index: Int) {
        val room = record ?: return
        spotIndex = index
        fishingSpot = FISHING_SPOTS[room.variant][index].let { (x, z) -> tile(x, z) }
        snakeSpot = SNAKE_SPOTS[room.variant][index].let { (x, z) -> tile(x, z) }
    }

    override fun tick() {
        if (fishingSpot == null) return
        if (++ticks >= SNAKE_MOVE_TICKS || rises >= SNAKE_MAX_RISES) {
            ticks = 0
            rises = 0
            val others = (0..2).filter { it != spotIndex }
            moveSnake(others[deps.random.of(0, others.size - 1)])
        }
    }

    private fun riseSnake() {
        if (snake != null) return
        val at = snakeSpot ?: return
        rises++
        val spawned = spawnNpc(SNAKE, at.translate(-1, -1), scale = false) ?: return
        snake = spawned
        spawned.anim(SNAKE_RISE)
        later(SNAKE_BITE_AT) { bite() }
        later(SNAKE_DIVE_AT) {
            if (spawned.isSlotAssigned) spawned.anim(SNAKE_DIVE)
            later(2) {
                removeNpc(spawned)
                snake = null
            }
        }
    }

    private fun bite() {
        val spot = fishingSpot ?: return
        for (player in livingRaiders()) {
            if (distance(player.coords, spot) > 1) continue
            player.typeless(deps.random.of(SNAKE_MIN_HIT, SNAKE_MAX_HIT))
            val food = FOOD.firstOrNull { player.inv.count(it) > 0 } ?: continue
            if (player.invDel(player.inv, food).failure) continue
            player.raidMessage("The snake stole some food off you!")
        }
    }

    suspend fun fish(access: ProtectedAccess, spot: CoordGrid) {
        val player = access.player
        if (RODS.none { player.inv.count(it) > 0 }) {
            access.mes("You need a fishing rod to fish here.")
            return
        }
        val type = FISH.last { it.level <= player.fishingLvl }
        access.anim(FISHING_ANIM)
        access.mes("You cast out your line...")
        while (true) {
            if (spot == fishingSpot) {
                riseSnake()
                access.mes("This seems like a very bad moment to fish here.")
                return
            }
            if (player.inv.isFull()) {
                access.mes("Your inventory is too full to do that.")
                return
            }
            if (player.inv.count(BAIT) <= 0) {
                access.mes("You need some suitable bait to catch these fish.")
                return
            }
            access.delay(FISHING_TICKS)
            if (spot == fishingSpot) continue
            access.anim(FISHING_ANIM)
            val chance = minOf(Math.round((player.fishingLvl - type.level) * 0.6).toInt() + 30, 70)
            if (deps.random.of(0, 99) >= chance) continue
            if (access.invDel(player.inv, BAIT, 1).failure) return
            access.invAdd(player.inv, type.item, 1)
            access.statAdvance("stat.fishing", type.xp)
        }
    }

    suspend fun catchBat(access: ProtectedAccess, bat: Npc) {
        val player = access.player
        val type = BATS.firstOrNull { bat.visType.isType(it.npc) } ?: return
        val netted = getOrNull(player.righthand)?.internalName in NETS
        if (!netted && player.baseHunterLvl < BAREHANDED_HUNTER) {
            access.mesbox("You need a butterfly net to catch these bats.")
            return
        }
        if (player.hunterLvl < type.level) {
            access.mes("You need a Hunter level of at least ${type.level} to catch this bat.")
            return
        }
        if (player.inv.isFull()) {
            access.mes("You need some free inventory space to catch the bat.")
            return
        }
        val chance = maxOf(MIN_BAT_CHANCE, ((306 * (player.hunterLvl - 1)) / 98 - 78) * 1000 / 255)
        val caught = deps.random.of(0, 999) < chance
        access.anim(if (caught) BAT_CAUGHT else BAT_MISSED)
        access.soundSynth(NET_SOUND)
        access.delay(1)
        val name = type.name
        if (!caught || !alive(bat)) {
            access.mes("You fail to catch the $name.")
            return
        }
        access.mes("You successfully catch the $name.")
        access.soundSynth(CAUGHT_SOUND)
        access.invAdd(player.inv, type.item, 1)
        access.statAdvance("stat.hunter", type.xp)
        val at = bat.coords
        removeNpc(bat)
        later(2) { spawnNpc(type.npc, at, scale = false) }
    }

    suspend fun plant(access: ProtectedAccess, loc: BoundLocInfo, seed: String) {
        val herb = HERBS.firstOrNull { it.seed == seed } ?: return
        val at = loc.coords
        if (patches[at] != null || at in planting) {
            access.mes("There are already herbs growing there!")
            return
        }
        if (access.player.farmingLvl < herb.level) {
            access.mes("You need a Farming level of at least ${herb.level} to plant ${herb.name} seeds.")
            return
        }
        if (access.player.inv.count(DIBBER) <= 0) {
            access.mes("You need a seed dibber to plant seeds.")
            return
        }
        planting += at
        access.anim(PLANT_ANIM)
        access.soundSynth(PLANT_SOUND)
        access.delay(1)
        planting -= at
        if (patches[at] != null || access.invDel(access.player.inv, herb.seed, 1).failure) return
        access.mes("You plant a ${herb.name} in the herb patch.")
        access.statAdvance("stat.farming", herb.plantXp)
        val bound = deps.locRepo.findExact(at, loc.shape) ?: return
        val patch = Patch(herb, change(bound, herb.stages[0]))
        patches[at] = patch
        grow(at, patch)
    }

    private fun change(loc: LocInfo, type: String): LocInfo {
        removeLoc(loc)
        return placeLoc(type, loc.coords, loc.angle.id, loc.shape)
    }

    private fun grow(at: CoordGrid, patch: Patch) {
        later(STAGE_TICKS) {
            if (patches[at] !== patch || patch.stage >= GROWN_STAGE) return@later
            patch.stage++
            patch.loc = change(patch.loc, patch.herb.stages[patch.stage])
            if (patch.stage < GROWN_STAGE) grow(at, patch)
        }
    }

    fun inspect(access: ProtectedAccess, at: CoordGrid) {
        access.mes("You inspect the herb patch...")
        val patch = patches[at]
        if (patch == null) {
            access.mes("This patch is currently empty. The soil looks to be imbued by a magical power, not many seeds would be capable of growing here.")
            return
        }
        val name = patch.herb.name
        val text =
            when (patch.stage) {
                0 -> "There's a freshly planted $name plant growing here."
                1 -> "There's a $name plant growing here."
                2 -> "There's a $name plant growing here. It looks to be about half-grown."
                3 -> "There's a $name plant growing here. It's almost ready for harvesting."
                else -> "There's a $name plant growing here. It's ready to be harvested."
            }
        access.mes(text)
    }

    suspend fun pick(access: ProtectedAccess, at: CoordGrid) {
        val patch = patches[at] ?: return
        val player = access.player
        if (player.farmingLvl < patch.herb.level) {
            access.mes("You need a Farming level of at least ${patch.herb.level} to harvest these herbs.")
            return
        }
        access.mes("You begin to harvest the herb patch.")
        while (patches[at] === patch && patch.lives > 0) {
            if (player.inv.isFull()) {
                access.mes("You don't have enough inventory space to do that.")
                return
            }
            access.anim(PICK_ANIM)
            access.delay(2)
            if (patches[at] !== patch) return
            access.soundSynth(PICK_SOUND)
            access.invAdd(player.inv, patch.herb.grimy, 1)
            access.statAdvance("stat.farming", patch.herb.pickXp)
            val keep = minOf(950, 650 + (player.farmingLvl - patch.herb.level) * 4)
            if (deps.random.of(0, 999) >= keep && --patch.lives <= 0) {
                empty(at, patch)
                access.mes("The herb patch is now empty.")
                return
            }
        }
    }

    suspend fun clear(access: ProtectedAccess, at: CoordGrid) {
        val patch = patches[at] ?: return
        val player = access.player
        if (player.farmingLvl < patch.herb.level) {
            access.mes("You need a Farming level of at least ${patch.herb.level} to clear ${patch.herb.name} patch.")
            return
        }
        if (player.inv.count(SPADE) <= 0) {
            access.mes("You need a spade to clear this patch.")
            return
        }
        access.anim(DIG_ANIM)
        access.soundSynth(DIG_SOUND)
        access.delay(1)
        if (patches[at] !== patch) return
        access.mes("You clear the patch...")
        raid.players.forEach { it.raidMessage("${player.displayName} has cleared the farming patch.") }
        empty(at, patch)
    }

    private fun empty(at: CoordGrid, patch: Patch) {
        patches.remove(at)
        change(patch.loc, EMPTY_PATCH)
    }

    class Herb(
        val name: String,
        val seed: String,
        val grimy: String,
        val level: Int,
        val plantXp: Double,
        val pickXp: Double,
        val stages: List<String>,
    )

    class Fish(val item: String, val level: Int, val xp: Double)

    class Bat(val npc: String, val name: String, val item: String, val level: Int, val xp: Double)

    companion object {
        const val EMPTY_PATCH = "loc.raids_patch_empty"
        const val BAIT = "obj.raids_fishingbait"
        const val DIBBER = "obj.dibber"
        const val SPADE = "obj.spade"
        const val SNAKE = "npc.raids_fishing_snake"
        private val RODS = listOf("obj.fishing_rod", "obj.fishingrod_pearl")
        private val NETS = listOf("obj.hunting_butterfly_net", "obj.ii_magic_butterfly_net")

        val HERBS =
            listOf(
                Herb(
                    "golpar", "obj.raids_seed_golpar", "obj.raids_grimy_golpar", 27, 4.0, 10.0,
                    listOf("loc.raids_patch_golpar_seed", "loc.raids_patch_golpar_growth1", "loc.raids_patch_golpar_growth2", "loc.raids_patch_golpar_growth3", "loc.raids_patch_golpar_fullygrown"),
                ),
                Herb(
                    "buchu", "obj.raids_seed_buchuleaf", "obj.raids_grimy_buchuleaf", 39, 6.0, 15.0,
                    listOf("loc.raids_patch_buchu_seed", "loc.raids_patch_buchu_growth1", "loc.raids_patch_buchu_growth2", "loc.raids_patch_buchu_growth3", "loc.raids_patch_buchu_fullygrown"),
                ),
                Herb(
                    "noxifer", "obj.raids_seed_noxifer", "obj.raids_grimy_noxifer", 55, 12.0, 30.0,
                    listOf("loc.raids_patch_noxifer_seed", "loc.raids_patch_noxifer_growth1", "loc.raids_patch_noxifer_growth2", "loc.raids_patch_noxifer_growth3", "loc.raids_patch_noxifer_fullygrown"),
                ),
            )
        val PATCH_LOCS: List<String> = listOf(EMPTY_PATCH) + HERBS.flatMap { it.stages }

        val FISH =
            listOf(
                Fish("obj.raids_fish0_raw", 1, 20.0),
                Fish("obj.raids_fish1_raw", 15, 23.0),
                Fish("obj.raids_fish2_raw", 30, 26.0),
                Fish("obj.raids_fish3_raw", 45, 29.0),
                Fish("obj.raids_fish4_raw", 60, 32.0),
                Fish("obj.raids_fish5_raw", 75, 35.0),
                Fish("obj.raids_fish6_raw", 90, 38.0),
            )

        val BATS =
            listOf(
                Bat("npc.raids_bat_0", "guanic bat", "obj.raids_bat0_raw", 1, 5.0),
                Bat("npc.raids_bat_1", "prael bat", "obj.raids_bat1_raw", 15, 9.0),
                Bat("npc.raids_bat_2", "giral bat", "obj.raids_bat2_raw", 30, 13.0),
                Bat("npc.raids_bat_3", "phluxia bat", "obj.raids_bat3_raw", 45, 17.0),
                Bat("npc.raids_bat_4", "kryket bat", "obj.raids_bat4_raw", 60, 21.0),
                Bat("npc.raids_bat_5", "murng bat", "obj.raids_bat5_raw", 75, 25.0),
                Bat("npc.raids_bat_6", "psykk bat", "obj.raids_bat6_raw", 90, 29.0),
            )

        private val FOOD =
            listOf(
                "obj.raids_fish0_cooked", "obj.raids_fish1_cooked", "obj.raids_fish2_cooked", "obj.raids_fish3_cooked",
                "obj.raids_fish4_cooked", "obj.raids_fish5_cooked", "obj.raids_fish6_cooked",
                "obj.raids_bat0_cooked", "obj.raids_bat1_cooked", "obj.raids_bat2_cooked", "obj.raids_bat3_cooked",
                "obj.raids_bat4_cooked", "obj.raids_bat5_cooked", "obj.raids_bat6_cooked",
            )

        private val BAT_SPOTS =
            listOf(
                listOf(3282 to 5463, 3288 to 5461, 3285 to 5457),
                listOf(3308 to 5455, 3301 to 5458, 3305 to 5462),
                listOf(3348 to 5455, 3344 to 5459, 3343 to 5464),
            )
        private val FISHING_SPOTS =
            listOf(
                listOf(3274 to 5457, 3280 to 5451, 3281 to 5454),
                listOf(3302 to 5459, 3308 to 5449, 3306 to 5461),
                listOf(3337 to 5453, 3345 to 5445, 3343 to 5461),
            )
        private val SNAKE_SPOTS =
            listOf(
                listOf(3275 to 5457, 3279 to 5451, 3280 to 5454),
                listOf(3302 to 5458, 3309 to 5449, 3306 to 5460),
                listOf(3338 to 5453, 3345 to 5446, 3343 to 5460),
            )

        private const val SNAKE_MOVE_TICKS = 50
        private const val SNAKE_MAX_RISES = 10
        private const val SNAKE_BITE_AT = 3
        private const val SNAKE_DIVE_AT = 5
        private const val SNAKE_MIN_HIT = 3
        private const val SNAKE_MAX_HIT = 6
        private const val SNAKE_RISE = "seq.royal_sea_snake_mother_emergeandstrike"
        private const val SNAKE_DIVE = "seq.royal_sea_snake_mother_death"
        private const val FISHING_TICKS = 4
        private const val FISHING_ANIM = "seq.human_fishing_casting"
        private const val BAREHANDED_HUNTER = 99
        private const val MIN_BAT_CHANCE = 100
        private const val BAT_CAUGHT = "seq.ii_human_net_throw_oldnet"
        private const val BAT_MISSED = "seq.ii_human_net_throw"
        private const val NET_SOUND = "synth.hunting_butterflynet"
        private const val CAUGHT_SOUND = "synth.bat_death"
        private const val PATCH_LIVES = 3
        private const val GROWN_STAGE = 4
        private const val STAGE_TICKS = 12
        private const val PLANT_ANIM = "seq.farming_seed_dibbing"
        private const val PLANT_SOUND = "synth.farming_dibbing"
        private const val PICK_ANIM = "seq.picking_low"
        private const val PICK_SOUND = "synth.pick"
        private const val DIG_ANIM = "seq.human_dig"
        private const val DIG_SOUND = "synth.digspade"
    }
}
