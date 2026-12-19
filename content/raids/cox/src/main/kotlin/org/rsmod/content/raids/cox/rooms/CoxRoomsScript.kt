package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.raids.cox.layout.CoxRoomType
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Gives the raid its room kinds, and binds what raiders use inside them. */
class CoxRoomsScript @Inject constructor(private val raids: CoxRaids) : PluginScript() {
    override fun ScriptContext.startup() {
        raids.registerRoom(CoxRoomType.DarkAltarRoom, ::MysticsRoom)
        raids.registerRoom(CoxRoomType.LizardmenShaman, ::ShamansRoom)
        raids.registerRoom(CoxRoomType.Guardians, ::GuardiansRoom)
        raids.registerRoom(CoxRoomType.Vanguard, ::VanguardsRoom)
        raids.registerRoom(CoxRoomType.Tekton, ::TektonRoom)
        raids.registerRoom(CoxRoomType.Muttadiles, ::MuttadilesRoom)
        raids.registerRoom(CoxRoomType.VasaNistirio, ::VasaRoom)
        raids.registerRoom(CoxRoomType.Vespula, ::VespulaRoom)
        raids.registerRoom(CoxRoomType.IceDemon, ::IceDemonRoom)
        raids.registerRoom(CoxRoomType.DeathlyRoom, ::TightropeRoom)
        raids.registerRoom(CoxRoomType.CreatureKeeper, ::ThievingRoom)
        raids.registerRoom(CoxRoomType.CrabPuzzle, ::CrabsRoom)
        raids.registerRoom(CoxRoomType.SmallScavengerRunt, ::ScavengersRoom)
        raids.registerRoom(CoxRoomType.LargeScavengerBeast, ::ScavengersRoom)
        raids.registerRoom(CoxRoomType.ResourcesA, ::ResourcesRoom)
        raids.registerRoom(CoxRoomType.ResourcesB, ::ResourcesRoom)
        for (crab in CrabsRoom.CRABS) {
            onOpNpc3(crab) { room<CrabsRoom>()?.smash(this, it.npc) }
            onModifyNpcHit(checkNotNull(ServerCacheManager.getNpc(crab.asRSCM(RSCMType.NPC)))) { (raids.roomOfNpc(npc) as? CrabsRoom)?.modifyHit(npc, hit) }
        }
        onOpLoc1(ThievingRoom.CHEST_CLOSED) { room<ThievingRoom>()?.openChest(this, it.loc) }
        for (pick in ThievingRoom.LOCKPICKS) {
            onOpLocU(ThievingRoom.CHEST_CLOSED, pick) { room<ThievingRoom>()?.openChest(this, it.loc) }
        }
        for (trough in listOf(ThievingRoom.TROUGH, ThievingRoom.TROUGH_FULL)) {
            onOpLoc1(trough) { room<ThievingRoom>()?.deposit(this, it.loc) }
            onOpLocU(trough, ThievingRoom.GRUBS) { room<ThievingRoom>()?.deposit(this, it.loc) }
        }
        onOpLoc1(ThievingRoom.KEEPER) { room<ThievingRoom>()?.searchKeeper(this) }
        onOpLoc1(TightropeRoom.ROPE) { room<TightropeRoom>()?.cross(this, it.loc.coords) }
        onOpLoc1(TightropeRoom.KEYSTONE_LOC) { if (raids.inside(player) != null) room<TightropeRoom>()?.takeKeystone(this) }
        onOpLoc1(TightropeRoom.BARRIER) { room<TightropeRoom>()?.dispel(this) }
        onOpLocU(TightropeRoom.BARRIER, TightropeRoom.KEYSTONE) { room<TightropeRoom>()?.dispel(this) }
        onOpLoc1(IceDemonRoom.UNLIT) { room<IceDemonRoom>()?.useBrazier(this, it.loc.coords) }
        onOpLoc1(IceDemonRoom.LIT) { room<IceDemonRoom>()?.useBrazier(this, it.loc.coords) }
        onModifyNpcHit(checkNotNull(ServerCacheManager.getNpc(IceDemonRoom.DEMON.asRSCM(RSCMType.NPC)))) { (raids.roomOfNpc(npc) as? IceDemonRoom)?.modifyHit(hit) }
        onOpLoc1(VespulaRoom.TENDRIL) {
            val room = room<VespulaRoom>() ?: return@onOpLoc1
            forcedWalk(room.tendrilCrossing(player, it.loc.coords), 2)
        }
        onOpLoc1(VespulaRoom.ROOT) { room<VespulaRoom>()?.pickRoot(this, it.loc.coords) }
        for (grub in VespulaRoom.GRUBS) {
            onOpNpc1(grub) { room<VespulaRoom>()?.feed(this, it.npc) }
            onOpNpcU(grub) {
                val room = room<VespulaRoom>() ?: return@onOpNpcU
                if (it.objType.isType(VespulaRoom.BLOSSOM)) room.feed(this, it.npc) else room.wrongFood(player)
            }
        }
        onOpLoc1(VasaRoom.FIRE) {
            val room = room<VasaRoom>() ?: return@onOpLoc1
            forcedWalk(room.fireCrossing(player, it.loc.coords), 2)
        }
        onOpLoc1(MuttadilesRoom.TENDRILS) {
            val room = room<MuttadilesRoom>() ?: return@onOpLoc1
            forcedWalk(room.tendrilCrossing(player, it.loc.coords), 2)
        }
        onOpNpc1(MuttadilesRoom.TREE) { room<MuttadilesRoom>()?.chop(this, it.npc) }
        onOpLoc1(TektonRoom.FIRE) {
            val room = room<TektonRoom>() ?: return@onOpLoc1
            forcedWalk(room.fireCrossing(player, it.loc.coords), 2)
        }
        onOpLoc1(ShamansRoom.TENDRIL) {
            val room = room<ShamansRoom>() ?: return@onOpLoc1
            forcedWalk(room.tendrilCrossing(player, it.loc.coords), 2)
        }
        onOpLoc1(MysticsRoom.PORTAL_START) { mysticsRoom()?.travel(player, toEnd = true) }
        onOpLoc1(MysticsRoom.PORTAL_END) { mysticsRoom()?.travel(player, toEnd = false) }
        onOpLoc1(MysticsRoom.PORTAL_MIDDLE) {
            val room = mysticsRoom() ?: return@onOpLoc1
            val toEnd = choice2("End of the room", true, "Start of the room", false, title = "Choose location")
            room.travel(player, toEnd)
        }
    }

    private inline fun <reified T> ProtectedAccess.room(): T? {
        val raid = raids.inside(player) ?: return null
        return raids.roomAt(raid, player.coords) as? T
    }

    private fun ProtectedAccess.mysticsRoom(): MysticsRoom? = room()
}
