package org.rsmod.content.quest.util

import org.rsmod.api.config.refs.params
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.miningLvl
import org.rsmod.game.inv.InvObj

internal fun ProtectedAccess.bestPickaxe(): InvObj? =
    (listOf(player.righthand) + player.inv.toList())
        .filterNotNull()
        .filter { ocIsContentType(it, "content.mining_pickaxe") }
        .filter { pickaxeLevel(it) <= player.miningLvl }
        .maxByOrNull { pickaxeLevel(it) }

private fun ProtectedAccess.pickaxeLevel(pickaxe: InvObj): Int =
    ocParamOrNull(pickaxe, params.levelrequire) ?: 1
