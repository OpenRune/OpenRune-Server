package org.rsmod.api.player.worn

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.rsmod.api.config.refs.params
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isAnyType
import org.rsmod.utils.bits.getBits
import org.rsmod.utils.bits.withBits

public object ToxicBlowpipe {
    public const val SCALES: String = "obj.snakeboss_scale"
    public const val MAX_CHARGES: Int = 16_383
    public const val DISMANTLE_SCALES: Int = 20_000

    public const val EMPTY: String = "obj.toxic_blowpipe"
    public const val LOADED: String = "obj.toxic_blowpipe_loaded"
    public const val EMPTY_ORNAMENT: String = "obj.toxic_blowpipe_ornament"
    public const val LOADED_ORNAMENT: String = "obj.toxic_blowpipe_loaded_ornament"

    private const val DART_TYPE = "varobj.snakeboss_blowpipe_darttype"
    private const val DART_COUNT = "varobj.snakeboss_blowpipe_dartcount"
    private const val FLAKES = "varobj.snakeboss_blowpipe_flakes"

    public val PIPES: List<String> = listOf(EMPTY, LOADED, EMPTY_ORNAMENT, LOADED_ORNAMENT)
    public val LOADED_PIPES: List<String> = listOf(LOADED, LOADED_ORNAMENT)
    public val EMPTY_PIPES: List<String> = listOf(EMPTY, EMPTY_ORNAMENT)

    public val DARTS: List<Dart> =
        listOf(
            Dart("obj.bronze_dart", 1),
            Dart("obj.iron_dart", 2),
            Dart("obj.steel_dart", 3),
            Dart("obj.mithril_dart", 4),
            Dart("obj.adamant_dart", 5),
            Dart("obj.rune_dart", 6),
            Dart("obj.dragon_dart", 7),
            Dart("obj.black_dart", 8),
            Dart("obj.amethyst_dart", 9),
        )

    public val POISONED_DARTS: List<String> =
        listOf(
            "obj.bronze_dart_p",
            "obj.iron_dart_p",
            "obj.steel_dart_p",
            "obj.black_dart_p",
            "obj.mithril_dart_p",
            "obj.adamant_dart_p",
            "obj.rune_dart_p",
            "obj.amethyst_dart_p",
            "obj.dragon_dart_p",
            "obj.bronze_dart_p+",
            "obj.iron_dart_p+",
            "obj.steel_dart_p+",
            "obj.black_dart_p+",
            "obj.mithril_dart_p+",
            "obj.adamant_dart_p+",
            "obj.rune_dart_p+",
            "obj.amethyst_dart_p+",
            "obj.dragon_dart_p+",
            "obj.bronze_dart_p++",
            "obj.iron_dart_p++",
            "obj.steel_dart_p++",
            "obj.black_dart_p++",
            "obj.mithril_dart_p++",
            "obj.adamant_dart_p++",
            "obj.rune_dart_p++",
            "obj.amethyst_dart_p++",
            "obj.dragon_dart_p++",
        )

    public data class Dart(val obj: String, val type: Int)

    public fun isPipe(obj: InvObj?): Boolean =
        obj.isAnyType(EMPTY, LOADED, EMPTY_ORNAMENT, LOADED_ORNAMENT)

    public fun isLoaded(obj: InvObj?): Boolean = obj.isAnyType(LOADED, LOADED_ORNAMENT)

    public fun isEmpty(obj: InvObj?): Boolean = obj.isAnyType(EMPTY, EMPTY_ORNAMENT)

    public fun dart(obj: String): Dart? = DARTS.firstOrNull { it.obj == obj }

    public fun dart(type: Int): Dart? = DARTS.firstOrNull { it.type == type }

    public fun dartType(obj: InvObj?): Int = bits(obj, DART_TYPE)

    public fun dartCount(obj: InvObj?): Int = bits(obj, DART_COUNT)

    public fun scales(obj: InvObj?): Int = bits(obj, FLAKES)

    public fun dartItem(obj: InvObj?): ItemServerType? {
        val dart = dart(dartType(obj)) ?: return null
        return ServerCacheManager.getItem(dart.obj.asRSCM(RSCMType.OBJ))
    }

    public fun dartStrength(obj: InvObj?): Int {
        if (dartCount(obj) <= 0) {
            return 0
        }
        return dartItem(obj)?.param(params.ranged_strength) ?: 0
    }

    public fun canWield(obj: InvObj?): Boolean = isLoaded(obj) && dartCount(obj) > 0 && scales(obj) > 0

    public fun loadedVariant(obj: InvObj): String =
        if (obj.isAnyType(EMPTY_ORNAMENT, LOADED_ORNAMENT)) LOADED_ORNAMENT else LOADED

    public fun emptyVariant(obj: InvObj): String =
        if (obj.isAnyType(EMPTY_ORNAMENT, LOADED_ORNAMENT)) EMPTY_ORNAMENT else EMPTY

    public fun withCharges(obj: InvObj, dartType: Int, dartCount: Int, scales: Int): InvObj {
        var vars = obj.vars
        vars = vars.withBits(varBits(DART_TYPE), dartType)
        vars = vars.withBits(varBits(DART_COUNT), dartCount)
        vars = vars.withBits(varBits(FLAKES), scales)
        val type = if (scales > 0 || dartCount > 0) loadedVariant(obj) else emptyVariant(obj)
        return InvObj(type, count = 1, vars = vars)
    }

    public fun consumeShot(obj: InvObj, savedDart: Boolean, saveScale: Boolean): InvObj {
        val dartCount = (dartCount(obj) - if (savedDart) 0 else 1).coerceAtLeast(0)
        val scales = (scales(obj) - if (saveScale) 0 else 1).coerceAtLeast(0)
        return withCharges(obj, if (dartCount > 0) dartType(obj) else 0, dartCount, scales)
    }

    public fun lostDrops(obj: InvObj): List<InvObj>? {
        if (!isPipe(obj)) {
            return null
        }
        val dartCount = dartCount(obj)
        val scales = scales(obj)
        if (dartCount <= 0 && scales <= 0) {
            return null
        }
        val drops = mutableListOf(InvObj(emptyVariant(obj)))
        if (scales > 0) {
            drops += InvObj(SCALES, scales)
        }
        val dart = dart(dartType(obj))
        if (dartCount > 0 && dart != null) {
            drops += InvObj(dart.obj, dartCount)
        }
        return drops
    }

    private fun bits(obj: InvObj?, varobj: String): Int {
        if (obj == null) {
            return 0
        }
        return obj.vars.getBits(varBits(varobj))
    }

    private fun varBits(varobj: String) =
        ServerCacheManager.getVarObj(varobj)?.bits ?: error("Unable to find varobj: $varobj")
}
