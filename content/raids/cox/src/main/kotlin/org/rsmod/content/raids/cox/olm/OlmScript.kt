package org.rsmod.content.raids.cox.olm

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.player.vars.enumVarBit
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Gives the raid the Great Olm, and binds its barrier, its claws' and head's damage, and dousing the fire wall. */
class OlmScript
@Inject
constructor(
    private val raids: CoxRaids,
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
) : PluginScript() {
    private val Player.spellbook by enumVarBit<Spellbook>("varbit.spellbook")

    override fun ScriptContext.startup() {
        raids.registerOlm(::OlmRoom)
        onOpLoc1(OlmRoom.BARRIER) { olm()?.passBarrier(this, it.loc.coords, confirm = true) }
        onOpLoc2(OlmRoom.BARRIER) { olm()?.passBarrier(this, it.loc.coords, confirm = false) }
        for (part in listOf(OlmRoom.HEAD_NPC, OlmRoom.LEFT_NPC, OlmRoom.RIGHT_NPC)) {
            onModifyNpcHit(npcType(part)) {
                val room = raids.roomOfNpc(npc) as? OlmRoom ?: return@onModifyNpcHit
                val attacker = hit.sourceSlot?.takeIf { hit.isFromPlayer }?.let { raids.deps.playerList[it] }
                room.modifyHit(npc, hit, attacker)
            }
        }
        onOpNpc1(OlmRoom.FIRE_NPC) { douse(it.npc) }
        onApNpc1(OlmRoom.FIRE_NPC) { douse(it.npc) }
        onOpNpcU(OlmRoom.FIRE_NPC) {
            val room = olm() ?: return@onOpNpcU
            if (!room.isBurning(it.npc)) return@onOpNpcU
            val vessel = VESSELS.entries.firstOrNull { (full, _) -> it.objType.isType(full) }
            if (vessel == null || invReplace(player.inv, vessel.key, 1, vessel.value).failure) {
                player.mes(CANT_DOUSE)
                return@onOpNpcU
            }
            room.extinguish(player, it.npc)
        }
    }

    private fun ProtectedAccess.olm(): OlmRoom? = raids.of(player)?.olmRoom as? OlmRoom

    /**
     * Wiki (Great Olm): a water or ice spell, Humidify or a watering can puts a flame out; no runes
     * go, and a full can or gourd loses a dose. The fire's Douse picks the first that works.
     */
    private fun ProtectedAccess.douse(fire: Npc) {
        val room = olm() ?: return
        if (!room.isBurning(fire)) return
        if (WATER_SPELLS.any { canCast(it) } || canCast(HUMIDIFY)) {
            room.extinguish(player, fire)
            return
        }
        for ((full, empty) in VESSELS) {
            if (invReplace(player.inv, full, 1, empty).success) {
                room.extinguish(player, fire)
                return
            }
        }
        player.mes(CANT_DOUSE)
    }

    private fun ProtectedAccess.canCast(spellObj: String): Boolean {
        val obj = ServerCacheManager.getItem(spellObj.asRSCM(RSCMType.OBJ)) ?: return false
        val spell = spells.getObjSpell(obj) ?: return false
        if (spell.spellbook != player.spellbook || player.magicLvl < spell.levelReq) return false
        return runes.validateSpell(player, spell).none { it.isInvalid }
    }

    private fun npcType(type: String) =
        checkNotNull(ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)))

    private companion object {
        const val CANT_DOUSE = "Only water, ice spells or humidify can douse this flame!"
        const val HUMIDIFY = "obj.68_humidify"
        val WATER_SPELLS =
            listOf(
                "obj.05_water_strike",
                "obj.23_water_bolt",
                "obj.47_water_blast",
                "obj.65_water_wave",
                "obj.85_water_surge",
                "obj.58_ice_rush",
                "obj.70_ice_burst",
                "obj.82_ice_blitz",
                "obj.94_ice_barrage",
            )
        val VESSELS =
            linkedMapOf(
                "obj.watering_can_1" to "obj.watering_can_0",
                "obj.watering_can_2" to "obj.watering_can_1",
                "obj.watering_can_3" to "obj.watering_can_2",
                "obj.watering_can_4" to "obj.watering_can_3",
                "obj.watering_can_5" to "obj.watering_can_4",
                "obj.watering_can_6" to "obj.watering_can_5",
                "obj.watering_can_7" to "obj.watering_can_6",
                "obj.watering_can_8" to "obj.watering_can_7",
                "obj.raids_vial_water" to "obj.raids_vial_empty",
            )
    }
}
