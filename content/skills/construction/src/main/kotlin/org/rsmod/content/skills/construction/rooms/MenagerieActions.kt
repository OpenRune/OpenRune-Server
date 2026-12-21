package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.EnumHelper
import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.content.other.pets.Pets
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MenagerieActions
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val followers: PetFollowers,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
) : PluginScript() {

    private class RoamingPet(val objId: Int, val npc: Npc)

    private val petHouseLocIds = HashSet<Int>()
    private val roaming = HashSet<Int>()
    private val roamingNpcs = HashMap<Int, MutableList<RoamingPet>>()
    private val storedPets =
        AttributeKey<MutableMap<String, Int>>(persistenceKey = "poh_menagerie_pets")

    override fun ScriptContext.startup() {
        for (id in PohLocResolver.resolveLocIds("poh_menagerie_pethouse")) {
            petHouseLocIds.add(id)
            onProtectedEvent<LocEvents.Op1>(id) { openMenagerie() }
            ServerCacheManager.getObject(id)?.let { lt -> onOpLocU(lt) { storeViaItem(it.objType) } }
        }
        for (id in PohLocResolver.resolveLocIds("poh_menagerie_petlist")) {
            onProtectedEvent<LocEvents.Op1>(id) { openPetList() }
        }
        onIfOpen(MAIN) { player.drawMenagerie() }
        onIfClose(MAIN) { player.stopInvTransmit(player.menagerieInv()) }
        onIfOpen(SIDE) { player.drawPetList() }
        onIfModalButton(LIST) { it.obj?.let { obj -> takePet(obj) } }
        onIfModalButton(PETLIST_LIST) { it.obj?.let { obj -> storeViaItem(obj) } }
        onIfModalButton(ROAMING) { toggleRoaming() }
        pohInstance.addEnterListener { onEnter(it) }
        pohInstance.addLeaveListener { despawnRoaming(it) }
        onPlayerLogin { player.syncMenagerieInv() }
    }

    private fun Player.menagerieInv() = invMap.getOrPut(INV)

    private fun Player.stored(): MutableMap<String, Int> = attr.getOrPut(storedPets) { mutableMapOf() }

    private fun Player.syncMenagerieInv() {
        val menagerie = menagerieInv()
        val pets = stored()
        val normalized = HashMap<String, Int>()
        for ((key, morph) in pets) {
            val name = normalizeObjName(key) ?: continue
            normalized[name] = morph
            if (menagerie.count(name) <= 0) invAdd(menagerie, name, 1)
        }
        if (normalized.keys != pets.keys) {
            pets.clear()
            pets.putAll(normalized)
        }
    }

    private fun normalizeObjName(key: String): String? {
        if (key.startsWith("obj.")) return key
        val id = key.toIntOrNull() ?: return null
        return runCatching { RSCM.getReverseMapping(RSCMType.OBJ, id) }.getOrNull()
    }

    private fun ProtectedAccess.openMenagerie() {
        ifOpenMainModal(MAIN)
        ifSetEvents(LIST, 0..8191, IfEvent.Op1, IfEvent.Op10)
        ifSetEvents(ROAMING, 0..0, IfEvent.Op1)
    }

    private fun ProtectedAccess.openPetList() {
        ifOpenMainModal(SIDE)
        ifSetEvents(PETLIST_LIST, 0..8191, IfEvent.Op1, IfEvent.Op10)
    }

    private fun Player.drawMenagerie() {
        startInvTransmit(menagerieInv())
        runClientScript(
            CS_INITLIST,
            LIST.asRSCM(RSCMType.COMPONENT),
            SCROLLBAR.asRSCM(RSCMType.COMPONENT),
        )
        runClientScript(CS_INITROAMING, ROAMING.asRSCM(RSCMType.COMPONENT))
    }

    private fun Player.drawPetList() {
        runClientScript(CS_PETLIST, petListNames())
    }

    private fun Player.petListNames(): String {
        val roster = enumMapInt(PET_ROSTER_ENUM)
        val menagerie = menagerieInv()
        return (0..MAX_PET_INDEX).joinToString("|") { index ->
            val objId = roster[index] ?: return@joinToString ""
            val item = ServerCacheManager.getItem(objId) ?: return@joinToString ""
            val name = item.name ?: ""
            val owned =
                ownedVariantNames(item).any { variant ->
                    inv.count(variant) > 0 ||
                        menagerie.count(variant) > 0 ||
                        stored().containsKey(variant)
                }
            if (owned) "<col=00ff00>$name</col>" else "<col=666666>$name</col>"
        }
    }

    private fun ownedVariantNames(item: ItemServerType): List<String> {
        val names = mutableListOf(item.internalName)
        val enumId = (item.paramsRaw?.get(PARAM_MULTIFORM_ENUM) as? Number)?.toInt()
        if (enumId != null) {
            for (variantId in enumMapInt(enumId).values) {
                ServerCacheManager.getItem(variantId)?.internalName?.let { names.add(it) }
            }
        }
        return names
    }

    private fun enumMapInt(enumId: Int): Map<Int, Int> {
        val out = HashMap<Int, Int>()
        for ((k, v) in EnumHelper.of(enumId).enum.values) {
            val key = (k as? Number)?.toInt() ?: continue
            val value = (v as? Number)?.toInt() ?: continue
            out[key] = value
        }
        return out
    }

    private fun ProtectedAccess.storeViaItem(obj: ItemServerType) {
        val petVariants =
            ownedVariantNames(obj).filter { name ->
                runCatching { Pets.formForObj(RSCM.getRSCM(name)) }.getOrNull() != null
            }
        if (petVariants.isEmpty()) {
            mes("You can only store pets in the menagerie.")
            return
        }
        val menagerie = player.menagerieInv()
        if (petVariants.any { menagerie.count(it) > 0 }) {
            mes("That pet is already in your menagerie.")
            return
        }
        val ownedName = petVariants.firstOrNull { inv.count(it) > 0 }
        if (ownedName == null) {
            mes("You don't have that pet with you.")
            return
        }
        invDel(inv, ownedName, 1)
        player.invAdd(menagerie, ownedName, 1)
        player.stored()[ownedName] = 0
        if (player.slotId in roaming) {
            val objId = runCatching { RSCM.getRSCM(ownedName) }.getOrNull()
            if (objId != null) {
                findPetHouse(player)?.let { coords -> spawnRoamingPet(player, objId, coords) }
            }
        }
        mes("You add your pet to the menagerie.")
    }

    private fun ProtectedAccess.takePet(obj: ItemServerType) {
        if (followers.hasFollower(player)) {
            mes("You already have a pet following you.")
            return
        }
        val menagerie = player.menagerieInv()
        if (menagerie.count(obj.internalName) <= 0) {
            return
        }
        val form = Pets.formForObj(obj.id) ?: return
        invDel(menagerie, obj.internalName, 1)
        player.stored().remove(obj.internalName)
        removeRoamingPet(player, obj.id)
        followers.spawn(player, form)
        player.drawMenagerie()
        mes("You take your pet from the menagerie.")
    }

    private fun ProtectedAccess.toggleRoaming() {
        if (player.slotId in roaming) {
            roaming.remove(player.slotId)
            despawnRoaming(player)
            mes("Your pets settle down.")
        } else {
            roaming.add(player.slotId)
            spawnAllRoaming(player)
            mes("Your pets begin to roam the menagerie.")
        }
    }

    private fun onEnter(player: Player) {
        if (player.slotId in roaming) {
            spawnAllRoaming(player)
        }
    }

    private fun spawnAllRoaming(player: Player) {
        despawnRoaming(player)
        val coords = findPetHouse(player) ?: return
        for (name in player.stored().keys) {
            val objId = runCatching { RSCM.getRSCM(name) }.getOrNull() ?: continue
            spawnRoamingPet(player, objId, coords)
        }
    }

    private fun spawnRoamingPet(player: Player, objId: Int, near: CoordGrid) {
        val form = Pets.formForObj(objId) ?: return
        val type = ServerCacheManager.getNpc(form.npcId) ?: return
        val npc = Npc(type, near)
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        npc.respawns = false
        npc.mode = NpcMode.Wander
        roamingNpcs.getOrPut(player.slotId) { mutableListOf() }.add(RoamingPet(objId, npc))
    }

    private fun removeRoamingPet(player: Player, objId: Int) {
        val list = roamingNpcs[player.slotId] ?: return
        list.filter { it.objId == objId }.forEach {
            npcRepo.del(it.npc, duration = Int.MAX_VALUE)
            list.remove(it)
        }
    }

    private fun despawnRoaming(player: Player) {
        roamingNpcs.remove(player.slotId)?.forEach { npcRepo.del(it.npc, duration = Int.MAX_VALUE) }
    }

    private fun findPetHouse(player: Player): CoordGrid? {
        val region = pohInstance.sessionOf(player)?.region ?: return null
        return scanForPetHouse(region)
    }

    private fun scanForPetHouse(region: Region): CoordGrid? {
        for (level in 0..2) {
            val zxStart = region.southWest.x shr 3
            val zxEnd = region.northEast.x shr 3
            val zzStart = region.southWest.z shr 3
            val zzEnd = region.northEast.z shr 3
            for (zx in zxStart..zxEnd) {
                for (zz in zzStart..zzEnd) {
                    for (loc in locRepo.findAll(ZoneKey(zx, zz, level))) {
                        if (loc.id in petHouseLocIds) return loc.coords
                    }
                }
            }
        }
        return null
    }

    private companion object {
        const val MAIN = "interface.poh_menagerie"
        const val SIDE = "interface.poh_petlist"
        const val LIST = "component.poh_menagerie:list"
        const val SCROLLBAR = "component.poh_menagerie:scrollbar"
        const val ROAMING = "component.poh_menagerie:roaming"
        const val PETLIST_LIST = "component.poh_petlist:list"
        const val INV = "inv.poh_menagerie_pets"
        const val MAX_PET_INDEX = 67

        val CS_INITLIST: Int by lazy {
            "clientscript.[clientscript,poh_menagerie_initlist]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
        val CS_INITROAMING: Int by lazy {
            "clientscript.[clientscript,poh_menagerie_initroaming]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
        val CS_PETLIST: Int by lazy {
            "clientscript.[clientscript,poh_menagerie_petlist]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
        val PET_ROSTER_ENUM: Int by lazy {
            "enum.pet_insurance_pets".asRSCM(RSCMType.ENUM)
        }
        val PARAM_MULTIFORM_ENUM: Int by lazy {
            "param.poh_pet_multiform_enum".asRSCM(RSCMType.PARAM)
        }
    }
}
