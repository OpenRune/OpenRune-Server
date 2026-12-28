package org.rsmod.api.combat.commons

import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.random.GameRandom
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

    /**
     * Max hits behind a shield or Protect from Magic; a null [prayerMax] means the prayer does
     * nothing. Potions come off after the roll, and only when [potions] is set. A projectile is
     * judged when it lands, or when it is fired if [judgedOnImpact] is off.
     */
    public enum class DragonfireType(
        internal val shieldMax: Int,
        internal val prayerMax: Int?,
        internal val resistible: Boolean = false,
        internal val potions: Boolean = true,
        public val judgedOnImpact: Boolean = true,
    ) {
        Chromatic(shieldMax = 5, prayerMax = 10, resistible = true),
        Metal(shieldMax = 5, prayerMax = null, resistible = true),
        KingBlackDragon(shieldMax = 15, prayerMax = 20),
        KingBlackDragonSpecial(shieldMax = 10, prayerMax = 15, potions = false),
        WyvernIce(shieldMax = 10, prayerMax = 20, potions = false),
        Elvarg(shieldMax = 10, prayerMax = 55),
        Vorkath(VORKATH_SHIELD_CAP, VORKATH_PRAYER_CAP, judgedOnImpact = false),
    }

    /** What a player has up against dragonfire; a super antifire hides the regular one. */
    public data class Protections(
        val prayer: Boolean = false,
        val shield: Boolean = false,
        val antifire: Boolean = false,
        val superAntifire: Boolean = false,
    ) {
        public val none: Boolean
            get() = !prayer && !shield && !antifire && !superAntifire
    }

    public data class Breath(
        val maxHit: Int,
        val reduction: Int = 0,
        val messages: List<String> = emptyList(),
    ) {
        public fun roll(random: GameRandom): Int =
            if (maxHit <= 0) 0 else (random.of(maxHit + 1) - reduction).coerceAtLeast(0)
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

    public fun rollDamage(
        player: Player,
        type: DragonfireType,
        baseMax: Int,
        random: GameRandom,
        accurate: () -> Boolean,
    ): Int {
        val breath =
            when (type) {
                DragonfireType.WyvernIce ->
                    resolve(type, wyvernIceProtections(player), baseMax, accurate)
                DragonfireType.Vorkath ->
                    Breath(vorkathMaxHit(protections(player), wearingWyvernShield(player), baseMax))
                else -> resolve(type, protections(player), baseMax, accurate)
            }
        breath.messages.forEach {
            player.mes(it, if (it in UNFILTERED_MESSAGES) ChatType.GameMessage else ChatType.Spam)
        }
        return breath.roll(random)
    }

    /** [accurate] is only rolled when no shield or prayer takes priority over it. */
    internal fun resolve(
        type: DragonfireType,
        protections: Protections,
        baseMax: Int,
        accurate: () -> Boolean,
    ): Breath {
        val antifire = type.potions && protections.antifire
        if (type.potions && protections.superAntifire) {
            return Breath(maxHit = 0, messages = listOfNotNull(superAntifireMessage(type)))
        }
        if (type == DragonfireType.Elvarg) {
            val max = elvargMaxHit(protections.shield, protections.prayer, antifire, baseMax)
            return Breath(max, messages = if (protections.shield) listOf(ELVARG_SHIELD) else emptyList())
        }
        val prayerMax = type.prayerMax?.takeIf { protections.prayer }
        val resisted = !protections.shield && prayerMax == null && type.resistible && !accurate()
        val max =
            when {
                protections.shield -> type.shieldMax
                prayerMax != null -> prayerMax
                resisted -> baseMax * RESISTED_PERCENT / 100
                else -> baseMax
            }
        if (type == DragonfireType.WyvernIce) {
            val exposed = !protections.shield && prayerMax == null
            return Breath(max, messages = if (exposed) listOf(CHILLED) else emptyList())
        }
        if (!type.resistible) return Breath(max, if (antifire) ANTIFIRE_REDUCTION else 0)
        val message =
            when {
                protections.shield -> SHIELD
                prayerMax != null -> PRAYER
                resisted -> RESISTED
                else -> BURNT
            }
        return if (antifire) {
            Breath(max, ANTIFIRE_REDUCTION, listOf(message, ANTIFIRE))
        } else {
            Breath(max, messages = listOf(message))
        }
    }

    private fun superAntifireMessage(type: DragonfireType): String? =
        when {
            type == DragonfireType.Elvarg -> ELVARG_SUPER_ANTIFIRE
            type.resistible -> SUPER_ANTIFIRE
            else -> null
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

    public fun isShielded(player: Player): Boolean =
        questGate.hasStartedDragonSlayer(player) && hasAntifireShield(player)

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

    private fun wyvernIceProtections(player: Player): Protections =
        Protections(
            prayer = isProtectingFromMagic(player),
            shield = wyvernIceShields.any { it in player.worn },
        )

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

    private const val RESISTED_PERCENT = 60
    private const val ANTIFIRE_REDUCTION = 15

    private const val SHIELD = "Your shield absorbs most of the dragon fire!"
    private const val PRAYER = "Your prayers resist some of the dragon fire!"
    private const val RESISTED = "You manage to resist some of the dragon fire!"
    private const val BURNT = "You're horribly burnt by the dragon fire!"
    private val UNFILTERED_MESSAGES = setOf(RESISTED, BURNT)
    private const val ANTIFIRE =
        "Your antifire potion helps to protect you from the dragon's breath!"
    private const val SUPER_ANTIFIRE =
        "Your super antifire potion completely protects you from the dragon fire!"
    private const val CHILLED = "You're chilled to the bone by the wyvern's icy breath!"
    private const val ELVARG_SHIELD = "Your shield absorbs most of the dragon fire."
    private const val ELVARG_SUPER_ANTIFIRE =
        "Your super antifire potion protects you from the dragon fire!"
}
