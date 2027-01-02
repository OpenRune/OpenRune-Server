package org.rsmod.content.skills.construction.rooms

import dev.openrune.ParamReferences.param
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.construction.ConstructionTrophyRow
import org.rsmod.content.skills.construction.PohBuildingMode
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.rooms.Trophies.lowestTier
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.type.getOrNull
import org.rsmod.map.CoordGrid

@Singleton
class TrophyMenu
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
) {
    private var Player.openDisplay: Int by intVarp("varp.poh_trophy_display")

    private class Standing(
        val loc: LocInfo,
        val display: TrophyDisplay,
        val room: PohInstance.PlacedRoom,
        val hotspot: Int,
    )

    fun ProtectedAccess.openTrophies(coords: CoordGrid) {
        if (!pohInstance.isOwner(player)) {
            // UNVERIFIED: wording
            mes("Only the house owner can do that.")
            return
        }
        val display = standingAt(player, coords)?.display ?: return
        player.openDisplay = coords.packed
        VarPlayerIntMapSetter.set(player, "varp.if4", Trophies.lines(player))
        VarPlayerIntMapSetter.set(player, "varp.if3", display.mount.kind)
        VarPlayerIntMapSetter.set(player, "varp.if2", display.trophy?.line ?: -1)
        VarPlayerIntMapSetter.set(player, "varp.if1", display.tier + 1)
        ifOpenMainSidePair("interface.poh_trophy_menu", "interface.poh_trophy_side", -1, -1)
        for (component in TIER_COMPONENTS) {
            ifSetEvents(component, TROPHY_SUBS, IfEvent.Op1, IfEvent.Op10)
        }
        ifSetEvents("component.poh_trophy_side:items", inv.indices, IfEvent.Op1, IfEvent.Op10)
    }

    fun ProtectedAccess.examineTrophy(comsub: Int) {
        val furniture = Trophies.byLine(comsub - TROPHY_SUBS.first)?.furniture?.first() ?: return
        mes("${furniture.modelObj.name}: Requires level ${furniture.level} Construction.")
    }

    suspend fun ProtectedAccess.displayTrophy(comsub: Int) {
        val standing = standingAt(player, CoordGrid(player.openDisplay)) ?: return
        val trophy = Trophies.byLine(comsub - TROPHY_SUBS.first) ?: return
        if (!Trophies.has(player, trophy) || !fits(standing, trophy)) return
        show(standing, trophy)
        delay(1)
        ifClose()
    }

    suspend fun ProtectedAccess.mountTrophy(slot: Int) {
        val coords = CoordGrid(player.openDisplay)
        val standing = standingAt(player, coords) ?: return
        val obj = getOrNull(inv[slot]) ?: return
        val trophy = Trophies.ofStuffed(obj)
        if (trophy == null) {
            val isRaw = obj.hasParam(STUFFED)
            mes(if (isRaw) NEEDS_STUFFING else "You can't mount that.")
            return
        }
        if (!player.pohBuildingMode) {
            // UNVERIFIED: wording
            mes("You need to be in building mode to do that.")
            return
        }
        if (!fits(standing, trophy)) return
        val level = trophy.furniture.first().level
        if (player.constructionLvl < level) {
            // UNVERIFIED: wording
            mes("You need a Construction level of $level to mount that.")
            return
        }

        ifClose()
        val isSuperlative = trophy.stat.size > 1
        val takesStatXp = if (isSuperlative) choosesCombatXp(trophy) ?: return else true

        val current = standingAt(player, coords) ?: return
        if (!Trophies.mount(player, inv, trophy, obj)) return
        show(current, trophy)
        TrainingXpSource.note(player, "construction:${obj.gameval}")
        if (takesStatXp) {
            for (stat in trophy.statGamevals) statAdvance(stat, trophy.statXp.toDouble())
        }
        statAdvance("stat.construction", trophy.constructionXp.toDouble())
        delay(REOPEN_TICKS)
        openTrophies(coords)
    }

    suspend fun ProtectedAccess.chooseRemoval(
        coords: CoordGrid,
        canUpgrade: Boolean,
    ): RemovalChoice {
        val choice = if (canUpgrade) askToUpgrade() else askToRemove()
        if (choice == RemovalChoice.ViewTrophies) openTrophies(coords)
        if (choice != RemovalChoice.Remove) return choice
        mesbox(
            "Your trophy collection will remain safe when you remove the display, but you won't " +
                "be able to see it again until you build another display."
        )
        return choice2("Proceed", RemovalChoice.Remove, "Cancel", RemovalChoice.Keep)
    }

    private suspend fun ProtectedAccess.askToUpgrade(): RemovalChoice {
        mesbox(
            "You could upgrade that display rather than removing it.<br>" +
                "Alternatively, view the Trophies menu to browse your mounted<br>" +
                "trophies, and to mount more items."
        )
        return choice4(
            "Remove the display",
            RemovalChoice.Remove,
            "Upgrade the display",
            RemovalChoice.Upgrade,
            "View trophies",
            RemovalChoice.ViewTrophies,
            "Cancel",
            RemovalChoice.Keep,
        )
    }

    private suspend fun ProtectedAccess.askToRemove(): RemovalChoice {
        mesbox(
            "Rather than removing the display, you could view the Trophies menu to browse your " +
                "mounted trophies, and to mount more items."
        )
        return choice3(
            "Remove the display",
            RemovalChoice.Remove,
            "View trophies",
            RemovalChoice.ViewTrophies,
            "Cancel",
            RemovalChoice.Keep,
        )
    }

    private suspend fun ProtectedAccess.choosesCombatXp(trophy: ConstructionTrophyRow): Boolean? {
        objbox(
            trophy.furniture.first().modelObj.internalName,
            "You can get ${trophy.statXp} XP in Defence, Attack, Strength, Ranged and Magic for " +
                "installing that head.",
        )
        return choice3(
            "Accept XP.",
            true,
            "Decline XP",
            false,
            "Cancel.",
            null,
            title = "Accept the combat XP?",
        )
    }

    private fun ProtectedAccess.fits(standing: Standing, trophy: ConstructionTrophyRow): Boolean {
        val mount = standing.display.mount
        if (trophy.mount.rowId != mount.rowId) {
            // UNVERIFIED: wording
            mes("You can't mount that here.")
            return false
        }
        if (standing.display.tier < trophy.lowestTier) {
            val material = mount.material[trophy.lowestTier]
            mes("You'd need a $material mount to display that ${mount.noun}.")
            return false
        }
        return true
    }

    private fun ProtectedAccess.show(standing: Standing, trophy: ConstructionTrophyRow) {
        val furniture = Trophies.onDisplay(trophy, standing.display.tier) ?: return
        val loc = PohDefinitions.resolveBuiltLoc(furniture) ?: return
        anim("seq.reach_forward_high")
        locRepo.change(standing.loc, loc, Int.MAX_VALUE)
        soundArea(worldRepo, standing.loc.coords, "synth.poh_cloth", delay = 10, radius = 4)
        val room = standing.room
        PohBuildingMode.saveFurniture(
            player,
            room.level,
            room.cellX,
            room.cellZ,
            standing.hotspot,
            furniture.rowId,
        )
    }

    private fun standingAt(player: Player, coords: CoordGrid): Standing? {
        val room = pohInstance.roomAt(player, coords) ?: return null
        val saved = PohBuildingMode.getSavedFurniture(player)
        val locs = locRepo.findAll(coords).toList()
        for (hotspot in room.row.hotspot.indices) {
            val furniture = saved[room.furnitureKey(hotspot)]?.let(FurnitureRow::getRow) ?: continue
            val display = Trophies.displayOf(furniture) ?: continue
            val built = PohDefinitions.resolveBuiltLoc(furniture) ?: continue
            val loc = locs.firstOrNull { it.id == built.id } ?: continue
            return Standing(loc, display, room, hotspot)
        }
        return null
    }

    private val FurnitureRow.level: Int
        get() = levelRequirement.firstOrNull()?.t1 ?: 1

    enum class RemovalChoice {
        Remove,
        Upgrade,
        ViewTrophies,
        Keep,
    }

    internal companion object {
        private const val REOPEN_TICKS = 2
        private const val NEEDS_STUFFING =
            "You'll need to get that stuffed by a professional taxidermist before you can mount it."

        private val STUFFED = param<ItemServerType>("poh_trophy_stuffed")

        /** The client keeps the first two for the box and the frame around what is on show. */
        private val TROPHY_SUBS = 2..20

        val TIER_COMPONENTS =
            listOf(
                "component.poh_trophy_menu:tier1",
                "component.poh_trophy_menu:tier2",
                "component.poh_trophy_menu:tier3",
            )
    }
}
