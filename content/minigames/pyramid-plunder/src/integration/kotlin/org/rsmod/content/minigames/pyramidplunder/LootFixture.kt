package org.rsmod.content.minigames.pyramidplunder

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.DropRateModifiers
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.entity.Player

private const val DROP_RATE = "varp.drop_rate_multiplier"
private const val SCEPTRE_CERTAIN = 420_000
private const val SCEPTRE_UNLIKELY = 1

internal object LootModule : AbstractModule() {
    override fun configure() {
        bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
        Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
    }
}

/** Drop tables have a random source of their own, so the odds of the sceptre settle its roll. */
internal fun Player.rollSceptre(found: Boolean) {
    DropRateModifiers.playerMultiplier = { player ->
        val percent = player.vars[DROP_RATE]
        if (percent == 0) 1.0 else percent / 100.0
    }
    DropRateModifiers.install()
    VarPlayerIntMapSetter.set(this, DROP_RATE, if (found) SCEPTRE_CERTAIN else SCEPTRE_UNLIKELY)
}
