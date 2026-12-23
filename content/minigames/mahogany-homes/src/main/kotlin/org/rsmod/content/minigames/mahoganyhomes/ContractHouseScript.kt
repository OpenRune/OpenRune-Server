package org.rsmod.content.minigames.mahoganyhomes

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onPlayerSoftQueue
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.MahoganyHomesClientRow
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ContractHouseScript @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    override fun ScriptContext.startup() {
        for (client in ContractData.clients) {
            onArea(client.areaGameval) { player.enterHouse(client.id) }
            onAreaExit(client.areaGameval) { player.leaveHouse(client.id) }
            client.hotspots.forEachIndexed { index, hotspot ->
                if (hotspot.t2 == 0) {
                    onOpLoc3(hotspot.t0) { repair(client, index, it.loc) }
                } else {
                    onOpLoc2(hotspot.t0) { remove(client, index, it.loc) }
                    onOpLoc4(hotspot.t0) { build(client, index, it.loc) }
                }
            }
        }
        onPlayerSoftQueue(CLIENT_HAPPY) { player.announceFinished() }
    }

    private suspend fun ProtectedAccess.remove(
        client: MahoganyHomesClientRow,
        index: Int,
        loc: BoundLocInfo,
    ) {
        arriveDelay()
        if (!player.isWorkingFor(client)) return
        when (player.hotspotState(index)) {
            HotspotState.UNWANTED -> {
                faceLoc(loc)
                player.setHotspotState(index, HotspotState.EMPTY)
                anim("seq.human_throw_away")
                soundSynth(random.pick("synth.demolish_1", "synth.demolish_2"), delay = DEMOLISH_DELAY)
            }
            in HotspotState.BUILT + 1..HotspotState.BUILT + ContractData.tiers.size ->
                startDialogue { chatPlayer(happy, "I think this is fine as it is.") }
        }
    }

    private suspend fun ProtectedAccess.build(
        client: MahoganyHomesClientRow,
        index: Int,
        loc: BoundLocInfo,
    ) {
        arriveDelay()
        if (!canWorkOn(client, index, HotspotState.EMPTY)) return
        val tier = player.contractTier
        val planks = client.hotspots[index].t2
        if (!takeMaterials(tier.plankGameval, tier.plank.name, planks)) return
        player.setHotspotState(index, HotspotState.BUILT + tier.id)
        craft(loc)
        construction(tier.buildXpTenths / 10.0 * planks)
        announceIfFinished()
    }

    private suspend fun ProtectedAccess.repair(
        client: MahoganyHomesClientRow,
        index: Int,
        loc: BoundLocInfo,
    ) {
        arriveDelay()
        if (!canWorkOn(client, index, HotspotState.BROKEN)) return
        val tier = player.contractTier
        val steelBar = client.hotspots[index].t3
        val taken =
            if (steelBar) {
                takeMaterials("obj.steel_bar", "steel bar", 1)
            } else {
                takeMaterials(tier.plankGameval, tier.plank.name, 1)
            }
        if (!taken) return
        player.setHotspotState(index, HotspotState.REPAIRED)
        craft(loc)
        construction(if (steelBar) STEEL_BAR_REPAIR_XP else tier.repairXpTenths / 10.0)
        announceIfFinished()
        delay(1)
    }

    private fun Player.isWorkingFor(client: MahoganyHomesClientRow): Boolean =
        contractClientId == client.id && isInHouseOf(client.id)

    private fun ProtectedAccess.canWorkOn(
        client: MahoganyHomesClientRow,
        index: Int,
        state: Int,
    ): Boolean {
        if (!player.contractActive || !player.isWorkingFor(client)) return false
        if (player.hotspotState(index) != state) return false
        val hammer = ContractData.hammers.any { it in inv || it in player.worn }
        val saw = ContractData.saws.any { it in inv || it in player.worn }
        if (hammer && saw) return true
        // UNVERIFIED: no recording works without tools; the texts are those of Daddy's Home.
        mes(
            when {
                saw -> "You need a hammer to build furniture."
                hammer -> "You need a saw to build furniture."
                else -> "You need a hammer and a saw to build furniture."
            }
        )
        return false
    }

    private fun ProtectedAccess.takeMaterials(material: String, name: String, count: Int): Boolean {
        if (invDel(inv, material, count).success) return true
        // UNVERIFIED: no recording runs out of materials; the text is that of Daddy's Home.
        mes("You don't have enough ${name.lowercase()}s to build that.")
        return false
    }

    private fun ProtectedAccess.craft(loc: BoundLocInfo) {
        faceLoc(loc)
        anim("seq.human_poh_build")
        soundSynth("synth.poh_build_wood")
    }

    private fun ProtectedAccess.construction(xp: Double) {
        statAdvance("stat.construction", xp * xpMods.get(player, "stat.construction"))
    }

    private fun ProtectedAccess.announceIfFinished() {
        if (player.hasFinishedContract()) {
            softQueue(CLIENT_HAPPY, 1)
        }
    }

    private fun Player.announceFinished() {
        if (!hasFinishedContract()) return
        val client = contractClient
        val pronoun = if (client.female) "her" else "him"
        mes(
            "@mes_hl_gre@${client.name} seems happy with your work. Talk to $pronoun for your " +
                "reward. </col>"
        )
    }

    private companion object {
        const val CLIENT_HAPPY = "queue.mahogany_homes_client_happy"
        const val STEEL_BAR_REPAIR_XP = 120.0
        const val DEMOLISH_DELAY = 20
    }
}
