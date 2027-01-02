package org.rsmod.content.quest.area.kandarin.grandtree

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpHeld1
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The readable items of the quest. */
class GrandTreeBooks : PluginScript() {
    private var Player.pagePos by intVarp("varp.pagepos")

    // UNVERIFIED: which interface each text opens on, and where its lines break (guess).
    override fun ScriptContext.startup() {
        onOpHeld1(GrandTreeItems.BOOK) { readBook("Translation book", TRANSLATIONS) }
        onOpHeld1(GrandTreeItems.JOURNAL) { readBook("Glough's journal", JOURNAL) }
        onOpHeld1(GrandTreeItems.SCROLL) { readScroll(MESSAGE) }
        onOpHeld1(GrandTreeItems.ORDER) { readScroll(LUMBER_ORDER) }
        onOpHeld1(GrandTreeItems.PLANS) { readScroll(INVASION) }
    }

    private fun ProtectedAccess.readScroll(text: List<String>) {
        ifOpenMainModal("interface.messagescroll")
        for ((index, component) in SCROLL_LINES.withIndex()) {
            ifSetText(component, text.getOrElse(index - SCROLL_MARGIN) { "" })
        }
    }

    // Page arrows close the book client-side, so reopen it on the new spread.
    private suspend fun ProtectedAccess.readBook(title: String, pages: List<List<String>>) {
        player.pagePos = 0
        anim("seq.human_readbook")
        showSpread(title, pages)
        while (true) {
            val input = pauseButton()
            when {
                input.isComponentType("component.book:page_right_button") ->
                    turnPage(title, pages, SPREAD_PAGES)
                input.isComponentType("component.book:page_left_button") ->
                    turnPage(title, pages, -SPREAD_PAGES)
                else -> return
            }
        }
    }

    private fun ProtectedAccess.turnPage(title: String, pages: List<List<String>>, delta: Int) {
        val next = player.pagePos + delta
        if (next !in pages.indices) return
        player.pagePos = next
        if (delta > 0) {
            spotanim("spotanim.readbook_spotanim_turnright", height = SPOTANIM_HEIGHT)
            anim("seq.human_readbook_turnright")
        } else {
            spotanim("spotanim.readbook_spotanim_turnleft", height = SPOTANIM_HEIGHT)
            anim("seq.human_readbook_turnleft")
        }
        showSpread(title, pages)
    }

    private fun ProtectedAccess.showSpread(title: String, pages: List<List<String>>) {
        val left = player.pagePos
        ifOpenMainModal("interface.book")
        ifSetText("component.book:title", title)
        ifSetText("component.book:page_left_number", "${left + 1}")
        ifSetText("component.book:page_right_number", "${left + 2}")
        writePage("left", pages.getOrElse(left) { emptyList() })
        writePage("right", pages.getOrElse(left + 1) { emptyList() })
        for (line in 1..LINES_PER_PAGE) {
            ifSetHide("component.book:page_left_model_$line", true)
            ifSetHide("component.book:page_right_model_$line", true)
        }
        ifSetHide("component.book:page_right_button", left + SPREAD_PAGES >= pages.size)
        ifSetHide("component.book:page_left_button", left == 0)
    }

    private fun ProtectedAccess.writePage(side: String, lines: List<String>) {
        for (line in 1..LINES_PER_PAGE) {
            ifSetText("component.book:page_${side}_text_$line", lines.getOrElse(line - 1) { "" })
        }
    }

