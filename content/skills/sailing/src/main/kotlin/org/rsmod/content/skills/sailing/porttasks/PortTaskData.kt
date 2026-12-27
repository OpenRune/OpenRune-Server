package org.rsmod.content.skills.sailing.porttasks

/**
 * `port-reward-bags.json`: each notice board's pool of tasks (the cache's
 * `port_task_<board>_<type>_<n>` rows), the port coin bags and each destination's reward bags
 * (tiny to huge), and the reward bags' loot (OSRS Wiki, Port reward bag). Generated; do not edit.
 */
public object PortTaskData {
    /** Tasks a finished delivery gives no bag for (quest deliveries). */
    public val noReward: Set<Int> = setOf(599, 600)

    /** A quest's own delivery: only its box, no task message. */
    public val questDelivery: Set<Int> = setOf(599)

    /** Each notice board's pool, by the board's port. */
    public val boards: Map<String, List<String>> =
        mapOf(
            "aldarin" to
                listOf(
                    "dbrow.port_task_aldarin_courier_0",
                    "dbrow.port_task_aldarin_courier_1",
                    "dbrow.port_task_aldarin_courier_2",
                    "dbrow.port_task_aldarin_courier_3",
                    "dbrow.port_task_aldarin_courier_4",
                    "dbrow.port_task_aldarin_courier_5",
                    "dbrow.port_task_aldarin_courier_6",
                    "dbrow.port_task_aldarin_courier_7",
                    "dbrow.port_task_aldarin_courier_8",
                    "dbrow.port_task_aldarin_courier_9",
                    "dbrow.port_task_aldarin_courier_10",
                    "dbrow.port_task_aldarin_courier_11",
                    "dbrow.port_task_aldarin_courier_12",
                    "dbrow.port_task_aldarin_courier_13",
                    "dbrow.port_task_aldarin_courier_14",
                    "dbrow.port_task_aldarin_courier_15",
                    "dbrow.port_task_aldarin_courier_16",
                    "dbrow.port_task_aldarin_courier_17",
                    "dbrow.port_task_aldarin_courier_18",
                    "dbrow.port_task_aldarin_bounty_0",
                    "dbrow.port_task_aldarin_bounty_1",
                    "dbrow.port_task_aldarin_bounty_2",
                    "dbrow.port_task_aldarin_bounty_3",
                    "dbrow.port_task_aldarin_bounty_4",
                    "dbrow.port_task_aldarin_bounty_5",
                    "dbrow.port_task_aldarin_bounty_6",
                ),
            "ardougne" to
                listOf(
                    "dbrow.port_task_ardougne_courier_0",
                    "dbrow.port_task_ardougne_courier_1",
                    "dbrow.port_task_ardougne_courier_2",
                    "dbrow.port_task_ardougne_courier_3",
                    "dbrow.port_task_ardougne_courier_4",
                    "dbrow.port_task_ardougne_courier_5",
                    "dbrow.port_task_ardougne_courier_6",
                    "dbrow.port_task_ardougne_courier_7",
                    "dbrow.port_task_ardougne_courier_8",
                    "dbrow.port_task_ardougne_courier_9",
                    "dbrow.port_task_ardougne_courier_10",
                    "dbrow.port_task_ardougne_courier_11",
                    "dbrow.port_task_ardougne_courier_12",
                    "dbrow.port_task_ardougne_courier_13",
                    "dbrow.port_task_ardougne_courier_14",
                    "dbrow.port_task_ardougne_courier_15",
                    "dbrow.port_task_ardougne_courier_16",
                    "dbrow.port_task_ardougne_courier_17",
                    "dbrow.port_task_ardougne_courier_18",
                    "dbrow.port_task_ardougne_bounty_0",
                    "dbrow.port_task_ardougne_bounty_1",
                    "dbrow.port_task_ardougne_bounty_2",
                    "dbrow.port_task_ardougne_bounty_3",
                    "dbrow.port_task_ardougne_bounty_4",
                    "dbrow.port_task_ardougne_bounty_5",
                    "dbrow.port_task_ardougne_bounty_6",
                ),
            "brimhaven" to
                listOf(
                    "dbrow.port_task_brimhaven_courier_0",
                    "dbrow.port_task_brimhaven_courier_1",
                    "dbrow.port_task_brimhaven_courier_2",
                    "dbrow.port_task_brimhaven_courier_3",
                    "dbrow.port_task_brimhaven_courier_4",
                    "dbrow.port_task_brimhaven_courier_5",
                    "dbrow.port_task_brimhaven_courier_6",
                    "dbrow.port_task_brimhaven_courier_7",
                    "dbrow.port_task_brimhaven_courier_8",
                    "dbrow.port_task_brimhaven_courier_9",
                    "dbrow.port_task_brimhaven_courier_10",
                    "dbrow.port_task_brimhaven_courier_11",
                    "dbrow.port_task_brimhaven_courier_12",
                    "dbrow.port_task_brimhaven_courier_13",
                    "dbrow.port_task_brimhaven_courier_14",
                    "dbrow.port_task_brimhaven_courier_15",
                    "dbrow.port_task_brimhaven_courier_16",
                    "dbrow.port_task_brimhaven_courier_17",
                    "dbrow.port_task_brimhaven_courier_18",
                    "dbrow.port_task_brimhaven_bounty_0",
                    "dbrow.port_task_brimhaven_bounty_1",
                    "dbrow.port_task_brimhaven_bounty_2",
                    "dbrow.port_task_brimhaven_bounty_3",
                    "dbrow.port_task_brimhaven_bounty_4",
                    "dbrow.port_task_brimhaven_bounty_5",
                    "dbrow.port_task_brimhaven_bounty_6",
                ),
            "catherby" to
                listOf(
                    "dbrow.port_task_catherby_courier_0",
                    "dbrow.port_task_catherby_courier_1",
                    "dbrow.port_task_catherby_courier_2",
                    "dbrow.port_task_catherby_courier_3",
                    "dbrow.port_task_catherby_courier_4",
                    "dbrow.port_task_catherby_courier_5",
                    "dbrow.port_task_catherby_courier_6",
                    "dbrow.port_task_catherby_courier_7",
                    "dbrow.port_task_catherby_courier_8",
                    "dbrow.port_task_catherby_courier_9",
                    "dbrow.port_task_catherby_courier_10",
                    "dbrow.port_task_catherby_courier_11",
                    "dbrow.port_task_catherby_courier_12",
                    "dbrow.port_task_catherby_courier_13",
                    "dbrow.port_task_catherby_courier_14",
                    "dbrow.port_task_catherby_courier_15",
                    "dbrow.port_task_catherby_courier_16",
                    "dbrow.port_task_catherby_courier_17",
                    "dbrow.port_task_catherby_courier_18",
                    "dbrow.port_task_catherby_bounty_0",
                    "dbrow.port_task_catherby_bounty_1",
                    "dbrow.port_task_catherby_bounty_2",
                    "dbrow.port_task_catherby_bounty_3",
                    "dbrow.port_task_catherby_bounty_4",
                    "dbrow.port_task_catherby_bounty_5",
                    "dbrow.port_task_catherby_bounty_6",
                ),
            "civitas_illa_fortis" to
                listOf(
                    "dbrow.port_task_civitas_illa_fortis_courier_0",
                    "dbrow.port_task_civitas_illa_fortis_courier_1",
                    "dbrow.port_task_civitas_illa_fortis_courier_2",
                    "dbrow.port_task_civitas_illa_fortis_courier_3",
                    "dbrow.port_task_civitas_illa_fortis_courier_4",
                    "dbrow.port_task_civitas_illa_fortis_courier_5",
                    "dbrow.port_task_civitas_illa_fortis_courier_6",
                    "dbrow.port_task_civitas_illa_fortis_courier_7",
                    "dbrow.port_task_civitas_illa_fortis_courier_8",
                    "dbrow.port_task_civitas_illa_fortis_courier_9",
                    "dbrow.port_task_civitas_illa_fortis_courier_10",
                    "dbrow.port_task_civitas_illa_fortis_courier_11",
                    "dbrow.port_task_civitas_illa_fortis_courier_12",
                    "dbrow.port_task_civitas_illa_fortis_courier_13",
                    "dbrow.port_task_civitas_illa_fortis_courier_14",
                    "dbrow.port_task_civitas_illa_fortis_courier_15",
                    "dbrow.port_task_civitas_illa_fortis_courier_16",
                    "dbrow.port_task_civitas_illa_fortis_courier_17",
                    "dbrow.port_task_civitas_illa_fortis_courier_18",
                    "dbrow.port_task_civitas_illa_fortis_bounty_0",
                    "dbrow.port_task_civitas_illa_fortis_bounty_1",
                    "dbrow.port_task_civitas_illa_fortis_bounty_2",
                    "dbrow.port_task_civitas_illa_fortis_bounty_3",
                    "dbrow.port_task_civitas_illa_fortis_bounty_4",
                    "dbrow.port_task_civitas_illa_fortis_bounty_5",
                    "dbrow.port_task_civitas_illa_fortis_bounty_6",
                ),
            "corsair_cove" to
                listOf(
                    "dbrow.port_task_corsair_cove_courier_0",
                    "dbrow.port_task_corsair_cove_courier_1",
                    "dbrow.port_task_corsair_cove_courier_2",
                    "dbrow.port_task_corsair_cove_courier_3",
                    "dbrow.port_task_corsair_cove_courier_4",
                    "dbrow.port_task_corsair_cove_courier_5",
                    "dbrow.port_task_corsair_cove_courier_6",
                    "dbrow.port_task_corsair_cove_courier_7",
                    "dbrow.port_task_corsair_cove_courier_8",
                    "dbrow.port_task_corsair_cove_courier_9",
                    "dbrow.port_task_corsair_cove_courier_10",
                    "dbrow.port_task_corsair_cove_courier_11",
                    "dbrow.port_task_corsair_cove_courier_12",
                    "dbrow.port_task_corsair_cove_courier_13",
                    "dbrow.port_task_corsair_cove_courier_14",
                    "dbrow.port_task_corsair_cove_courier_15",
                    "dbrow.port_task_corsair_cove_courier_16",
                    "dbrow.port_task_corsair_cove_courier_17",
                    "dbrow.port_task_corsair_cove_courier_18",
                    "dbrow.port_task_corsair_cove_bounty_0",
                    "dbrow.port_task_corsair_cove_bounty_1",
                    "dbrow.port_task_corsair_cove_bounty_2",
                    "dbrow.port_task_corsair_cove_bounty_3",
                    "dbrow.port_task_corsair_cove_bounty_4",
                    "dbrow.port_task_corsair_cove_bounty_5",
                    "dbrow.port_task_corsair_cove_bounty_6",
                ),
            "deepfin_point" to
                listOf(
                    "dbrow.port_task_deepfin_point_courier_0",
                    "dbrow.port_task_deepfin_point_courier_1",
                    "dbrow.port_task_deepfin_point_courier_2",
                    "dbrow.port_task_deepfin_point_courier_3",
                    "dbrow.port_task_deepfin_point_courier_4",
                    "dbrow.port_task_deepfin_point_courier_5",
                    "dbrow.port_task_deepfin_point_courier_6",
                    "dbrow.port_task_deepfin_point_courier_7",
                    "dbrow.port_task_deepfin_point_courier_8",
                    "dbrow.port_task_deepfin_point_courier_9",
                    "dbrow.port_task_deepfin_point_courier_10",
                    "dbrow.port_task_deepfin_point_courier_11",
                    "dbrow.port_task_deepfin_point_courier_12",
                    "dbrow.port_task_deepfin_point_courier_13",
                    "dbrow.port_task_deepfin_point_courier_14",
                    "dbrow.port_task_deepfin_point_courier_15",
                    "dbrow.port_task_deepfin_point_courier_16",
                    "dbrow.port_task_deepfin_point_courier_17",
                    "dbrow.port_task_deepfin_point_courier_18",
                    "dbrow.port_task_deepfin_point_bounty_0",
                    "dbrow.port_task_deepfin_point_bounty_1",
                    "dbrow.port_task_deepfin_point_bounty_2",
                    "dbrow.port_task_deepfin_point_bounty_3",
                    "dbrow.port_task_deepfin_point_bounty_4",
                    "dbrow.port_task_deepfin_point_bounty_5",
                    "dbrow.port_task_deepfin_point_bounty_6",
                    "dbrow.port_task_deepfin_point_bounty_7",
                ),
            "etceteria" to
                listOf(
                    "dbrow.port_task_etceteria_courier_0",
                    "dbrow.port_task_etceteria_courier_1",
                    "dbrow.port_task_etceteria_courier_2",
                    "dbrow.port_task_etceteria_courier_3",
                    "dbrow.port_task_etceteria_courier_4",
                    "dbrow.port_task_etceteria_courier_5",
                    "dbrow.port_task_etceteria_courier_6",
                    "dbrow.port_task_etceteria_courier_7",
                    "dbrow.port_task_etceteria_courier_8",
                    "dbrow.port_task_etceteria_courier_9",
                    "dbrow.port_task_etceteria_courier_10",
                    "dbrow.port_task_etceteria_courier_11",
                    "dbrow.port_task_etceteria_courier_12",
                    "dbrow.port_task_etceteria_courier_13",
                    "dbrow.port_task_etceteria_courier_14",
                    "dbrow.port_task_etceteria_courier_15",
                    "dbrow.port_task_etceteria_courier_16",
                    "dbrow.port_task_etceteria_courier_17",
                    "dbrow.port_task_etceteria_courier_18",
                    "dbrow.port_task_etceteria_bounty_0",
                    "dbrow.port_task_etceteria_bounty_1",
                    "dbrow.port_task_etceteria_bounty_2",
                    "dbrow.port_task_etceteria_bounty_3",
                    "dbrow.port_task_etceteria_bounty_4",
                    "dbrow.port_task_etceteria_bounty_5",
                    "dbrow.port_task_etceteria_bounty_6",
                ),
            "lands_end" to
                listOf(
                    "dbrow.port_task_lands_end_courier_0",
                    "dbrow.port_task_lands_end_courier_1",
                    "dbrow.port_task_lands_end_courier_2",
                    "dbrow.port_task_lands_end_courier_3",
                    "dbrow.port_task_lands_end_courier_4",
                    "dbrow.port_task_lands_end_courier_5",
                    "dbrow.port_task_lands_end_courier_6",
                    "dbrow.port_task_lands_end_courier_7",
                    "dbrow.port_task_lands_end_courier_8",
                    "dbrow.port_task_lands_end_courier_9",
                    "dbrow.port_task_lands_end_courier_10",
                    "dbrow.port_task_lands_end_courier_11",
                    "dbrow.port_task_lands_end_courier_12",
                    "dbrow.port_task_lands_end_courier_13",
                    "dbrow.port_task_lands_end_courier_14",
                    "dbrow.port_task_lands_end_courier_15",
                    "dbrow.port_task_lands_end_courier_16",
                    "dbrow.port_task_lands_end_courier_17",
                    "dbrow.port_task_lands_end_courier_18",
                    "dbrow.port_task_lands_end_bounty_0",
                    "dbrow.port_task_lands_end_bounty_1",
                    "dbrow.port_task_lands_end_bounty_2",
                    "dbrow.port_task_lands_end_bounty_3",
                    "dbrow.port_task_lands_end_bounty_4",
                    "dbrow.port_task_lands_end_bounty_5",
                    "dbrow.port_task_lands_end_bounty_6",
                ),
            "lunar_isle" to
                listOf(
                    "dbrow.port_task_lunar_isle_courier_0",
                    "dbrow.port_task_lunar_isle_courier_1",
                    "dbrow.port_task_lunar_isle_courier_2",
                    "dbrow.port_task_lunar_isle_courier_3",
                    "dbrow.port_task_lunar_isle_courier_4",
                    "dbrow.port_task_lunar_isle_courier_5",
                    "dbrow.port_task_lunar_isle_courier_6",
                    "dbrow.port_task_lunar_isle_courier_7",
                    "dbrow.port_task_lunar_isle_courier_8",
                    "dbrow.port_task_lunar_isle_courier_9",
                    "dbrow.port_task_lunar_isle_courier_10",
                    "dbrow.port_task_lunar_isle_courier_11",
                    "dbrow.port_task_lunar_isle_courier_12",
                    "dbrow.port_task_lunar_isle_courier_13",
                    "dbrow.port_task_lunar_isle_courier_14",
                    "dbrow.port_task_lunar_isle_courier_15",
                    "dbrow.port_task_lunar_isle_courier_16",
                    "dbrow.port_task_lunar_isle_courier_17",
                    "dbrow.port_task_lunar_isle_courier_18",
                    "dbrow.port_task_lunar_isle_bounty_0",
                    "dbrow.port_task_lunar_isle_bounty_1",
                    "dbrow.port_task_lunar_isle_bounty_2",
                    "dbrow.port_task_lunar_isle_bounty_3",
                    "dbrow.port_task_lunar_isle_bounty_4",
                    "dbrow.port_task_lunar_isle_bounty_5",
                    "dbrow.port_task_lunar_isle_bounty_6",
                ),
            "musa_point" to
                listOf(
                    "dbrow.port_task_musa_point_courier_0",
                    "dbrow.port_task_musa_point_courier_1",
                    "dbrow.port_task_musa_point_courier_2",
                    "dbrow.port_task_musa_point_courier_3",
                    "dbrow.port_task_musa_point_courier_4",
                    "dbrow.port_task_musa_point_courier_5",
                    "dbrow.port_task_musa_point_courier_6",
                    "dbrow.port_task_musa_point_courier_7",
                    "dbrow.port_task_musa_point_courier_8",
                    "dbrow.port_task_musa_point_courier_9",
                    "dbrow.port_task_musa_point_courier_10",
                    "dbrow.port_task_musa_point_courier_11",
                    "dbrow.port_task_musa_point_courier_12",
                    "dbrow.port_task_musa_point_courier_13",
                    "dbrow.port_task_musa_point_courier_14",
                    "dbrow.port_task_musa_point_courier_15",
                    "dbrow.port_task_musa_point_courier_16",
                    "dbrow.port_task_musa_point_courier_17",
                    "dbrow.port_task_musa_point_courier_18",
                    "dbrow.port_task_musa_point_bounty_0",
                    "dbrow.port_task_musa_point_bounty_1",
                    "dbrow.port_task_musa_point_bounty_2",
                    "dbrow.port_task_musa_point_bounty_3",
                    "dbrow.port_task_musa_point_bounty_4",
                    "dbrow.port_task_musa_point_bounty_5",
                    "dbrow.port_task_musa_point_bounty_6",
                ),
            "port_khazard" to
                listOf(
                    "dbrow.port_task_port_khazard_courier_0",
                    "dbrow.port_task_port_khazard_courier_1",
                    "dbrow.port_task_port_khazard_courier_2",
                    "dbrow.port_task_port_khazard_courier_3",
                    "dbrow.port_task_port_khazard_courier_4",
                    "dbrow.port_task_port_khazard_courier_5",
                    "dbrow.port_task_port_khazard_courier_6",
                    "dbrow.port_task_port_khazard_courier_7",
                    "dbrow.port_task_port_khazard_courier_8",
                    "dbrow.port_task_port_khazard_courier_9",
                    "dbrow.port_task_port_khazard_courier_10",
                    "dbrow.port_task_port_khazard_courier_11",
                    "dbrow.port_task_port_khazard_courier_12",
                    "dbrow.port_task_port_khazard_courier_13",
                    "dbrow.port_task_port_khazard_courier_14",
                    "dbrow.port_task_port_khazard_courier_15",
                    "dbrow.port_task_port_khazard_courier_16",
                    "dbrow.port_task_port_khazard_courier_17",
                    "dbrow.port_task_port_khazard_courier_18",
                    "dbrow.port_task_port_khazard_bounty_0",
                    "dbrow.port_task_port_khazard_bounty_1",
                    "dbrow.port_task_port_khazard_bounty_2",
                    "dbrow.port_task_port_khazard_bounty_3",
                    "dbrow.port_task_port_khazard_bounty_4",
                    "dbrow.port_task_port_khazard_bounty_5",
                    "dbrow.port_task_port_khazard_bounty_6",
                ),
            "port_piscarilius" to
                listOf(
                    "dbrow.port_task_port_piscarilius_courier_0",
                    "dbrow.port_task_port_piscarilius_courier_1",
                    "dbrow.port_task_port_piscarilius_courier_2",
                    "dbrow.port_task_port_piscarilius_courier_3",
                    "dbrow.port_task_port_piscarilius_courier_4",
                    "dbrow.port_task_port_piscarilius_courier_5",
                    "dbrow.port_task_port_piscarilius_courier_6",
                    "dbrow.port_task_port_piscarilius_courier_7",
                    "dbrow.port_task_port_piscarilius_courier_8",
                    "dbrow.port_task_port_piscarilius_courier_9",
                    "dbrow.port_task_port_piscarilius_courier_10",
                    "dbrow.port_task_port_piscarilius_courier_11",
                    "dbrow.port_task_port_piscarilius_courier_12",
                    "dbrow.port_task_port_piscarilius_courier_13",
                    "dbrow.port_task_port_piscarilius_courier_14",
                    "dbrow.port_task_port_piscarilius_courier_15",
                    "dbrow.port_task_port_piscarilius_courier_16",
                    "dbrow.port_task_port_piscarilius_courier_17",
                    "dbrow.port_task_port_piscarilius_courier_18",
                    "dbrow.port_task_port_piscarilius_bounty_0",
                    "dbrow.port_task_port_piscarilius_bounty_1",
                    "dbrow.port_task_port_piscarilius_bounty_2",
                    "dbrow.port_task_port_piscarilius_bounty_3",
                    "dbrow.port_task_port_piscarilius_bounty_4",
                    "dbrow.port_task_port_piscarilius_bounty_5",
                    "dbrow.port_task_port_piscarilius_bounty_6",
                ),
            "port_roberts" to
                listOf(
                    "dbrow.port_task_port_roberts_courier_0",
                    "dbrow.port_task_port_roberts_courier_1",
                    "dbrow.port_task_port_roberts_courier_2",
                    "dbrow.port_task_port_roberts_courier_3",
                    "dbrow.port_task_port_roberts_courier_4",
                    "dbrow.port_task_port_roberts_courier_5",
                    "dbrow.port_task_port_roberts_courier_6",
                    "dbrow.port_task_port_roberts_courier_7",
                    "dbrow.port_task_port_roberts_courier_8",
                    "dbrow.port_task_port_roberts_courier_9",
                    "dbrow.port_task_port_roberts_courier_10",
                    "dbrow.port_task_port_roberts_courier_11",
                    "dbrow.port_task_port_roberts_courier_12",
                    "dbrow.port_task_port_roberts_courier_13",
                    "dbrow.port_task_port_roberts_courier_14",
                    "dbrow.port_task_port_roberts_courier_15",
                    "dbrow.port_task_port_roberts_courier_16",
                    "dbrow.port_task_port_roberts_courier_17",
                    "dbrow.port_task_port_roberts_courier_18",
                    "dbrow.port_task_port_roberts_bounty_0",
                    "dbrow.port_task_port_roberts_bounty_1",
                    "dbrow.port_task_port_roberts_bounty_2",
                    "dbrow.port_task_port_roberts_bounty_3",
                    "dbrow.port_task_port_roberts_bounty_4",
                    "dbrow.port_task_port_roberts_bounty_5",
                    "dbrow.port_task_port_roberts_bounty_6",
                ),
            "port_sarim" to
                listOf(
                    "dbrow.port_task_port_sarim_courier_0",
                    "dbrow.port_task_port_sarim_courier_1",
                    "dbrow.port_task_port_sarim_courier_2",
                    "dbrow.port_task_port_sarim_courier_3",
                    "dbrow.port_task_port_sarim_courier_4",
                    "dbrow.port_task_port_sarim_courier_5",
                    "dbrow.port_task_port_sarim_courier_6",
                    "dbrow.port_task_port_sarim_courier_7",
                    "dbrow.port_task_port_sarim_courier_8",
                    "dbrow.port_task_port_sarim_courier_9",
                    "dbrow.port_task_port_sarim_courier_10",
                    "dbrow.port_task_port_sarim_courier_11",
                    "dbrow.port_task_port_sarim_courier_12",
                    "dbrow.port_task_port_sarim_courier_13",
                    "dbrow.port_task_port_sarim_courier_14",
                    "dbrow.port_task_port_sarim_courier_15",
                    "dbrow.port_task_port_sarim_courier_16",
                    "dbrow.port_task_port_sarim_courier_17",
                    "dbrow.port_task_port_sarim_courier_18",
                    "dbrow.port_task_port_sarim_bounty_0",
                    "dbrow.port_task_port_sarim_bounty_1",
                    "dbrow.port_task_port_sarim_bounty_2",
                    "dbrow.port_task_port_sarim_bounty_3",
                    "dbrow.port_task_port_sarim_bounty_4",
                    "dbrow.port_task_port_sarim_bounty_5",
                    "dbrow.port_task_port_sarim_bounty_6",
                ),
            "port_tyras" to
                listOf(
                    "dbrow.port_task_port_tyras_courier_0",
                    "dbrow.port_task_port_tyras_courier_1",
                    "dbrow.port_task_port_tyras_courier_2",
                    "dbrow.port_task_port_tyras_courier_3",
                    "dbrow.port_task_port_tyras_courier_4",
                    "dbrow.port_task_port_tyras_courier_5",
                    "dbrow.port_task_port_tyras_courier_6",
                    "dbrow.port_task_port_tyras_courier_7",
                    "dbrow.port_task_port_tyras_courier_8",
                    "dbrow.port_task_port_tyras_courier_9",
                    "dbrow.port_task_port_tyras_courier_10",
                    "dbrow.port_task_port_tyras_courier_11",
                    "dbrow.port_task_port_tyras_courier_12",
                    "dbrow.port_task_port_tyras_courier_13",
                    "dbrow.port_task_port_tyras_courier_14",
                    "dbrow.port_task_port_tyras_courier_15",
                    "dbrow.port_task_port_tyras_courier_16",
                    "dbrow.port_task_port_tyras_courier_17",
                    "dbrow.port_task_port_tyras_courier_18",
                    "dbrow.port_task_port_tyras_bounty_0",
                    "dbrow.port_task_port_tyras_bounty_1",
                    "dbrow.port_task_port_tyras_bounty_2",
                    "dbrow.port_task_port_tyras_bounty_3",
                    "dbrow.port_task_port_tyras_bounty_4",
                    "dbrow.port_task_port_tyras_bounty_5",
                    "dbrow.port_task_port_tyras_bounty_6",
                    "dbrow.port_task_port_tyras_bounty_7",
                ),
            "prifddinas" to
                listOf(
                    "dbrow.port_task_prifddinas_courier_0",
                    "dbrow.port_task_prifddinas_courier_1",
                    "dbrow.port_task_prifddinas_courier_2",
                    "dbrow.port_task_prifddinas_courier_3",
                    "dbrow.port_task_prifddinas_courier_4",
                    "dbrow.port_task_prifddinas_courier_5",
                    "dbrow.port_task_prifddinas_courier_6",
                    "dbrow.port_task_prifddinas_courier_7",
                    "dbrow.port_task_prifddinas_courier_8",
                    "dbrow.port_task_prifddinas_courier_9",
                    "dbrow.port_task_prifddinas_courier_10",
                    "dbrow.port_task_prifddinas_courier_11",
                    "dbrow.port_task_prifddinas_courier_12",
                    "dbrow.port_task_prifddinas_courier_13",
                    "dbrow.port_task_prifddinas_courier_14",
                    "dbrow.port_task_prifddinas_courier_15",
                    "dbrow.port_task_prifddinas_courier_16",
                    "dbrow.port_task_prifddinas_courier_17",
                    "dbrow.port_task_prifddinas_courier_18",
                    "dbrow.port_task_prifddinas_bounty_0",
                    "dbrow.port_task_prifddinas_bounty_1",
                    "dbrow.port_task_prifddinas_bounty_2",
                    "dbrow.port_task_prifddinas_bounty_3",
                    "dbrow.port_task_prifddinas_bounty_4",
                    "dbrow.port_task_prifddinas_bounty_5",
                    "dbrow.port_task_prifddinas_bounty_6",
                ),
            "red_rock" to
                listOf(
                    "dbrow.port_task_red_rock_courier_0",
                    "dbrow.port_task_red_rock_courier_1",
                    "dbrow.port_task_red_rock_courier_2",
                    "dbrow.port_task_red_rock_courier_3",
                    "dbrow.port_task_red_rock_courier_4",
                    "dbrow.port_task_red_rock_courier_5",
                    "dbrow.port_task_red_rock_courier_6",
                    "dbrow.port_task_red_rock_courier_7",
                    "dbrow.port_task_red_rock_courier_8",
                    "dbrow.port_task_red_rock_courier_9",
                    "dbrow.port_task_red_rock_courier_10",
                    "dbrow.port_task_red_rock_courier_11",
                    "dbrow.port_task_red_rock_courier_12",
                    "dbrow.port_task_red_rock_courier_13",
                    "dbrow.port_task_red_rock_courier_14",
                    "dbrow.port_task_red_rock_courier_15",
                    "dbrow.port_task_red_rock_courier_16",
                    "dbrow.port_task_red_rock_courier_17",
                    "dbrow.port_task_red_rock_courier_18",
                    "dbrow.port_task_red_rock_bounty_0",
                    "dbrow.port_task_red_rock_bounty_1",
                    "dbrow.port_task_red_rock_bounty_2",
                    "dbrow.port_task_red_rock_bounty_3",
                    "dbrow.port_task_red_rock_bounty_4",
                    "dbrow.port_task_red_rock_bounty_5",
                    "dbrow.port_task_red_rock_bounty_6",
                ),
            "rellekka" to
                listOf(
                    "dbrow.port_task_rellekka_courier_0",
                    "dbrow.port_task_rellekka_courier_1",
                    "dbrow.port_task_rellekka_courier_2",
                    "dbrow.port_task_rellekka_courier_3",
                    "dbrow.port_task_rellekka_courier_4",
                    "dbrow.port_task_rellekka_courier_5",
                    "dbrow.port_task_rellekka_courier_6",
                    "dbrow.port_task_rellekka_courier_7",
                    "dbrow.port_task_rellekka_courier_8",
                    "dbrow.port_task_rellekka_courier_9",
                    "dbrow.port_task_rellekka_courier_10",
                    "dbrow.port_task_rellekka_courier_11",
                    "dbrow.port_task_rellekka_courier_12",
                    "dbrow.port_task_rellekka_courier_13",
                    "dbrow.port_task_rellekka_courier_14",
                    "dbrow.port_task_rellekka_courier_15",
                    "dbrow.port_task_rellekka_courier_16",
                    "dbrow.port_task_rellekka_courier_17",
                    "dbrow.port_task_rellekka_courier_18",
                    "dbrow.port_task_rellekka_courier_19",
                    "dbrow.port_task_rellekka_courier_20",
                    "dbrow.port_task_rellekka_bounty_0",
                    "dbrow.port_task_rellekka_bounty_1",
                    "dbrow.port_task_rellekka_bounty_2",
                    "dbrow.port_task_rellekka_bounty_3",
                    "dbrow.port_task_rellekka_bounty_4",
                    "dbrow.port_task_rellekka_bounty_5",
                    "dbrow.port_task_rellekka_bounty_6",
                ),
            "ruins_of_unkah" to
                listOf(
                    "dbrow.port_task_ruins_of_unkah_courier_0",
                    "dbrow.port_task_ruins_of_unkah_courier_1",
                    "dbrow.port_task_ruins_of_unkah_courier_2",
                    "dbrow.port_task_ruins_of_unkah_courier_3",
                    "dbrow.port_task_ruins_of_unkah_courier_4",
                    "dbrow.port_task_ruins_of_unkah_courier_5",
                    "dbrow.port_task_ruins_of_unkah_courier_6",
                    "dbrow.port_task_ruins_of_unkah_courier_7",
                    "dbrow.port_task_ruins_of_unkah_courier_8",
                    "dbrow.port_task_ruins_of_unkah_courier_9",
                    "dbrow.port_task_ruins_of_unkah_courier_10",
                    "dbrow.port_task_ruins_of_unkah_courier_11",
                    "dbrow.port_task_ruins_of_unkah_courier_12",
                    "dbrow.port_task_ruins_of_unkah_courier_13",
                    "dbrow.port_task_ruins_of_unkah_courier_14",
                    "dbrow.port_task_ruins_of_unkah_courier_15",
                    "dbrow.port_task_ruins_of_unkah_courier_16",
                    "dbrow.port_task_ruins_of_unkah_courier_17",
                    "dbrow.port_task_ruins_of_unkah_courier_18",
                    "dbrow.port_task_ruins_of_unkah_bounty_0",
                    "dbrow.port_task_ruins_of_unkah_bounty_1",
                    "dbrow.port_task_ruins_of_unkah_bounty_2",
                    "dbrow.port_task_ruins_of_unkah_bounty_3",
                    "dbrow.port_task_ruins_of_unkah_bounty_4",
                    "dbrow.port_task_ruins_of_unkah_bounty_5",
                    "dbrow.port_task_ruins_of_unkah_bounty_6",
                ),
            "the_pandemonium" to
                listOf(
                    "dbrow.port_task_the_pandemonium_courier_0",
                    "dbrow.port_task_the_pandemonium_courier_1",
                    "dbrow.port_task_the_pandemonium_courier_2",
                    "dbrow.port_task_the_pandemonium_courier_3",
                    "dbrow.port_task_the_pandemonium_courier_4",
                    "dbrow.port_task_the_pandemonium_courier_5",
                    "dbrow.port_task_the_pandemonium_courier_6",
                    "dbrow.port_task_the_pandemonium_courier_7",
                    "dbrow.port_task_the_pandemonium_courier_8",
                    "dbrow.port_task_the_pandemonium_courier_9",
                    "dbrow.port_task_the_pandemonium_courier_10",
                    "dbrow.port_task_the_pandemonium_courier_11",
                    "dbrow.port_task_the_pandemonium_courier_12",
                    "dbrow.port_task_the_pandemonium_courier_13",
                    "dbrow.port_task_the_pandemonium_courier_14",
                    "dbrow.port_task_the_pandemonium_courier_15",
                    "dbrow.port_task_the_pandemonium_courier_16",
                    "dbrow.port_task_the_pandemonium_courier_17",
                    "dbrow.port_task_the_pandemonium_courier_18",
                    "dbrow.port_task_the_pandemonium_bounty_0",
                    "dbrow.port_task_the_pandemonium_bounty_1",
                    "dbrow.port_task_the_pandemonium_bounty_2",
                    "dbrow.port_task_the_pandemonium_bounty_3",
                    "dbrow.port_task_the_pandemonium_bounty_4",
                    "dbrow.port_task_the_pandemonium_bounty_5",
                    "dbrow.port_task_the_pandemonium_bounty_6",
                ),
            "the_summer_shore" to
                listOf(
                    "dbrow.port_task_the_summer_shore_courier_0",
                    "dbrow.port_task_the_summer_shore_courier_1",
                    "dbrow.port_task_the_summer_shore_courier_2",
                    "dbrow.port_task_the_summer_shore_courier_3",
                    "dbrow.port_task_the_summer_shore_courier_4",
                    "dbrow.port_task_the_summer_shore_courier_5",
                    "dbrow.port_task_the_summer_shore_courier_6",
                    "dbrow.port_task_the_summer_shore_courier_7",
                    "dbrow.port_task_the_summer_shore_courier_8",
                    "dbrow.port_task_the_summer_shore_courier_9",
                    "dbrow.port_task_the_summer_shore_courier_10",
                    "dbrow.port_task_the_summer_shore_courier_11",
                    "dbrow.port_task_the_summer_shore_courier_12",
                    "dbrow.port_task_the_summer_shore_courier_13",
                    "dbrow.port_task_the_summer_shore_courier_14",
                    "dbrow.port_task_the_summer_shore_courier_15",
                    "dbrow.port_task_the_summer_shore_courier_16",
                    "dbrow.port_task_the_summer_shore_courier_17",
                    "dbrow.port_task_the_summer_shore_courier_18",
                    "dbrow.port_task_the_summer_shore_bounty_0",
                    "dbrow.port_task_the_summer_shore_bounty_1",
                    "dbrow.port_task_the_summer_shore_bounty_2",
                    "dbrow.port_task_the_summer_shore_bounty_3",
                    "dbrow.port_task_the_summer_shore_bounty_4",
                    "dbrow.port_task_the_summer_shore_bounty_5",
                    "dbrow.port_task_the_summer_shore_bounty_6",
                ),
            "void_knights_outpost" to
                listOf(
                    "dbrow.port_task_void_knights_outpost_courier_0",
                    "dbrow.port_task_void_knights_outpost_courier_1",
                    "dbrow.port_task_void_knights_outpost_courier_2",
                    "dbrow.port_task_void_knights_outpost_courier_3",
                    "dbrow.port_task_void_knights_outpost_courier_4",
                    "dbrow.port_task_void_knights_outpost_courier_5",
                    "dbrow.port_task_void_knights_outpost_courier_6",
                    "dbrow.port_task_void_knights_outpost_courier_7",
                    "dbrow.port_task_void_knights_outpost_courier_8",
                    "dbrow.port_task_void_knights_outpost_courier_9",
                    "dbrow.port_task_void_knights_outpost_courier_10",
                    "dbrow.port_task_void_knights_outpost_courier_11",
                    "dbrow.port_task_void_knights_outpost_courier_12",
                    "dbrow.port_task_void_knights_outpost_courier_13",
                    "dbrow.port_task_void_knights_outpost_courier_14",
                    "dbrow.port_task_void_knights_outpost_courier_15",
                    "dbrow.port_task_void_knights_outpost_courier_16",
                    "dbrow.port_task_void_knights_outpost_courier_17",
                    "dbrow.port_task_void_knights_outpost_courier_18",
                    "dbrow.port_task_void_knights_outpost_bounty_0",
                    "dbrow.port_task_void_knights_outpost_bounty_1",
                    "dbrow.port_task_void_knights_outpost_bounty_2",
                    "dbrow.port_task_void_knights_outpost_bounty_3",
                    "dbrow.port_task_void_knights_outpost_bounty_4",
                    "dbrow.port_task_void_knights_outpost_bounty_5",
                    "dbrow.port_task_void_knights_outpost_bounty_6",
                ),
        )

