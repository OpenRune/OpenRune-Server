package org.rsmod.content.skills.construction.servants

enum class ServantType(
    val displayName: String,
    val npcName: String,
    val levelReq: Int,
    val hireCost: Int,
    val wagePerTrip: Int,
    val capacity: Int,
    val tripTicks: Int,
    val canSawmill: Boolean,
) {
    Rick("Rick", "npc.poh_servant_dogsbody", 20, 500, 63, 6, 100, false),
    Maid("Maid", "npc.poh_servant_waiter_woman", 25, 1000, 125, 10, 70, false),
    Cook("Cook", "npc.poh_servant_cook_woman", 30, 3000, 375, 16, 47, true),
    Butler("Butler", "npc.poh_servant_maitre_d_man", 40, 5000, 625, 20, 20, true),
    DemonButler("Demon Butler", "npc.poh_servant_demon", 50, 10000, 1250, 26, 12, true);

    companion object {
        fun fromOrdinal(id: Int): ServantType? = entries.getOrNull(id)
    }
}
