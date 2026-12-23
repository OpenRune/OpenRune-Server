package org.rsmod.content.areas.misc.fossilisland

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.enums.DaddysHomeEnums.daddys_home_hammers
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The machines in the House on the Hill that make wyvern shields and enchant pendants. */
class HouseMachines @Inject constructor(private val worldRepo: WorldRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(SHIELD_MACHINE) { useShieldMachine(it.loc) }
        onOpLocU(SHIELD_MACHINE, SHIELD) { useShieldMachine(it.loc) }
        onOpLocU(SHIELD_MACHINE, VISAGE) { useShieldMachine(it.loc) }
        for (pendant in PENDANTS) {
            onOpLocU("loc.fossil_lab_necklace_enchanter", pendant) { enchantPendant(pendant) }
        }
    }

    suspend fun ProtectedAccess.useShieldMachine(machine: BoundLocInfo) {
        val shield = SHIELD in inv
        val visage = VISAGE in inv
        if (!shield && !visage) {
            mesbox("The machine seems to have two depressions and various mechanisms. It looks dormant.")
            return
        }
        if (!shield) {
            objbox(
                VISAGE,
                "The visage appears to fit in one of the nooks in this machine, but it doesn't do " +
                    "anything.",
            )
            return
        }
        if (!visage) {
            objbox(
                SHIELD,
                "The shield appears to fit in one of the nooks in this machine, but it doesn't do " +
                    "anything.",
            )
            return
        }
        if (daddys_home_hammers.none { (_, hammer) -> hammer != null && hammer in inv }) {
            mes("You need a hammer to make things work.")
            return
        }
        // UNVERIFIED: the wiki has only the Magic refusal. The Smithing one is worded like it.
        for ((stat, name) in listOf("stat.smithing" to "Smithing", "stat.magic" to "Magic")) {
            if (stat(stat) < LEVEL) {
                mesbox(
                    "You need a $name level of at least $LEVEL to construct an ancient wyvern shield."
                )
                return
            }
        }
        makeShield(machine)
    }

    private suspend fun ProtectedAccess.makeShield(machine: BoundLocInfo) {
        anim("seq.human_smithing")
        delay(4)
        anim("seq.human_casting")
        spotanim("spotanim.teleport_casting", delay = 32, height = 128)
        worldRepo.locAnim(machine, "seq.fi_dkl_shield_machine_active")
        soundSynth("synth.charge")
        delay(3)
        worldRepo.locAnim(machine, "seq.fi_dkl_shield_machine_inactive")
        val made =
            player.invTransaction(inv) {
                val carried = select(inv)
                delete(carried, SHIELD.asRSCM(RSCMType.OBJ), count = 1)
                delete(carried, VISAGE.asRSCM(RSCMType.OBJ), count = 1)
                add(carried, WYVERN_SHIELD.asRSCM(RSCMType.OBJ), count = 1)
            }
        if (!made.success) {
            return
        }
        statAdvance("stat.magic", XP)
        statAdvance("stat.smithing", XP)
        statSub("stat.magic", constant = stat("stat.magic"), percent = 0)
        objbox(
            WYVERN_SHIELD,
            "At great cost to your personal magical energies, you have crafted the wyvern visage " +
                "and elemental shield into an ancient wyvern shield.",
        )
    }

    /** UNVERIFIED: nobody recorded this. The text is the wiki's; it names no animation or sound. */
    private suspend fun ProtectedAccess.enchantPendant(pendant: String) {
        vars["varbit.digsite_pendant_house"] = 1
        objbox(pendant, "The necklace glows brightly. It seems to bind its magic to this place.")
    }

    private companion object {
        const val SHIELD_MACHINE = "loc.fossil_lab_shield_maker"
        const val SHIELD = "obj.elemental_shield"
        const val VISAGE = "obj.wyvern_visage"
        const val WYVERN_SHIELD = "obj.wyvern_shield_uncharged"
        const val LEVEL = 66
        const val XP = 2000.0

        val PENDANTS =
            listOf(
                "obj.necklace_of_digsite_1",
                "obj.necklace_of_digsite_2",
                "obj.necklace_of_digsite_3",
                "obj.necklace_of_digsite_4",
                "obj.necklace_of_digsite_5",
            )
    }
}
