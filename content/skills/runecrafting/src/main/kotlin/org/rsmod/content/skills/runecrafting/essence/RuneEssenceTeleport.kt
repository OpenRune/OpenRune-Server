package org.rsmod.content.skills.runecrafting.essence

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.enums.NamedEnums.essence_mine_teleporter_exits
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.runecrafting.essenceMineTeleporter
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Bounds
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class EssencePortals @Inject constructor(private val worldRepo: WorldRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.blankrunestone_exit_portal") { teleportToMainLand(it.loc) }
        onOpLoc1("loc.blankrunestone_exit_portal_2") { teleportToMainLand(it.loc) }
    }

    private suspend fun ProtectedAccess.teleportToMainLand(portal: BoundLocInfo) {
        mes("You step through the portal...", ChatType.Spam)
        spotanim("spotanim.curse_impact", delay = 30, height = 124)
        worldRepo.projAnim(
            ProjAnim.fromBoundsToPlayer(
                Bounds(portal.coords),
                player,
                "spotanim.curse_travel".asRSCM(RSCMType.SPOTANIM),
                "projanim.essence_mine_exit",
            )
        )
        delay(1)
        telejump(randomizeLocation(returnExit(player)))
        soundSynth("synth.teleport_all")
    }

    companion object {

        private val RUNE_ESSENCE_MINE = CoordGrid(2910, 4832)
        private const val LANDING_RADIUS = 20

        private const val UNRECORDED_TELEPORTER_NPC = "npc.head_wizard"

        fun randomEssenceMineDest(access: ProtectedAccess): CoordGrid =
            access.mapFindSquareNone(RUNE_ESSENCE_MINE, 0, LANDING_RADIUS) ?: RUNE_ESSENCE_MINE

        fun randomizeLocation(base: CoordGrid): CoordGrid {
            if ((0..1).random() == 0) {
                return base
            }
            return CoordGrid(
                x = base.x + (-1..1).random(),
                z = base.z + (-1..1).random(),
            )
        }

        fun checkTeleporter(npc: Npc) {
            check(exitFor(npc.type.id) != null) {
                "Npc is not a rune essence mine teleporter: ${npc.type.internalName}"
            }
        }

        fun returnExit(player: Player): CoordGrid {
            val recorded = exitFor(player.essenceMineTeleporter)
            return recorded ?: checkNotNull(exitFor(UNRECORDED_TELEPORTER_NPC.asRSCM(RSCMType.NPC)))
        }

        private fun exitFor(npcId: Int): CoordGrid? =
            essence_mine_teleporter_exits.backing.entries
                .firstOrNull { (npc, _) -> npc.id == npcId }
                ?.value
    }
}

suspend fun ProtectedAccess.teleportToRuneEssenceMine(npc: Npc, worldRepo: WorldRepository) {
    startDialogue(npc) { teleportToRuneEssenceMine(worldRepo) }
}

suspend fun Dialogue.teleportToRuneEssenceMine(worldRepo: WorldRepository) {
    val npc = checkNotNull(npc) { "Rune essence mine teleport requires an npc dialogue context." }
    EssencePortals.checkTeleporter(npc)
    val dest = EssencePortals.randomEssenceMineDest(access)

    npc.say("Senventior Disthine Molenko!")
    npc.spotanim("spotanim.curse_casting", height = 92)
    worldRepo.soundArea(npc.coords, "synth.curse_cast_and_fire", radius = 10)
    worldRepo.projAnim(
        npc,
        player,
        SpotanimType("spotanim.curse_travel".asRSCM(RSCMType.SPOTANIM)),
        "projanim.essence_mine_teleport",
    )
    access.spotanim("spotanim.curse_impact", delay = 100, height = 124)
    worldRepo.soundArea(player.coords, "synth.curse_hit", delay = 100, radius = 10)
    delay(1)
    npc.facePlayer(player)
    delay(3)
    player.essenceMineTeleporter = npc.type.id
    access.telejump(dest)
    npc.resetFaceEntity()
    access.absorbTeleport(npc)
}

/** The Mage of Zamorak's orb has to see the teleport of [TELEPORTS_TO_ABSORB] different wizards. */
private fun ProtectedAccess.absorbTeleport(wizard: Npc) {
    val slot = inv.indexOfFirst { it.isType("obj.scrying_orb_empty") }
    if (slot == -1) {
        return
    }
    val seen =
        when (wizard.type.gameval) {
            "npc.head_wizard" -> "varbit.rcu_essencespot_wizardstower"
            "npc.aubury" -> "varbit.rcu_essencespot_aubury"
            "npc.ardounge_wizard" -> "varbit.rcu_essencespot_cromperty"
            "npc.gnome_brimstail" -> "varbit.rcu_essencespot_brimstail"
            "npc.guild_wizard" -> "varbit.rcu_essencespot_wizardsguild"
            else -> return
        }
    VarPlayerIntMapSetter.set(player, seen, 1)
    if (ESSENCE_SPOTS.count { player.vars[it] == 1 } < TELEPORTS_TO_ABSORB) {
        return
    }
    val full = checkNotNull(ServerCacheManager.getItem("obj.scrying_orb_full".asRSCM(RSCMType.OBJ)))
    if (invReplaceSlot(inv, slot, count = 1, replacement = full).success) {
        mes("Your scrying orb has absorbed enough teleportation information.")
    }
}

private const val TELEPORTS_TO_ABSORB = 3

private val ESSENCE_SPOTS =
    listOf(
        "varbit.rcu_essencespot_wizardstower",
        "varbit.rcu_essencespot_aubury",
        "varbit.rcu_essencespot_cromperty",
        "varbit.rcu_essencespot_brimstail",
        "varbit.rcu_essencespot_wizardsguild",
    )
