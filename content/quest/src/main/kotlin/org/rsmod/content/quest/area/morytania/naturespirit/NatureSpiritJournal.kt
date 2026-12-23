package org.rsmod.content.quest.area.morytania.naturespirit

import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.BLESSED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.BLOSSOM_PICKED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.CONVINCED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.ENTERED_GROTTO
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.FUNGUS_PICKED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.JOURNAL_GIVEN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.ONE_GHAST
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.POUCH_FILLED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.RITUAL_DONE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SICKLE_BLESSED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SICKLE_CAST
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SPELL_CAST
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SPELL_GIVEN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.STARTED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.THREE_GHASTS
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TOLD_HE_IS_DEAD
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TRANSFORMED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TWO_GHASTS

/** Finished steps stay in the journal struck through, followed by what is left to do. */
internal object NatureSpiritJournal {
    private val HISTORY =
        listOf(
            STARTED to
                listOf(
                    "<str>After talking to Drezel in the temple of Saradomin I've agreed",
                    "<str>to look for a Druid called Filliman Tarlock.",
                ),
            TOLD_HE_IS_DEAD to
                listOf(
                    "<str>I've found a spirit in the swamp which I think might be Filliman",
                    "<str>Tarlock.",
                    "<str>I've communicated with Filliman using the amulet of",
                    "<str>ghostspeak.",
                ),
            CONVINCED to
                listOf(
                    "<str>I managed to convince Filliman that he's a ghost. ",
                    "<str>Filliman is looking for his journal to help him plan what his",
                    "<str>next step is.",
                ),
            JOURNAL_GIVEN to
                listOf(
                    "<str>I've given Filliman his journal. I wonder what he plans to do",
                    "<str>now?",
                ),
            SPELL_GIVEN to
                listOf(
                    "<str>I've agreed to help Filliman become a nature spirit.",
                    "<str>I need to find 'something from nature', 'something of <str>faith'",
                    "<str>and 'something of the spirit-to-become freely given'.",
                ),
            BLESSED to
                listOf(
                    "<str>Filliman gave me a 'bloom' spell to cast in the swamp.",
                    "<str>With the bloom spell I can collect 'Something of nature.'",
                    "<str>I've been blessed at the temple by Drezel.",
                ),
            SPELL_CAST to listOf("<str>I've cast the bloom spell in the swamp."),
            FUNGUS_PICKED to listOf("<str>I collected a Mort Myre Fungi."),
            RITUAL_DONE to
                listOf(
                    "<str>I managed to get all the required items that Filliman asked for.",
                    "<str>He says that he can cast the spell now which will transform",
                    "<str>him into a Nature Spirit.",
                ),
            ENTERED_GROTTO to listOf("<str>I entered Fillimans grotto as he asked me to."),
            TRANSFORMED to
                listOf(
                    "<str>Filliman has turned into a nature spirit, it was an impressive",
                    "<str>transformation!",
                    "<str>Filliman says he can help me to defeat the ghasts.",
                ),
            SICKLE_BLESSED to listOf("<str>Filliman has blessed the silver sickle for me."),
            SICKLE_CAST to listOf("<str>I cast the bloom spell in the swamp."),
            BLOSSOM_PICKED to listOf("<str>I collected some bloomed items from the swamp."),
            POUCH_FILLED to
                listOf(
                    "<str>I collected some bloomed items from the swamp and put them",
                    "<str>into a druid pouch.",
                ),
            ONE_GHAST to
                listOf(
                    "<str>The druid pouch made a ghast appear which I attacked and",
                    "<str>killed.",
                ),
            TWO_GHASTS to listOf("<str>I've killed two ghasts now."),
            THREE_GHASTS to listOf("<str>I've killed three ghasts now."),
        )

    val COMPLETED =
        listOf(
            "<str>Drezel, a priest of Saradomin, asked me to look for the druid",
            "<str>Filliman Tarlock in the swamps of Mort Myre. However Filliman",
            "<str>had been slain and appeared as a ghost. After pesuading",
            "<str>Filliman that he was in fact dead I helped him to make a",
            "<str>transformation into a Nature Spirit.",
            "<str>In return for this help Filliman blessed a silver sickle and",
            "<str>showed me how to defeat the ghasts of Mort Myre.",
            "<str>He also gave me some skill experience in crafting, hitpoints",
            "<str>and defence.",
        )

    fun progress(
        stage: Int,
        fungusPlaced: Boolean,
        spellPlaced: Boolean,
        carriesSickle: Boolean,
    ): List<String> =
        HISTORY.filter { (reached, _) -> stage >= reached }.flatMap { (_, lines) -> lines } +
            when (stage) {
                in FUNGUS_PICKED until RITUAL_DONE -> components(fungusPlaced, spellPlaced)
                TRANSFORMED -> sickle(carriesSickle)
                else -> next(stage)
            }

