package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.other.pets.PetForm
import org.rsmod.content.other.pets.PetHouse
import org.rsmod.content.other.pets.PetInsurance
import org.rsmod.content.other.pets.RoamingPets
import org.rsmod.content.other.pets.cats.Cats
import org.rsmod.content.other.pets.ownsPet
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

class MenagerieActions
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val insurance: PetInsurance,
    private val roamingPets: RoamingPets,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
) : PluginScript() {

    private class RoamingPet(val form: PetForm, val npc: Npc)

    private val roaming = HashMap<PlayerUid, MutableList<RoamingPet>>()

    override fun ScriptContext.startup() {
        for ((house, limit) in PetHouseLimits.byLoc) {
            onProtectedEvent<LocEvents.Op1>(house) { openPetHouse() }
            onOpLocU(checkNotNull(ServerCacheManager.getObject(house))) {
                store(it.objType, limit)
            }
        }
        for (arena in ARENAS) {
            onOpLocU(arena) { letOut(it.objType, it.loc.coords) }
        }
        val petList =
            PohLocResolver.requireLocId("loc.poh_menagerie_petlist_1", op = 1, action = "Read pet list")
        onProtectedEvent<LocEvents.Op1>(petList) { openPetList() }
        onIfClose("interface.poh_menagerie") { player.stopInvTransmit(PetHouse.inventory(player)) }
        onIfModalButton("component.poh_menagerie:list") { clickPet(it.op, it.obj) }
        onIfModalButton("component.poh_menagerie:roaming") { toggleRoaming() }
        onIfModalButton("component.poh_petlist:list") { it.obj?.let { obj -> mes(obj.examine) } }
        roamingPets.register { pickUp(it) }
        pohInstance.addEnterListener(::spawnAll)
        pohInstance.addLeaveListener(::despawnAll)
    }

    private fun ProtectedAccess.openPetHouse() {
        if (!isHost()) return
        val others = PetHouse.inventory(player)
        player.startInvTransmit(others)
        ifOpenMainModal("interface.poh_menagerie")
        val lines = 0 until insurance.slots + others.size
        ifSetEvents("component.poh_menagerie:list", lines, IfEvent.Op1, IfEvent.Op10)
    }

    private fun ProtectedAccess.openPetList() {
        ifOpenMainModal("interface.poh_petlist")
        ifSetEvents("component.poh_petlist:list", 0 until insurance.slots, IfEvent.Op10)
        val lines =
            (0 until insurance.slots).joinToString("") { slot ->
                val pet = insurance.pet(slot)
                if (pet != null && player.ownsPet(pet)) OWNED else NOT_OWNED
            }
        val script = "clientscript.[clientscript,poh_menagerie_petlist]"
        player.runClientScript(script.asRSCM(RSCMType.CLIENTSCRIPT), lines)
    }

    private fun ProtectedAccess.isHost(): Boolean {
        if (pohInstance.isOwner(player)) return true
        // UNVERIFIED: wording for guests
        mes("Only the house owner can do that.")
        return false
    }

    private fun ProtectedAccess.store(obj: ItemServerType, limit: Int) {
        val form = storableForm(obj) ?: return
        if (!moveIn(form, limit)) return
        findPetHouse(player)?.let { spawn(player, form, tileNear(it)) }
    }

    private fun ProtectedAccess.letOut(obj: ItemServerType, coords: CoordGrid) {
        val form = storableForm(obj) ?: return
        if (player.pohBuildingMode) {
            mes(
                "You can't spawn pets unless they're permitted to roam the house, which they " +
                    "can't do in building mode.",
            )
            return
        }
        if (player.petsStayInside) {
            mes("You can't spawn pets unless they're permitted to roam the house.")
            return
        }
        val house = findPetHouse(player)
        val limit =
            house?.let { at -> locRepo.findAll(at).firstNotNullOf { PetHouseLimits.byLoc[it.id] } }
        if (limit == null) {
            // UNVERIFIED: wording
            mes("You need a pet house for your pets to live in.")
            return
        }
        if (moveIn(form, limit)) spawn(player, form, coords)
    }

    private fun ProtectedAccess.storableForm(obj: ItemServerType): PetForm? {
        val form = PetHouse.formOf(obj.id)
        if (form == null) {
            mes(constants.dm_default)
            return null
        }
        if (!isHost()) return null
        if (Cats.forObj(obj.id)?.isKitten == true) {
            mes("Kittens need more personal care and attention than the pet house can provide.")
            return null
        }
        return form
    }

    internal fun ProtectedAccess.moveIn(form: PetForm, limit: Int): Boolean {
        if (PetHouse.stored(player).size >= limit) {
            mes("The pet house is full. Only $limit creatures can live in this kind of pet house.")
            return false
        }
        if (PetHouse.store(player, form)) return true
        // UNVERIFIED: wording
        mes("There is no room for that pet in the pet house.")
        return false
    }

    private fun ProtectedAccess.clickPet(op: IfButtonOp, obj: ItemServerType?) {
        val form = PetHouse.stored(player).firstOrNull { it.objId == obj?.id } ?: return
        if (op == IfButtonOp.Op10) mes(checkNotNull(obj).examine) else moveOut(form)
    }

    private fun ProtectedAccess.moveOut(form: PetForm): Boolean {
        if (!PetHouse.take(player, form)) {
            // UNVERIFIED: wording
            mes("You don't have enough inventory space.")
            return false
        }
        val pets = roaming[player.uid] ?: return true
        val pet = pets.firstOrNull { it.form === form } ?: return true
        npcRepo.del(pet.npc, duration = Int.MAX_VALUE)
        pets -= pet
        return true
    }

    private fun ProtectedAccess.pickUp(npc: Npc): Boolean {
        val pet = roaming[player.uid]?.firstOrNull { it.npc === npc } ?: return false
        moveOut(pet.form)
        return true
    }

    private fun ProtectedAccess.toggleRoaming() {
        player.petsStayInside = !player.petsStayInside
        if (player.petsStayInside) despawnAll(player) else spawnAll(player)
    }

    private fun spawnAll(player: Player) {
        if (!pohInstance.isOwner(player)) return
        despawnAll(player)
        val pets = PetHouse.stored(player)
        if (pets.isEmpty()) return
        val house = findPetHouse(player) ?: return
        for (form in pets) {
            spawn(player, form, tileNear(house))
        }
    }

    private fun spawn(player: Player, form: PetForm, coords: CoordGrid) {
        if (player.pohBuildingMode || player.petsStayInside) return
        val npc = Npc(form.npc, coords)
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        npc.respawns = false
        npc.mode = NpcMode.Wander
        roaming.getOrPut(player.uid) { mutableListOf() } += RoamingPet(form, npc)
    }

    private fun despawnAll(player: Player) {
        roaming.remove(player.uid)?.forEach { npcRepo.del(it.npc, duration = Int.MAX_VALUE) }
    }

    private fun tileNear(house: CoordGrid): CoordGrid {
        val corner = ZoneKey.from(house).toCoords()
        val free =
            (0 until ZONE_TILES).map { corner.translate(it % ZONE_SIZE, it / ZONE_SIZE) }.filter {
                val flags = collision[it.x, it.z, it.level]
                flags and (CollisionFlag.BLOCK_WALK or CollisionFlag.LOC) == 0
            }
        return if (free.isEmpty()) house else random.pick(free)
    }

    private fun findPetHouse(player: Player): CoordGrid? {
        val region = pohInstance.sessionOf(player)?.region ?: return null
        return zonesOf(region)
            .flatMap(locRepo::findAll)
            .firstOrNull { it.id in PetHouseLimits.byLoc }
            ?.coords
    }

    private fun zonesOf(region: Region): Sequence<ZoneKey> = sequence {
        for (level in 0 until CoordGrid.LEVEL_COUNT) {
            for (x in (region.southWest.x shr 3)..(region.northEast.x shr 3)) {
                for (z in (region.southWest.z shr 3)..(region.northEast.z shr 3)) {
                    yield(ZoneKey(x, z, level))
                }
            }
        }
    }

    private companion object {
        const val ZONE_SIZE = 8
        const val ZONE_TILES = ZONE_SIZE * ZONE_SIZE
        const val OWNED = "<col=00ff00>Owned</col>|"
        const val NOT_OWNED = "<col=ff0000>Not owned</col>|"

        val ARENAS =
            listOf(
                "loc.poh_menagerie_combatring_1",
                "loc.poh_menagerie_combatring_2",
                "loc.poh_menagerie_combatring_3",
                "loc.poh_menagerie_combatring_mat",
            )

        var Player.petsStayInside: Boolean by boolVarBit("varbit.poh_menagerie_closed")
    }
}

internal object PetHouseLimits {
    val byLoc: Map<Int, Int> =
        PohEnums.poh_menagerie_pethouse_limits.filterValuesNotNull().associate { (house, limit) ->
            PohLocResolver.requireLocId(house, op = 1, action = "View pet house") to limit
        }
}
