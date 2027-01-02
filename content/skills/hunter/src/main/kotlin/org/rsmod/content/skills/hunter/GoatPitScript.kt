package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.aconverted.SpotanimType
import dtx.core.ArgMap
import jakarta.inject.Inject
import kotlin.math.sign
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.enums.HunterEnums.hunter_goat_pit_capacity
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.worn.HeldEquipResult
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpcT
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onNpcQueueWithArgs
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.table.QuestRow
import org.rsmod.api.table.hunter.HunterGoatPitRow
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.hunter.HunterPouch.Companion.pouchHunted
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.distance
import org.rsmod.content.skills.magic.spell.attacks.arceuus.DarkLure
import org.rsmod.content.skills.magic.spell.attacks.arceuus.darkLureCooldown
import org.rsmod.content.skills.magic.spell.attacks.arceuus.startDarkLureCooldown
import org.rsmod.content.skills.magic.telegrab.TelekineticGrab
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

class GoatPitScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val lootTracker: HunterLootTracker,
    private val collision: CollisionFlagMap,
    private val rumours: HunterRumours,
    private val pets: PetRewards,
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
    private val worldRepo: WorldRepository,
    private val locRepo: LocRepository,
    private val players: PlayerList,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(PIT) { pitOp() }
        onOpLoc2(PIT) { inspect() }
        onOpNpc1(GOAT) { prod(it.npc) }
        onOpLoc1(SPIKES_SUPPLY) { takeSpikes(1) }
        onOpLoc2(SPIKES_SUPPLY) { takeSpikes(5) }
        onOpLoc3(SPIKES_SUPPLY) { takeSpikes(10) }
        // UNVERIFIED: the prompt (recorded elsewhere, not at this pile)
        onOpLoc4(SPIKES_SUPPLY) { takeSpikes(countDialog("Enter amount:")) }
        onOpLoc1(PROD_SUPPLY) { takeProd() }
        onOpHeld2(PROD) { invEquip(it.slot).let { result -> if (result is HeldEquipResult.Fail) result.messages.forEach(::mes) } }
        onOpNpc1(GEOFF) { startDialogue(it.npc) { geoff() } }
        val goat = checkNotNull(ServerCacheManager.getNpc(GOAT.asRSCM(RSCMType.NPC)))
        // UNVERIFIED: a driven goat does not wander until it has stood for 2 ticks (guess)
        onNpcQueue(goat, DRIVEN_QUEUE) { resetMode() }
        onNpcQueueWithArgs<Fall>(goat, FALL_QUEUE) { fall(npc, it.args) }
        val telegrab = spell(TelekineticGrab.SPELL_OBJ)
        onApNpcT(goat, telegrab.component) { telegrab(it.npc, telegrab) }
        val darkLure = spell(DarkLure.SPELL_OBJ)
        onApNpcT(goat, darkLure.component) { darkLure(it.npc, darkLure) }
    }

    private fun spell(obj: String): MagicSpell =
        checkNotNull(spells.getObjSpell(checkNotNull(ServerCacheManager.getItem(obj))))

    // UNVERIFIED: every expression in Geoff's talk (guess; the wiki has the lines)
    private suspend fun Dialogue.geoff() {
        when {
            vars[INTRODUCTION] == INTRO_NONE && vars[TRAPPED] == 0 -> geoffFirst()
            vars[INTRODUCTION] == INTRO_NONE -> {
                chatNpc(angry, "Have ye been pittin me goats without permission?!")
                chatPlayer(neutral, "Sorry, I didn't realise that I-")
                chatNpc(laugh, "Ha! I'm just pullin' yer leg, outsider. Ye've got nothin' t'worry 'bout!")
                chatNpc(
                    neutral,
                    "Glad t'see ye've figured out how t'use the pit, at least. If ye need help with anythin' " +
                        "else, we can talk later, else I'll leave ye to it.",
                )
                VarPlayerIntMapSetter.set(player, INTRODUCTION, INTRO_DONE)
            }
            else -> {
                chatNpc(neutral, "Outsider.")
                chatPlayer(quiz, "What am I meant to be doing here?")
                chatNpc(neutral, "Ye wanna grab a set of spikes from this pile o'er 'ere and line the pit wit' 'em.")
                chatNpc(
                    neutral,
                    "Then take a prod and shove the goats in t'pit. Me pal reckons you could use a 'telly knee " +
                        "rectric grab' or a 'dark le hure' to do it, but I don't go fer that magic nonsense.",
                )
                chatNpc(
                    neutral,
                    "Ye can probably fit more goats in t'pit if ye get better at herdin' animals, but eventually " +
                        "it'll get full regardless.",
                )
                chatNpc(
                    neutral,
                    "Once it is, ye'll need to sort the carcasses. Ye can keep any furs or horns ye salvage as ye " +
                        "clear 'em out. Then ye can just re-line the pit and keep at it.",
                )
                chatPlayer(happy, "Thanks!")
            }
        }
    }

    private suspend fun Dialogue.geoffFirst() {
        chatNpc(sad, "Ah, what'm'ah gonna do with these damn goats...")
        chatPlayer(quiz, "Is there anything I can do to help?")
        chatNpc(
            quiz,
            "Hrm... ye are an outsider... but ye do have a look about ye. Tell me, d'y'ave experience herdin' goats?",
        )
        if (!QuestRequirements.hasReached(player, SHEEP_HERDER, SHEEP_HERDER_PROGRESS, SHEEP_HERDER_COMPLETE)) {
            chatPlayer(confused, "Uh... no?")
            chatNpc(
                sad,
                "Ah, a damn shame. If ye get some experience under yer belt, come back, but these goats aren't for " +
                    "the weak handed.",
            )
            mesbox("You need to have completed the Sheep Herder quest to hunt goats.")
            return
        }
        chatPlayer(neutral, "I have experience herding sheep, if that counts for anything?")
        chatNpc(neutral, "Aye? Well, I s'pose I should take what I can get. Feel like helpin' out with the goat problem?")
        chatPlayer(confused, "How can goats be a problem?")
        chatNpc(angry, "When there's too bleedin' many of 'em!")
        chatNpc(
            neutral,
            "As yer can see, on this hill, there's a... large goat herd. We think the wyrms used to eat 'em and " +
                "keep the numbers down, but since we moved in, we think they've just kept spawnin' and... well, " +
                "you can see what happens.",
        )
        chatNpc(
            neutral,
            "Best plan o' action we came up with is the goat pit. It ain't pretty, but the goats are dumb enough " +
                "for it t'work.",
        )
        chatPlayer(quiz, "So how does goat herding come into this?")
        chatNpc(neutral, "You herd the goats into the pit and they're dumb enough t' jump right in.")
        chatNpc(
            neutral,
            "There's a pile o' spikes right 'ere. You'll wanna grab yerself a set of them and line the pit with " +
                "'em first.",
        )
        chatNpc(
            neutral,
            "The other pile 'ere is a bunch o' cattleprods. You can use one of them, or if ye fancy yerself one " +
                "of them mages, me pal Jeff reckons ye might be able to pull 'em around wit' a spell or two.",
        )
        chatNpc(
            confused,
            "Telly knee rectric grab? Dark le hure? I don't remember. If those names mean anything to ye, don't " +
                "tell me. I'm better off not knowing.",
        )
        chatPlayer(quiz, "So I just prod the goats into the pit?")
        chatNpc(
            neutral,
            "Aye, but the pit can only hold so many goats at a time. I reckon ye could fit more in if ye get " +
                "better at animal handlin', but ye'd need to inspect the pit to tell, I reckon.",
        )
        chatNpc(
            neutral,
            "Once ye've got goats in t'pit, ye'll need t'sort out the carcasses. Feel free t'keep any horns or fur " +
                "ye can salvage. Just remember t'line the pit with spikes again once yer done.",
        )
        chatPlayer(
            happy,
            "So, line the pit with spikes, herd the goats into the pit, sort the carcasses and repeat. Got it, " +
                "thank you!",
        )
        chatNpc(angry, "Aye, ye could reduce me speech into a single line, ye bloody outsider...")
        VarPlayerIntMapSetter.set(player, INTRODUCTION, INTRO_DONE)
    }

    private fun ProtectedAccess.questDone(): Boolean {
        if (QuestRequirements.hasReached(player, SHEEP_HERDER, SHEEP_HERDER_PROGRESS, SHEEP_HERDER_COMPLETE)) return true
        mes("You must complete the Sheep Herder quest to use the Wyrmscraig Goat Pit.")
        return false
    }

    private fun ProtectedAccess.takeSpikes(count: Int) {
        if (count <= 0 || !questDone()) return
        invAdd(inv, SPIKES, count)
    }

    private suspend fun ProtectedAccess.takeProd() {
        if (!questDone()) return
        when {
            PROD in inv || PROD in player.worn -> objbox(PROD, "You don't feel like you need another cattleprod.")
            inv.freeSpace() == 0 -> objbox(PROD, "You don't have room to take a cattleprod.")
            else -> {
                invAdd(inv, PROD)
                mes("You take a cattleprod.")
            }
        }
    }

    private suspend fun ProtectedAccess.pitOp() {
        when (vars[STATE]) {
            EMPTY -> line()
            SPIKED -> inspect()
            else -> clear()
        }
    }

    private suspend fun ProtectedAccess.line() {
        if (!questDone()) return
        if (stat(HUNTER) < LEVEL) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a Hunter level of $LEVEL to use the goat pit.")
            return
        }
        if (SPIKES !in inv) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need some wooden spikes to line the pit.")
            return
        }
        anim(LAY_SEQ)
        // UNVERIFIED: the tick lining takes (guess; the animation lasts three)
        delay(1)
        if (vars[STATE] != EMPTY || invDel(inv, SPIKES).failure) return
        VarPlayerIntMapSetter.set(player, SPIKES_VARBIT, 1)
        VarPlayerIntMapSetter.set(player, STATE, SPIKED)
        mes("You line the pit with wooden spikes.")
    }

    private fun ProtectedAccess.inspect() {
        if (vars[STATE] == EMPTY) {
            // UNVERIFIED: wording for a pit without spikes (guess)
            mes("The pit has not been lined with spikes.")
            return
        }
        // UNVERIFIED: "The spikes are broken." (guess; the wiki has only the sharp ones)
        val spikes = if (vars[SPIKES_VARBIT] != 0) "The spikes are still sharp." else "The spikes are broken."
        mes("The pit contains ${vars[IN_PIT]} goat remains, out of ${capacity(stat(HUNTER))}. $spikes")
    }

    private suspend fun ProtectedAccess.clear() {
        VarPlayerIntMapSetter.set(player, SPIKES_VARBIT, 0)
        while (vars[IN_PIT] > 0) {
            if (inv.freeSpace() == 0) {
                // UNVERIFIED: refusal wording (the line of other activities)
                mes("You don't have enough inventory space.")
                return
            }
            anim(CLEAR_SEQ)
            delay(1)
            if (vars[IN_PIT] <= 0) return
            val loot = GoatPitDropTables.goat.roll(player, ArgMap()).toDropList().single().obj
            if (!pouchHunted(loot) && invAdd(inv, loot).failure) {
                // UNVERIFIED: refusal wording (the line of other activities)
                mes("You don't have enough inventory space.")
                return
            }
            lootTracker.track(player, RULES.lootSource, listOf(loot to 1))
            noteHunterXp(loot)
            statAdvance(HUNTER, harvestXp(statBase(HUNTER)).toDouble())
            rumours.onCatch(player, GOAT)
            // UNVERIFIED: the pet is rolled for each goat cleared (guess; the wiki has the rate alone)
            pets.rollSkillingPet(player, PET, HUNTER, PET_BASE)
            player.setInPit(vars[IN_PIT] - 1)
        }
        VarPlayerIntMapSetter.set(player, STATE, EMPTY)
    }

    private fun ProtectedAccess.prod(goat: Npc) {
        val weapon = player.righthand
        if (weapon == null) {
            mes("You should use a cattleprod if you want to prod the goats.")
            return
        }
        if (PROD !in player.worn) {
            mes("You don't think your current weapon would work as a cattleprod.")
            return
        }
        if (!canHerd()) return
        faceEntitySquare(goat)
        anim(PROD_SEQ)
        // UNVERIFIED: the prod's sound (recorded on a sheep of Sheep Herder)
        worldRepo.soundArea(goat.coords, PROD_SYNTH)
        val dx = (goat.coords.x - player.coords.x).sign
        val dz = (goat.coords.z - player.coords.z).sign
        // UNVERIFIED: the player may prod again at once, a goat on its way too (recorded on a sheep of Sheep Herder, two ticks apart)
        drive(goat, (1..PUSH_TILES).map { goat.coords.translate(dx * it, dz * it) }, JUMP_SEQ, PROD_XP)
    }

    private fun ProtectedAccess.canHerd(): Boolean {
        if (!questDone()) return false
        if (stat(HUNTER) >= LEVEL) return true
        // UNVERIFIED: refusal wording (guess)
        mes("You need a Hunter level of $LEVEL to herd the goats.")
        return false
    }

    private suspend fun ProtectedAccess.telegrab(goat: Npc, spell: MagicSpell) {
        if (!canHerd() || runes.attemptCast(player, spell).isFailure()) return
        faceEntitySquare(goat)
        anim(TelekineticGrab.CAST_SEQ)
        spotanim(TelekineticGrab.CAST_SPOTANIM, height = TelekineticGrab.CAST_SPOTANIM_HEIGHT)
        soundSynth(TelekineticGrab.CAST_SOUND)
        val travel = SpotanimType(TelekineticGrab.TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
        val impact = SpotanimType(TelekineticGrab.IMPACT_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
        val proj = worldRepo.projAnim(player, goat, travel, TELEGRAB_PROJANIM)
        worldRepo.spotanimMap(impact, goat.coords, TELEGRAB_IMPACT_HEIGHT, proj.endTime)
        worldRepo.soundArea(goat.coords, TelekineticGrab.IMPACT_SOUND, delay = proj.endTime, radius = TelekineticGrab.IMPACT_SOUND_RADIUS)
        TrainingXpSource.note(player, "spell:${spell.obj.internalName}")
        statAdvance(MAGIC, spell.castXp)
        // UNVERIFIED: the player may cast again once the spell lands (guess; the wiki has 3 ticks as its casting speed)
        delay(maxOf(1, proj.durations.serverDelay))
        pull(goat)
    }

    private suspend fun ProtectedAccess.darkLure(goat: Npc, spell: MagicSpell) {
        if (!canHerd()) return
        if (player.darkLureCooldown) {
            mes(DarkLure.COOLDOWN_MESSAGE)
            return
        }
        if (runes.attemptCast(player, spell).isFailure()) return
        faceEntitySquare(goat)
        // UNVERIFIED: Dark Lure looks on a goat as it does on a monster, and has no sound (no recording)
        anim(DarkLure.CAST_ANIM)
        spotanim(DarkLure.CAST_SPOTANIM)
        val travel = SpotanimType(DarkLure.TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
        val proj = worldRepo.projAnim(player, goat, travel, DarkLure.PROJANIM)
        TrainingXpSource.note(player, "spell:${spell.obj.internalName}")
        statAdvance(MAGIC, spell.castXp)
        startDarkLureCooldown()
        delay(maxOf(1, proj.durations.serverDelay))
        if (goat.isSlotAssigned && goat.isVisible) goat.spotanim(DarkLure.HIT_SPOTANIM, height = DarkLure.HIT_SPOTANIM_HEIGHT)
        pull(goat)
    }

    private fun ProtectedAccess.pull(goat: Npc) {
        if (!goat.isSlotAssigned || !goat.isVisible) return
        // UNVERIFIED: a lured goat comes straight to the caster, diagonal first (guess)
        val path =
            generateSequence(goat.coords) {
                it.translate((player.coords.x - it.x).sign, (player.coords.z - it.z).sign)
            }
        drive(goat, path.drop(1).takeWhile { it != player.coords }.toList(), LURE_DEATH_SEQ, LURE_XP)
    }

    private fun ProtectedAccess.drive(goat: Npc, path: List<CoordGrid>, jumpSeq: String, xp: Double) {
        var target = goat.coords
        var intoPit = false
        for (next in path) {
            if (inPit(next)) {
                intoPit = true
                break
            }
            if (collision.isWalkBlocked(next)) break
            target = next
        }
        if (target == goat.coords && !intoPit) return
        goat.noneMode()
        goat.clearQueue(DRIVEN_QUEUE)
        goat.clearQueue(FALL_QUEUE)
        val steps = distance(goat.coords, target)
        if (steps > 0) goat.walk(listOf(target), MoveRestrict.PassThru)
        if (intoPit) {
            // UNVERIFIED: a goat falls on the tick after its last step (guess)
            goat.queue(FALL_QUEUE, steps + 1, Fall(player.uid, jumpSeq, xp))
        } else {
            goat.queue(DRIVEN_QUEUE, steps + DRIVEN_REST_TICKS)
        }
    }

    private fun fall(goat: Npc, fall: Fall) {
        // UNVERIFIED: a goat falls for a player who has walked or teleported away, not for one who has logged out (guess)
        val player = fall.player.resolve(players)
        if (player == null || !player.canTakeGoat()) {
            // UNVERIFIED: a goat whose pit is full or cleared when it gets there stays at the edge and wanders again (guess)
            goat.queue(DRIVEN_QUEUE, DRIVEN_REST_TICKS)
            return
        }
        goat.anim(fall.jumpSeq)
        goat.resetMode()
        npcRepo.despawn(goat, GOAT_RESPAWN_TICKS)
        player.setInPit(player.vars[IN_PIT] + 1)
        VarPlayerIntMapSetter.set(player, TRAPPED, 1)
        player.noteHunterXp(goat.visType.gameval)
        player.statAdvance(HUNTER, fall.xp)
        if (player.vars[STATE] == FULL) player.mes("The pit is now filled with goats.", ChatType.Spam)
    }

    private fun Player.canTakeGoat(): Boolean =
        vars[SPIKES_VARBIT] != 0 && vars[STATE] in SPIKED until FULL && vars[IN_PIT] < capacity(stat(HUNTER))

    private fun Player.setInPit(count: Int) {
        VarPlayerIntMapSetter.set(this, IN_PIT, count)
        val cap = capacity(stat(HUNTER))
        val state =
            when {
                count <= 0 -> if (vars[SPIKES_VARBIT] != 0) SPIKED else EMPTY
                count >= cap -> FULL
                count == 1 -> ONE
                else -> SOME
            }
        VarPlayerIntMapSetter.set(this, STATE, state)
    }

    private fun inPit(coords: CoordGrid): Boolean =
        locRepo.findAll(ZoneKey.from(coords)).any { it.id == PIT_TYPE.id && coords in BoundLocInfo(it, PIT_TYPE).bounds().asSequence() }

    private class Fall(val player: PlayerUid, val jumpSeq: String, val xp: Double)

    internal companion object {
        const val HUNTER = "stat.hunter"
        private val RULES = HunterGoatPitRow.getRow("dbrow.hunter_goat_pit")
        val LEVEL: Int get() = RULES.level
        const val SHEEP_HERDER = "quest_sheepherder"
        const val SHEEP_HERDER_PROGRESS = "varp.sheepherderquest"
        val SHEEP_HERDER_COMPLETE: Int = QuestRow.getRow("dbrow.quest_sheepherder").endstate
        const val PIT = "loc.goat_pit"
        private val PIT_TYPE = checkNotNull(ServerCacheManager.getObject(PIT.asRSCM(RSCMType.LOC)))
        const val SPIKES_SUPPLY = "loc.goat_pit_spikes"
        const val PROD_SUPPLY = "loc.goat_pit_prod"
        const val GOAT = "npc.goat_pit_goat"
        const val GEOFF = "npc.goat_pit_helper"
        const val INTRODUCTION = "varbit.goat_pit_introduction"
        const val INTRO_NONE = 0
        const val INTRO_DONE = 1
        const val TRAPPED = "varp.goat_pit_trapped"
        const val SPIKES = "obj.goat_pit_spikes"
        const val PROD = "obj.cattleprod"
        const val HORN = "obj.desert_goat_horn"
        const val FUR = "obj.goat_pit_fur"
        const val PET = "obj.goatpitpet"
        val PET_BASE: Int get() = RULES.petRate
        const val STATE = "varbit.goat_pit_state"
        const val IN_PIT = "varbit.goat_pit_inpit"
        const val SPIKES_VARBIT = "varbit.goat_pit_spikes"

        // UNVERIFIED: the animation of lining the pit (its name in the cache)
        const val LAY_SEQ = "seq.goat_hunting_lay_spikes"
        const val PROD_SEQ = "seq.cattleprod"
        const val PROD_SYNTH = "synth.cattleprod"

        // UNVERIFIED: the goat's jump when prodded, and that it is gone as it starts (its name in the cache)
        const val JUMP_SEQ = "seq.goat_hunting_jump_death"

        // UNVERIFIED: the animation of clearing the pit, with no sound (guess)
        const val CLEAR_SEQ = "seq.human_pickupfloor"
        const val EMPTY = 0
        const val SPIKED = 1
        const val ONE = 2
        const val SOME = 3
        const val FULL = 4
        val PROD_XP: Double get() = RULES.prodXpTenths / 10.0
        val PUSH_TILES: Int get() = RULES.pushTiles
        val GOAT_RESPAWN_TICKS: Int get() = RULES.goatRespawnTicks
        const val DRIVEN_QUEUE = "queue.generic_queue1"
        const val DRIVEN_REST_TICKS = 2
        const val FALL_QUEUE = "queue.generic_queue2"
        const val MAGIC = "stat.magic"
        val LURE_XP: Double get() = RULES.lureXpTenths / 10.0

        // UNVERIFIED: the goat's end when lured (its name in the cache, where it has the sounds of the prodded goat's)
        const val LURE_DEATH_SEQ = "seq.goat_hunting_telegrab_death"
        const val TELEGRAB_PROJANIM = "projanim.goat_lure_telegrab"
        const val TELEGRAB_IMPACT_HEIGHT = 100

        fun capacity(level: Int): Int = HunterTrapScript.byLevel(hunter_goat_pit_capacity, level)

        fun harvestXp(level: Int): Int {
            val l = level.coerceIn(LEVEL, 99)
            return if (l <= 80) 100 + (l - 60) * 3 else 160 + (l - 80)
        }
    }
}