    private fun components(fungusPlaced: Boolean, spellPlaced: Boolean): List<String> =
        if (fungusPlaced) {
            listOf(
                "<str>The Mort Myre Fungi was absorbed into the nature stone.",
                "<str>I think I have collected 'something of nature'.",
            )
        } else {
            listOf(
                "<col=000080>I have a <col=800000>Mort Myre Fungi<col=000080>, I hope this is " +
                    "what <col=800000>Filliman<col=000080> wanted."
            )
        } +
            "<col=000080>I need to find '<col=800000>Something with faith<col=000080>'" +
            if (spellPlaced) {
                listOf(
                    "<str>The spell scroll was absorbed into the spirit stone I think I",
                    "<str>have collected 'something of spirit-to-become freely given.'",
                )
            } else {
                listOf(
                    "<col=000080>I need to find :",
                    "<col=000080>'<col=800000>Something of the spirit-to-become freely given." +
                        "<col=000080>'",
                )
            }

    // UNVERIFIED: the entry without a sickle to hand over was not recorded.
    private fun sickle(carried: Boolean): List<String> =
        if (carried) {
            listOf(
                "<str>I have the silver sickle that Filliman asked me to get.",
                "<col=000080>I need to take this <col=800000>silver sickle<col=000080> back to " +
                    "<col=800000>Filliman<col=000080>.",
            )
        } else {
            emptyList()
        }

    // UNVERIFIED: the entries between casting a spell and picking what it grew were not recorded.
    private fun next(stage: Int): List<String> =
        when (stage) {
            in STARTED until TOLD_HE_IS_DEAD ->
                listOf(
                    "<col=000080>I need to look for <col=800000>Filliman Tarlock<col=000080> in " +
                        "the <col=800000>Swamps <col=000080>of Mort Myre<col=000080>. I",
                    "<col=000080>should be wary of the <col=800000>Ghasts<col=000080>.",
                )
            TOLD_HE_IS_DEAD ->
                listOf(
                    "<col=000080>I think I need to convince this poor fellow " +
                        "<col=800000>Tarlock<col=000080> that he's",
                    "<col=000080>actually <col=800000>dead<col=000080>!",
                )
            CONVINCED ->
                listOf(
                    "<col=000080>Perhaps I should try to help <col=800000>Filliman<col=000080> " +
                        "to find his <col=800000>journal<col=000080>?"
                )
            JOURNAL_GIVEN ->
                listOf(
                    "<col=800000>Filliman<col=000080> might need <col=800000>my help" +
                        "<col=000080> with his <col=800000>plan<col=000080>."
                )
            SPELL_GIVEN ->
                listOf(
                    "<col=800000>Filliman<col=000080> gave me a '<col=800000>bloom'" +
                        "<col=000080> spell but I need to be <col=800000>blessed<col=000080> at",
                    "<col=000080>the <col=800000>temple<col=000080> before I can cast it. I am " +
                        "supposed to collect",
                    "<col=000080>'<col=800000>something from nature<col=000080>'.",
                )
            BLESSED,
            SPELL_CAST ->
                listOf(
                    "<col=000080>I need to collect '<col=800000>something of nature." +
                        "<col=000080>'"
                )
            RITUAL_DONE,
            ENTERED_GROTTO ->
                listOf(
                    "<col=800000>Filliman<col=000080> asked me to meet him in his " +
                        "<col=800000>grotto<col=000080>."
                )
            SICKLE_BLESSED,
            SICKLE_CAST ->
                listOf(
                    "<col=000080>I need to use the <col=800000>sickle<col=000080> to make the " +
                        "swamp bloom."
                )
            BLOSSOM_PICKED ->
                listOf(
                    "<col=800000>Filliman<col=000080> said something about a '<col=800000>druid " +
                        "pouch<col=000080>' perhaps this will",
                    "<col=000080>help with the <col=800000>ghasts<col=000080>.",
                )
            POUCH_FILLED -> listOf(THREE_WANTED)
            ONE_GHAST ->
                listOf(
                    THREE_WANTED,
                    "<col=000080>I've killed <col=800000>one<col=000080> ghast, I have another " +
                        "<col=800000>two<col=000080> to kill.",
                )
            TWO_GHASTS ->
                listOf(
                    THREE_WANTED,
                    "<col=000080>I've killed <col=800000>two<col=000080> ghasts, I have " +
                        "<col=800000>one<col=000080> more to kill.",
                )
            THREE_GHASTS ->
                listOf(
                    "<col=000080>I should tell <col=800000>Filliman<col=000080> that I've " +
                        "killed the <col=800000>three ghasts<col=000080>."
                )
            else -> emptyList()
        }

    private const val THREE_WANTED =
        "<col=800000>Filliman<col=000080> asked me to kill <col=800000>three ghasts<col=000080>."
}
