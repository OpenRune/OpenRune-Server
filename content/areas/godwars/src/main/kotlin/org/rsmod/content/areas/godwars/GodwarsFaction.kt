package org.rsmod.content.areas.godwars

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.NpcServerType
import org.rsmod.api.enums.ItemsEnums.armadyl_items
import org.rsmod.api.enums.ItemsEnums.bandos_items
import org.rsmod.api.enums.SaradominEnums.saradomin_items
import org.rsmod.api.enums.ZamorakEnums.zamorak_items
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

internal class GodwarsFaction(
    val altar: String,
    val killCounter: String,
    avatar: String,
    bodyguards: String,
    followers: String,
    items: Set<ItemServerType>,
    val servesZamorak: Boolean = false,
) {
    private val avatarId = avatar.asRSCM(RSCMType.NPC)
    private val bodyguardCategory = bodyguards.asRSCM(RSCMType.CATEGORY)
    private val followerCategory = followers.asRSCM(RSCMType.CATEGORY)
    private val itemIds = items.mapTo(HashSet()) { it.id }

    fun includes(npc: Npc): Boolean =
        npc.id == avatarId ||
            npc.visType.category == bodyguardCategory ||
            npc.visType.category == followerCategory

    fun wornItems(player: Player): Int = player.worn.count { it != null && it.id in itemIds }

    companion object {
        val ALL: List<GodwarsFaction> by lazy {
            listOf(
                GodwarsFaction(
                    altar = "loc.godwars_dungeon_bandos_altar01",
                    killCounter = "varbit.godwars_counter_bandos",
                    avatar = "npc.godwars_bandos_avatar",
                    bodyguards = "category.godwars_bandos_bodyguard",
                    followers = "category.godwars_bandos_follower",
                    items = bandos_items.keys,
                ),
                GodwarsFaction(
                    altar = "loc.godwars_dungeon_armadyl_altar01",
                    killCounter = "varbit.godwars_counter_armadyl",
                    avatar = "npc.godwars_armadyl_avatar",
                    bodyguards = "category.godwars_armadyl_bodyguard",
                    followers = "category.godwars_armadyl_follower",
                    items = armadyl_items.keys,
                ),
                GodwarsFaction(
                    altar = "loc.godwars_dungeon_saradomin_altar01",
                    killCounter = "varbit.godwars_counter_saradomin",
                    avatar = "npc.godwars_saradomin_avatar",
                    bodyguards = "category.godwars_saradomin_bodyguard",
                    followers = "category.godwars_saradomin_follower",
                    items = saradomin_items.keys,
                ),
                GodwarsFaction(
                    altar = "loc.godwars_dungeon_zamorak_altar01",
                    killCounter = "varbit.godwars_counter_zamorak",
                    avatar = "npc.godwars_zamorak_avatar",
                    bodyguards = "category.godwars_zamorak_bodyguard",
                    followers = "category.godwars_zamorak_follower",
                    items = zamorak_items.keys,
                    servesZamorak = true,
                ),
            )
        }

        private val BY_FOLLOWER by lazy { ALL.associateBy { it.followerCategory } }

        fun followedBy(npc: NpcServerType): GodwarsFaction? = BY_FOLLOWER[npc.category]
    }
}
