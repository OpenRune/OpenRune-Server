package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.rsmod.api.enums.MmPotionEnums
import org.rsmod.api.enums.NamedEnums
import org.rsmod.api.table.MmPotionRow
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.utils.bits.getBits
import org.rsmod.utils.bits.withBits

internal object MixologyPotions {
    const val MODIFIER_NONE = 0
    const val MODIFIER_HOMOGENOUS = 1
    const val MODIFIER_CONCENTRATED = 2
    const val MODIFIER_CRYSTALISED = 3

    fun rows(): List<MmPotionRow> = MmPotionRow.all()

    fun rowOfIndex(index: Int): MmPotionRow = rows().first { it.index == index }

    fun rowOfUnfinished(type: ItemServerType): MmPotionRow? = rows().firstOrNull {
        it.unfinished.id == type.id
    }

    fun indexOfUnfinished(type: ItemServerType): Int? =
        MmPotionEnums.mm_potion_unfinished_index[type]

    fun indexOfFinished(type: ItemServerType): Int? = NamedEnums.mm_potion_finished_index[type]

    fun unfinishedOfIndex(index: Int): ItemServerType? = MmPotionEnums.mm_potion_index[index]

    fun finishedOf(unfinished: ItemServerType): ItemServerType? =
        MmPotionEnums.mm_potion_finished[unfinished]

    fun levelOf(unfinished: ItemServerType): Int = MmPotionEnums.mm_potion_level[unfinished] ?: 0

    fun modifierName(modifier: Int): String =
        MmPotionEnums.mm_potion_modifier_name[modifier]
            ?: MmPotionEnums.mm_potion_modifier_name.default.orEmpty()

    fun rates(): List<PotionRates> =
        rows().map { row ->
            PotionRates(
                index = row.index,
                mox = row.mox,
                aga = row.aga,
                lye = row.lye,
                xp = row.xp,
                resin = Resin(row.resinMox, row.resinAga, row.resinLye),
            )
        }

    fun ratesOf(index: Int): PotionRates = rates().first { it.index == index }

    fun candidates(): List<OrderCandidate> =
        rows().map { row ->
            OrderCandidate(
                index = row.index,
                level = levelOf(row.unfinished),
                weight = MmPotionEnums.mm_potion_weight[row.index] ?: 0,
            )
        }

    fun modifierOf(obj: InvObj?): Int = obj?.vars?.getBits(bitsOf("varobj.mm_potion_modifier")) ?: 0

    fun hasDigweed(obj: InvObj?): Boolean =
        (obj?.vars?.getBits(bitsOf("varobj.mm_potion_digweed")) ?: 0) != 0

    fun withModifier(obj: InvObj, modifier: Int): InvObj =
        obj.copy(vars = obj.vars.withBits(bitsOf("varobj.mm_potion_modifier"), modifier))

    fun withDigweed(obj: InvObj, digweed: Boolean): InvObj =
        obj.copy(
            vars = obj.vars.withBits(bitsOf("varobj.mm_potion_digweed"), if (digweed) 1 else 0)
        )

    fun finishedObj(unfinished: InvObj, unfinishedType: ItemServerType, modifier: Int): InvObj? {
        val finished = finishedOf(unfinishedType) ?: return null
        return withModifier(InvObj(finished, 1, unfinished.vars), modifier)
    }

    private fun bitsOf(varobj: String): IntRange =
        ServerCacheManager.getVarObj(varobj.asRSCM(RSCMType.VAROBJ))?.bits
            ?: error("Unable to find varobj: $varobj")

    val ORDER_TYPE_VARBITS =
        listOf(
            "varbit.mm_lab_order_1_type",
            "varbit.mm_lab_order_2_type",
            "varbit.mm_lab_order_3_type",
        )

    val ORDER_MODIFIER_VARBITS =
        listOf(
            "varbit.mm_lab_order_1_modifier",
            "varbit.mm_lab_order_2_modifier",
            "varbit.mm_lab_order_3_modifier",
        )

    val MIXER_SLOT_VARBITS =
        listOf(
            "varbit.mm_lab_mixer_slot_0",
            "varbit.mm_lab_mixer_slot_1",
            "varbit.mm_lab_mixer_slot_2",
        )

    val MIXER_COORDS =
        listOf(CoordGrid(1393, 9323, 0), CoordGrid(1394, 9323, 0), CoordGrid(1395, 9323, 0))

