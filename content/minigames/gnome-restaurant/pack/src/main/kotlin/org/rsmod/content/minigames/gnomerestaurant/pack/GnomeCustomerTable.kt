package org.rsmod.content.minigames.gnomerestaurant.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** Who orders from Aluft Aloft, where Gianne jnr. says they are and what they say to their food. */
object GnomeCustomerTable {
    private const val ID = 0
    private const val NPC = 1
    private const val NAME = 2
    private const val ORDER_NAME = 3
    private const val HARD = 4
    private const val HINT = 5
    private const val THANKS = 6
    private const val TIP_LINE = 7

    // UNVERIFIED: the numbers. Recorded are only Rometti (6), Meegle (13), Froono (16) and Dalila
    // (20).
    fun customers(): DBTable =
        dbTable("dbtable.gnome_restaurant_customers", serverOnly = true) {
            column("id", ID, VarType.INT)
            column("npc", NPC, VarType.NPC)
            column("name", NAME, VarType.STRING)
            column("order_name", ORDER_NAME, VarType.STRING)
            column("hard", HARD, VarType.BOOLEAN)
            column("hint", HINT, VarType.STRING)
            column("thanks", THANKS, VarType.STRING)
            column("tip_line", TIP_LINE, VarType.STRING)

            customer(
                id = 1,
                row = "dbrow.gnome_customer_burkor",
                name = "Burkor",
                hint = "Burkor keeps guard in the tower just south east of the Gnomeball field.",
                thanks = "Thank you. Can't talk now I'm on duty.",
                npcs = listOf("npc.aluft_gnomeknight"),
            )
            customer(
                id = 2,
                row = "dbrow.gnome_customer_brimstail",
                name = "Brimstail",
                hint = "Brimstail has a cave in the Western side of the Stronghold.",
                thanks = "You have my gratitude, young delivery person!",
                npcs = listOf("npc.gnome_brimstail"),
            )
            customer(
                id = 3,
                row = "dbrow.gnome_customer_errdo",
                name = "Captain Errdo",
                hint = "Captain Errdo is the gnome pilot stationed upstairs.",
                thanks = "An excellent delivery. Thank you.",
                npcs = listOf("npc.pilot_grand_tree"),
            )
            customer(
                id = 4,
                row = "dbrow.gnome_customer_coach",
                name = "Coach",
                hint = "You'll find Coach by the Gnomeball pitch, unsurprisingly.",
                thanks = "Ah, sustenance! Thanks.",
                npcs = listOf("npc.gnome_ball_coach"),
            )
            customer(
                id = 5,
                row = "dbrow.gnome_customer_gulluck",
                name = "Gulluck",
                hint = "Gulluck is the local armourer, he's upstairs in the Grand Tree.",
                thanks = "Thanks. Hmph.",
                npcs = listOf("npc.gnome_gulluck"),
            )
            customer(
                id = 6,
                row = "dbrow.gnome_customer_rometti",
                name = "Rometti",
                hint =
                    "Rometti is the gnome Master Tailor. His shop of beautiful pastel robes can " +
                        "be found in the North East Corner of the Grand Tree.",
                thanks = "Ooh, Thank you darling.",
                npcs = listOf("npc.gnome_rometti"),
            )
            customer(
                id = 7,
                row = "dbrow.gnome_customer_damwin",
                name = "Damwin",
                hint = "Damwin likes to have a drink with the Gnomeball fans after the match.",
                thanks = "Ooh, thanks a lot dearie.",
                npcs = listOf("npc.aluft_gnome_cheerleader"),
            )
            customer(
                id = 8,
                row = "dbrow.gnome_customer_eebel",
                name = "Eebel",
                hint =
                    "Eebel lives in a hut in the southern end of the stronghold, near to " +
                        "Brimstail's cave.",
                thanks = "I didn't expect a human to deliver my order! Thank you very much.",
                npcs = listOf("npc.aluft_customer_male"),
            )
            customer(
                id = 9,
                row = "dbrow.gnome_customer_ermin",
                name = "Ermin",
                hint = "Ermin is one of the flax spinners in the South East of the Stronghold.",
                thanks = "Ahhh. Thank you, I'll take few minutes from spinning to enjoy this.",
                npcs = listOf("npc.aluft_customer_spinner"),
            )
            customer(
                id = 10,
                row = "dbrow.gnome_customer_femi",
                name = "Femi",
                hint =
                    "Femi delivers goods to the Stronghold, she can usually be found just " +
                        "outside the Stronghold gates.",
                thanks = "Thanks. Yummy.",
                npcs = listOf("npc.grandtree_femi"),
            )
            customer(
                id = 11,
                row = "dbrow.gnome_customer_vemmeldo",
                name = "Guard Vemmeldo",
                hint =
                    "Guard Vemmeldo is in charge of bank security at the bank in the main part " +
                        "of the Stronghold.",
                thanks = "Thank you. Be vigilant.",
                npcs = listOf("npc.gnome_bank_guard"),
            )
            customer(
                id = 12,
                row = "dbrow.gnome_customer_heckel",
                name = "Heckel Funch",
                hint =
                    "Heckel Funch runs the cocktail ingredient shop on the other side of the " +
                        "Grand Tree,",
                thanks = "Hey! Thanks a lot mate. You're a diamond.",
                npcs = listOf("npc.gnome_heckelfunch"),
            )
            customer(
                id = 13,
                row = "dbrow.gnome_customer_meegle",
                name = "Meegle",
                hint =
                    "Meegle breeds Terrorbirds, in the big Terrorbird pen to the West of the " +
                        "Village.",
                thanks = "Ah, just in time for a break. Thank you.",
                npcs = listOf("npc.aluft_gnome_terrorbird_trainer"),
            )
            customer(
                id = 14,
                row = "dbrow.gnome_customer_narnode",
                name = "King Narnode",
                orderName = "His Royal Highness King Narnode",
                hint = "The King has a throne in the base of the Grand tree.",
                thanks = "Thank you my son.",
                npcs = listOf("npc.grandtree_narnode"),
            )
            customer(
                id = 15,
                row = "dbrow.gnome_customer_perrdur",
                name = "Perrdur",
                hint =
                    "Perrdur is sitting in the gnome restaurant with his domineering wife Dalila.",
                thanks = "Thank you dear, This looks as if it might be edible for a change!",
                npcs = listOf("npc.aluft_gnome_customer_one"),
            )
            customer(
                id = 16,
                row = "dbrow.gnome_customer_froono",
                name = "Froono",
                hint =
                    "Froono likes to look down on the Magic trees in the South of the Stronghold.",
                thanks = "Hee Hee Hee. It worked! Thanks mister.",
                npcs = listOf("npc.aluft_gnome_child"),
            )
            customer(
                id = 17,
                row = "dbrow.gnome_customer_sarble",
                name = "Sarble",
                hint = "Sarble keeps an eye on the toads and the worms near the pond.",
                thanks =
                    "Thank you kindly, you might want to grab some toads and worms while you are " +
                        "here.",
                npcs = listOf("npc.aluft_toad_handler"),
            )
            customer(
                id = 18,
                row = "dbrow.gnome_customer_nacklepen",
                name = "Trainer Nacklepen",
                hint =
                    "Nacklepen is the giant tortoise trainer, he hangs around the tortoise " +
                        "training pen north west of the Grand Tree.",
                thanks = "Huzzah!",
                npcs = listOf("npc.gnome_tortoise_trainer"),
            )
            customer(
                id = 19,
                row = "dbrow.gnome_customer_wurbel",
                name = "Wurbel",
                hint = "Wurbel likes to watch the Gnomeball. He always tries to get a good view.",
                thanks =
                    "Come on guys, I've got a blurberry special riding on this one. Oh my order? " +
                        "Thanks.",
                npcs = listOf("npc.aluft_gnomeball_fan"),
            )
            customer(
                id = 20,
                row = "dbrow.gnome_customer_dalila",
                name = "Dalila",
                hint =
                    "Dalila is sitting in the gnome restaurant with her long- suffering husband.",
                thanks = "Ah my order. At last....",
                npcs = listOf("npc.aluft_gnome_customer_two"),
            )
            customer(
                id = 21,
                row = "dbrow.gnome_customer_ferrnook",
                name = "Ambassador Ferrnook",
                hint =
                    "Ambassador Ferrnook is attempting to get an audience with the King in " +
                        "Varrock.",
                thanks = "Excellent. A taste of home.",
                hard = true,
                npcs = listOf("npc.aluft_gnome_diplomat_varrock"),
            )
            customer(
                id = 22,
                row = "dbrow.gnome_customer_gimblewap",
                name = "Ambassador Gimblewap",
                hint = "Ambassador Gimblewap is conducting negotiations in Ardougne Castle.",
                thanks =
                    "Many thanks. This will help wile away the time whilst I'm waiting for an " +
                        "audience.",
                hard = true,
                npcs = listOf("npc.aluft_gnome_diplomat_ardougne"),
            )
            customer(
                id = 23,
                row = "dbrow.gnome_customer_spanfipple",
                name = "Ambassador Spanfipple",
                hint =
                    "Ambassador Spanfipple is conducting negotiations in the White Knight Castle " +
                        "in Falador.",
                thanks = "Thank you kindly. I haven't got used to this human food and drink yet.",
                hard = true,
                npcs = listOf("npc.aluft_gnome_diplomat_falador"),
            )
            customer(
                id = 24,
                row = "dbrow.gnome_customer_brambickle",
                name = "Brambickle",
                hint =
                    "Brave Brambickle is off exploring the Northern peaks of Trollweiss Mountain.",
                thanks = "Brrrr. This will warm me up, I'm bored of snow and Troll food.",
                hard = true,
                npcs = listOf("npc.aluft_gnome_explorer_mountain"),
            )
            customer(
                id = 25,
                row = "dbrow.gnome_customer_bleemadge",
                name = "Captain Bleemadge",
                hint =
                    "Captain Bleemadge has the misfortune to be stationed on the top of White " +
                        "Wolf Mountain.",
                thanks = "Aahh, the smell of home, there's nothing like it. Thanks.",
                hard = true,
                npcs = listOf("npc.pilot_white_wolf"),
            )
            customer(
                id = 26,
                row = "dbrow.gnome_customer_daerkin",
                name = "Captain Daerkin",
                hint =
                    "Captain Daerkin is a gnome pilot, though currently off duty. You should " +
                        "find him somewhere in Al Kharid, he likes to watch a good fight.",
                thanks = "Excellent. Just what I need whilst watching the duels.",
                hard = true,
                npcs = listOf("npc.aluft_pilot_daerkin"),
            )
            customer(
                id = 27,
                row = "dbrow.gnome_customer_dalbur",
                name = "Captain Dalbur",
                hint = "Captain Dalbur is stationed in Al Kharid.",
                thanks = "Good show old chap, nothing like a reminder of home.",
                hard = true,
                npcs = listOf("npc.pilot_al_kharid"),
            )
            customer(
                id = 28,
                row = "dbrow.gnome_customer_klemfoodle",
                name = "Captain Klemfoodle",
                hint = "Captain Klemfoodle is stationed on the eastern coast of Karamja.",
                thanks = "Very good, very good. Its good to taste real gnomish flavours.",
                hard = true,
                npcs = listOf("npc.pilot_karamja"),
            )
            customer(
                id = 29,
                row = "dbrow.gnome_customer_ninto",
                name = "Captain Ninto",
                hint =
                    "Captain Ninto is an off duty gnome pilot usually stationed on White Wolf " +
                        "Mountain, he should be found somewhere nearby - probably the closest place " +
                        "that sells beer.",
                thanks =
                    "Aaa shomefing ter go wiv my beer. Thish dwarf beerz quite shtrong you " +
                        "know...",
                hard = true,
                npcs = listOf("npc.aluft_pilot_ninto"),
            )
            customer(
                id = 30,
                row = "dbrow.gnome_customer_caranock",
                name = "G.L.O. Caranock",
                orderName = "G.L.O Caranock",
                hint = "G.L.O Caranock? I'm not sure where he is I'm afraid.",
                thanks = "Just hand over the order human.",
                hard = true,
                npcs = listOf("npc.mm_caranock"),
            )
            customer(
                id = 31,
                row = "dbrow.gnome_customer_garkor",
                name = "Garkor",
                hint =
                    "Garkor. How interesting. I thought he was missing after a gnome glider " +
                        "incident. I'm sure I heard some monkeys in the background when he called.",
                thanks = "You found me. Excellent. I wasn't sure the order would get here.",
                hard = true,
                npcs = listOf("npc.mm_garkor", "npc.mm2_garkor_breach_multi"),
            )
            customer(
                id = 32,
                row = "dbrow.gnome_customer_garkor_guardian",
                name = "Garkor",
                hint =
                    "Garkor's the Grand Tree Guardian now. He'll be in the official guardian's " +
                        "residence, near the Grand Tree.",
                thanks = "Always good to see you again, @name.",
                tipLine =
                    "I guess you didn't travel far, but since it's you... Here's a little " +
                        "something extra as a tip.",
                hard = true,
                npcs = listOf("npc.mm2_garkor_postquest"),
            )
            customer(
                id = 33,
                row = "dbrow.gnome_customer_gnormadium",
                name = "Gnormadium Avlafrim",
                hint = "Gnormadium is all the way south in the Feldips.",
                thanks =
                    "Oh my! I've had nothing to eat or drink but chompy birds and smelly water " +
                        "for days. Thank you.",
                hard = true,
                npcs = listOf("npc.gnormadium_avlafrim"),
            )
            customer(
                id = 34,
                row = "dbrow.gnome_customer_hazelmere",
                name = "Hazelmere",
                hint = "I believe Hazelmere has a hut on an Island East of Yanille.",
                thanks = "*Hazelmere nods his thanks*",
                hard = true,
                npcs = listOf("npc.grandtree_hazelmere_multi"),
            )
            customer(
                id = 35,
                row = "dbrow.gnome_customer_bolren",
                name = "King Bolren",
                hint = "King Bolren rules the Gnome Tree Village, inside the maze.",
                thanks =
                    "Thank you. I don't have any gnome cooks here. I should really do something " +
                        "about that.",
                hard = true,
                npcs = listOf("npc.king_bolren"),
            )
            customer(
                id = 36,
                row = "dbrow.gnome_customer_schepbur",
                name = "Lieutenant Schepbur",
                hint =
                    "Lieutenant Schepbur commands the Battle Tortoises on the Khazard " +
                        "Battlefield.",
                thanks = "Soon Gnome Cuisine will take over the world! Thanks.",
                hard = true,
                npcs = listOf("npc.gnome_tortoise_commander"),
            )
            customer(
                id = 37,
                row = "dbrow.gnome_customer_penwie",
                name = "Penwie",
                hint = "Penwie the explorer is investigating the Island of Karamja.",
                thanks = "At last a taste of home!",
                hard = true,
                npcs = listOf("npc.aluft_gnome_explorer_jungle"),
            )
            customer(
                id = 38,
                row = "dbrow.gnome_customer_imblewyn",
                name = "Professor Imblewyn",
                hint = "Professor Imblewyn is studying human magic in the Mages Guild in Yanille.",
                thanks =
                    "Hmmm, I wonder... Oh. My order. Thank you - mind you don't get any food or " +
                        "drink on the books.",
                hard = true,
                npcs = listOf("npc.aluft_gnome_mage_2"),
            )
            customer(
                id = 39,
                row = "dbrow.gnome_customer_manglethorp",
                name = "Professor Manglethorp",
                hint = "Professor Manglethorp is visiting some engineers in Keldagrim.",
                thanks = "Just what I need. Dwarven cuisine is a bit ... solid for my tastes.",
                hard = true,
                npcs = listOf("npc.aluft_gnome_inventor"),
            )
            customer(
                id = 40,
                row = "dbrow.gnome_customer_onglewip",
                name = "Professor Onglewip",
                hint = "Professor Onglewip is visiting the Wizards in the Wizards Tower.",
                thanks = "Ah, now that's a familiar smell. Thank you.",
                hard = true,
                npcs = listOf("npc.aluft_gnome_mage"),
            )
            customer(
                id = 41,
                row = "dbrow.gnome_customer_wingstone",
                name = "Wingstone",
                hint =
                    "Wingstone the explorer is surveying the Southern half of the Kharidian " +
                        "Desert.",
                thanks = "This will hit the spot. Oh yes. Thanks.",
                hard = true,
                npcs = listOf("npc.aluft_gnome_explorer_safari"),
            )
        }

    private fun DBTableBuilder.customer(
        id: Int,
        row: String,
        name: String,
        hint: String,
        thanks: String,
        npcs: List<String>,
        orderName: String = name,
        tipLine: String =
            "You must have had to travel a long way to get this to me. Here's a little something " +
                "extra as a tip.",
        hard: Boolean = false,
    ) {
        row(row) {
            column(ID, id)
            columnRSCM(NPC, *npcs.toTypedArray())
            column(NAME, name)
            column(ORDER_NAME, orderName)
            column(HARD, hard)
            column(HINT, hint)
            column(THANKS, thanks)
            column(TIP_LINE, tipLine)
        }
    }
}
