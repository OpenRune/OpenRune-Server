package org.rsmod.content.other.special.weapons.ether

import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType

/** A weapon that runs on revenant ether. [noun] is what the game calls it in its messages. */
class EtherWeapon(
    val noun: String,
    val forms: List<Form>,
    val components: Components? = null,
) {
    class Form(val uncharged: String, val charged: String)

    /** What an upgraded weapon comes apart into. */
    class Components(val weapon: String, val upgrade: String)

    companion object {
        const val ETHER = "obj.wild_cave_shard"

        val CRAWS_BOW =
            EtherWeapon(
                noun = "bow",
                forms = listOf(Form("obj.wild_cave_bow_uncharged", "obj.wild_cave_bow_charged")),
            )

        val WEBWEAVER_BOW =
            EtherWeapon(
                noun = "bow",
                forms =
                    listOf(
                        Form(
                            uncharged = "obj.wild_cave_webweaver_uncharged",
                            charged = "obj.wild_cave_webweaver_charged",
                        )
                    ),
                components = Components("obj.wild_cave_bow_uncharged", "obj.wbr_venenatis_fang"),
            )

        val VIGGORAS_CHAINMACE =
            EtherWeapon(
                noun = "chainmace",
                forms =
                    listOf(
                        Form(
                            uncharged = "obj.wild_cave_chainmace_uncharged",
                            charged = "obj.wild_cave_chainmace_charged",
                        )
                    ),
            )

        val URSINE_CHAINMACE =
            EtherWeapon(
                noun = "chainmace",
                forms =
                    listOf(Form("obj.wild_cave_ursine_uncharged", "obj.wild_cave_ursine_charged")),
                components =
                    Components("obj.wild_cave_chainmace_uncharged", "obj.wbr_callisto_claws"),
            )

        val CHAINMACES = listOf(VIGGORAS_CHAINMACE, URSINE_CHAINMACE)

        val THAMMARONS_SCEPTRE =
            EtherWeapon(
                noun = "sceptre",
                forms =
                    listOf(
                        Form("obj.wild_cave_sceptre_uncharged", "obj.wild_cave_sceptre_charged"),
                        Form(
                            uncharged = "obj.wild_cave_sceptre_uncharged_recol",
                            charged = "obj.wild_cave_sceptre_charged_recol",
                        ),
                    ),
            )

        val ACCURSED_SCEPTRE =
            EtherWeapon(
                noun = "sceptre",
                forms =
                    listOf(
                        Form("obj.wild_cave_accursed_uncharged", "obj.wild_cave_accursed_charged"),
                        Form(
                            uncharged = "obj.wild_cave_accursed_uncharged_recol",
                            charged = "obj.wild_cave_accursed_charged_recol",
                        ),
                    ),
                components = Components("obj.wild_cave_sceptre_uncharged", "obj.wbr_vetion_skull"),
            )

        val ALL =
            listOf(
                CRAWS_BOW,
                WEBWEAVER_BOW,
                VIGGORAS_CHAINMACE,
                URSINE_CHAINMACE,
                THAMMARONS_SCEPTRE,
                ACCURSED_SCEPTRE,
            )

        private val FORMS = ALL.flatMap { it.forms }

        fun formOf(obj: InvObj?): Form? =
            FORMS.firstOrNull { obj.isType(it.uncharged) || obj.isType(it.charged) }
    }
}
