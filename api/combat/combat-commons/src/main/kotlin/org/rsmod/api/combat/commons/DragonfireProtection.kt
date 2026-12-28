package org.rsmod.api.combat.commons

import org.rsmod.game.entity.Player

public fun interface DragonfireQuestGate {
    public fun hasStartedDragonSlayer(player: Player): Boolean
}

public object DragonfireProtection {
    @Volatile
    private var questGate: DragonfireQuestGate = DragonfireQuestGate {
        it.vars["varp.dragonquest"] > 0
    }

    public fun install(gate: DragonfireQuestGate) {
        questGate = gate
    }

    public enum class DragonfireType { Chromatic, Metal, WyvernIce, Elvarg, Vorkath }

    /** What [player][protections] has up against dragonfire; a super antifire hides the regular one. */
    public data class Protections(
        val prayer: Boolean,
        val shield: Boolean,
        val antifire: Boolean,
        val superAntifire: Boolean,
    ) {
        public val none: Boolean
            get() = !prayer && !shield && !antifire && !superAntifire
    }

    private val antifireShields = setOf(
        "obj.antidragonbreathshield",
        "obj.dragonfire_shield",
        "obj.dragonfire_shield_uncharged",
        "obj.dragonfire_ward",
        "obj.dragonfire_ward_uncharged",
        "obj.wyvern_shield",
        "obj.wyvern_shield_uncharged",
    )

    private val wyvernIceShields = setOf(
        "obj.elemental_shield",
        "obj.elemental_mind_shield",
        "obj.dragonfire_shield",
        "obj.dragonfire_shield_uncharged",
        "obj.dragonfire_ward",
        "obj.dragonfire_ward_uncharged",
        "obj.wyvern_shield",
        "obj.wyvern_shield_uncharged",
    )

    public fun resolveMaxHit(player: Player, type: DragonfireType, baseMax: Int): Int {
        if (type == DragonfireType.WyvernIce) {
            return when {
                wyvernIceShields.any { it in player.worn } -> 10
                isProtectingFromMagic(player) -> 20
                else -> baseMax
            }
        }

        if (type == DragonfireType.Vorkath) {
            return vorkathMaxHit(protections(player), wearingWyvernShield(player), baseMax)
        }

        val started = questGate.hasStartedDragonSlayer(player)
        if (started && hasSuperAntifire(player)) return 0

        val shield = started && hasAntifireShield(player)
        val antifire = started && hasAntifire(player)

        if (type == DragonfireType.Elvarg) {
            return elvargMaxHit(shield, isProtectingFromMagic(player), antifire, baseMax)
        }

        val protect = type == DragonfireType.Chromatic && isProtectingFromMagic(player)

        if (antifire && (shield || protect)) return 0

        var cap = when {
            shield -> 5
            protect -> 10
            else -> baseMax
        }
        if (antifire) cap = (cap - 15).coerceAtLeast(0)
        return cap
    }

    /** Elvarg's breath reaches past melee range, so her caps differ from other chromatic dragons. */
    internal fun elvargMaxHit(shield: Boolean, protect: Boolean, antifire: Boolean, baseMax: Int): Int =
        when {
            shield && protect && antifire -> 4
            shield && (protect || antifire) -> 7
            shield -> 10
            protect && antifire -> 40
            protect || antifire -> 55
            else -> baseMax
        }

    public fun isProtected(player: Player): Boolean =
        hasAntifireShield(player) ||
            hasAntifire(player) ||
            hasSuperAntifire(player) ||
            isProtectingFromMagic(player)

    public fun protections(player: Player): Protections {
        val started = questGate.hasStartedDragonSlayer(player)
        val superAntifire = started && hasSuperAntifire(player)
        return Protections(
            prayer = isProtectingFromMagic(player),
            shield = started && hasAntifireShield(player),
            antifire = started && !superAntifire && hasAntifire(player),
            superAntifire = superAntifire,
        )
    }

    /**
     * Vorkath's breath: the best of the shield and prayer sets a cap, which a potion then lowers by
     * a flat amount. No potion blocks it outright, not even a super antifire.
     */
    internal fun vorkathMaxHit(
        protections: Protections,
        wyvernShield: Boolean,
        baseMax: Int,
    ): Int {
        var cap = baseMax
        if (protections.prayer) cap = minOf(cap, VORKATH_PRAYER_CAP)
        if (protections.shield) {
            cap = minOf(cap, if (wyvernShield) VORKATH_WYVERN_SHIELD_CAP else VORKATH_SHIELD_CAP)
        }
        val potion =
            when {
                protections.superAntifire -> VORKATH_SUPER_ANTIFIRE_REDUCTION
                protections.antifire -> VORKATH_ANTIFIRE_REDUCTION
                else -> 0
            }
        return (cap - potion).coerceAtLeast(0)
    }

    private const val VORKATH_PRAYER_CAP = 30
    private const val VORKATH_WYVERN_SHIELD_CAP = 25
    private const val VORKATH_SHIELD_CAP = 20
    private const val VORKATH_ANTIFIRE_REDUCTION = 10
    private const val VORKATH_SUPER_ANTIFIRE_REDUCTION = 20

    private fun wearingWyvernShield(player: Player): Boolean =
        "obj.wyvern_shield" in player.worn || "obj.wyvern_shield_uncharged" in player.worn

    private fun hasAntifireShield(player: Player): Boolean =
        antifireShields.any { it in player.worn }

    private fun hasSuperAntifire(player: Player): Boolean =
        player.vars["varbit.super_antifire_potion"] > 0

    private fun hasAntifire(player: Player): Boolean =
        player.vars["varbit.antifire_potion"] > 0

    private fun isProtectingFromMagic(player: Player): Boolean =
        player.vars["varbit.prayer_protectfrommagic"] > 0
}