    val VESSEL_COORDS = CoordGrid(1394, 9326, 0)

    val CONVEYOR_PROJECTILES =
        listOf(
            "spotanim.mm_conveor_travel_mmm",
            "spotanim.mm_conveor_travel_mma",
            "spotanim.mm_conveor_travel_mml",
            "spotanim.mm_conveor_travel_aaa",
            "spotanim.mm_conveor_travel_aam",
            "spotanim.mm_conveor_travel_aal",
            "spotanim.mm_conveor_travel_lll",
            "spotanim.mm_conveor_travel_llm",
            "spotanim.mm_conveor_travel_lla",
            "spotanim.mm_conveor_travel_mal",
        )

    fun conveyorProjectile(index: Int): String = CONVEYOR_PROJECTILES[index - 1]

    val MIXER_COLOURS = listOf("clear", "blue", "green", "red")

    private val MIXER_SEQS =
        mapOf(
            (0 to 1) to "seq.machinery_alchemy01_mixer_clear_to_blue01",
            (0 to 2) to "seq.machinery_alchemy01_mixer_clear_to_green01",
            (0 to 3) to "seq.machinery_alchemy01_mixer_clear_to_red01",
            (1 to 0) to "seq.machinery_alchemy01_mixer_blue_to_clear01",
            (1 to 2) to "seq.machinery_alchemy01_mixer_blue_to_green01",
            (1 to 3) to "seq.machinery_alchemy01_mixer_blue_to_red01",
            (2 to 0) to "seq.machinery_alchemy01_mixer_green_to_clear01",
            (2 to 1) to "seq.machinery_alchemy01_mixer_green_to_blue01",
            (2 to 3) to "seq.machinery_alchemy01_mixer_green_to_red01",
            (3 to 0) to "seq.machinery_alchemy01_mixer_red_to_clear01",
            (3 to 1) to "seq.machinery_alchemy01_mixer_red_to_blue01",
            (3 to 2) to "seq.machinery_alchemy01_mixer_red_to_green01",
        )

    fun mixerSeq(from: Int, to: Int): String? = MIXER_SEQS[from to to]
}

internal data class Paste(
    val letter: Int,
    val obj: String,
    val availableVarbit: String,
    val resinVarp: String,
    val chatterColour: String,
    val opaqueColour: String,
    val transparentColour: String,
)

internal object MixologyPastes {
    val MOX =
        Paste(
            letter = 1,
            obj = "obj.mm_mox_paste",
            availableVarbit = "varbit.mm_available_mox",
            resinVarp = "varp.mixology_mox_points",
            chatterColour = "389cff",
            opaqueColour = "0000b2",
            transparentColour = "3366ff",
        )
    val AGA =
        Paste(
            letter = 2,
            obj = "obj.mm_aga_paste",
            availableVarbit = "varbit.mm_available_aga",
            resinVarp = "varp.mixology_aga_points",
            chatterColour = "11ff00",
            opaqueColour = "06600c",
            transparentColour = "229628",
        )
    val LYE =
        Paste(
            letter = 3,
            obj = "obj.mm_lye_paste",
            availableVarbit = "varbit.mm_available_lye",
            resinVarp = "varp.mixology_lye_points",
            chatterColour = "ff242f",
            opaqueColour = "e00a19",
            transparentColour = "ff3045",
        )

    val ALL = listOf(MOX, AGA, LYE)

    const val POTION_COLOUR_OPAQUE = "6800bf"
    const val POTION_COLOUR_TRANSPARENT = "a53fff"
}

internal data class Lever(val loc: String, val paste: Paste, val seq: String, val coords: CoordGrid)

internal object MixologyLevers {
    val ALL =
        listOf(
            Lever(
                "loc.mm_lab_switch_mox",
                MixologyPastes.MOX,
                "seq.machinery_alchemy01_lever02_interact01",
                CoordGrid(1395, 9324, 0),
            ),
            Lever(
                "loc.mm_lab_switch_aga",
                MixologyPastes.AGA,
                "seq.machinery_alchemy01_lever01_interact01",
                CoordGrid(1394, 9324, 0),
            ),
            Lever(
                "loc.mm_lab_switch_lye",
                MixologyPastes.LYE,
                "seq.machinery_alchemy01_lever03_interact01",
                CoordGrid(1393, 9324, 0),
            ),
        )
}

internal data class HerbPatch(
    val loc: String,
    val readyVarbit: String,
    val direction: String,
    val coords: CoordGrid,
)