    private companion object {
        const val LINES_PER_PAGE = 15
        const val SPREAD_PAGES = 2
        const val SPOTANIM_HEIGHT = 92
        const val SCROLL_MARGIN = 2

        val SCROLL_LINES =
            listOf(
                "component.messagescroll:messcroll1",
                "component.messagescroll:messcroll2",
                "component.messagescroll:messcroll3",
                "component.messagescroll:messcroll4",
                "component.messagescroll:messcroll5",
                "component.messagescroll:messcroll6",
                "component.messagescroll:messcroll7",
                "component.messagescroll:messcroll8",
                "component.messagescroll:messcroll9",
                "component.messagescroll:messcroll10",
                "component.messagescroll:messcroll11",
                "component.messagescroll:messcroll12",
                "component.messagescroll:messcroll13",
                "component.messagescroll:messcroll14",
                "component.messagescroll:messcroll15",
            )

        val MESSAGE =
            listOf(
                "Es lemanto meso pro eis prit ta Cinqo mond.",
                "",
                "Mi lovos te lemanto Daconia arpos",
                "",
                "et Daconia arpos eto meriz ta priwl!",
            )

        val LUMBER_ORDER =
            listOf(
                "Karamja shipyard",
                "",
                "Order",
                "",
                "Order for 30 Karamja battleships",
                "Lumber required: 2000",
                "Troop capacity: 300",
            )

        val INVASION =
            listOf(
                "<col=ff0000>Invasion</col>",
                "Troops board three fleets of battleships at Karamja.",
                "<col=00ff00>Fleet 1</col>",
                "Attacks Misthalin from the south.",
                "<col=00ff00>Fleet 2</col>",
                "Groups at Crandor and attacks Asgarnia",
                "from the west.",
                "<col=00ff00>Fleet 3</col>",
                "Sails north to attack Kandarin from south,",
                "reinforced by gnome foot soldiers leaving",
                "gnome stronghold.",
                "",
                "<col=ff0000>Take no prisoners!</col>",
            )

        val JOURNAL =
            listOf(
                listOf(
                    "<col=ff0000>The migration failed!</col>",
                    "After spending half a",
                    "century hiding underground",
                    "you would think that the",
                    "great migration would have",
                    "improved life on Gielinor",
                    "for tree gnomes. However,",
                    "rather than the great",
                    "liberation promised to us by",
                    "King Healthorg at the end of",
                    "the last age, we have been",
                    "forced to live in hiding, up",
                    "trees or in the gnome maze,",
                    "laughed at and mocked by",
                    "man. Living in constant fear",
                ),
                listOf(
                    "of human aggression, we are",
                    "in a no better situation now",
                    "than when we lived in the",
                    "caves! Change must come",
                    "soon!",
                    "",
                    "<col=ff0000>They must be stopped!</col>",
                    "Today I heard of three more",
                    "gnomes slain by Khazard's",
                    "human troops for fun, I",
                    "can't control my anger!",
                    "Humanity seems to have",
                    "acquired a level of",
                    "arrogance comparable to that",
                    "of Zamorak, killing and",
                ),
                listOf(
                    "pillaging at will! We are",
                    "small and at heart not",
                    "warriors but something must",
                    "be done! We will pick up",
                    "arms and go forth into the",
                    "human world! We will defend",
                    "ourselves and we will pursue",
                    "justice for all gnomes who",
                    "fell at the hands of humans!",
                    "",
                    "<col=ff0000>Gaining support.</col>",
                    "Some of the local gnomes",
                    "seem strangely deluded about",
                    "humans, many actually",
                    "believe that humans are not",
                ),
                listOf(
                    "all naturally evil but",
                    "instead vary from person to",
                    "person. This sort of talk",
                    "could be the end for the",
                    "tree gnomes and I must",
                    "continue to convince my",
                    "fellow gnome folk the cold",
                    "truth about these human",
                    "creatures! How they will not",
                    "stop until all gnome life is",
                    "destroyed! Unless we can",
                    "destroy them first!",
                ),
            )

        val TRANSLATIONS =
            listOf(
                listOf(
                    "Gnome-English Translation",
                    "",
                    "written by Anita",
                    "",
                    "This text contains the",
                    "ancient Gnome words I have",
                    "managed to translate thus",
                    "far.",
                    "",
                    "-A-",
                    "arpos: rocks",
                    "ando: gate",
                    "andra: city",
                    "ataris: cow",
                    "",
                ),
                listOf(
                    "-C-",
                    "cef: threat",
                    "cheray: lazy",
                    "Cinqo: King",
                    "cretor: bucket",
                    "",
                    "-E-",
                    "eis: me",
                    "es: a",
                    "et: and",
                    "eto: will",
                    "",
                    "-G-",
                    "gandius: jungle",
                    "Gal: All",
                ),
                listOf(
                    "gentis: leaf",
                    "gutus: banana",
                    "gomondo: branch",
                    "",
                    "-H-",
                    "har: old",
                    "harij: harpoon",
                    "hewo: grass",
                    "",
                    "-I-",
                    "ip: you",
                    "imindus: quest",
                    "irno: translate",
                    "",
                    "-K-",
                ),
                listOf(
                    "kar: no",
                    "kai: boat",
                    "ko: sail",
                    "",
                    "-L-",
                    "lauf: eye",
                    "laquinay: common sense",
                    "lemanto: man",
                    "lemantolly: stupid man",
                    "lovos: gave",
                    "",
                    "-M-",
                    "meso: came",
                    "meriz: kill",
                    "mina: time(s)",
                ),
                listOf(
                    "mos: coin",
                    "mi: I",
                    "mond: seal",
                    "",
                    "-P-",
                    "por: long",
                    "prit: with",
                    "priw: tree",
                    "pro: to",
                    "",
                    "-Q-",
                    "Qui: guard",
                    "Quir: guardian",
                    "",
                    "-R-",
                ),
                listOf(
                    "rentos: agility",
                    "",
                    "-S-",
                    "sarko: Begone",
                    "sind: big",
                    "",
                    "-T-",
                    "ta: the",
                    "tuzo: open",
                    "",
                    "-U-",
                    "Undri: lands",
                    "Umesco: Soul",
                ),
            )
    }
}
