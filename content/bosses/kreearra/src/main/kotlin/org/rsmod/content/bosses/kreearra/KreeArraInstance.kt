package org.rsmod.content.bosses.kreearra

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.content.areas.godwars.GodwarsRoom
import org.rsmod.map.CoordGrid

class KreeArraInstance @Inject constructor(registry: BossInstanceRegistry) :
    GodwarsRoom(
        registry,
        door = "loc.godwars_dungeon_door_armadyl",
        altar = "loc.godwars_dungeon_armadyl_altar01",
        counter = "varbit.godwars_counter_armadyl",
        god = "Armadyl",
    ) {
    override fun settingsRow(): String = "dbrow.instance_kreearra"

    override fun area(): InstanceArea = INSTANCE

    private companion object {
        private val INSTANCE =
            InstanceArea.copyRegions(
                regionIds = listOf(11346),
                level = 2,
                npcSpawns =
                    listOf(
                        InstanceNpc("npc.godwars_armadyl_avatar", CoordGrid(2832, 5302, 2)),
                        InstanceNpc(
                            "npc.godwars_armadyl_bodyguard_geerin",
                            CoordGrid(2828, 5299, 2),
                        ),
                        InstanceNpc(
                            "npc.godwars_armadyl_bodyguard_kilisa",
                            CoordGrid(2833, 5297, 2),
                        ),
                        InstanceNpc("npc.godwars_armadyl_bodyguard_skree", CoordGrid(2840, 5303, 2)),
                    ),
            )
    }
}
