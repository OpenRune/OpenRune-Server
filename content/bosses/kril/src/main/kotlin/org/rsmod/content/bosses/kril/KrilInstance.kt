package org.rsmod.content.bosses.kril

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.content.areas.godwars.GodwarsRoom
import org.rsmod.map.CoordGrid

class KrilInstance @Inject constructor(registry: BossInstanceRegistry) :
    GodwarsRoom(
        registry,
        door = "loc.godwars_dungeon_door_zamorak",
        altar = "loc.godwars_dungeon_zamorak_altar01",
        counter = "varbit.godwars_counter_zamorak",
        god = "Zamorak",
    ) {
    override fun settingsRow(): String = "dbrow.instance_kril"

    override fun area(): InstanceArea = INSTANCE

    private companion object {
        private val INSTANCE =
            InstanceArea.copyRegions(
                regionIds = listOf(11603),
                level = 2,
                npcSpawns =
                    listOf(
                        InstanceNpc("npc.godwars_zamorak_avatar", CoordGrid(2925, 5322, 2)),
                        InstanceNpc(
                            "npc.godwars_ancient_black_demon",
                            CoordGrid(2921, 5319, 2),
                        ),
                        InstanceNpc(
                            "npc.godwars_ancient_greater_demon",
                            CoordGrid(2932, 5328, 2),
                        ),
                        InstanceNpc(
                            "npc.godwars_ancient_lesser_demon",
                            CoordGrid(2919, 5327, 2),
                        ),
                    ),
            )
    }
}
