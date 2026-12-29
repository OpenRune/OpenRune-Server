package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.enums.HunterEnums.hunter_pearl_shop_prices
import org.rsmod.api.enums.HunterEnums.hunter_radas_blessing_chances
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerShopEvents
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpWorn1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.shops.Shops
import org.rsmod.api.shops.operation.ShopOperationMap
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.hunter.HunterAerialFishRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class AerialFishingScript
@Inject
constructor(
    private val shops: Shops,
    private val shopOps: ShopOperationMap,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
    private val npcList: NpcList,
    private val clock: MapClock,
    private val random: GameRandom,
    private val xpMods: XpModifiers,
    private val lootTracker: HunterLootTracker,
) : PluginScript() {
    private val fishes: List<HunterAerialFishRow> =
        HunterAerialFishRow.all().sortedByDescending { it.roll }
    private val prices: Map<Int, Int?> =
        hunter_pearl_shop_prices.associate { it.key.id to it.value }
    private val blessings: Map<Int, Int?> =
        hunter_radas_blessing_chances.associate { it.key.id to it.value }

    override fun ScriptContext.startup() {
        shopOps.costOf(CURRENCY) { type -> prices[type.id] ?: type.cost.coerceAtLeast(1) }
        onOpNpc1(ALRY) { startDialogue(it.npc) { alry() } }
        onOpNpc3(ALRY) { openShop() }
        onOpNpc4(ALRY) { startDialogue(it.npc) { getBird() } }
        onEvent<PlayerShopEvents.Bought> {
            if (shop.currency == CURRENCY) CollectionLog.grant(player, item.id, count)
        }
        for (spot in listOf(SPOT, FRENZIED_SPOT)) {
            onOpNpc1(spot) { send(it.npc) }
            onApNpc1(spot) {
                val near = isWithinDistance(it.npc, RANGE)
                val inSight = near && lineOfSight(player.coords, it.npc.coords)
                if (inSight) send(it.npc) else apRange(RANGE)
            }
        }
        onEvent<NpcStateEvents.Create> {
            if (npc.isType(SPOT)) {
                npc.noneMode()
                npc.lifecycleDelCycle = clock.cycle + random.of(SPOT_MIN_TICKS, SPOT_MAX_TICKS)
            }
        }
        onEvent<NpcStateEvents.Delete> { if (npc.isType(SPOT) && npc.respawns) replaceSpot() }
        for (glove in GLOVES) {
            onOpWorn1(glove) { mes("You should speak to Alry to get this removed safely.") }
        }
        for (knife in KNIVES) {
            for (fish in fishes) onOpHeldU(knife, fish.fish.internalName) { cut(fish) }
        }
        onPlayerQueueWithArgs<Flight>(RETURN_QUEUE) { land(it.args) }
        onPlayerQueueWithArgs<HunterAerialFishRow>(CUT_QUEUE) {
            if (KNIVES.any { it in inv }) cut(it.args)
        }
        onPlayerLogin { if (EMPTY_GLOVE in player.worn) player.wearGlove(BIRD_GLOVE) }
    }

    private fun npcType(name: String) =
        checkNotNull(ServerCacheManager.getNpc(name.asRSCM(RSCMType.NPC)))

    private fun replaceSpot() {
        val shore = SPOT_SHORES[random.of(SPOT_SHORES.size)]
        val free = shore.filter { npcRepo.findAll(it).none() }
        npcRepo.add(Npc(SPOT, free[random.of(free.size)]), Int.MAX_VALUE)
    }

    private fun ProtectedAccess.openShop() {
        shops.open(
            player = player,
            title = SHOP_TITLE,
            shopInv = SHOP_INV,
            buyPercentage = 0.0,
            sellPercentage = 100.0,
            changePercentage = 0.0,
            currency = CURRENCY,
        )
    }

    private fun wearsGlove(player: Player): Boolean = GLOVES.any { it in player.worn }

    private fun Player.wearGlove(glove: String?) {
        for (slot in worn.indices) if (GLOVES.any { worn[slot].isType(it) }) worn[slot] = null
        if (glove != null) worn[Wearpos.RightHand.slot] = InvObj(glove)
        rebuildAppearance()
    }

    private suspend fun Dialogue.alry() {
        if (wearsGlove(player)) {
            chatPlayer(neutral, "Hello again.")
            chatNpc(neutral, "Ah, it's you. How are you finding things?")
            chatPlayer(neutral, "It certainly is a challenge...")
            chatNpc(neutral, "Yes, your type do often seem to underestimate it! Are you finished?")
            val tench = GOLDEN_TENCH in player.inv
            val choice =
                if (tench) {
                    choice3(
                        "Not yet. I think I'll keep trying.", 1,
                        "Yeah, I'll try again another time.", 2,
                        "I found this big fish...", 3,
                    )
                } else {
                    choice2(
                        "Not yet. I think I'll keep trying.", 1,
                        "Yeah, I'll try again another time.", 2,
                    )
                }
            when (choice) {
                1 -> {
                    chatPlayer(neutral, "Not yet. I think I'll keep trying.")
                    chatNpc(neutral, "Just come back and let me know when you get tired!")
                }
                2 -> {
                    chatPlayer(neutral, "I'll try again another time.")
                    access.returnGlove()
                }
                else -> goldenTench()
            }
            return
        }
        chatPlayer(neutral, "Hello there.")
        chatNpc(neutral, "What brings you to these parts, stranger?")
        val tench = GOLDEN_TENCH in player.inv
        val choice =
            if (tench) {
                choice5(
                    "What is this place?", 1,
                    "Could I have a go with your bird?", 2,
                    "What's in the sack?", 3,
                    "I found this big fish...", 4,
                    "About feeding the bird...", 5,
                )
            } else {
                choice4(
                    "What is this place?", 1,
                    "Could I have a go with your bird?", 2,
                    "What's in the sack?", 3,
                    "About feeding the bird...", 5,
                )
            }
        when (choice) {
            1 -> {
                chatPlayer(quiz, "What is this place?")
                chatNpc(
                    neutral,
                    "I suppose it is a little different to the places your type are used " +
                        "to...",
                )
                chatNpc(
                    neutral,
                    "This is my humble little hideaway! Plenty of fish around to sustain a man " +
                        "like me, with the help of my trusty cormorant.",
                )
                chatPlayer(quiz, "A bird helps you to fish?")
                chatNpc(
                    happy,
                    "Sure she does! I haven't used a rod in years, just send her out to the " +
                        "waters and she takes care of it for me!",
                )
                val go =
                    choice2(
                        "Could I have a go with your bird?", true,
                        "I don't think that's for me.", false,
                    )
                if (go) {
                    getBird()
                } else {
                    chatPlayer(neutral, "I don't think that's for me... I'll leave that to you.")
                    chatNpc(
                        neutral,
                        "No surprises there! Your type never have been cut out for it.",
                    )
                }
            }
            2 -> getBird()
            3 -> {
                chatPlayer(quiz, "What's in the sack?")
                chatNpc(happy, "Oh, this? This is my trusty old fish sack!")
                chatPlayer(quiz, "Fish sack?")
                chatNpc(
                    neutral,
                    "Yeah, fish sack! I might sell you one if you've found any of those " +
                        "pearls around here.",
                )
                if (choice2("Let's take a look.", true, "No thanks.", false)) {
                    access.openShop()
                } else {
                    chatPlayer(neutral, "No thanks.")
                }
            }
            4 -> goldenTench()
            else -> feeding()
        }
    }

    private suspend fun Dialogue.getBird() {
        chatPlayer(quiz, "Could I have a go with your bird?")
        if (player.stat(FISHING) < FISHING_LEVEL || player.stat(HUNTER) < HUNTER_LEVEL) {
            chatNpc(
                neutral,
                "These birds can be a lot of work... I'm not sure you could handle them, let " +
                    "alone to catch a fish!",
            )
            access.mes(
                "You need $FISHING_LEVEL Fishing and $HUNTER_LEVEL Hunter to go aerial " +
                    "fishing.",
            )
            return
        }
        chatNpc(neutral, "I don't know, I doubt that your type's up to the task...")
        chatNpc(happy, "But it would be quite the amusing sight. Go on!")
        if (HAND_SLOTS.any { player.worn[it] != null }) {
            chatNpc(
                neutral,
                "You're going to need to free up your hands first, though. Nothing in or on " +
                    "your hands.",
            )
            return
        }
        chatNpc(
            neutral,
            "I'll keep an eye on you and make sure you don't have too much trouble with her!",
        )
        access.takeBird()
    }

    private fun ProtectedAccess.takeBird() {
        if (HAND_SLOTS.any { player.worn[it] != null }) return
        player.wearGlove(BIRD_GLOVE)
    }

    private suspend fun Dialogue.goldenTench() {
        chatPlayer(neutral, "I found this big fish...")
        chatNpc(
            happy,
            "Now that is a biggun! How she managed to wrangle one like that I'll never know.",
        )
        chatNpc(
            neutral,
            "If you don't want it, I could take it off your hands for a few of those pearls!",
        )
        chatPlayer(quiz, "I'm interested... How many pearls are we talking?")
        chatNpc(neutral, "I'll give you a hundred pearls for it. What do you say?")
        val title = "Trade in your golden tench for 100 molch pearls?"
        if (!choice2("It's a deal.", true, "No thanks.", false, title = title)) {
            chatPlayer(neutral, "No thanks.")
            chatNpc(neutral, "Well, let me know if you change your mind.")
            return
        }
        val keep =
            choice2(
                "No, keep the tench.", true,
                "Yes, exchange the golden tench.", false,
                title = "Are you REALLY sure?",
            )
        if (keep) {
            chatPlayer(neutral, "On seconds thoughts, I'd rather keep it.")
            chatNpc(neutral, "As you wish.")
            return
        }
        chatPlayer(happy, "It's a deal.")
        if (!access.sellTench()) return
        chatNpc(happy, "Pleasure doing business with you!")
    }

    private fun ProtectedAccess.sellTench(): Boolean =
        player
            .invTransaction(inv) {
                val target = select(inv)
                delete(target, GOLDEN_TENCH.asRSCM(RSCMType.OBJ), 1)
                add(target, PEARL.asRSCM(RSCMType.OBJ), TENCH_PEARLS)
            }
            .success

    private suspend fun Dialogue.feeding() {
        chatPlayer(quiz, "About feeding the bird... Do I have to cut up the fish for it?")
        chatNpc(neutral, "Yes, she likes her food chopped up.")
        chatPlayer(quiz, "But she could eat them whole in a pinch?")
        chatNpc(neutral, "I suppose, but you wouldn't want me to catch you feeding her that way.")
        if (vars[WHOLE_FISH_PAID] == 0) {
            if (player.inv.count(PEARL) < WHOLE_FISH_COST) {
                chatPlayer(neutral, "Of course, I'd never do such a thing.")
                mesbox("You could bargain better if you had some pearls.")
                return
            }
            chatPlayer(neutral, "What if I were to... Sweeten the deal.")
            mesbox("You flash a handful of pearls.")
            chatNpc(happy, "I do like pearls...")
            chatNpc(neutral, "I'll do it for 20 of them.")
            if (!choice2("Yes", true, "No", false, title = "Pay 20 pearls?")) {
                chatPlayer(neutral, "I'm afraid that's a little too steep for me.")
                chatNpc(angry, "Then get out of my sight!")
                return
            }
            chatPlayer(neutral, "Here you go.")
            if (!access.payWholeFish()) return
        }
        val on = choice2("Yes", true, "No", false, title = "Feed the cormorant whole fish?")
        VarPlayerIntMapSetter.set(player, WHOLE_FISH_TOGGLE, if (on) 1 else 0)
    }

    private fun ProtectedAccess.payWholeFish(): Boolean {
        if (vars[WHOLE_FISH_PAID] == 1) return true
        if (invDel(inv, PEARL, WHOLE_FISH_COST).failure) return false
        VarPlayerIntMapSetter.set(player, WHOLE_FISH_PAID, 1)
        return true
    }

    private fun ProtectedAccess.returnGlove() {
        player.clearQueue(RETURN_QUEUE)
        player.wearGlove(null)
    }

    private fun ProtectedAccess.send(spot: Npc) {
        if (BIRD_GLOVE !in player.worn || !spot.isSlotAssigned || !spot.isVisible) return
        if (!hasBait()) {
            mes("You need some fish offcuts or king worms to reward your cormorant.")
            return
        }
        faceEntitySquare(spot)
        player.wearGlove(EMPTY_GLOVE)
        val frenzied = spot.isVisType(FRENZIED_SPOT)
        val returned = fly(spot.coords)
        val ticks = if (frenzied) FRENZY_CATCH_TICKS else returned / CLIENT_CYCLES_PER_TICK
        player.queue(RETURN_QUEUE, ticks, Flight(spot.uid, spot.coords, frenzied))
    }

    private fun ProtectedAccess.hasBait(): Boolean =
        BAITS.any { it in inv } || vars[WHOLE_FISH_TOGGLE] == 1

    private fun ProtectedAccess.fly(spot: CoordGrid): Int {
        val tiles = (player.coords.chebyshevDistance(spot) - 1).coerceAtLeast(0)
        val flight = tiles * FLIGHT_TILE_CYCLES
        val arrival = FLIGHT_START + flight
        val departure = arrival + FLIGHT_TURN
        val returned = departure + flight
        spotanim("spotanim.aerial_fishing_launch", height = GLOVE_HEIGHT)
        val out =
            ProjAnim(
                spotanim = "spotanim.aerial_fishing_travel".asRSCM(RSCMType.SPOTANIM),
                startHeight = GLOVE_HEIGHT,
                endHeight = 0,
                startTime = FLIGHT_START,
                endTime = arrival,
                angle = FLIGHT_ANGLE,
                progress = 0,
                sourceIndex = 0,
                targetIndex = 0,
                startCoord = player.coords,
                endCoord = spot,
            )
        worldRepo.projAnim(out)
        spotanimMap(
            worldRepo,
            "spotanim.aerial_fishing_splash",
            spot,
            delay = arrival - SPLASH_LEAD,
        )
        worldRepo.projAnim(
            out.copy(
                startHeight = 0,
                endHeight = GLOVE_HEIGHT,
                startTime = departure,
                endTime = returned,
                targetIndex = -(player.slotId + 1),
                startCoord = spot,
                endCoord = player.coords,
            )
        )
        return returned
    }

    private fun ProtectedAccess.land(flight: Flight) {
        if (EMPTY_GLOVE !in player.worn) return
        catchFish()
        val spot = flight.spot.resolve(npcList)
        if (flight.frenzied) {
            val stays = spot != null && spot.isVisType(FRENZIED_SPOT)
            if (stays && isWithinDistance(flight.coords, RANGE) && hasBait()) {
                fly(flight.coords)
                val countsThisTick = if (player.queueList.isNotEmpty) 1 else 0
                player.queue(RETURN_QUEUE, FRENZY_CATCH_TICKS + countsThisTick, flight)
                return
            }
        } else if (spot != null && spot.transmog == null && random.of(FRENZY_CHANCE) == 0) {
            spot.transmog(npcType(FRENZIED_SPOT), Int.MAX_VALUE)
            spot.lifecycleDelCycle = clock.cycle + 1 + FRENZY_TICKS
        }
        player.wearGlove(BIRD_GLOVE)
    }

    private fun ProtectedAccess.catchFish() {
        val fishing = player.stat(FISHING)
        val hunter = player.stat(HUNTER)
        val skill = (fishing * 2 + hunter) / 3
        val roll = random.of(skill.coerceAtLeast(1))
        val fish =
            fishes.firstOrNull {
                roll >= it.roll && fishing >= it.fishingLevel && hunter >= it.hunterLevel
            } ?: fishes.last()
        val fed = feed()
        val tench = random.of(GOLDEN_TENCH_RATE) == 0
        val goldenTench = ServerCacheManager.getItem(GOLDEN_TENCH)
        val type = if (tench) checkNotNull(goldenTench) else fish.fish
        val caught = if (tench) GOLDEN_TENCH else fish.fish.internalName
        val flakes = SPIRIT_FLAKES in inv && inv.freeSpace() >= 2
        val fishingXp = fish.fishingXpTenths / 10.0 * xpMods.get(player, FISHING)
        val award =
            awardSkillingProduct(
                SkillingProduct(
                    player = player,
                    skill = FISHING,
                    item = caught,
                    experience = fishingXp,
                    source = SkillingProductSource.Fishing(type),
                )
            )
        var kept = if (tench) 1 else 0
        if (award == SkillingAwardResult.Success) {
            if (flakes) invDel(inv, SPIRIT_FLAKES, 1)
            kept = 1 + rollExtra(caught, flakes)
            if (!fed && !tench && invDel(inv, caught, 1).success) kept--
        } else {
            statAdvance(FISHING, fishingXp)
            if (tench) invAddOrDrop(objRepo, GOLDEN_TENCH)
        }
        statAdvance(HUNTER, fish.hunterXpTenths / 10.0 * xpMods.get(player, HUNTER))
        if (tench) {
            CollectionLog.grant(player, GOLDEN_TENCH)
            val message = if (vars[WHOLE_FISH_TOGGLE] == 1) TENCH_SAVED else TENCH_BROUGHT
            mes("<col=ff0000>$message</col>")
        }
        val pearl = random.of(pearlChance(skill)) == 0
        if (pearl) invAddOrDrop(objRepo, PEARL)
        val loot = buildList {
            if (kept > 0) add(caught to kept)
            if (pearl) add(PEARL to 1)
        }
        if (loot.isNotEmpty()) lootTracker.track(player, LOOT_SOURCE, loot, LOOT_KIND)
    }

    internal fun pearlChance(skill: Int): Int = (100 - (skill - 10) * 38 / 59).coerceAtLeast(1)

    private fun ProtectedAccess.rollExtra(caught: String, flakes: Boolean): Int {
        val blessing = player.worn.firstNotNullOfOrNull { obj -> obj?.let { blessings[it.id] } } ?: 0
        val flakesChance = if (flakes) SPIRIT_FLAKES_CHANCE else 0
        val chance = flakesChance + blessing
        if (chance == 0 || inv.isFull()) return 0
        val roll = random.of(100)
        if (roll >= chance || invAdd(inv, caught, 1).failure) return 0
        val source = if (roll < flakesChance) "The spirit flakes" else "Rada's blessing"
        spam("$source enabled you to catch an extra fish.")
        return 1
    }

    private fun ProtectedAccess.feed(): Boolean {
        if (invDel(inv, KING_WORM, 1).success) return true
        val offcut = OFFCUTS.firstOrNull { it in inv }
        if (offcut != null) {
            val catches = vars[OFFCUT_CATCHES] + 1
            val eaten =
                catches >= OFFCUT_CATCHES_MAX ||
                    (catches >= OFFCUT_CATCHES_MIN && random.of(2) == 0)
            if (eaten) invDel(inv, offcut, 1)
            VarPlayerIntMapSetter.set(player, OFFCUT_CATCHES, if (eaten) 0 else catches)
            return true
        }
        if (vars[WHOLE_FISH_TOGGLE] == 0) return false
        val whole = fishes.firstOrNull { it.fish.internalName in inv } ?: return false
        return invDel(inv, whole.fish.internalName, 1).success
    }

    private fun ProtectedAccess.cut(fish: HunterAerialFishRow) {
        player.clearWeakQueue(CUT_QUEUE)
        if (invReplace(inv, fish.fish.internalName, 1, FISH_OFFCUTS).failure) return
        statAdvance(COOKING, fish.cookingXpTenths / 10.0 * xpMods.get(player, COOKING))
        spam("You cut the fish into offcuts.")
        val next = (listOf(fish) + fishes).firstOrNull { it.fish.internalName in inv } ?: return
        player.weakQueue(CUT_QUEUE, CUT_TICKS + 1, next)
    }

    private class Flight(val spot: NpcUid, val coords: CoordGrid, val frenzied: Boolean)

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val FISHING = "stat.fishing"
        const val COOKING = "stat.cooking"
        const val FISHING_LEVEL = 43
        const val HUNTER_LEVEL = 35
        const val ALRY = "npc.fishing_npc_angler"
        const val SPOT = "npc.fishing_spot_aerial"
        const val FRENZIED_SPOT = "npc.fishing_spot_aerial_large"
        const val SHOP_INV = "inv.aerial_fishing_pearl_shop"
        const val SHOP_TITLE = "Alry the Angler's Angling Accessories"
        const val CURRENCY = "currency.molch_pearl"
        const val BIRD_GLOVE = "obj.aerial_fishing_gloves_bird"
        const val EMPTY_GLOVE = "obj.aerial_fishing_gloves_no_bird"
        val GLOVES = listOf(BIRD_GLOVE, EMPTY_GLOVE)
        val HAND_SLOTS = listOf(Wearpos.RightHand.slot, Wearpos.LeftHand.slot, Wearpos.Hands.slot)
        val KNIVES = listOf("obj.knife", "obj.fletching_knife")
        const val KING_WORM = "obj.king_worm"
        const val FISH_OFFCUTS = "obj.brut_fish_cuts"
        val OFFCUTS = listOf(FISH_OFFCUTS, "obj.sailing_fine_fish_offcuts")
        val BAITS = OFFCUTS + KING_WORM
        const val PEARL = "obj.aerial_fishing_pearl"
        const val GOLDEN_TENCH = "obj.golden_tench"
        const val TENCH_BROUGHT = "The cormorant has brought you a very strange tench."
        const val TENCH_SAVED =
            "The cormorant is about to eat a strange tench before you quickly yank it out of " +
                "its mouth."
        const val SPIRIT_FLAKES = "obj.spirit_flakes"
        const val WHOLE_FISH_TOGGLE = "varbit.aerial_fishing_whole_fish_toggle"
        const val WHOLE_FISH_PAID = "varbit.aerial_fishing_whole_fish_toggle_paid"
        const val OFFCUT_CATCHES = "varp.aerial_fishing_offcut_catches"
        const val RETURN_QUEUE = "queue.hunter_aerial_return"
        const val CUT_QUEUE = "queue.hunter_aerial_cut"
        const val CUT_TICKS = 2
        val SPOT_SHORES =
            listOf(
                shore(1353..1358, 3625..3640),
                shore(1377..1382, 3625..3640),
                shore(1353..1382, 3619..3624),
            )
        const val SPOT_MIN_TICKS = 10
        const val SPOT_MAX_TICKS = 19
        const val CLIENT_CYCLES_PER_TICK = 30
        const val GLOVE_HEIGHT = 150
        const val FLIGHT_ANGLE = 10
        const val FLIGHT_START = 24
        const val FLIGHT_TILE_CYCLES = 8
        const val FLIGHT_TURN = 17
        const val SPLASH_LEAD = 5
        const val LOOT_SOURCE = 97
        const val LOOT_KIND = 9
        const val RANGE = 8
        const val FRENZY_CHANCE = 50
        const val FRENZY_TICKS = 28
        const val FRENZY_CATCH_TICKS = 3
        const val TENCH_PEARLS = 100
        const val WHOLE_FISH_COST = 20
        const val GOLDEN_TENCH_RATE = 20_000
        const val SPIRIT_FLAKES_CHANCE = 50
        const val OFFCUT_CATCHES_MIN = 3
        const val OFFCUT_CATCHES_MAX = 4

        private fun shore(xs: IntRange, zs: IntRange): List<CoordGrid> =
            xs.flatMap { x -> zs.map { z -> CoordGrid(x, z) } }
    }
}
