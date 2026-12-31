package org.rsmod.api.death

import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

public val DEATH_KILLER_ATTR: AttributeKey<Player> = AttributeKey()

public val LAST_PVP_HIT_TICK_ATTR: AttributeKey<Int> = AttributeKey()

public val DEATH_DROPS_BYPASS_ADMIN_ATTR: AttributeKey<Boolean> = AttributeKey()

public data class PlayerDeathContext(
    val player: Player,
    val coords: CoordGrid,
    val inWilderness: Boolean,
    val wildernessLevel: Int,
    val inRevenantCaves: Boolean,
    val inInstance: Boolean,
    val isSkulled: Boolean,
    val hasProtectItem: Boolean,
    val recentPvpDamage: Boolean,
    val gamemode: Int,
    val killer: Player?,
) {
    val isUIM: Boolean get() = gamemode == PlayerGamemode.ULTIMATE_IRONMAN
    val isHardcoreIronman: Boolean get() = gamemode == PlayerGamemode.HARDCORE_IRONMAN
    val isIronman: Boolean get() = gamemode != PlayerGamemode.NORMAL
    val isPvpDeath: Boolean get() = killer != null || recentPvpDamage
}

public data class PlayerDeathHandling(
    val keepCount: Int,
    val dropReceiver: Player?,
    val dropDuration: Int,
    val revealDelay: Int,
    val supplyPile: Boolean,
    val untradeableHandling: UntradeableHandling,
    val grave: DeathGrave? = null,
    /** Food, potions and phoenix necklaces that would be lost are deleted instead. */
    val deleteSupplies: Boolean = false,
    /** Where lost items drop, when not on the death tile. */
    val dropCoords: CoordGrid? = null,
    /** Everything carried is left untouched, whatever the other fields say. */
    val safe: Boolean = false,
    /** Takes the lost items instead of a grave or the floor. */
    val retrieval: DeathRetrieval? = null,
)

/** Keeps what a death lost for the player to buy back later. */
public fun interface DeathRetrieval {
    /**
     * Takes [items] and returns those it could not hold, which drop. Called before the death clears
     * the player's inventory and equipment.
     */
    public fun store(player: Player, items: List<InvObj>): List<InvObj>
}

public enum class UntradeableHandling {
    DROP,
    COINS,
    DESTROY,
    KEEP,
}

/** A death counts as PvP only with player combat in the last 30 seconds (update of 27 May 2026). */
public const val RECENT_PVP_HIT_TICKS: Int = 50

public interface PlayerDeathHook {
    /** Hooks with a higher priority are asked first; the first non-null handling wins. */
    public val priority: Int
        get() = 0

    public fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling?
}

/** Supplies a public recovery tile for a private scene that closes on death. */
public fun interface PlayerDeathPlacementHook {
    public fun recoveryTile(context: PlayerDeathContext): CoordGrid?
}