    /** Port coin bags, tiny to huge. */
    public val coinBags: List<String> = listOf("obj.port_task_lootsack_t0_coins", "obj.port_task_lootsack_t1_coins", "obj.port_task_lootsack_t2_coins", "obj.port_task_lootsack_t3_coins", "obj.port_task_lootsack_t4_coins")

    /** Each destination's reward bags, tiny to huge. */
    public val rewardBags: Map<String, List<String>> =
        mapOf(
            "port_sarim" to listOf("obj.port_task_lootsack_t0_port_sarim", "obj.port_task_lootsack_t1_port_sarim", "obj.port_task_lootsack_t2_port_sarim", "obj.port_task_lootsack_t3_port_sarim", "obj.port_task_lootsack_t4_port_sarim"),
            "the_pandemonium" to listOf("obj.port_task_lootsack_t0_the_pandemonium", "obj.port_task_lootsack_t1_the_pandemonium", "obj.port_task_lootsack_t2_the_pandemonium", "obj.port_task_lootsack_t3_the_pandemonium", "obj.port_task_lootsack_t4_the_pandemonium"),
            "lands_end" to listOf("obj.port_task_lootsack_t0_lands_end", "obj.port_task_lootsack_t1_lands_end", "obj.port_task_lootsack_t2_lands_end", "obj.port_task_lootsack_t3_lands_end", "obj.port_task_lootsack_t4_lands_end"),
            "musa_point" to listOf("obj.port_task_lootsack_t0_musa_point", "obj.port_task_lootsack_t1_musa_point", "obj.port_task_lootsack_t2_musa_point", "obj.port_task_lootsack_t3_musa_point", "obj.port_task_lootsack_t4_musa_point"),
            "hosidius" to listOf("obj.port_task_lootsack_t0_hosidius", "obj.port_task_lootsack_t1_hosidius", "obj.port_task_lootsack_t2_hosidius", "obj.port_task_lootsack_t3_hosidius", "obj.port_task_lootsack_t4_hosidius"),
            "catherby" to listOf("obj.port_task_lootsack_t0_catherby", "obj.port_task_lootsack_t1_catherby", "obj.port_task_lootsack_t2_catherby", "obj.port_task_lootsack_t3_catherby", "obj.port_task_lootsack_t4_catherby"),
            "port_piscarilius" to listOf("obj.port_task_lootsack_t0_port_piscarilius", "obj.port_task_lootsack_t1_port_piscarilius", "obj.port_task_lootsack_t2_port_piscarilius", "obj.port_task_lootsack_t3_port_piscarilius", "obj.port_task_lootsack_t4_port_piscarilius"),
            "brimhaven" to listOf("obj.port_task_lootsack_t0_brimhaven", "obj.port_task_lootsack_t1_brimhaven", "obj.port_task_lootsack_t2_brimhaven", "obj.port_task_lootsack_t3_brimhaven", "obj.port_task_lootsack_t4_brimhaven"),
            "ardougne" to listOf("obj.port_task_lootsack_t0_ardougne", "obj.port_task_lootsack_t1_ardougne", "obj.port_task_lootsack_t2_ardougne", "obj.port_task_lootsack_t3_ardougne", "obj.port_task_lootsack_t4_ardougne"),
            "port_khazard" to listOf("obj.port_task_lootsack_t0_port_khazard", "obj.port_task_lootsack_t1_port_khazard", "obj.port_task_lootsack_t2_port_khazard", "obj.port_task_lootsack_t3_port_khazard", "obj.port_task_lootsack_t4_port_khazard"),
            "entrana" to listOf("obj.port_task_lootsack_t0_entrana", "obj.port_task_lootsack_t1_entrana", "obj.port_task_lootsack_t2_entrana", "obj.port_task_lootsack_t3_entrana", "obj.port_task_lootsack_t4_entrana"),
            "civitas_illa_fortis" to listOf("obj.port_task_lootsack_t0_civitas_illa_fortis", "obj.port_task_lootsack_t1_civitas_illa_fortis", "obj.port_task_lootsack_t2_civitas_illa_fortis", "obj.port_task_lootsack_t3_civitas_illa_fortis", "obj.port_task_lootsack_t4_civitas_illa_fortis"),
            "corsair_cove" to listOf("obj.port_task_lootsack_t0_corsair_cove", "obj.port_task_lootsack_t1_corsair_cove", "obj.port_task_lootsack_t2_corsair_cove", "obj.port_task_lootsack_t3_corsair_cove", "obj.port_task_lootsack_t4_corsair_cove"),
            "cairn_isle" to listOf("obj.port_task_lootsack_t0_cairn_isle", "obj.port_task_lootsack_t1_cairn_isle", "obj.port_task_lootsack_t2_cairn_isle", "obj.port_task_lootsack_t3_cairn_isle", "obj.port_task_lootsack_t4_cairn_isle"),
            "sunset_coast" to listOf("obj.port_task_lootsack_t0_sunset_coast", "obj.port_task_lootsack_t1_sunset_coast", "obj.port_task_lootsack_t2_sunset_coast", "obj.port_task_lootsack_t3_sunset_coast", "obj.port_task_lootsack_t4_sunset_coast"),
            "the_summer_shore" to listOf("obj.port_task_lootsack_t0_summer_shore", "obj.port_task_lootsack_t1_summer_shore", "obj.port_task_lootsack_t2_summer_shore", "obj.port_task_lootsack_t3_summer_shore", "obj.port_task_lootsack_t4_summer_shore"),
            "aldarin" to listOf("obj.port_task_lootsack_t0_aldarin", "obj.port_task_lootsack_t1_aldarin", "obj.port_task_lootsack_t2_aldarin", "obj.port_task_lootsack_t3_aldarin", "obj.port_task_lootsack_t4_aldarin"),
            "ruins_of_unkah" to listOf("obj.port_task_lootsack_t0_ruins_of_unkah", "obj.port_task_lootsack_t1_ruins_of_unkah", "obj.port_task_lootsack_t2_ruins_of_unkah", "obj.port_task_lootsack_t3_ruins_of_unkah", "obj.port_task_lootsack_t4_ruins_of_unkah"),
            "void_knights_outpost" to listOf("obj.port_task_lootsack_t0_void_knights_outpost", "obj.port_task_lootsack_t1_void_knights_outpost", "obj.port_task_lootsack_t2_void_knights_outpost", "obj.port_task_lootsack_t3_void_knights_outpost", "obj.port_task_lootsack_t4_void_knights_outpost"),
            "port_roberts" to listOf("obj.port_task_lootsack_t0_port_roberts", "obj.port_task_lootsack_t1_port_roberts", "obj.port_task_lootsack_t2_port_roberts", "obj.port_task_lootsack_t3_port_roberts", "obj.port_task_lootsack_t4_port_roberts"),
            "red_rock" to listOf("obj.port_task_lootsack_t0_red_rock", "obj.port_task_lootsack_t1_red_rock", "obj.port_task_lootsack_t2_red_rock", "obj.port_task_lootsack_t3_red_rock", "obj.port_task_lootsack_t4_red_rock"),
            "rellekka" to listOf("obj.port_task_lootsack_t0_rellekka", "obj.port_task_lootsack_t1_rellekka", "obj.port_task_lootsack_t2_rellekka", "obj.port_task_lootsack_t3_rellekka", "obj.port_task_lootsack_t4_rellekka"),
            "etceteria" to listOf("obj.port_task_lootsack_t0_etceteria", "obj.port_task_lootsack_t1_etceteria", "obj.port_task_lootsack_t2_etceteria", "obj.port_task_lootsack_t3_etceteria", "obj.port_task_lootsack_t4_etceteria"),
            "port_tyras" to listOf("obj.port_task_lootsack_t0_port_tyras", "obj.port_task_lootsack_t1_port_tyras", "obj.port_task_lootsack_t2_port_tyras", "obj.port_task_lootsack_t3_port_tyras", "obj.port_task_lootsack_t4_port_tyras"),
            "deepfin_point" to listOf("obj.port_task_lootsack_t0_deepfin_point", "obj.port_task_lootsack_t1_deepfin_point", "obj.port_task_lootsack_t2_deepfin_point", "obj.port_task_lootsack_t3_deepfin_point", "obj.port_task_lootsack_t4_deepfin_point"),
            "jatizso" to listOf("obj.port_task_lootsack_t0_jatizso", "obj.port_task_lootsack_t1_jatizso", "obj.port_task_lootsack_t2_jatizso", "obj.port_task_lootsack_t3_jatizso", "obj.port_task_lootsack_t4_jatizso"),
            "neitiznot" to listOf("obj.port_task_lootsack_t0_neitiznot", "obj.port_task_lootsack_t1_neitiznot", "obj.port_task_lootsack_t2_neitiznot", "obj.port_task_lootsack_t3_neitiznot", "obj.port_task_lootsack_t4_neitiznot"),
            "prifddinas" to listOf("obj.port_task_lootsack_t0_prifddinas", "obj.port_task_lootsack_t1_prifddinas", "obj.port_task_lootsack_t2_prifddinas", "obj.port_task_lootsack_t3_prifddinas", "obj.port_task_lootsack_t4_prifddinas"),
            "piscatoris" to listOf("obj.port_task_lootsack_t0_piscatoris", "obj.port_task_lootsack_t1_piscatoris", "obj.port_task_lootsack_t2_piscatoris", "obj.port_task_lootsack_t3_piscatoris", "obj.port_task_lootsack_t4_piscatoris"),
            "lunar_isle" to listOf("obj.port_task_lootsack_t0_lunar_isle", "obj.port_task_lootsack_t1_lunar_isle", "obj.port_task_lootsack_t2_lunar_isle", "obj.port_task_lootsack_t3_lunar_isle", "obj.port_task_lootsack_t4_lunar_isle"),
        )

