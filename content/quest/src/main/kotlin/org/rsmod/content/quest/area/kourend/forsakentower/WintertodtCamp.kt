package org.rsmod.content.quest.area.kourend.forsakentower

import org.rsmod.api.config.Constants
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.game.entity.Player

/** Undor only has time for the player once Ignisia has explained the Wintertodt to them. */
internal var Player.metIgnisia by boolVarp("varp.wintertodt_intro_seen")

internal val Player.isMale: Boolean
    get() = appearance.bodyType == Constants.bodytype_a
