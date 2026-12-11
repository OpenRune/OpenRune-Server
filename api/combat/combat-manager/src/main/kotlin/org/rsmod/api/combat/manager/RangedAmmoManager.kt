package org.rsmod.api.combat.manager

import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.ranged.RangedAmmunition
import org.rsmod.api.player.events.ResourceKind
import org.rsmod.api.player.events.attackRecord
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

public class RangedAmmoManager
@Inject
constructor(
    private val random: GameRandom,
    private val eventBus: EventBus,
    private val collision: CollisionFlagMap,
    private val worldQueues: WorldQueueList,
    private val objRepo: ObjRepository,
) {
    /**
     * Validates whether the given [weapon] and [ammo] combination are usable by [player].
     *
     * This function verifies that the provided ammunition is appropriate for the weapon type (e.g.,
     * bolts for crossbows, arrows for bows) and that [player] has the required level to use them.
     * If validation fails, an appropriate error message is sent to the player.
     *
     * **Note:** This function only performs validation and messaging. It does **not** remove
     * ammunition or handle ammo dropping - use [useQuiverAmmo] or [useThrownWeapon] for that
     * behavior.
     *
     * @return `true` if the weapon and ammo combination is valid or the weapon doesn't require
     *   specific ammo.
     * @see [RangedAmmunition.attemptAmmoUsage]
     */
    public fun attemptAmmoUsage(
        player: Player,
        weapon: ItemServerType,
        ammo: ItemServerType?,
    ): Boolean = RangedAmmunition.attemptAmmoUsage(player, weapon, ammo)

    public fun activeAmmo(player: Player, weapon: ItemServerType): InvObj? =
        RangedAmmunition.activeAmmo(player, weapon)

    /**
     * Consumes ammunition from the player's `quiver` slot, deducting it and handling possible ammo
     * drops.
     *
     * The cape slot first recovers its share (e.g., Ava's devices, see
     * [RangedAmmunition.ammoRecoveryRate]). Otherwise the ammunition is deducted from the `quiver`
     * slot and either breaks ([RangedAmmunition.AMMO_BREAK_CHANCE]%) or lands at [dropCoord].
     *
     * @param quiverType The type of ammunition used from the `quiver` slot. If the `quiver` slot
     *   obj does **not** match this type, an [IllegalStateException] will be thrown.
     * @param dropCoord The coordinate where the ammo drop should land when applicable.
     * @param dropDelay The delay in cycles before the ammo appears on the ground.
     * @param dropDuration The duration in cycles that the dropped ammo will remain on the ground.
     * @param useCount The number of ammo units to consume from the `quiver` slot. If the `quiver`
     *   slot obj does not have at least this value as its `count`, an [IllegalStateException] will
     *   be thrown.
     */
    public fun useQuiverAmmo(
        player: Player,
        quiverType: ItemServerType,
        dropCoord: CoordGrid,
        dropDelay: Int,
        dropDuration: Int = RangedAmmunition.DEFAULT_AMMO_DROP_DURATION,
        useCount: Int = 1,
    ): Unit =
        useAmmo(
            player = player,
            ammoWearpos = Wearpos.Quiver,
            ammoType = quiverType,
            ammoCount = useCount,
            dropCoord = dropCoord,
            dropDelay = dropDelay,
            dropDuration = dropDuration,
        )

    /**
     * Consumes ammunition from the player's `righthand` slot (for thrown weapons), deducting it and
     * handling possible ammo drops.
     *
     * The cape slot first recovers its share (e.g., Ava's devices, see
     * [RangedAmmunition.ammoRecoveryRate]). Otherwise the weapon is deducted from the `righthand`
     * slot and either breaks ([RangedAmmunition.AMMO_BREAK_CHANCE]%) or lands at [dropCoord].
     *
     * @param weaponType The type of thrown weapon used from the `righthand` slot. If the
     *   `righthand` slot obj does **not** match this type, an [IllegalStateException] will be
     *   thrown.
     * @param dropCoord The coordinate where the ammo drop should land when applicable.
     * @param dropDelay The delay in cycles before the ammo appears on the ground.
     * @param dropDuration The duration in cycles that the dropped ammo will remain on the ground.
     * @param useCount The number of thrown weapon units to consume from the `righthand` slot. If
     *   the slot obj does not have at least this value as its `count`, an [IllegalStateException]
     *   will be thrown.
     */
    public fun useThrownWeapon(
        player: Player,
        weaponType: ItemServerType,
        dropCoord: CoordGrid,
        dropDelay: Int,
        dropDuration: Int = RangedAmmunition.DEFAULT_AMMO_DROP_DURATION,
        useCount: Int = 1,
    ): Unit =
        useAmmo(
            player = player,
            ammoWearpos = Wearpos.RightHand,
            ammoType = weaponType,
            ammoCount = useCount,
            dropCoord = dropCoord,
            dropDelay = dropDelay,
            dropDuration = dropDuration,
        )

    private fun useAmmo(
        player: Player,
        ammoWearpos: Wearpos,
        ammoType: ItemServerType,
        ammoCount: Int,
        dropCoord: CoordGrid,
        dropDelay: Int,
        dropDuration: Int,
    ) {
        val record = player.attackRecord
        val roll = random.of(maxExclusive = 100)
        val recovery = RangedAmmunition.ammoRecoveryRate(player)
        val conserve = roll < recovery || record?.rollSave(random) == true
        record?.addResource(ResourceKind.Ammo, ammoType, ammoCount, conserve)
        if (conserve) {
            return
        }

        RangedAmmunition.detractAmmo(player, ammoWearpos, ammoType, ammoCount, eventBus)

        val broke = roll < recovery + RangedAmmunition.AMMO_BREAK_CHANCE
        if (!broke) {
            RangedAmmunition.attemptAmmoDrop(
                player = player,
                delay = dropDelay,
                ammoType = ammoType,
                ammoCount = ammoCount,
                dropCoord = dropCoord,
                dropDuration = dropDuration,
                collision = collision,
                worldQueues = worldQueues,
                objRepo = objRepo,
            )
        }
    }
}
