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
     * nothing. Potions come off after the roll, and only when [potions] is set.
     */
    public enum class DragonfireType(
        internal val shieldMax: Int,
        internal val prayerMax: Int?,
        internal val resistible: Boolean = false,
        internal val potions: Boolean = true,
    ) {
        Chromatic(shieldMax = 5, prayerMax = 10, resistible = true),
        Metal(shieldMax = 5, prayerMax = null, resistible = true),
        KingBlackDragon(shieldMax = 15, prayerMax = 20),
        KingBlackDragonSpecial(shieldMax = 10, prayerMax = 15, potions = false),
        WyvernIce(shieldMax = 10, prayerMax = 20, potions = false),
        Elvarg(shieldMax = 10, prayerMax = 55),
    }

    public data class Protections(
        val shield: Boolean = false,
        val prayer: Boolean = false,
        val antifire: Boolean = false,
        val superAntifire: Boolean = false,
    )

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

    /** Rolls a breath's damage and tells [player] what protected them. */
    public fun rollDamage(
        player: Player,
        type: DragonfireType,
        baseMax: Int,
        random: GameRandom,
        accurate: () -> Boolean,
    ): Int {
        val breath = resolve(type, protections(player, type), baseMax, accurate)
        breath.messages.forEach { player.mes(it, ChatType.Spam) }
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

    private fun protections(player: Player, type: DragonfireType): Protections {
        val prayer = isProtectingFromMagic(player)
        if (type == DragonfireType.WyvernIce) {
            return Protections(shield = wyvernIceShields.any { it in player.worn }, prayer = prayer)
        }
        val started = questGate.hasStartedDragonSlayer(player)
        return Protections(
            shield = started && hasAntifireShield(player),
            prayer = prayer,
            antifire = started && hasAntifire(player),
            superAntifire = started && hasSuperAntifire(player),
        )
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
    private const val ANTIFIRE =
        "Your antifire potion helps to protect you from the dragon's breath!"
    private const val SUPER_ANTIFIRE =
        "Your super antifire potion completely protects you from the dragon fire!"
    private const val CHILLED = "You're chilled to the bone by the wyvern's icy breath!"
    private const val ELVARG_SHIELD = "Your shield absorbs most of the dragon fire."
    private const val ELVARG_SUPER_ANTIFIRE =
        "Your super antifire potion protects you from the dragon fire!"
}
