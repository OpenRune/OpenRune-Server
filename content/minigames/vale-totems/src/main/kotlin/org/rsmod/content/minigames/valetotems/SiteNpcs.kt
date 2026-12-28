package org.rsmod.content.minigames.valetotems

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.npcAnimSpecific
import org.rsmod.api.player.output.npcHeadIconSpecific
import org.rsmod.api.player.output.npcSpotanimSpecific
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.table.ValeTotemsSpiritsRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/** The npcs that stand for a player's own spirits and totem durability at each site. */
@Singleton
class SiteNpcs
@Inject
constructor(private val sites: TotemSites, private val npcRepo: NpcRepository) {
    private val icons = HashMap<TotemSite, Npc>()
    private val spirits = HashMap<TotemSite, List<Npc>>()

    fun spawn() {
        for (site in sites.all) {
            val icon = Npc(SITE_ICON, site.row.totem)
            icon.mode = NpcMode.None
            npcRepo.add(icon, Int.MAX_VALUE)
            icons[site] = icon
            spirits[site] =
                site.row.spiritsGamevals.mapIndexed { index, type ->
                    Npc(type, site.row.spiritTiles[index]).also { npcRepo.add(it, Int.MAX_VALUE) }
                }
        }
    }

    /** The client forgets the icon with the npc, so it has to be sent again on every approach. */
    fun showDurability(player: Player, site: TotemSite) {
        val icon = icons[site] ?: return
        val visits = site.durability(player)
        if (visits == 0) {
            player.npcHeadIconSpecific(icon, graphic = -1, index = -1)
        } else {
            player.npcHeadIconSpecific(icon, graphic = DURABILITY_SPRITES, index = visits - 1)
        }
    }

    fun fadeOut(player: Player, site: TotemSite, leaving: Set<Int>) {
        fade(player, site, leaving, FADE_OUT_SYNTH) { it.despawnSeqGameval to it.despawnSpot }
    }

    fun fadeIn(player: Player, site: TotemSite, arriving: Set<Int>) {
        fade(player, site, arriving, FADE_IN_SYNTH) { it.spawnSeqGameval to it.spawnSpot }
    }

    private fun fade(
        player: Player,
        site: TotemSite,
        indices: Set<Int>,
        synth: String,
        effect: (ValeTotemsSpiritsRow) -> Pair<String, Int>,
    ) {
        if (indices.isEmpty() || !player.isNear(site)) return
        val npcs = spirits[site] ?: return
        val types = ValeTotemsSpiritsRow.all()
        for (index in indices) {
            val (seq, spot) = effect(types[index])
            player.npcAnimSpecific(npcs[index], seq.asRSCM(RSCMType.SEQ))
            player.npcSpotanimSpecific(npcs[index], spot, slot = SPOTANIM_SLOT)
        }
        player.soundSynth(synth)
    }

    private companion object {
        const val SITE_ICON = "npc.ent_totems_site_icon"
        const val DURABILITY_SPRITES = 6405
        const val SPOTANIM_SLOT = 2
        const val FADE_OUT_SYNTH = "synth.fletch_act_spirit_animal_fade_out_02"
        const val FADE_IN_SYNTH = "synth.fletch_act_spirit_animal_fade_in_02"
    }
}

/** Npcs are only sent to a client from this far away. */
private const val VIEW_DISTANCE = 15

internal fun TotemSite.isInView(from: CoordGrid): Boolean =
    from.level == 0 && from.chebyshevDistance(row.totem) <= VIEW_DISTANCE

internal fun Player.isNear(site: TotemSite): Boolean = site.isInView(coords)
