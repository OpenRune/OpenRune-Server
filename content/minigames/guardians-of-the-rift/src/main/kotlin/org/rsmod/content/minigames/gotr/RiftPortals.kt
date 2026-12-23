package org.rsmod.content.minigames.gotr

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseAgilityLvl
import org.rsmod.api.player.stat.runecraftingLvl
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.GotrPortalRow
import org.rsmod.content.minigames.gotr.RiftMap.level
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.runecrafting.altar.AltarExitEvent
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The portal guardians, the altars behind them and the ways to the guardian remains. */
class RiftPortals @Inject constructor(private val game: RiftGame, private val hud: RiftHud) :
    PluginScript() {
    override fun ScriptContext.startup() {
        for (portal in RiftMap.portals) {
            onOpLoc1(portal.portalGameval) { enter(portal) }
            onOpLoc2(portal.portalGameval) { toggleTalisman(portal) }
            onOpLocU(portal.portalGameval, portal.talismanGameval) { shatterTalisman(portal) }
        }
        onProtectedEvent<AltarExitEvent>(AltarExitEvent.ID) { returnFromAltar(it.altar.altarObject.id) }

        onOpLoc1("loc.gotr_agility_portal_top") { enterMine() }
        onOpLoc1("loc.gotr_agility_portal_bottom_child") { leaveMine() }
        onOpLoc1("loc.gotr_agility_shortcut_top") { climbRubble(RUBBLE_BOTTOM) }
        onOpLoc1("loc.gotr_agility_shortcut_bottom") { climbRubble(RUBBLE_TOP) }
    }

    private suspend fun ProtectedAccess.enter(portal: GotrPortalRow) {
        arriveDelay()
        if (!game.isOpen(portal)) {
            mes("The Guardian is dormant. Its energy might return soon.")
            return
        }
        if (!canEnter(portal)) return
        travel(portal)
    }

    private suspend fun ProtectedAccess.shatterTalisman(portal: GotrPortalRow) {
        arriveDelay()
        if (!canEnter(portal)) return
        if (invDel(inv, portal.talismanGameval, 1).failure) return
        spam("The portal talisman shatters and you find yourself at the altar it originated from.")
        travel(portal)
    }

    /** UNVERIFIED: the wording for a missing level or quest has never been recorded. */
    private suspend fun ProtectedAccess.canEnter(portal: GotrPortalRow): Boolean {
        if (player.runecraftingLvl < portal.level) {
            mesbox("You need a Runecraft level of ${portal.level} to use this.")
            return false
        }
        val quest = portal.quest
        if (quest != null && !QuestRequirements.hasCompleted(player, quest)) {
            mesbox("You need to complete ${portal.questName} to use this.")
            return false
        }
        val stone = RiftItems.stones.firstOrNull { inv.count(it) > 0 } ?: return true
        startDialogue {
            chatNpcSpecific(
                title = "The Great Guardian",
                type = "npc.gotr_great_guardian",
                mesanim = neutral,
                text = "Human, I need the power of the guardian stones.",
            )
        }
        objbox(
            stone,
            "You should feed the guardian stones to the Great Guardian before making more of them.",
        )
        return false
    }

    private suspend fun ProtectedAccess.travel(portal: GotrPortalRow) {
        stepThrough(
            portal.model,
            portal.colour,
            random.pick(portal.landings),
            "You step through the rift and find yourself at the ${portal.name} Altar.",
        )
    }

    private suspend fun ProtectedAccess.returnFromAltar(altar: Int) {
        val portal = RiftMap.portals.firstOrNull { it.altar.id == altar } ?: return
        stepThrough(
            portal.model,
            portal.colour,
            RiftMap.ALTAR_RETURN,
            "You step through the portal and find yourself back in the temple.",
        )
    }

    private suspend fun ProtectedAccess.enterMine() {
        player.isAtHugeRemains = true
        stepThroughMine(RiftMap.HUGE_REMAINS)
    }

    private suspend fun ProtectedAccess.leaveMine() {
        val landing =
            mapFindSquareNone(RiftMap.GREAT_GUARDIAN, minRadius = 0, maxRadius = MINE_EXIT_RADIUS)
        player.isAtHugeRemains = false
        stepThroughMine(landing ?: RiftMap.ALTAR_RETURN)
    }

    private suspend fun ProtectedAccess.stepThroughMine(dest: CoordGrid) =
        stepThrough(
            MINE_MODEL,
            MINE_COLOUR,
            dest,
            "You step through the portal and find yourself in another part of the temple.",
        )

    private suspend fun ProtectedAccess.stepThrough(
        model: Int,
        colour: Int,
        dest: CoordGrid,
        message: String,
    ) {
        resetAnim()
        soundSynth("synth.ft_fairy_teleport")
        hud.startPortalEffect(player, model, colour)
        delay(PORTAL_TICKS)
        spam(message)
        telejump(dest)
        hud.endPortalEffect(player)
    }

    /** UNVERIFIED: the message that the option gives has never been recorded, so there is none. */
    private fun ProtectedAccess.toggleTalisman(portal: GotrPortalRow) {
        VarPlayerIntMapSetter.set(player, portal.toggle, 1 - player.vars[portal.toggle])
    }

    private suspend fun ProtectedAccess.climbRubble(to: CoordGrid) {
        if (player.baseAgilityLvl < RUBBLE_LEVEL) {
            mes("You need an Agility level of $RUBBLE_LEVEL to climb the rubble.")
            return
        }
        delay(1)
        anim("seq.death_human_climbing_down")
        delay(1)
        exactMove(coords, to, delay1 = 0, delay2 = RUBBLE_GLIDE, dir = FACE_WEST)
        soundSynth("synth.climbing_loop", loops = 6, delay = 19)
        delay(RUBBLE_TICKS)
        resetAnim()
        soundSynth("synth.fall_land")
    }

    private companion object {
        const val PORTAL_TICKS = 2
        const val MINE_MODEL = 44090
        const val MINE_COLOUR = 15855475
        const val MINE_EXIT_RADIUS = 6

        const val RUBBLE_LEVEL = 56
        const val RUBBLE_TICKS = 3
        const val RUBBLE_GLIDE = 90
        const val FACE_WEST = 512
        val RUBBLE_TOP = CoordGrid(3633, 9503)
        val RUBBLE_BOTTOM = CoordGrid(3637, 9503)
    }
}
