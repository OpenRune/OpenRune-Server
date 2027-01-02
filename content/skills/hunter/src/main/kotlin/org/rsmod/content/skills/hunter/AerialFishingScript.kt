package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import dtx.core.ArgMap
import dtx.rs.RSWeightedTable
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.enums.NamedEnums.fishing_extra_fish_chances
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerShopEvents
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.TrainingXpSource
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
import org.rsmod.api.table.hunter.HunterAerialShoreRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.quest.manager.QuestRequirements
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
import org.rsmod.api.invtx.set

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
    private val spotShores: List<List<CoordGrid>> = HunterAerialShoreRow.all().map(::tiles)
    private val bluegill = HunterAerialFishRow.getRow("dbrow.hunter_aerial_fish_bluegill")
    private val extraFishChances: Map<String, Int> =
        fishing_extra_fish_chances.filterValuesNotNull().associate { it.key.internalName to it.value }

    override fun ScriptContext.startup() {
        shopOps.costOf(CURRENCY) { it.cost.coerceAtLeast(1) }
        onOpNpc1(ALRY) { startDialogue(it.npc) { alry(it.npc) } }
        onOpNpc3(ALRY) { openShop(it.npc) }
        onOpNpc4(ALRY) { startDialogue(it.npc) { getBird() } }
        onEvent<PlayerShopEvents.Bought> {
            if (shop.currency == CURRENCY) CollectionLog.grant(player, item.id, count)
        }
        bindSpot(SPOT)
        bindSpot(FRENZIED_SPOT)
        onEvent<NpcStateEvents.Create> {
            if (npc.isType(SPOT)) {
                npc.noneMode()
                npc.lifecycleDelCycle = clock.cycle + random.of(SPOT_MIN_TICKS, SPOT_MAX_TICKS)
            }
        }
        onEvent<NpcStateEvents.Delete> { if (npc.isType(SPOT) && npc.respawns) replaceSpot() }
        onOpWorn1(BIRD_GLOVE) { refuseRemoval() }
        onOpWorn1(EMPTY_GLOVE) { refuseRemoval() }
        bindKnife(KNIFE)
        bindKnife(FLETCHING_KNIFE)
        onPlayerQueueWithArgs<Flight>(RETURN_QUEUE) { land(it.args) }
        onPlayerQueueWithArgs<HunterAerialFishRow>(CUT_QUEUE) {
            // UNVERIFIED: a knife that is only worn does not keep the cutting going (guess).
            if (KNIFE in inv || FLETCHING_KNIFE in inv) cut(it.args)
        }
        // UNVERIFIED: a login puts a bird that was out back on the glove (guess).
        onPlayerLogin { if (EMPTY_GLOVE in player.worn) player.wearGlove(BIRD_GLOVE) }
    }

    private fun ScriptContext.bindSpot(spot: String) {
        onOpNpc1(spot) { send(it.npc) }
        onApNpc1(spot) {
            val near = isWithinDistance(it.npc, RANGE)
            val inSight = near && lineOfSight(player.coords, it.npc.coords)
            if (inSight) send(it.npc) else apRange(RANGE)
        }
    }

    private fun ScriptContext.bindKnife(knife: String) {
        for (fish in fishes) onOpHeldU(knife, fish.fish.internalName) { cut(fish) }
    }

    private fun ProtectedAccess.refuseRemoval() {
        // UNVERIFIED: the words of this line (those Matthias has for the falconer's glove).
        mes("You should speak to Alry to get this removed safely.")
    }

    private fun npcType(name: String) =
        checkNotNull(ServerCacheManager.getNpc(name.asRSCM(RSCMType.NPC)))

    private fun replaceSpot() {
        // UNVERIFIED: one spot comes for each that goes, by shore, then by tile (recorded counts).
        val shore = spotShores[random.of(spotShores.size)]
        val free = shore.filter { npcRepo.findAll(it).none() }
        npcRepo.add(Npc(SPOT, free[random.of(free.size)]), Int.MAX_VALUE)
    }

    private fun tiles(shore: HunterAerialShoreRow): List<CoordGrid> =
        (shore.southWest.x..shore.northEast.x).flatMap { x ->
            (shore.southWest.z..shore.northEast.z).map { z -> CoordGrid(x, z) }
        }

    private fun ProtectedAccess.openShop(npc: Npc) {
        val trained =
            QuestRequirements.hasReached(player, BARBARIAN_TRAINING, ROD_LESSON, ROD_LESSON_COMPLETE)
        shops.open(player, npc, SHOP_TITLE, if (trained) TRAINED_SHOP_INV else SHOP_INV, CURRENCY)
    }

    private fun wearsGlove(player: Player): Boolean =
        BIRD_GLOVE in player.worn || EMPTY_GLOVE in player.worn

    private fun Player.wearGlove(glove: String?) {
        for (slot in worn.indices) {
            val held = worn[slot]
            if (held.isType(BIRD_GLOVE) || held.isType(EMPTY_GLOVE)) worn.set(slot, null)
        }
        if (glove != null) worn.set(Wearpos.RightHand.slot, InvObj(glove))
        rebuildAppearance()
    }

    // UNVERIFIED: the expressions of his whole dialogue (guess).
    private suspend fun Dialogue.alry(npc: Npc) {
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
                    access.openShop(npc)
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
        val fishing = bluegill.fishingLevel
        val hunter = bluegill.hunterLevel
        if (player.stat(FISHING) < fishing || player.stat(HUNTER) < hunter) {
            chatNpc(
                neutral,
                "These birds can be a lot of work... I'm not sure you could handle them, let " +
                    "alone to catch a fish!",
            )
            access.mes("You need $fishing Fishing and $hunter Hunter to go aerial fishing.")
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
                // UNVERIFIED: the zoom of the pearl (the default; the wiki shows the item alone).
                objbox(PEARL, "You could bargain better if you had some pearls.")
                return
            }
            chatPlayer(neutral, "What if I were to... Sweeten the deal.")
            // UNVERIFIED: the zoom of the pearl (the default; the wiki shows the item alone).
            objbox(PEARL, "You flash a handful of pearls.")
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
        // UNVERIFIED: one who paid before is asked this at once (guess, not in the transcript).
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
        // UNVERIFIED: he takes the glove with the bird still out, and its catch is lost (guess).
        player.clearQueue(RETURN_QUEUE)
        player.wearGlove(null)
    }

    private fun ProtectedAccess.send(spot: Npc) {
        // UNVERIFIED: without the bird on the glove nothing is said (guess).
        if (BIRD_GLOVE !in player.worn || !spot.isSlotAssigned || !spot.isVisible) return
        if (!hasBait()) {
            // UNVERIFIED: the words of this line (guess).
            mes("You need some fish offcuts or king worms to reward your cormorant.")
            return
        }
        faceEntitySquare(spot)
        player.wearGlove(EMPTY_GLOVE)
        val frenzied = spot.isVisType(FRENZIED_SPOT)
        val back = fly(spot.coords)
        val ticks = if (frenzied) FRENZY_CATCH_TICKS else back.serverCycles - 1
        player.queue(RETURN_QUEUE, ticks, Flight(spot.uid, spot.coords, frenzied))
    }

    private fun ProtectedAccess.hasBait(): Boolean =
        KING_WORM in inv || heldOffcuts() != null || vars[WHOLE_FISH_TOGGLE] == 1

    private fun ProtectedAccess.heldOffcuts(): String? =
        when {
            FISH_OFFCUTS in inv -> FISH_OFFCUTS
            FINE_OFFCUTS in inv -> FINE_OFFCUTS
            else -> null
        }

    private fun ProtectedAccess.fly(spot: CoordGrid): ProjAnim {
        // UNVERIFIED: flights other than of 3, 4 and 7 tiles (the formula of those recorded).
        val tiles = (player.coords.chebyshevDistance(spot) - 1).coerceAtLeast(0)
        val flight = tiles * FLIGHT_TILE_CYCLES
        val arrival = FLIGHT_START + flight
        val departure = arrival + FLIGHT_TURN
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
        val back =
            out.copy(
                startHeight = 0,
                endHeight = GLOVE_HEIGHT,
                startTime = departure,
                endTime = departure + flight,
                targetIndex = -(player.slotId + 1),
                startCoord = spot,
                endCoord = player.coords,
            )
        worldRepo.projAnim(back)
        return back
    }

    private fun ProtectedAccess.land(flight: Flight) {
        if (EMPTY_GLOVE !in player.worn) return
        catchFish()
        val spot = flight.spot.resolve(npcList)
        if (flight.frenzied) {
            val stays = spot != null && spot.isVisType(FRENZIED_SPOT)
            val near = isWithinDistance(flight.coords, RANGE)
            // UNVERIFIED: out of range or without bait the bird is not sent again (guess).
            // UNVERIFIED: a logout lands the bird that is out and sends no other (guess).
            if (stays && near && hasBait() && !player.pendingLogout) {
                // UNVERIFIED: each catch at a frenzied spot shows the flight (guess).
                fly(flight.coords)
                val countsThisTick = if (player.queueList.isNotEmpty) 1 else 0
                player.queue(RETURN_QUEUE, FRENZY_CATCH_TICKS + countsThisTick, flight)
                return
            }
        } else if (spot != null && spot.transmog == null && random.of(FRENZY_CHANCE) == 0) {
            spot.transmog(npcType(FRENZIED_SPOT), Int.MAX_VALUE)
            // UNVERIFIED: a frenzied spot goes at its end (the wiki: "until the spot disappears").
            spot.lifecycleDelCycle = clock.cycle + 1 + FRENZY_TICKS
        }
        player.wearGlove(BIRD_GLOVE)
    }

    private fun ProtectedAccess.catchFish() {
        val fishing = player.stat(FISHING)
        val hunter = player.stat(HUNTER)
        val skill = (fishing * 2 + hunter) / 3
        val rolled = AerialFishingDropTables.fish(fishes, skill, fishing, hunter).rollObj(player)
        val fish = fishes.first { it.fish.internalName == rolled }
        val fed = feed()
        val tench = AerialFishingDropTables.goldenTench.rollObj(player) != null
        val goldenTench = ServerCacheManager.getItem(GOLDEN_TENCH)
        val type = if (tench) checkNotNull(goldenTench) else fish.fish
        val caught = if (tench) GOLDEN_TENCH else fish.fish.internalName
        // UNVERIFIED: room in an open barrel counts as room for the second fish (guess).
        val flakes = SPIRIT_FLAKES in inv && invAdd(inv, caught, 2, autoCommit = false).success
        // UNVERIFIED: a golden tench gives the XP of the fish it replaces (guess).
        val fishingXp = fish.fishingXpTenths / 10.0 * xpMods.get(player, FISHING)
        val product =
            SkillingProduct(
                player = player,
                skill = FISHING,
                item = caught,
                experience = fishingXp,
                source = SkillingProductSource.Fishing(type),
            )
        // UNVERIFIED: a fish eaten as caught never gets to an open fish barrel (guess).
        val eaten = !fed && !tench
        if (eaten) publish(SkillingProductPrepareEvent(product))
        val landed = !eaten && awardSkillingProduct(product) == SkillingAwardResult.Success
        if (!landed) creditLost(product)
        if (tench && !landed) invAddOrDrop(objRepo, GOLDEN_TENCH)
        var kept = if (landed || tench) 1 else 0
        // UNVERIFIED: a fish eaten as caught can still give an extra one (guess).
        if (landed || eaten) {
            if (flakes) invDel(inv, SPIRIT_FLAKES, 1)
            kept += rollExtra(product, flakes)
        }
        noteHunterXp(fish.fish.internalName)
        statAdvance(HUNTER, fish.hunterXpTenths / 10.0 * xpMods.get(player, HUNTER))
        if (tench) {
            CollectionLog.grant(player, GOLDEN_TENCH)
            val message = if (vars[WHOLE_FISH_TOGGLE] == 1) TENCH_SAVED else TENCH_BROUGHT
            // UNVERIFIED: the colour of the line (guess).
            mes("<col=ff0000>$message</col>")
        }
        val pearl = AerialFishingDropTables.pearl(pearlChance(skill)).rollObj(player) != null
        if (pearl) invAddOrDrop(objRepo, PEARL)
        val loot = buildList {
            // UNVERIFIED: a fish lost to a full inventory or eaten as caught is not sent (guess).
            if (kept > 0) add(caught to kept)
            // UNVERIFIED: a pearl is sent with the fish (guess).
            if (pearl) add(PEARL to 1)
        }
        // UNVERIFIED: aerial fishing is sent to the loot tracker (recorded with other fishing).
        if (loot.isNotEmpty()) lootTracker.track(player, LOOT_SOURCE, loot, LOOT_KIND)
    }

    private fun ProtectedAccess.creditLost(product: SkillingProduct) {
        TrainingXpSource.note(player, "fishing:${product.item}")
        statAdvance(product.skill, product.experience)
        publish(
            SkillingActionCompleteEvent(
                player,
                SkillingActionContext.Product(
                    skill = product.skill,
                    item = product.item,
                    count = 0,
                    experienceGranted = product.experience,
                    source = product.source,
                ),
            )
        )
    }

    private fun RSWeightedTable<Player, DropRollItem>.rollObj(player: Player): String? =
        roll(player, ArgMap()).toDropList().singleOrNull { !it.isNothing }?.obj

    internal fun pearlChance(skill: Int): Int = (100 - (skill - 10) * 38 / 59).coerceAtLeast(1)

    private fun ProtectedAccess.rollExtra(caught: SkillingProduct, flakes: Boolean): Int {
        val blessing = extraFishChances.entries.firstOrNull { it.key in player.worn }?.value ?: 0
        val flakesChance = if (flakes) extraFishChances.getValue(SPIRIT_FLAKES) else 0
        val chance = flakesChance + blessing
        if (chance == 0) return 0
        val roll = random.of(100)
        if (roll >= chance) return 0
        val extra =
            SkillingProduct(
                player = player,
                skill = caught.skill,
                item = caught.item,
                grantsExperience = false,
                source = caught.source,
                isBonus = true,
            )
        if (awardSkillingProduct(extra) != SkillingAwardResult.Success) return 0
        // UNVERIFIED: with flakes and a blessing, the line is of the one that won the roll (guess).
        val source = if (roll < flakesChance) "The spirit flakes" else "Rada's blessing"
        // UNVERIFIED: aerial fishing says this line (recorded with a shark).
        spam("$source enabled you to catch an extra fish.")
        return 1
    }

    private fun ProtectedAccess.feed(): Boolean {
        // UNVERIFIED: worms go first, then offcuts, then fine ones, which last as long (guess).
        if (invDel(inv, KING_WORM, 1).success) return true
        val offcut = heldOffcuts()
        if (offcut != null) {
            val catches = vars[OFFCUT_CATCHES] + 1
            // UNVERIFIED: the third and the fourth catch are as likely (the wiki: "every 3 or 4").
            val eaten =
                catches >= OFFCUT_CATCHES_MAX ||
                    (catches >= OFFCUT_CATCHES_MIN && random.of(2) == 0)
            if (eaten) invDel(inv, offcut, 1)
            VarPlayerIntMapSetter.set(player, OFFCUT_CATCHES, if (eaten) 0 else catches)
            return true
        }
        if (vars[WHOLE_FISH_TOGGLE] == 0) return false
        // UNVERIFIED: one whole fish a catch, the highest fish first (guess).
        val whole = fishes.firstOrNull { it.fish.internalName in inv } ?: return false
        return invDel(inv, whole.fish.internalName, 1).success
    }

    private fun ProtectedAccess.cut(fish: HunterAerialFishRow) {
        player.clearWeakQueue(CUT_QUEUE)
        // UNVERIFIED: cutting shows no animation (guess).
        if (invReplace(inv, fish.fish.internalName, 1, FISH_OFFCUTS).failure) return
        TrainingXpSource.note(player, "cooking:${fish.fish.internalName}")
        statAdvance(COOKING, fish.cookingXpTenths / 10.0 * xpMods.get(player, COOKING))
        // UNVERIFIED: the words of this line (guess).
        spam("You cut the fish into offcuts.")
        // UNVERIFIED: once a kind is gone the next is cut, the highest first (guess).
        val next = (listOf(fish) + fishes).firstOrNull { it.fish.internalName in inv } ?: return
        player.weakQueue(CUT_QUEUE, CUT_TICKS + 1, next)
    }

    private class Flight(val spot: NpcUid, val coords: CoordGrid, val frenzied: Boolean)

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val FISHING = "stat.fishing"
        const val COOKING = "stat.cooking"
        const val ALRY = "npc.fishing_npc_angler"
        const val SPOT = "npc.fishing_spot_aerial"
        const val FRENZIED_SPOT = "npc.fishing_spot_aerial_large"

        // UNVERIFIED: Alry's shop with Barbarian Training (nine slots, next to the shop without it).
        const val TRAINED_SHOP_INV = "inv.smithing_mithril_claws"
        const val SHOP_INV = "inv.smithing_steel_claws"
        const val SHOP_TITLE = "Alry the Angler's Angling Accessories"
        const val BARBARIAN_TRAINING = "miniquest_barbariantraining"
        const val ROD_LESSON = "varbit.brut_fishing_r"
        const val ROD_LESSON_COMPLETE = 3
        const val CURRENCY = "currency.molch_pearl"
        const val BIRD_GLOVE = "obj.aerial_fishing_gloves_bird"
        const val EMPTY_GLOVE = "obj.aerial_fishing_gloves_no_bird"
        val HAND_SLOTS = listOf(Wearpos.RightHand.slot, Wearpos.LeftHand.slot, Wearpos.Hands.slot)
        const val KNIFE = "obj.knife"
        const val FLETCHING_KNIFE = "obj.fletching_knife"
        const val KING_WORM = "obj.king_worm"
        const val FISH_OFFCUTS = "obj.brut_fish_cuts"
        const val FINE_OFFCUTS = "obj.sailing_fine_fish_offcuts"
        const val PEARL = "obj.aerial_fishing_pearl"
        const val GOLDEN_TENCH = "obj.golden_tench"
        const val TENCH_BROUGHT = "The cormorant has brought you a very strange tench."
        const val TENCH_SAVED =
            "The cormorant is about to eat a strange tench before you quickly yank it out of " +
                "its mouth."
        const val SPIRIT_FLAKES = "obj.spirit_flakes"
        const val WHOLE_FISH_TOGGLE = "varbit.aerial_fishing_whole_fish_toggle"
        const val WHOLE_FISH_PAID = "varbit.aerial_fishing_whole_fish_toggle_paid"

        // UNVERIFIED: the varbit counts the catches an offcut lasts (its name, 3 at a login).
        const val OFFCUT_CATCHES = "varbit.aerial_fishing_catch"
        const val RETURN_QUEUE = "queue.hunter_aerial_return"
        const val CUT_QUEUE = "queue.hunter_aerial_cut"

        // UNVERIFIED: the pace of a fletching knife (the wiki: "as a normal knife would").
        const val CUT_TICKS = 2

        const val SPOT_MIN_TICKS = 10
        const val SPOT_MAX_TICKS = 19
        const val GLOVE_HEIGHT = 150
        const val FLIGHT_ANGLE = 10
        const val FLIGHT_START = 24
        const val FLIGHT_TILE_CYCLES = 8
        const val FLIGHT_TURN = 17
        const val SPLASH_LEAD = 5

        // UNVERIFIED: the loot tracker's source (its name in enum 4976).
        const val LOOT_SOURCE = 97
        const val LOOT_KIND = 9

        // UNVERIFIED: the range (guess).
        const val RANGE = 8

        // UNVERIFIED: the chance of a catch to turn its spot frenzied (guess).
        const val FRENZY_CHANCE = 50
        const val FRENZY_TICKS = 28
        const val FRENZY_CATCH_TICKS = 3
        const val TENCH_PEARLS = 100
        const val WHOLE_FISH_COST = 20
        const val OFFCUT_CATCHES_MIN = 3
        const val OFFCUT_CATCHES_MAX = 4
    }
}
