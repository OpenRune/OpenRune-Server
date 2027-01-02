package org.rsmod.content.quest.area.kandarin.treegnomevillage

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.isSpawnOwnedBy
import org.rsmod.api.npc.owner.isSpawnOwnedByOther
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORBS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FIND_WARLORD
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_ORB_FOUND
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_WARLORD_DEAD
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The warlord everyone sees only talks. Each challenger fights a copy of their own. */
class KhazardWarlord
@Inject
constructor(
    private val quest: TreeGnomeVillageQuest,
    private val npcRepo: NpcRepository,
    private val npcs: NpcList,
    private val players: PlayerList,
    private val interactions: AiPlayerInteractions,
    private val worldQueues: WorldQueueList,
    private val mapClock: MapClock,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.khazard_warlord") { talkTo(it.npc) }
        onAiTimer(FIGHTER) { checkInterest(npc) }
        onNpcHit(checkNotNull(ServerCacheManager.getNpc(FIGHTER))) {
            if (npc.hitpoints > 0) npc.aiTimer(IDLE_TICKS)
        }
        onPlayerLogin { player.fightingWarlord = false }
        onPlayerLogout { fighters(player).forEach { npcRepo.del(it, Int.MAX_VALUE) } }
    }

    private suspend fun ProtectedAccess.talkTo(warlord: Npc) {
        var fight = false
        startDialogue(warlord) { fight = talk() }
        if (fight) startFight(warlord)
    }

    /** Returns whether the warlord is about to attack. */
    private suspend fun Dialogue.talk(): Boolean {
        val stage = quest.stage(player)
        when {
            stage < STAGE_ORB_FOUND -> {
                chatPlayer(happy, "Hello, how are you?")
                chatNpc(
                    angry,
                    "Don't speak to me you insignificant wretch! Die in the name of Khazard!",
                )
            }
            stage == STAGE_ORB_FOUND -> {
                chatPlayer(neutral, "Hello there.")
                chatNpc(angry, "You think you're so clever. You know nothing!")
                chatPlayer(confused, "What?")
                chatNpc(angry, "I'll crush you and those pesky little green men!")
            }
            stage == STAGE_FIND_WARLORD -> {
                chatPlayer(angry, "You there, stop!")
                chatNpc(angry, "Go back to your pesky little green friends.")
                chatPlayer(angry, "I've come for the orbs.")
                chatNpc(
                    angry,
                    "You're out of your depth traveller. These orbs are part of a much " +
                        "larger picture.",
                )
                chatPlayer(angry, "They're stolen goods, now give them here!")
                chatNpc(angry, "Ha, you really think you stand a chance? I'll crush you.")
                return true
            }
            // UNVERIFIED: he fights again after his defeat, even after the quest (guess).
            else -> {
                chatPlayer(confused, "I thought I killed you?")
                chatNpc(
                    angry,
                    "Fool, warriors blessed by Khazard don't die. You can't kill that which " +
                        "is already dead. However I can kill you!",
                )
                return true
            }
        }
        return false
    }

    private suspend fun ProtectedAccess.startFight(warlord: Npc) {
        if (player.fightingWarlord || fighters(player).any()) return
        player.fightingWarlord = true
        val fighter = Npc(FIGHTER, warlord.coords)
        npcRepo.add(fighter, Int.MAX_VALUE)
        fighter.assignSpawnOwner(player, this@KhazardWarlord.mapClock.cycle)
        fighter.aiTimer(IDLE_TICKS)
        fighter.facePlayer(player)
        player.currentHintArrow = HINT_ARROW_NPC
        MiscOutput.hintArrowReset(player)
        MiscOutput.hintArrowNpc(player, fighter.slotId)
        delay(1)
        if (fighter.isSlotAssigned) fighter.opPlayer2(player, interactions)
    }

    /** He gives up on an owner who neither hits him nor stands within his reach. */
    // UNVERIFIED: how long he waits before giving up, and that his arrow goes too (guess).
    private fun checkInterest(fighter: Npc) {
        if (fighter.hitpoints <= 0) return
        val owner = fighter.spawnOwner.resolve(players)
        if (owner != null && fighter.isWithinDistance(owner, 1)) {
            fighter.aiTimer(IDLE_TICKS)
            return
        }
        fighter.say("Bah, enough of you!")
        worldQueues.add(LEAVE_TICKS) {
            if (!fighter.isSlotAssigned || fighter.hitpoints <= 0) return@add
            npcRepo.del(fighter, Int.MAX_VALUE)
            val player = fighter.spawnOwner.resolve(players) ?: return@add
            player.fightingWarlord = false
            player.currentHintArrow = 0
            MiscOutput.hintArrowReset(player)
        }
    }

    private fun fighters(player: Player): List<Npc> =
        npcs.ownedBy(player).filter { it.isType(FIGHTER) }.toList()

    companion object {
        const val FIGHTER = "npc.khazard_warlord_combat"
        private const val IDLE_TICKS = 50
        private const val LEAVE_TICKS = 2
        private const val HINT_ARROW_NPC = 7
    }
}

class WarlordAttackHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (npc.isType(KhazardWarlord.FIGHTER) && npc.isSpawnOwnedByOther(player)) {
            // UNVERIFIED: the message for attacking another player's warlord (guess).
            NpcAttackValidateResult.Deny("This is not your target.")
        } else {
            NpcAttackValidateResult.Pass
        }
}

class WarlordKillHook
@Inject
constructor(
    private val quest: TreeGnomeVillageQuest,
    private val launcher: ProtectedAccessLauncher,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val players: PlayerList,
) : NpcDeathKillHook {
    @OptIn(InternalApi::class)
    override fun onKill(context: NpcDeathKillContext) {
        val npc = context.npc
        val player = context.hero
        if (!npc.isType(KhazardWarlord.FIGHTER) || !npc.isSpawnOwnedBy(player)) return
        val puff = SpotanimType("spotanim.smokepuff".asRSCM(RSCMType.SPOTANIM))
        worldRepo.spotanimMap(puff, npc.coords, height = 10)
        worldRepo.soundArea(npc.coords, "synth.smokepuff", radius = SOUND_RADIUS)
        worldRepo.soundArea(
            npc.coords,
            "synth.myarm_male_scream",
            delay = 10,
            radius = SOUND_RADIUS,
        )
        returnLater(player)
        if (quest.stage(player) != STAGE_FIND_WARLORD) return
        launcher.launchLenient(player) {
            if (quest.stage(player) != STAGE_FIND_WARLORD) return@launchLenient
            quest.setStage(this, STAGE_WARLORD_DEAD)
            objbox(
                ORBS,
                ITEM_ZOOM,
                "As the warlord falls to the ground, a ghostly vapour floats upwards from " +
                    "his battle-worn armour. Out of sight you hear a shrill scream in the still " +
                    "air. You spot the orbs of protection among his remains.",
            )
        }
    }

    private fun returnLater(player: Player) {
        val uid = player.uid
        worldQueues.add(RETURN_TICKS) { uid.resolve(players)?.fightingWarlord = false }
    }

    private companion object {
        const val RETURN_TICKS = 30
        const val SOUND_RADIUS = 5
    }
}

private var Player.fightingWarlord by boolVarBit("varbit.khazard_warlord_fighting")
private var Player.currentHintArrow by intVarBit("varbit.current_hint_arrow")
