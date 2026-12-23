package org.rsmod.content.quest.area.wilderness.magearena

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The chamber behind Kolodion's pool, where a battle mage picks a god and earns a staff. */
class MageArenaChamber
@Inject
constructor(
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
    private val shops: Shops,
) : PluginScript() {
    private var Player.miniquestsCompleted by intVarBit("varbit.miniquests_completed_count")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.magearena_waterportal1") { enterChamber() }
        onOpLoc1("loc.magearena_waterportal2") { jumpIntoPool(CHAMBER_EDGE, -2, CAVE_EDGE) }
        for (god in ArenaGod.entries) {
            onOpLoc1(god.statue) { chant(it.loc, god) }
        }
        onOpNpc1("npc.magearena_guardian") { startDialogue(it.npc) { talk(it.npc) } }
    }

    private suspend fun ProtectedAccess.enterChamber() {
        if (!QuestRequirements.hasReached(player, MAGE_ARENA_MINIQUEST, MAGE_ARENA_VARP, STAGE_DUEL_WON)) {
            // UNVERIFIED: the wiki says the pool can't be used yet, but not what it answers.
            mes(constants.dm_default)
            return
        }
        jumpIntoPool(CAVE_EDGE, 2, CHAMBER_EDGE)
    }

    private suspend fun ProtectedAccess.jumpIntoPool(edge: CoordGrid, jump: Int, destination: CoordGrid) {
        mesbox("You step into the pool of sparkling water. You feel energy rush through your veins.")
        playerWalkWithMinDelay(edge)
        delay(1)
        anim("seq.human_spot_jump")
        exactMove(
            start = edge,
            end = edge.translateZ(jump),
            delay1 = 20,
            delay2 = 35,
            dir = if (jump > 0) constants.em_face_north else constants.em_face_south,
            teleportType = TeleportType.Exempt,
        )
        delay(2)
        anim("seq.human_smokepuff_tele_disappear")
        spotanim("spotanim.watersplash")
        soundSynth("synth.pool_plop")
        delay(2)
        resetAnim()
        telejump(destination, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.chant(statue: BoundLocInfo, god: ArenaGod) {
        val chant = "You kneel and chant to ${god.displayName}..."
        mesboxNp(chant)
        arriveDelay()
        anim("seq.human_pray", delay = 10)
        if (player.mageArenaStage != STAGE_DUEL_WON) {
            delay(2)
            takeCapes(god, chant)
            return
        }
        delay(1)
        player.mageArenaStage = STAGE_CAPE_CHOSEN
        smokepuff(statue.coords)
        delay(1)
        objRepo.add(god.cape, statue.coords, CAPE_TICKS, receiver = player, reveal = CAPE_TICKS)
        mesbox("$chant<br>$RUSH<br>Suddenly a cape appears before you.")
    }

    private suspend fun ProtectedAccess.takeCapes(god: ArenaGod, chant: String) {
        if (inv.isFull()) {
            mesbox(
                "$chant<br>... but there is no response.<br>" +
                    "You feel that making space in your inventory could help."
            )
            return
        }
        val menu =
            SkillMultiConfig(
                actionType = SkillingActionType.TAKE_ALT_1,
                verb = "take",
                entries = listOf(SkillMultiEntry(god.cape)),
                maxCountProvider = { inv, _ -> inv.freeSpace() },
                defaultAmount = 1,
                eventsEndAtMaxCount = true,
                eventsAfterSetup = true,
            )
        openSkillMulti(menu) { selection ->
            if (invAdd(inv, god.cape, selection.amount).failure) return@openSkillMulti
            smokepuff(coords)
            mesbox("$chant<br>$RUSH<br>Suddenly a cape appears in your pack.")
        }
    }

    private fun ProtectedAccess.smokepuff(tile: CoordGrid) {
        spotanimMap(worldRepo, "spotanim.smokepuff_large", tile, height = 60)
        soundSynth("synth.smokepuff")
    }

    private suspend fun Dialogue.talk(guardian: Npc) {
        val stage = player.mageArenaStage
        when {
            stage == STAGE_CAPE_CHOSEN -> reviewChoice()
            stage < STAGE_DUEL_WON &&
                QuestRequirements.hasCompleted(player, MAGE_ARENA_MINIQUEST) -> offerStaffs(guardian)
            stage < STAGE_COMPLETE -> explainStatues()
            else -> offerStaffs(guardian)
        }
    }

    // UNVERIFIED: the words are the wiki's; every recording visits him with a cape.
    private suspend fun Dialogue.explainStatues() {
        chatPlayer(neutral, "Hello my friend, Kolodion sent me down.")
        chatNpc(shifty, "Sssshhh... the gods are talking. I can hear their whispers.")
        chatNpc(quiz, "Can you hear them adventurer, they're calling you.")
        chatPlayer(confused, "Erm... ok!")
        chatNpc(neutral, "Go chant at the statue of the god you most wish to represent in this world, you will be rewarded.")
        chatNpc(neutral, "Once you are done, come back to me. I shall supply you with a mage staff ready for battle.")
    }

    private suspend fun Dialogue.reviewChoice() {
        chatPlayer(neutral, "Hi.")
        chatNpc(quiz, "Hello adventurer, have you made your choice?")
        chatPlayer(neutral, "I have.")
        val god = ArenaGod.entries.firstOrNull { it.cape in player.worn || it.cape in player.inv }
        if (god == null) {
            chatNpc(quiz, "Good, good, I hope you have chosen well. Have you been rewarded with a cape from your chosen god?")
            chatPlayer(sad, "I'm afraid I don't have it with me.")
            chatNpc(neutral, "Once you have your cape come back to me, and I shall supply you with a mage staff ready for battle.")
            return
        }
        chatNpc(neutral, "Good, good, I hope you have chosen well. I will now present you with a magic staff. This, along with the cape awarded to you by your chosen god, are all the weapons and armour you will need here.")
        if (player.mageArenaStage != STAGE_CAPE_CHOSEN) return
        player.mageArenaStage = STAGE_COMPLETE
        player.miniquestsCompleted++
        access.invAddOrDrop(objRepo, god.staff)
        objbox(god.staff, "The guardian hands you an ornate magic staff.")
    }

    private suspend fun Dialogue.offerStaffs(guardian: Npc) {
        chatPlayer(neutral, "Hello again.")
        chatNpc(quiz, "Hello adventurer, are you looking for another staff?")
        when (
            choice3(
                "What do you have to offer?", 1,
                "No thanks.", 2,
                "Tell me what you know about the charge spell.", 3,
            )
        ) {
            1 -> shops.open(player, guardian)
            2 -> {
                chatPlayer(neutral, "No thanks.")
                chatNpc(neutral, "Well let me know if you need one.")
            }
            else -> {
                chatPlayer(quiz, "Tell me what you know about the charge spell.")
                chatNpc(shifty, "We believe the spells are gifts from the gods. The charge spell draws even more power from the cosmos.")
                chatNpc(shifty, "While wearing a matching cape and staff it will add 50% more damage to that already caused by battle mage spells for several minutes.")
                chatPlayer(happy, "Good stuff.")
            }
        }
    }

    private companion object {
        const val CAPE_TICKS = 50
        const val RUSH = "You feel a rush of energy charge through your veins."
        val CAVE_EDGE = CoordGrid(2542, 4718, 0)
        val CHAMBER_EDGE = CoordGrid(2509, 4689, 0)
    }
}
