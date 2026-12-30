package org.rsmod.content.areas.misc.tutorialisland

import jakarta.inject.Inject
import org.rsmod.api.table.FacialHairStylesRow
import org.rsmod.api.table.HairStylesRow
import org.rsmod.api.table.HandStylesRow
import org.rsmod.api.table.LeggingStylesRow
import org.rsmod.api.table.ShoeStylesRow
import org.rsmod.api.table.SleeveStylesRow
import org.rsmod.api.table.TorsoStylesRow
import org.rsmod.api.table.TutorialDesignPartsRow
import org.rsmod.game.entity.Player

internal class TutorialDesign
@Inject
constructor() {
    private val parts: Map<String, TutorialDesignPartsRow> =
        TutorialDesignPartsRow.all().associateBy { it.name }

    private val styles: Map<String, List<Pair<Int, Int>>> =
        mapOf(
            "head" to HairStylesRow.all().map { it.playerKitIdTypeA to it.playerKitIdTypeB },
            "jaw" to
                FacialHairStylesRow.all().map { it.playerKitIdTypeA to it.playerKitIdTypeB },
            "torso" to TorsoStylesRow.all().map { it.playerKitIdTypeA to it.playerKitIdTypeB },
            "arms" to SleeveStylesRow.all().map { it.playerKitIdTypeA to it.playerKitIdTypeB },
            "hands" to HandStylesRow.all().map { it.playerKitIdTypeA to it.playerKitIdTypeB },
            "legs" to LeggingStylesRow.all().map { it.playerKitIdTypeA to it.playerKitIdTypeB },
            "feet" to ShoeStylesRow.all().map { it.playerKitIdTypeA to it.playerKitIdTypeB },
        )

    fun setGender(player: Player, bodyType: Int, pronoun: Int) {
        player.playerDesignBodyType = bodyType
        player.transmitPronouns = pronoun
        player.appearance.bodyType = bodyType
        player.appearance.pronoun = pronoun
        for (designPart in parts.values) {
            if (designPart.colour) {
                player.appearance.setColour(designPart.slot, designPart.defaultColour)
            } else {
                val kit =
                    if (bodyType == 0) designPart.maleDefault else designPart.femaleDefault
                player.appearance.setIdentKit(designPart.slot, kit)
            }
        }
    }

    fun cycle(player: Player, part: String, delta: Int) {
        val designPart = parts[part] ?: return
        if (!designPart.colour) {
            val partStyles = styles[part] ?: return
            val current = player.appearance.identKitSnapshot()[designPart.slot].toInt()
            val index = partStyles.indexOfFirst { it.first == current || it.second == current }
            val kits =
                partStyles.map { (typeA, typeB) ->
                    if (player.appearance.bodyType == 0) typeA else typeB
                }
            val next = Math.floorMod(if (index < 0) delta else index + delta, kits.size)
            player.appearance.setIdentKit(designPart.slot, kits[next])
            return
        }
        val current = player.appearance.coloursSnapshot()[designPart.slot].toInt() and 0xFF
        val next = Math.floorMod(current + delta, designPart.max + 1)
        player.appearance.setColour(designPart.slot, next)
    }
}