    /** Reward bag loot by size, tiny to huge: a roll over the shared table, the rest local. */
    public val rewardTiers: List<RewardTier> =
        listOf(
            RewardTier(
                totalWeight = 192,
                shared =
                    listOf(
                        RewardDrop("obj.coins", 5000, 12500, 12),
                        RewardDrop("obj.brut_fish_cuts", 15, 25, 8),
                        RewardDrop("obj.cert_copper_ore", 10, 20, 8),
                        RewardDrop("obj.cert_tin_ore", 10, 20, 8),
                        RewardDrop("obj.cert_iron_ore", 10, 20, 8),
                        RewardDrop("obj.cert_coal", 10, 20, 8),
                        RewardDrop("obj.bronze_cannonball", 40, 60, 8),
                        RewardDrop("obj.iron_cannonball", 40, 60, 8),
                        RewardDrop("obj.mcannonball", 40, 60, 8),
                        RewardDrop("obj.mithril_cannonball", 40, 60, 8),
                        RewardDrop("obj.nails_bronze", 20, 30, 8),
                        RewardDrop("obj.nails_iron", 20, 30, 8),
                        RewardDrop("obj.nails", 20, 30, 8),
                        RewardDrop("obj.nails_mithril", 20, 30, 8),
                        RewardDrop("obj.sawmill_coupon", 10, 20, 8),
                        RewardDrop("obj.sawmill_coupon_oak", 5, 15, 8),
                        RewardDrop("obj.cert_woodplank", 10, 20, 8),
                        RewardDrop("obj.cert_plank_oak", 10, 20, 8),
                        RewardDrop("obj.cert_plank_teak", 10, 20, 6),
                        RewardDrop("obj.cert_bronze_bar", 10, 20, 6),
                        RewardDrop("obj.cert_iron_bar", 10, 20, 6),
                        RewardDrop("obj.cert_steel_bar", 10, 20, 6),
                        RewardDrop("obj.cert_boat_repair_kit", 5, 15, 6),
                        RewardDrop("obj.cert_boat_repair_kit_oak", 5, 15, 6),
                        RewardDrop("obj.cert_boat_repair_kit_teak", 5, 15, 6),
                    ),
                local =
                    mapOf(
                        "ardougne" to
                            listOf(
                                RewardDrop("obj.cert_cake", 1, 1, 1),
                            ),
                        "brimhaven" to
                            listOf(
                                RewardDrop("obj.cert_pineapple", 20, 30, 1),
                            ),
                        "cairn_isle" to
                            listOf(
                                RewardDrop("obj.cert_uncut_sapphire", 10, 10, 1),
                            ),
                        "catherby" to
                            listOf(
                                RewardDrop("obj.cert_raw_cod", 12, 18, 1),
                            ),
                        "entrana" to
                            listOf(
                                RewardDrop("obj.cert_big_bones", 15, 15, 1),
                            ),
                        "hosidius" to
                            listOf(
                                RewardDrop("obj.cert_bucket_compost", 18, 18, 1),
                            ),
                        "lands_end" to
                            listOf(
                                RewardDrop("obj.cert_bird_nest_empty", 4, 4, 1),
                            ),
                        "musa_point" to
                            listOf(
                                RewardDrop("obj.cert_banana", 20, 30, 1),
                            ),
                        "the_pandemonium" to
                            listOf(
                                RewardDrop("obj.cert_barnacle_blaster", 1, 1, 1),
                                RewardDrop("obj.cert_gin", 1, 1, 1),
                                RewardDrop("obj.cert_grog", 1, 1, 1),
                                RewardDrop("obj.cert_kraken_colada", 1, 1, 1),
                                RewardDrop("obj.cert_rum", 1, 1, 1),
                                RewardDrop("obj.cert_sailors_mirage", 1, 1, 1),
                                RewardDrop("obj.cert_vodka", 1, 1, 1),
                                RewardDrop("obj.cert_whisky", 1, 1, 1),
                            ),
                        "port_khazard" to
                            listOf(
                                RewardDrop("obj.cert_raw_mantaray", 4, 6, 1),
                                RewardDrop("obj.cert_raw_seaturtle", 4, 6, 1),
                            ),
                        "port_piscarilius" to
                            listOf(
                                RewardDrop("obj.cert_raw_anglerfish", 4, 4, 1),
                            ),
                        "port_sarim" to
                            listOf(
                                RewardDrop("obj.cert_casket", 1, 1, 1),
                            ),
                        "ruins_of_unkah" to
                            listOf(
                                RewardDrop("obj.spirit_flakes", 8, 11, 1),
                            ),
                        "sunset_coast" to
                            listOf(
                                RewardDrop("obj.cert_bucket_sand", 32, 47, 1),
                            ),
                    ),
            ),
            RewardTier(
                totalWeight = 336,
                shared =
                    listOf(
                        RewardDrop("obj.coins", 10000, 17500, 30),
                        RewardDrop("obj.brut_fish_cuts", 40, 60, 16),
                        RewardDrop("obj.cert_iron_ore", 10, 20, 16),
                        RewardDrop("obj.cert_coal", 10, 20, 16),
                        RewardDrop("obj.iron_cannonball", 40, 60, 16),
                        RewardDrop("obj.mcannonball", 40, 60, 16),
                        RewardDrop("obj.nails_iron", 20, 30, 16),
                        RewardDrop("obj.nails", 20, 30, 16),
                        RewardDrop("obj.sawmill_coupon_oak", 10, 20, 16),
                        RewardDrop("obj.sawmill_coupon_teak", 10, 20, 16),
                        RewardDrop("obj.cert_plank_oak", 10, 20, 16),
                        RewardDrop("obj.cert_plank_teak", 10, 20, 16),
                        RewardDrop("obj.cert_mithril_ore", 10, 20, 14),
                        RewardDrop("obj.mithril_cannonball", 40, 60, 14),
                        RewardDrop("obj.nails_mithril", 20, 30, 14),
                        RewardDrop("obj.cert_iron_bar", 10, 20, 12),
                        RewardDrop("obj.cert_steel_bar", 10, 20, 12),
                        RewardDrop("obj.cert_mithril_bar", 10, 20, 12),
                        RewardDrop("obj.cert_plank_mahogany", 5, 15, 12),
                        RewardDrop("obj.cert_boat_repair_kit_oak", 5, 15, 12),
                        RewardDrop("obj.cert_boat_repair_kit_teak", 5, 15, 12),
                        RewardDrop("obj.cert_boat_repair_kit_mahogany", 5, 15, 12),
                    ),
                local =
                    mapOf(
                        "aldarin" to
                            listOf(
                                RewardDrop("obj.cert_grapes", 30, 50, 1),
                            ),
                        "ardougne" to
                            listOf(
                                RewardDrop("obj.cert_cake", 1, 2, 1),
                            ),
                        "brimhaven" to
                            listOf(
                                RewardDrop("obj.cert_pineapple", 20, 30, 1),
                            ),
                        "cairn_isle" to
                            listOf(
                                RewardDrop("obj.cert_uncut_sapphire", 10, 10, 1),
                            ),
                        "catherby" to
                            listOf(
                                RewardDrop("obj.cert_raw_tuna", 12, 18, 1),
                                RewardDrop("obj.cert_raw_cod", 12, 18, 1),
                            ),
                        "civitas_illa_fortis" to
                            listOf(
                                RewardDrop("obj.cert_varlamorian_kebab", 2, 2, 1),
                            ),
                        "corsair_cove" to
                            listOf(
                                RewardDrop("obj.cert_bronze_scimitar", 1, 1, 1),
                                RewardDrop("obj.cert_iron_scimitar", 1, 1, 1),
                                RewardDrop("obj.cert_steel_scimitar", 1, 1, 1),
                            ),
                        "etceteria" to
                            listOf(
                                RewardDrop("obj.cert_teak_logs", 5, 12, 1),
                            ),
                        "jatizso" to
                            listOf(
                                RewardDrop("obj.cert_iron_ore", 20, 30, 1),
                                RewardDrop("obj.cert_coal", 20, 40, 1),
                                RewardDrop("obj.cert_mithril_ore", 20, 30, 1),
                            ),
                        "lands_end" to
                            listOf(
                                RewardDrop("obj.cert_bird_nest_empty", 4, 6, 1),
                            ),
                        "musa_point" to
                            listOf(
                                RewardDrop("obj.cert_banana", 25, 25, 1),
                            ),
                        "the_pandemonium" to
                            listOf(
                                RewardDrop("obj.cert_grog", 1, 1, 1),
                                RewardDrop("obj.cert_barnacle_blaster", 1, 1, 1),
                                RewardDrop("obj.cert_sailors_mirage", 1, 1, 1),
                                RewardDrop("obj.cert_vodka", 1, 1, 1),
                            ),
                        "port_khazard" to
                            listOf(
                                RewardDrop("obj.cert_raw_mantaray", 5, 10, 1),
                                RewardDrop("obj.cert_raw_seaturtle", 5, 10, 1),
                            ),
                        "port_piscarilius" to
                            listOf(
                                RewardDrop("obj.cert_raw_anglerfish", 4, 6, 1),
                            ),
                        "port_roberts" to
                            listOf(
                                RewardDrop("obj.iron_cannonball", 30, 40, 1),
                                RewardDrop("obj.mcannonball", 30, 40, 1),
                            ),
                        "port_sarim" to
                            listOf(
                                RewardDrop("obj.cert_casket", 1, 1, 1),
                            ),
                        "red_rock" to
                            listOf(
                                RewardDrop("obj.coral_elkhorn", 6, 8, 1),
                            ),
                        "rellekka" to
                            listOf(
                                RewardDrop("obj.viking_helmet", 1, 1, 1),
                            ),
                        "ruins_of_unkah" to
                            listOf(
                                RewardDrop("obj.spirit_flakes", 8, 12, 1),
                            ),
                        "the_summer_shore" to
                            listOf(
                                RewardDrop("obj.coral_elkhorn_frag", 3, 3, 1),
                            ),
                        "void_knights_outpost" to
                            listOf(
                                RewardDrop("obj.cert_iron_platebody", 1, 1, 1),
                                RewardDrop("obj.cert_steel_platebody", 1, 1, 1),
                            ),
                    ),
            ),
            RewardTier(
                totalWeight = 320,
                shared =
                    listOf(
                        RewardDrop("obj.coins", 15000, 25000, 28),
                        RewardDrop("obj.cert_coal", 10, 20, 16),
                        RewardDrop("obj.cert_mithril_ore", 10, 20, 16),
                        RewardDrop("obj.mcannonball", 40, 60, 16),
                        RewardDrop("obj.mithril_cannonball", 40, 60, 16),
                        RewardDrop("obj.nails", 20, 30, 16),
                        RewardDrop("obj.nails_mithril", 20, 30, 16),
                        RewardDrop("obj.sawmill_coupon_teak", 10, 20, 16),
                        RewardDrop("obj.sawmill_coupon_mahogany", 10, 20, 16),
                        RewardDrop("obj.cert_plank_oak", 10, 20, 16),
                        RewardDrop("obj.cert_plank_teak", 10, 20, 16),
                        RewardDrop("obj.cert_plank_mahogany", 5, 15, 12),
                        RewardDrop("obj.cert_boat_repair_kit_oak", 5, 15, 12),
                        RewardDrop("obj.cert_boat_repair_kit_teak", 5, 15, 12),
                        RewardDrop("obj.cert_boat_repair_kit_mahogany", 5, 15, 12),
                        RewardDrop("obj.cert_steel_bar", 10, 20, 12),
                        RewardDrop("obj.cert_mithril_bar", 10, 20, 12),
                        RewardDrop("obj.cert_adamantite_ore", 10, 20, 11),
                        RewardDrop("obj.adamant_cannonball", 40, 60, 11),
                        RewardDrop("obj.nails_adamant", 20, 30, 11),
                        RewardDrop("obj.sailing_fine_fish_offcuts", 20, 30, 9),
                        RewardDrop("obj.brut_fish_cuts", 40, 60, 7),
                        RewardDrop("obj.cert_adamantite_bar", 10, 20, 7),
                    ),
                local =
                    mapOf(
                        "aldarin" to
                            listOf(
                                RewardDrop("obj.cert_grapes", 30, 50, 1),
                            ),
                        "ardougne" to
                            listOf(
                                RewardDrop("obj.cert_cake", 1, 2, 1),
                                RewardDrop("obj.cert_chocolate_cake", 1, 1, 1),
                            ),
                        "brimhaven" to
                            listOf(
                                RewardDrop("obj.cert_pineapple", 25, 30, 1),
                            ),
                        "catherby" to
                            listOf(
                                RewardDrop("obj.cert_raw_lobster", 12, 18, 1),
                            ),
                        "civitas_illa_fortis" to
                            listOf(
                                RewardDrop("obj.cert_varlamorian_kebab", 2, 2, 1),
                            ),
                        "corsair_cove" to
                            listOf(
                                RewardDrop("obj.cert_steel_scimitar", 1, 1, 1),
                            ),
                        "deepfin_point" to
                            listOf(
                                RewardDrop("obj.cert_nickel_ore", 10, 17, 1),
                                RewardDrop("obj.cert_lead_ore", 10, 18, 1),
                            ),
                        "etceteria" to
                            listOf(
                                RewardDrop("obj.cert_teak_logs", 5, 17, 1),
                            ),
                        "jatizso" to
                            listOf(
                                RewardDrop("obj.cert_iron_ore", 25, 25, 1),
                            ),
                        "lands_end" to
                            listOf(
                                RewardDrop("obj.cert_bird_nest_empty", 4, 5, 1),
                            ),
                        "lunar_isle" to
                            listOf(
                                RewardDrop("obj.astralrune", 23, 25, 1),
                            ),
                        "neitiznot" to
                            listOf(
                                RewardDrop("obj.cert_yak_hide", 15, 15, 1),
                            ),
                        "the_pandemonium" to
                            listOf(
                                RewardDrop("obj.cert_grog", 1, 1, 1),
                                RewardDrop("obj.cert_barnacle_blaster", 1, 1, 1),
                                RewardDrop("obj.cert_sailors_mirage", 1, 1, 1),
                                RewardDrop("obj.cert_vodka", 1, 1, 1),
                            ),
                        "piscatoris" to
                            listOf(
                                RewardDrop("obj.cert_raw_monkfish", 8, 12, 1),
                            ),
                        "port_khazard" to
                            listOf(
                                RewardDrop("obj.cert_raw_mantaray", 10, 10, 1),
                            ),
                        "port_piscarilius" to
                            listOf(
                                RewardDrop("obj.cert_raw_anglerfish", 4, 6, 1),
                            ),
                        "port_roberts" to
                            listOf(
                                RewardDrop("obj.mcannonball", 25, 40, 1),
                                RewardDrop("obj.mithril_cannonball", 30, 40, 1),
                            ),
                        "port_sarim" to
                            listOf(
                                RewardDrop("obj.cert_casket", 1, 1, 1),
                            ),
                        "port_tyras" to
                            listOf(
                                RewardDrop("obj.snakeboss_scale", 22, 29, 1),
                            ),
                        "prifddinas" to
                            listOf(
                                RewardDrop("obj.prif_crystal_shard", 9, 12, 1),
                            ),
                        "red_rock" to
                            listOf(
                                RewardDrop("obj.coral_pillar", 5, 5, 1),
                            ),
                        "rellekka" to
                            listOf(
                                RewardDrop("obj.viking_helmet", 1, 1, 1),
                                RewardDrop("obj.cert_viking_helmet_range", 1, 1, 1),
                                RewardDrop("obj.cert_viking_helmet_crush", 1, 1, 1),
                            ),
                        "ruins_of_unkah" to
                            listOf(
                                RewardDrop("obj.spirit_flakes", 8, 12, 1),
                            ),
                        "the_summer_shore" to
                            listOf(
                                RewardDrop("obj.coral_pillar_frag", 2, 2, 1),
                            ),
                        "sunset_coast" to
                            listOf(
                                RewardDrop("obj.cert_bucket_sand", 40, 40, 1),
                            ),
                        "void_knights_outpost" to
                            listOf(
                                RewardDrop("obj.cert_steel_full_helm", 1, 1, 1),
                                RewardDrop("obj.cert_steel_platebody", 1, 1, 1),
                                RewardDrop("obj.cert_steel_platelegs", 1, 1, 1),
                            ),
                    ),
            ),
            RewardTier(
                totalWeight = 310,
                shared =
                    listOf(
                        RewardDrop("obj.coins", 22500, 32500, 30),
                        RewardDrop("obj.cert_coal", 10, 20, 16),
                        RewardDrop("obj.cert_adamantite_ore", 10, 20, 16),
                        RewardDrop("obj.mithril_cannonball", 40, 60, 16),
                        RewardDrop("obj.adamant_cannonball", 40, 60, 16),
                        RewardDrop("obj.nails_mithril", 20, 30, 16),
                        RewardDrop("obj.nails_adamant", 20, 30, 16),
                        RewardDrop("obj.sawmill_coupon_mahogany", 10, 20, 16),
                        RewardDrop("obj.sawmill_coupon_camphor", 10, 20, 16),
                        RewardDrop("obj.cert_plank_teak", 10, 20, 16),
                        RewardDrop("obj.cert_plank_mahogany", 10, 20, 16),
                        RewardDrop("obj.sailing_fine_fish_offcuts", 40, 60, 14),
                        RewardDrop("obj.cert_boat_repair_kit_teak", 5, 15, 12),
                        RewardDrop("obj.cert_boat_repair_kit_mahogany", 5, 15, 12),
                        RewardDrop("obj.cert_mithril_bar", 10, 20, 12),
                        RewardDrop("obj.cert_adamantite_bar", 10, 20, 12),
                        RewardDrop("obj.cert_plank_camphor", 5, 15, 11),
                        RewardDrop("obj.cert_boat_repair_kit_camphor", 5, 15, 11),
                        RewardDrop("obj.rune_cannonball", 40, 60, 11),
                        RewardDrop("obj.nails_rune", 20, 30, 11),
                        RewardDrop("obj.cert_runite_ore", 10, 20, 6),
                        RewardDrop("obj.cert_runite_bar", 10, 20, 4),
                    ),
                local =
                    mapOf(
                        "aldarin" to
                            listOf(
                                RewardDrop("obj.cert_grapes", 35, 40, 1),
                            ),
                        "ardougne" to
                            listOf(
                                RewardDrop("obj.cert_cake", 2, 2, 1),
                            ),
                        "brimhaven" to
                            listOf(
                                RewardDrop("obj.cert_pineapple", 25, 25, 1),
                            ),
                        "catherby" to
                            listOf(
                                RewardDrop("obj.cert_raw_bass", 15, 18, 1),
                            ),
                        "civitas_illa_fortis" to
                            listOf(
                                RewardDrop("obj.cert_varlamorian_kebab", 2, 2, 1),
                            ),
                        "corsair_cove" to
                            listOf(
                                RewardDrop("obj.cert_steel_scimitar", 1, 1, 1),
                            ),
                        "deepfin_point" to
                            listOf(
                                RewardDrop("obj.cert_nickel_ore", 21, 24, 1),
                                RewardDrop("obj.cert_lead_ore", 10, 24, 1),
                            ),
                        "etceteria" to
                            listOf(
                                RewardDrop("obj.cert_teak_logs", 5, 24, 1),
                            ),
                        "hosidius" to
                            listOf(
                                RewardDrop("obj.cert_bucket_supercompost", 25, 25, 1),
                            ),
                        "lands_end" to
                            listOf(
                                RewardDrop("obj.cert_bird_nest_empty", 5, 6, 1),
                            ),
                        "lunar_isle" to
                            listOf(
                                RewardDrop("obj.astralrune", 20, 30, 1),
                            ),
                        "piscatoris" to
                            listOf(
                                RewardDrop("obj.cert_raw_monkfish", 10, 10, 1),
                            ),
                        "port_piscarilius" to
                            listOf(
                                RewardDrop("obj.cert_raw_anglerfish", 4, 6, 1),
                            ),
                        "port_roberts" to
                            listOf(
                                RewardDrop("obj.mcannonball", 25, 52, 1),
                                RewardDrop("obj.mithril_cannonball", 25, 25, 1),
                                RewardDrop("obj.adamant_cannonball", 32, 40, 1),
                            ),
                        "port_sarim" to
                            listOf(
                                RewardDrop("obj.cert_casket", 1, 1, 1),
                            ),
                        "port_tyras" to
                            listOf(
                                RewardDrop("obj.snakeboss_scale", 23, 25, 1),
                            ),
                        "prifddinas" to
                            listOf(
                                RewardDrop("obj.prif_crystal_shard", 8, 12, 1),
                            ),
                        "red_rock" to
                            listOf(
                                RewardDrop("obj.coral_pillar", 8, 9, 1),
                            ),
                        "rellekka" to
                            listOf(
                                RewardDrop("obj.viking_helmet", 1, 1, 1),
                                RewardDrop("obj.viking_helmet_magic", 1, 1, 1),
                                RewardDrop("obj.viking_helmet_slash", 1, 1, 1),
                                RewardDrop("obj.viking_helmet_crush", 1, 1, 1),
                                RewardDrop("obj.viking_helmet_range", 1, 1, 1),
                            ),
                        "the_summer_shore" to
                            listOf(
                                RewardDrop("obj.coral_pillar_frag", 3, 3, 1),
                            ),
                        "sunset_coast" to
                            listOf(
                                RewardDrop("obj.cert_bucket_sand", 40, 48, 1),
                            ),
                        "void_knights_outpost" to
                            listOf(
                                RewardDrop("obj.cert_steel_platebody", 1, 1, 1),
                                RewardDrop("obj.cert_mithril_platebody", 1, 1, 1),
                                RewardDrop("obj.cert_mithril_platelegs", 1, 1, 1),
                            ),
                    ),
            ),
            RewardTier(
                totalWeight = 450,
                shared =
                    listOf(
                        RewardDrop("obj.coins", 40000, 60000, 44),
                        RewardDrop("obj.sawmill_coupon_camphor", 10, 20, 26),
                        RewardDrop("obj.sawmill_coupon_ironwood", 10, 20, 26),
                        RewardDrop("obj.sailing_fine_fish_offcuts", 40, 60, 24),
                        RewardDrop("obj.adamant_cannonball", 40, 60, 24),
                        RewardDrop("obj.nails_adamant", 20, 30, 24),
                        RewardDrop("obj.cert_plank_mahogany", 10, 20, 24),
                        RewardDrop("obj.cert_plank_camphor", 10, 20, 24),
                        RewardDrop("obj.cert_plank_ironwood", 5, 15, 18),
                        RewardDrop("obj.cert_boat_repair_kit_mahogany", 5, 15, 18),
                        RewardDrop("obj.cert_boat_repair_kit_camphor", 5, 15, 18),
                        RewardDrop("obj.cert_boat_repair_kit_ironwood", 5, 15, 18),
                        RewardDrop("obj.cert_coal", 30, 50, 18),
                        RewardDrop("obj.cert_adamantite_ore", 10, 20, 18),
                        RewardDrop("obj.cert_mithril_bar", 10, 20, 18),
                        RewardDrop("obj.cert_adamantite_bar", 10, 20, 18),
                        RewardDrop("obj.rune_cannonball", 40, 60, 18),
                        RewardDrop("obj.nails_rune", 20, 30, 18),
                        RewardDrop("obj.cert_runite_ore", 5, 10, 16),
                        RewardDrop("obj.cert_runite_bar", 5, 10, 10),
                        RewardDrop("obj.dragon_cannonball", 40, 60, 12),
                        RewardDrop("obj.nails_dragon", 10, 15, 8),
                        RewardDrop("obj.cert_dragon_sheet", 1, 2, 2),
                    ),
                local =
                    mapOf(
                        "aldarin" to
                            listOf(
                                RewardDrop("obj.cert_grapes", 40, 40, 1),
                            ),
                        "ardougne" to
                            listOf(
                                RewardDrop("obj.cert_cake", 2, 2, 1),
                            ),
                        "deepfin_point" to
                            listOf(
                                RewardDrop("obj.cert_lead_ore", 10, 10, 1),
                                RewardDrop("obj.cert_nickel_ore", 27, 27, 1),
                            ),
                        "etceteria" to
                            listOf(
                                RewardDrop("obj.cert_teak_logs", 20, 29, 1),
                                RewardDrop("obj.cert_mahogany_logs", 21, 27, 1),
                            ),
                        "lunar_isle" to
                            listOf(
                                RewardDrop("obj.astralrune", 21, 29, 1),
                            ),
                        "port_roberts" to
                            listOf(
                                RewardDrop("obj.mcannonball", 25, 25, 1),
                            ),
                        "port_tyras" to
                            listOf(
                                RewardDrop("obj.snakeboss_scale", 25, 25, 1),
                            ),
                        "prifddinas" to
                            listOf(
                                RewardDrop("obj.prif_crystal_shard", 8, 10, 1),
                            ),
                        "red_rock" to
                            listOf(
                                RewardDrop("obj.coral_umbral", 4, 5, 1),
                            ),
                        "rellekka" to
                            listOf(
                                RewardDrop("obj.viking_helmet", 1, 1, 1),
                                RewardDrop("obj.viking_helmet_range", 1, 1, 1),
                                RewardDrop("obj.viking_helmet_crush", 1, 1, 1),
                                RewardDrop("obj.viking_helmet_magic", 1, 1, 1),
                                RewardDrop("obj.viking_helmet_slash", 1, 1, 1),
                            ),
                        "the_summer_shore" to
                            listOf(
                                RewardDrop("obj.coral_umbral_frag", 2, 2, 1),
                            ),
                        "void_knights_outpost" to
                            listOf(
                                RewardDrop("obj.cert_steel_platebody", 1, 1, 1),
                            ),
                    ),
            ),
        )
}

public data class RewardDrop(val obj: String, val min: Int, val max: Int, val weight: Int)

public class RewardTier(val totalWeight: Int, val shared: List<RewardDrop>, val local: Map<String, List<RewardDrop>>)
