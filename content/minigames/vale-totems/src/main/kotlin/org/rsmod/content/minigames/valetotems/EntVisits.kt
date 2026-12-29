package org.rsmod.content.minigames.valetotems

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.spotanimMapPrivate
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.ValeTotemsSpiritsRow
import org.rsmod.game.entity.Player

/** What the ents change for one player when all eight of them finish worshipping. */
@Singleton
class EntVisits
@Inject
constructor(
    private val sites: TotemSites,
    private val npcs: SiteNpcs,
    private val random: GameRandom,
) {
    fun settle(player: Player) {
        // Ents pass a totem by until the miniquest is over, but the spirits already move around.
        val spent =
            if (player.hasFinishedMiniquest) sites.all.filter { it.isCarved(player) } else emptyList()
        for (site in spent) {
            leaveOfferings(player, site)
        }
        moveTrailBuffs(player, spent)
        for (site in sites.all) {
            if (!site.isCarved(player)) {
                changeSpirits(player, site)
            }
        }
    }

    fun changeSpirits(player: Player, site: TotemSite) {
        val pool = ValeTotemsSpiritsRow.all().mapTo(ArrayList()) { it.stage }
        val stages = List(SPIRITS_PER_SITE) { pool.removeAt(random.of(pool.size)) }
        site.setSpirits(player, stages)
        val leaving = site.shownSpirits(player) - indices(site, player)
        npcs.fadeOut(player, site, leaving)
        player.softQueue("queue.vale_totems_spirits", SPIRIT_FADE_TICKS)
    }

    fun showSpirits(player: Player) {
        for (site in sites.all) {
            val present = indices(site, player)
            val arriving = present - site.shownSpirits(player)
            site.showSpirits(player, present)
            npcs.fadeIn(player, site, arriving)
        }
    }

    private fun leaveOfferings(player: Player, site: TotemSite) {
        val wood = site.wood(player) ?: return
        val base = wood.offerings[site.decorations(player)]
        // UNVERIFIED: the wiki only says wrong animals leave "significantly fewer" offerings. This
        // takes the same quarter per animal that they cost in experience.
        val kept = base * (WRONG_ANIMAL_PARTS - site.wrongCarvings(player)) / WRONG_ANIMAL_PARTS
        val left = if (site.hasTrailBuff(player)) kept * 2 else kept
        site.setOfferings(player, site.offerings(player) + left)
        player.spotanimMapPrivate(OFFERINGS_SPOT.spot(), site.row.offeringsTile, height = 0)

        val visits = site.durability(player) - 1
        if (visits > 0) {
            site.setDurability(player, visits)
        } else {
            site.collapse(player)
            player.spotanimMapPrivate(COLLAPSE_SPOT.spot(), site.row.totem, height = 0)
        }
        npcs.showDurability(player, site)
    }

    /** A buff stays on its ent until that ent has visited a carved totem. */
    private fun moveTrailBuffs(player: Player, spent: List<TotemSite>) {
        val moving = sites.all.filter { it.hasTrailBuff(player) && it !in spent }
        val next = moving.map(sites::next)
        for (site in sites.all) {
            site.setTrailBuff(player, site in next)
        }
    }

    private fun indices(site: TotemSite, player: Player): Set<Int> =
        site.spirits(player).mapTo(HashSet()) { it - TotemSite.FIRST_SPIRIT_STAGE }

    private fun String.spot(): Int = asRSCM(RSCMType.SPOTANIM)

    private companion object {
        const val SPIRITS_PER_SITE = 3
        const val SPIRIT_FADE_TICKS = 2
        const val WRONG_ANIMAL_PARTS = 4
        const val OFFERINGS_SPOT = "spotanim.vfx_ent_auburn_reward_spawn_01"
        const val COLLAPSE_SPOT = "spotanim.forestry_sapling_spawn"
    }
}
