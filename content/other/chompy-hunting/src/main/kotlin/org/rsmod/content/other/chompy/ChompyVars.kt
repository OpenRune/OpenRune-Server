package org.rsmod.content.other.chompy

import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.ChompyGroundsRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

internal var Player.chompyKills by intVarp("varp.chompy_kills")

internal val OGRE_BOWS = listOf("obj.ogre_bow", "obj.zogre_bow")

internal class HuntBird(
    val bird: String,
    val corpse: String,
    val baits: List<String>,
    val attackAnim: String,
    val flyDownAnim: String,
    val flyUpAnim: String,
)

internal val CHOMPY =
    HuntBird(
        bird = "npc.chompybird",
        corpse = "npc.chompybird_dead",
        baits = listOf("npc.bloated_toad"),
        attackAnim = "seq.chompy_update_attack",
        flyDownAnim = "seq.chompy_update_fly_down",
        flyUpAnim = "seq.chompy_update_fly_up",
    )

internal val JUBBLY =
    HuntBird(
        bird = "npc.100_jubbly_bird",
        corpse = "npc.100_jubbly_bird_dead",
        baits =
            listOf("npc.100_jubbly_balloon_toad_brown", "npc.100_jubbly_balloon_toad_white"),
        attackAnim = "seq.jubbly_update_attack",
        flyDownAnim = "seq.jubbly_update_fly_down",
        flyUpAnim = "seq.jubbly_update_fly_up",
    )

internal val Npc.huntBird: HuntBird?
    get() =
        when {
            isType(CHOMPY.bird) -> CHOMPY
            isType(JUBBLY.bird) -> JUBBLY
            else -> null
        }

internal operator fun ChompyGroundsRow.contains(coords: CoordGrid): Boolean =
    coords.level == southWest.level &&
        coords.x in southWest.x..northEast.x &&
        coords.z in southWest.z..northEast.z
