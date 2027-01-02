package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.subjectPronoun
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.worn.WornUnequipResult
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpWorn1
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.hunter.HunterFalconryFeesRow
import org.rsmod.api.table.hunter.HunterFalconryRow
import org.rsmod.api.table.hunter.HunterFalconryRulesRow
import org.rsmod.content.generic.locs.stile.CLIMB_OVER_TICKS
import org.rsmod.content.generic.locs.stile.climbOver
import org.rsmod.content.skills.hunter.HunterPouch.Companion.pouchHunted
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.distance
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.currentHintArrow by intVarBit("varbit.current_hint_arrow")

@Singleton
class FalconryScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val areas: AreaChecker,
    private val random: GameRandom,
    private val clock: MapClock,
    private val npcList: NpcList,
    private val bones: HunterBones,
    private val objRepo: ObjRepository,
    private val lootTracker: HunterLootTracker,
    private val rumours: HunterRumours,
) : PluginScript() {
    private val kebbits: List<Kebbit> = HunterFalconryRow.all().map(::Kebbit)
    private val rules = HunterFalconryRulesRow.getRow("dbrow.hunter_falconry_rules")
    private val fees = HunterFalconryFeesRow.getRow("dbrow.hunter_falconry_fees")
    private val minLevel = kebbits.minOf { it.level }
    private val flights = HashMap<PlayerUid, MutableList<Flight>>()

    override fun ScriptContext.startup() {
        for (matthias in MATTHIAS) {
            onOpNpc1(matthias) { startDialogue(it.npc) { matthias() } }
            onOpNpc3(matthias) { quickFalcon() }
        }
        for (kebbit in kebbits) {
            onOpNpc1(kebbit.npc) { send(it.npc, kebbit) }
            onApNpc1(kebbit.npc) {
                if (isWithinDistance(it.npc, RANGE) && lineOfSight(player.coords, it.npc.coords)) {
                    send(it.npc, kebbit)
                } else {
                    apRange(RANGE)
                }
            }
            onOpNpc1(kebbit.falcon) { retrieve(it.npc) }
        }
        for (glove in GLOVES) onOpWorn1(glove) { mes(REMOVE_MESSAGE) }
        onOpLoc1(STILE) { climbOver(it.loc) }
        onOpLoc3(STILE) { leave(it.loc) }
        onAreaExit(AREA) { if (wearsGlove(player) && !inArea(AREA, coords)) flyBack() }
        onPlayerSoftTimer(TIMER) { player.flightTick() }
        // UNVERIFIED: one line for each falcon left on its prey (guess; one is recorded)
        onPlayerLogout { player.loseFalcons() }
    }

    private fun hasFalcon(player: Player): Boolean = FALCON_GLOVE in player.worn

    // UNVERIFIED: the expressions of all of Matthias's dialogue but the talk of a lost falcon (guess)
    private suspend fun Dialogue.matthias() {
        if (wearsGlove(player)) {
            if (!hasFalcon(player) && !isFlying(player)) return falconLost()
            chatPlayer(neutral, "Hello again.")
            chatNpc(neutral, "Ah, you're back. How are you getting along with ${objectPronoun(player)} then?")
            chatPlayer(neutral, "It's certainly harder than it looks.")
            chatNpc(
                neutral,
                "Sorry, but I was talking to the falcon, not you. But yes it is; have you had enough yet?",
            )
            val leave =
                choice2("Actually, I'd like to keep trying a little longer.", false, "I think I'll leave it for now.", true)
            if (!leave) {
                chatPlayer(neutral, "Actually, I'd like to keep trying a little longer.")
                chatPlayer(neutral, "Ok then, just come talk to me when you're done.")
                return
            }
            chatPlayer(neutral, "I think I'll leave it for now.")
            access.returnGlove()
            // UNVERIFIED: that a message box says it (guess; the transcript has the words alone)
            mesbox("You give the falcon and glove back to Matthias.")
            return
        }
        chatPlayer(neutral, "Hello there.")
        chatNpc(neutral, "Greetings. Can I help you at all?")
        mainOptions()
    }

    private suspend fun Dialogue.mainOptions() {
        when (
            choice4(
                "Do you have any quests I could do?", 1,
                "What is this place?", 2,
                "Could I have a go with your bird?", 3,
                "Could I invest in your setup here?", 4,
            )
        ) {
            1 -> quests()
            2 -> {
                chatPlayer(quiz, "What is this place?")
                chatNpc(neutral, "A good question; straight and to the point.")
                chatNpc(neutral, "My name is Matthias, I am a falconer, and this is where I train my birds.")
                when (
                    choice4(
                        "Do you have any quests I could do?", 1,
                        "That sounds like fun; could I have a go?", 2,
                        "That doesn't sound like my sort of thing.", 3,
                        "What's this falconry thing all about then?", 4,
                    )
                ) {
                    1 -> quests()
                    2 -> soundsLikeFun()
                    3 -> notMyThing()
                    else -> aboutFalconry()
                }
            }
            3 -> {
                chatPlayer(quiz, "Could I have a go with your bird?")
                haveAGo()
            }
            else -> invest()
        }
    }

    private suspend fun Dialogue.soundsLikeFun() {
        chatPlayer(happy, "That sounds like fun; could I have a go?")
        haveAGo()
    }

    private suspend fun Dialogue.notMyThing() {
        chatPlayer(neutral, "That doesn't sound like my sort of thing.")
        chatNpc(
            neutral,
            "Fair enough; it does require a great deal of patience and skill, so I can understand if you might " +
                "feel intimidated.",
        )
    }

    private suspend fun Dialogue.aboutFalconry() {
        chatPlayer(quiz, "What's this falconry thing all about then?")
        chatNpc(
            neutral,
            "Well, some people see it as a sport, although such a term does not really convey the amount " +
                "of patience and dedication required to be proficient at the task.",
        )
        chatNpc(neutral, "Putting it simply, it is the training and use of birds of prey in hunting quarry.")
        chatPlayer(quiz, "So it's like keeping a pet then?")
        chatNpc(
            neutral,
            "Not exactly, no. Such a bird can never really be considered tame in the same way that a dog can.",
        )
        chatNpc(
            neutral,
            "They can be trained to associate people or places with food though, and, as such, a good " +
                "falconer can get a trained bird to do as he wishes.",
        )
        when (
            choice3(
                "Do you have any quests I could do?", 1,
                "That sounds like fun; could I have a go?", 2,
                "That doesn't sound like my sort of thing.", 3,
            )
        ) {
            1 -> quests()
            2 -> soundsLikeFun()
            else -> notMyThing()
        }
    }

    private suspend fun Dialogue.quests() {
        chatPlayer(quiz, "Do you have any quests I could do?")
        chatNpc(
            neutral,
            "A quest? What a strange notion. Do you normally go around asking complete strangers for quests?",
        )
        chatPlayer(neutral, "Er, yes, now you come to mention it.")
        chatNpc(neutral, "Oh, ok then. Well, no, I don't; sorry.")
    }

    private suspend fun Dialogue.haveAGo() {
        if (player.stat(HUNTER) < minLevel) {
            chatNpc(neutral, "I'm sorry, but training falcons is a lot of work and I doubt you're up to the task.")
            chatNpc(
                neutral,
                "I might occasionally lend some of my better trained birds to professionals to hunt with, that " +
                    "being what the birds are trained for after all, but I can't really lend them to anyone else.",
            )
            return
        }
        if (vars[INVESTED] == 1) {
            chatNpc(neutral, "Absolutely, are you ready?")
            chatPlayer(happy, "I am!")
            if (!access.freeHands()) return handsBusy()
            if (!access.takeFalcon(fee = 0)) return
            // UNVERIFIED: that talking shows the box Quick-falcon does (guess)
            mesbox("The falconer gives you a large leather glove and brings one of the smaller birds over to land on it.")
            chatNpc(neutral, "Don't worry; I'll keep an eye on you to make sure you don't upset it too much.")
            return
        }
        chatNpc(
            neutral,
            "Training falcons is a lot of work and I doubt you're up to the task. However, I suppose I could let " +
                "you try hunting with one.",
        )
        chatNpc(
            neutral,
            "I have some tamer birds that I occasionally lend to rich noblemen who consider it a sufficiently " +
                "refined sport for their tastes, and you look like the kind who might appreciate a good hunt.",
        )
        chatNpc(neutral, "I'd have to request a small fee, mind you; how does 500 gold pieces sound?")
        if (player.inv.count(COINS) < fees.fee) {
            chatPlayer(sad, "I'm afraid I don't have that much with me.")
            return
        }
        if (!choice2("Ok, that seems reasonable.", true, "I'm not interested then, thanks.", false)) {
            chatPlayer(neutral, "I'm not interested then, thanks.")
            chatNpc(neutral, "Well, you're welcome to come back if you change your mind.")
            return
        }
        chatPlayer(neutral, "Ok, that seems reasonable.")
        if (!access.freeHands()) return handsBusy()
        if (!access.takeFalcon(fees.fee)) return
        // UNVERIFIED: that talking shows the box Quick-falcon does (guess)
        mesbox("The falconer gives you a large leather glove and brings one of the smaller birds over to land on it.")
        chatNpc(neutral, "Don't worry; I'll keep an eye on you to make sure you don't upset it too much.")
    }

    private suspend fun Dialogue.handsBusy() {
        val hands = player.worn[Wearpos.RightHand.slot] != null || player.worn[Wearpos.Hands.slot] != null
        if (hands) {
            chatNpc(
                neutral,
                "Good, however you really need both hands free. I'd suggest that you put away your weapons and " +
                    "gloves before we start.",
            )
        } else {
            chatNpc(
                neutral,
                "Good, however you really need both hands free. I'd suggest that you take off some of that kit " +
                    "you're wearing before we start.",
            )
        }
    }

    private suspend fun Dialogue.invest() {
        chatPlayer(quiz, "Could I invest in your setup here?")
        if (vars[INVESTED] == 1) {
            chatNpc(neutral, "I appreciate that you want to invest more, but I really don't need it right now!")
            return
        }
        chatNpc(neutral, "If you'd like to put money forward for training more falcons, be my guest!")
        chatPlayer(quiz, "Would I get any benefit from this?")
        chatNpc(
            neutral,
            "I suppose I could let you use my falcons for free if you stump up enough cash. How does 500,000 " +
                "coins sound?",
        )
        if (player.inv.count(COINS) < fees.investment) {
            chatPlayer(sad, "Ah, I don't have that much on me right now.")
            return
        }
        if (!choice2("Yes", true, "No", false, title = "Unlock permanent access for 500,000 coins?")) {
            chatPlayer(neutral, "Hmm, that seems a little steep. I'll think on it.")
            return
        }
        access.payInvestment()
    }

    private fun ProtectedAccess.payInvestment() {
        if (vars[INVESTED] == 1) return
        if (invDel(inv, COINS, fees.investment).failure) return
        vars[INVESTED] = 1
    }

    private suspend fun Dialogue.falconLost() {
        chatPlayer(sad, "Hi, er, your falcon ran away.")
        chatNpc(
            neutral,
            "Falcons aren't domesticated you know. You can't expect them to just automatically return to you. " +
                "Fortunately for you, they can learn to associate areas with food. He'll probably be back on his post.",
        )
        chatNpc(quiz, "Do you want me to fetch him for you?")
        if (choice2("Yes, please.", true, "Actually, I think I'll leave it for now.", false)) {
            chatPlayer(neutral, "Yes, please.")
            player.swapGlove(FALCON_GLOVE)
            mesbox("The falconer brings a bird over to land on your glove.")
            chatNpc(
                neutral,
                "Right, try to be a bit more careful this time; these birds take a long time to raise. I'd rather " +
                    "not lose one.",
            )
        } else {
            // UNVERIFIED: the expression (guess)
            chatPlayer(neutral, "Actually, I think I'll leave it for now.")
            access.returnGlove()
            // UNVERIFIED: that a message box says it (guess; the transcript has the words alone)
            mesbox("You give the falcon glove back to Matthias.")
        }
    }

    private suspend fun ProtectedAccess.quickFalcon() {
        if (wearsGlove(player)) {
            // UNVERIFIED: Quick-falcon does nothing with a falcon at hand (guess)
            if (hasFalcon(player) || isFlying(player)) return
            player.swapGlove(FALCON_GLOVE)
            // UNVERIFIED: Quick-falcon shows the box that talking does (guess)
            mesbox("The falconer brings a bird over to land on your glove.")
            return
        }
        val fee = if (vars[INVESTED] == 1) 0 else fees.fee
        if (inv.count(COINS) < fee) {
            // UNVERIFIED: the words without the coins (guess)
            mes("You need $fee coins to hire a falcon.")
            return
        }
        if (!freeHands()) {
            // UNVERIFIED: the words without room for what is held (guess)
            mes("You need to free your hands before you can take a falcon.")
            return
        }
        if (!takeFalcon(fee)) return
        mesbox("The falconer gives you a large leather glove and brings one of the smaller birds over to land on it.")
    }

    private fun ProtectedAccess.freeHands(): Boolean =
        HAND_SLOTS.all { player.worn[it] == null || wornUnequip(it) is WornUnequipResult.Success }

    private fun ProtectedAccess.takeFalcon(fee: Int): Boolean {
        if (wearsGlove(player)) return false
        if (fee > 0 && invDel(inv, COINS, fee).failure) return false
        invAdd(player.worn, FALCON_GLOVE, slot = Wearpos.RightHand.slot)
        rebuildAppearance()
        return true
    }

    private fun Player.swapGlove(glove: String) {
        val slot = Wearpos.RightHand.slot
        val current = worn[slot]?.takeIf { obj -> GLOVES.any { obj.id == it.asRSCM(RSCMType.OBJ) } } ?: return
        invTransaction(worn) {
            val target = select(worn)
            delete {
                from = target
                obj = current.id
                strictCount = 1
                strictSlot = slot
            }
            insert {
                into = target
                obj = glove.asRSCM(RSCMType.OBJ)
                strictCount = 1
                strictSlot = slot
            }
        }
        rebuildAppearance()
    }

    private fun ProtectedAccess.returnGlove() {
        // UNVERIFIED: falcons on their prey are gone with the glove, and no line says so (guess)
        if (flights.remove(player.uid) != null) player.pointArrow()
        for (glove in GLOVES) if (glove in player.worn) invDel(player.worn, glove)
        rebuildAppearance()
    }

    private fun ProtectedAccess.flyBack() {
        returnGlove()
        mes("As you leave, Matthias' falcon flies back to him.")
    }

    private fun flightsOf(player: Player): List<Flight> = flights[player.uid].orEmpty()

    private fun isFlying(player: Player): Boolean = flightsOf(player).any { it.state == FlightState.Flying }

    private fun end(player: Player, flight: Flight) {
        val own = flights[player.uid] ?: return
        own -= flight
        if (own.isEmpty()) flights.remove(player.uid)
    }

    private fun Player.pointArrow() {
        // UNVERIFIED: the last falcon out has the arrow, shown to all (guess; one player had none)
        val falcon = flightsOf(this).lastOrNull { it.state == FlightState.OnPrey }?.npc?.resolve(npcList)
        MiscOutput.hintArrowReset(this)
        currentHintArrow = if (falcon == null) 0 else HINT_ARROW_NPC
        if (falcon != null) MiscOutput.hintArrowNpc(this, falcon.slotId)
    }

    private fun Npc.become(internal: String) {
        val type = checkNotNull(ServerCacheManager.getNpc(internal.asRSCM(RSCMType.NPC)))
        transmog(type, rules.falconTicks + 1)
    }

    private fun Npc.canBeCaught(): Boolean = isSlotAssigned && isVisible && transmog == null

    private fun ProtectedAccess.send(npc: Npc, kebbit: Kebbit) {
        // UNVERIFIED: no line without a falcon to send (guess)
        if (!hasFalcon(player) || !npc.canBeCaught()) return
        val level = stat(HUNTER)
        if (level < kebbit.level) {
            mes("You need a Hunter level of at least ${kebbit.level} to catch this creature.")
            return
        }
        faceEntitySquare(npc)
        anim(SEND_SEQ)
        spotanim(LAUNCH_SPOTANIM, height = HAND_HEIGHT)
        soundSynth(FLY_SYNTH)
        soundSynth(SWOOP_SYNTH)
        player.swapGlove(EMPTY_GLOVE)
        val d = distance(player.coords, npc.coords).coerceAtLeast(1)
        val chance = HunterTrapScript.catchChance256(kebbit.low, kebbit.high, level)
        val hit = random.of(256) < GuildHunterOutfit.applyTo(chance, player)
        val arrive = FLIGHT_START + FLIGHT_STEP * d
        val travel = TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM)
        if (hit) {
            npc.spotanim(HIT_SPOTANIM, delay = arrive)
            worldRepo.projAnim(
                ProjAnim(travel, HAND_HEIGHT, 5, FLIGHT_START, arrive, 10, OUT_PROGRESS,
                    -(player.slotId + 1), npc.slotId + 1, player.coords, npc.coords)
            )
        } else {
            worldRepo.projAnim(
                ProjAnim(travel, HAND_HEIGHT, 50, FLIGHT_START, arrive, 0, OUT_PROGRESS,
                    0, 0, player.coords, npc.coords)
            )
            worldRepo.projAnim(
                ProjAnim(travel, 50, 100, arrive, arrive + RETURN_STEP * d, 0, 0,
                    0, -(player.slotId + 1), npc.coords, player.coords)
            )
        }
        val returnCycles = if (hit) arrive else arrive + RETURN_STEP * d
        flights.getOrPut(player.uid) { mutableListOf() } +=
            Flight(kebbit, npc.uid, hit, clock.cycle + cyclesToTicks(returnCycles))
        player.softTimer(TIMER, 1)
    }

    private fun flightOn(player: Player, falcon: Npc): Flight? =
        flightsOf(player).firstOrNull { it.state == FlightState.OnPrey && it.npc == falcon.uid }

    private suspend fun ProtectedAccess.retrieve(falcon: Npc) {
        val flight = flightOn(player, falcon)
        if (flight == null) {
            // UNVERIFIED: the words at another player's falcon (guess)
            mes("This isn't your falcon.")
            return
        }
        anim(RETRIEVE_SEQ)
        if (player.hasMovedThisCycle) {
            falcon.become(flight.kebbit.falcon)
            delay(1)
            if (flightOn(player, falcon) !== flight) return
        }
        end(player, flight)
        falcon.resetTransmog()
        npcRepo.despawn(falcon, rules.kebbitRespawnTicks)
        collect(flight.kebbit)
        player.pointArrow()
        rumours.onCatch(player, flight.kebbit.npc)
    }

    private fun ProtectedAccess.collect(kebbit: Kebbit) {
        val fur = pouchHunted(kebbit.fur) || invAdd(inv, kebbit.fur).success
        // UNVERIFIED: what a pouch or a bonecrusher takes is listed as given (guess)
        val listed = mutableListOf<Pair<String, Int>>()
        if (fur) listed += kebbit.fur to 1
        for (obj in kebbit.loot) {
            if (obj == HunterBones.BONES) {
                if (!bones.crush(player, obj)) invAdd(inv, obj)
                listed += obj to 1
            } else if (!pouchHunted(obj)) {
                invAddOrDrop(objRepo, obj, reveal = Int.MAX_VALUE)
            }
        }
        player.swapGlove(FALCON_GLOVE)
        spam(
            if (fur) "You retrieve the falcon as well as the fur of the dead kebbit." else "You retrieve the falcon."
        )
        lootTracker.track(player, LOOT_SOURCE, listed)
        soundSynth(RETRIEVE_SYNTH)
        noteHunterXp(kebbit.npc)
        statAdvance(HUNTER, kebbit.xp.toDouble())
    }

    private fun Player.flightTick() {
        for (flight in flightsOf(this).toList()) {
            when (flight.state) {
                FlightState.Flying -> if (clock.cycle >= flight.landCycle) land(flight)
                FlightState.OnPrey ->
                    if (clock.cycle - flight.landCycle >= rules.leavePreyTicks) {
                        end(this, flight)
                        pointArrow()
                        mes(LEFT_PREY_MESSAGE)
                    }
            }
        }
        if (flightsOf(this).isEmpty()) clearSoftTimer(TIMER)
    }

    private fun Player.land(flight: Flight) {
        val target = flight.npc.resolve(npcList)
        // UNVERIFIED: a kebbit caught meanwhile counts as a miss (guess)
        if (!flight.hit || target == null || !target.canBeCaught()) {
            end(this, flight)
            if (EMPTY_GLOVE in worn) swapGlove(FALCON_GLOVE)
            spam("The falcon swoops down on the kebbit, but just misses catching it.")
            return
        }
        target.become(flight.kebbit.falcon)
        flight.state = FlightState.OnPrey
        flight.landCycle = clock.cycle
        spam("The falcon successfully swoops down and captures the kebbit.")
        ClientScripts.addOverlayTimerNpc(
            player = this,
            npc = NpcUid(target.slotId, target.visType.id),
            timer = HunterTrapScript.OVERLAY_TIMER,
            ticks = rules.falconTicks - 1,
            colour = HunterTrapScript.FULL_COLOUR,
            isDespawnTimer = true,
        )
        pointArrow()
        soundSynth(HIT_SYNTH)
    }

    private fun Player.loseFalcons() {
        val left = flights.remove(uid).orEmpty().count { it.state == FlightState.OnPrey }
        if (left == 0) return
        currentHintArrow = 0
        repeat(left) { mes(LEFT_PREY_MESSAGE) }
    }

    private suspend fun ProtectedAccess.climbOver(stile: BoundLocInfo) {
        if (wearsGlove(player)) {
            startDialogue { chatPlayer(neutral, "I should return the glove I borrowed from the falconer before leaving.") }
            return
        }
        cross(stile)
    }

    private suspend fun ProtectedAccess.leave(stile: BoundLocInfo) {
        if (!inArea(AREA, player.coords)) {
            startDialogue { chatPlayer(quiz, "Why am I trying to leave when I am not even inside?") }
            return
        }
        if (wearsGlove(player)) returnGlove()
        cross(stile)
    }

    private suspend fun ProtectedAccess.cross(stile: BoundLocInfo) {
        val south = stile.coords
        val north = south.translate(stile.adjustedWidth - 1, stile.adjustedLength - 1)
        // UNVERIFIED: northward is as southward (guess; only southward is recorded)
        val fromSouth = player.coords.z <= south.z
        val (start, dest) = if (fromSouth) south to north else north to south
        val step = if (dest.z > start.z) 1 else -1
        if (coords != start) {
            if (!walkOnto(start.translate(0, -step))) return
            teleport(start, TeleportType.Exempt)
            delay(1)
        }
        climbOver(start, dest)
        delay(CLIMB_OVER_TICKS)
    }

    private fun cyclesToTicks(cycles: Int): Int = (cycles + 29) / 30

    internal enum class FlightState {
        Flying,
        OnPrey,
    }

    internal class Flight(val kebbit: Kebbit, val npc: NpcUid, val hit: Boolean, var landCycle: Int) {
        var state: FlightState = FlightState.Flying
    }

    internal class Kebbit(row: HunterFalconryRow) {
        val npc: String = row.npcGameval
        val falcon: String = row.falconGameval
        val level: Int = row.level
        val xp: Int = row.xp
        val fur: String = row.furGameval
        val loot: List<String> = row.loot.map { it.internalName }
        val low: Int = row.low
        val high: Int = row.high
    }

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val COINS = "obj.coins"
        const val LOOT_SOURCE = 50
        const val AREA = "area.piscatoris_falconry"
        const val TIMER = "timer.hunter_falconry"
        const val INVESTED = "varp.falconry_invested"
        const val FALCON_GLOVE = "obj.falcon_on_gloves"
        const val EMPTY_GLOVE = "obj.falcon_gloves"
        const val STILE = "loc.hunting_fence_style"
        const val SEND_SEQ = "seq.human_falconer_attack"
        const val RETRIEVE_SEQ = "seq.human_pickupfloor"
        const val LAUNCH_SPOTANIM = "spotanim.falcon_launch_anim"
        const val HIT_SPOTANIM = "spotanim.falcon_hit_anim"
        const val FLY_SYNTH = "synth.hunting_falcon_fly"
        const val SWOOP_SYNTH = "synth.hunting_falcon_swoop"
        const val HIT_SYNTH = "synth.kebbit_hit"
        const val RETRIEVE_SYNTH = "synth.pick"
        const val TRAVEL_SPOTANIM = "spotanim.falcon_travel_anim"
        val MATTHIAS = listOf(FalconerPerchScript.FALCONER, FalconerPerchScript.FALCONER_NO_BIRD)
        val GLOVES = listOf(FALCON_GLOVE, EMPTY_GLOVE)
        val HAND_SLOTS = listOf(Wearpos.RightHand.slot, Wearpos.LeftHand.slot, Wearpos.Hands.slot)
        const val RANGE = 7
        const val FLIGHT_START = 24
        const val FLIGHT_STEP = 8
        const val RETURN_STEP = 16
        const val HAND_HEIGHT = 150
        const val OUT_PROGRESS = 64
        const val HINT_ARROW_NPC = 5
        const val LEFT_PREY_MESSAGE = "Your falcon has left its prey. You see it heading back toward the falconer."
        const val REMOVE_MESSAGE = "You should speak to Matthias to get this removed safely."

        fun wearsGlove(player: Player): Boolean = GLOVES.any { it in player.worn }

        fun objectPronoun(player: Player): String =
            when (player.subjectPronoun()) {
                "He" -> "him"
                "She" -> "her"
                else -> "them"
            }
    }
}
