package org.rsmod.content.areas.misc.abyss

import org.rsmod.api.enums.GuthixEnums.guthix_items
import org.rsmod.api.enums.SaradominEnums.saradomin_items
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

internal const val ENTER_THE_ABYSS = "miniquest_entertheabyss"
internal const val ABYSS_STAGE_VARP = "varp.abyssal_miniquest"

internal const val STAGE_INVITED = 1
internal const val STAGE_ORB = 2
internal const val STAGE_ORB_DELIVERED = 3
internal const val STAGE_COMPLETE = 4

internal var Player.abyssStage by intVarp(ABYSS_STAGE_VARP)

/** Which of the twelve layouts the entrances show, or the frame of the one being cleared. */
internal var Player.abyssLayout by intVarBit("varbit.rcu_abyssal_generator")

internal var Player.seenBattleRunes by boolVarBit("varbit.abyssal_miniquest_seen_shop")

private val SARADOMIN_ITEM_IDS by lazy { saradomin_items.keys.mapTo(HashSet()) { it.id } }
private val GUTHIX_ITEM_IDS by lazy { guthix_items.keys.mapTo(HashSet()) { it.id } }

internal fun Player.wearsSaradominItem(): Boolean =
    worn.any { it != null && it.id in SARADOMIN_ITEM_IDS }

internal fun Player.wearsGuthixItem(): Boolean =
    worn.any { it != null && it.id in GUTHIX_ITEM_IDS }