internal object MixologyHerbPatches {
    val ALL =
        listOf(
            HerbPatch(
                "loc.mm_herb_1",
                "varbit.mm_herb_ready_1",
                "north east",
                CoordGrid(1399, 9331, 0),
            ),
            HerbPatch(
                "loc.mm_herb_2",
                "varbit.mm_herb_ready_2",
                "south east",
                CoordGrid(1399, 9322, 0),
            ),
            HerbPatch(
                "loc.mm_herb_3",
                "varbit.mm_herb_ready_3",
                "south west",
                CoordGrid(1389, 9322, 0),
            ),
            HerbPatch(
                "loc.mm_herb_4",
                "varbit.mm_herb_ready_4",
                "north west",
                CoordGrid(1389, 9331, 0),
            ),
        )
}

internal data class StationSpec(
    val kind: StationKind,
    val loc: String,
    val locCoords: CoordGrid,
    val potionVarbit: String,
    val progressVarbit: String,
    val hitVarbit: String?,
    val inv: String,
    val playerSeq: String,
    val locSeq: String,
    val idleSeq: String,
    val workingSeq: String,
    val vfx: String?,
    val barCoords: CoordGrid,
    val modifier: Int,
    val gerund: String,
    val participle: String,
)

internal object MixologyStations {
    val RETORT =
        StationSpec(
            kind = StationKind.Retort,
            loc = "loc.mm_lab_machine_retort",
            locCoords = CoordGrid(1397, 9325, 0),
            potionVarbit = "varbit.mm_lab_retort_potion",
            progressVarbit = "varbit.mm_retort_progress",
            hitVarbit = null,
            inv = "inv.mm_lab_retort",
            playerSeq = "seq.human_machinery_alchemy01_retort01_interact01",
            locSeq = "seq.machinery_alchemy01_retort01_interact01",
            idleSeq = "seq.machinery_alchemy01_retort01_idle01",
            workingSeq = "seq.machinery_alchemy01_retort01_idle02",
            vfx = null,
            barCoords = CoordGrid(1397, 9326, 0),
            modifier = MixologyPotions.MODIFIER_CONCENTRATED,
            gerund = "concentrating",
            participle = "concentrated",
        )

    val AGITATOR =
        StationSpec(
            kind = StationKind.Agitator,
            loc = "loc.mm_lab_machine_agitator",
            locCoords = CoordGrid(1393, 9329, 0),
            potionVarbit = "varbit.mm_lab_agitator_potion",
            progressVarbit = "varbit.mm_agitator_progress",
            hitVarbit = "varbit.mm_lab_hit_skillshot_agitator",
            inv = "inv.mm_lab_agitator",
            playerSeq = "seq.human_machinery_alchemy01_agitator01_interact01",
            locSeq = "seq.machinery_alchemy01_agitator01_interact01",
            idleSeq = "seq.machinery_alchemy01_agitator01_idle01",
            workingSeq = "seq.machinery_alchemy01_agitator01_idle02",
            vfx = "spotanim.vfx_machinery_alchemy01_agitator01",
            barCoords = CoordGrid(1394, 9329, 0),
            modifier = MixologyPotions.MODIFIER_HOMOGENOUS,
            gerund = "homogenising",
            participle = "homogenised",
        )

    val ALEMBIC =
        StationSpec(
            kind = StationKind.Alembic,
            loc = "loc.mm_lab_machine_alembic",
            locCoords = CoordGrid(1391, 9325, 0),
            potionVarbit = "varbit.mm_lab_alembic_potion",
            progressVarbit = "varbit.mm_alembic_progress",
            hitVarbit = "varbit.mm_lab_hit_skillshot_alembic",
            inv = "inv.mm_lab_alembic",
            playerSeq = "seq.human_machinery_alchemy01_alembic01_interact01",
            locSeq = "seq.machinery_alchemy01_alembic01_interact01",
            idleSeq = "seq.machinery_alchemy01_alembic01_idle01",
            workingSeq = "seq.machinery_alchemy01_alembic01_idle02",
            vfx = "spotanim.vfx_machinery_alchemy01_alembic01",
            barCoords = CoordGrid(1391, 9326, 0),
            modifier = MixologyPotions.MODIFIER_CRYSTALISED,
            gerund = "crystallising",
            participle = "crystallised",
        )

    val ALL = listOf(RETORT, AGITATOR, ALEMBIC)
}
