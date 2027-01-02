package org.rsmod.content.bosses.graardor

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.content.areas.godwars.GodwarsRoom
import org.rsmod.map.CoordGrid

class GraardorInstance @Inject constructor(registry: BossInstanceRegistry) :
    GodwarsRoom(
        registry,
        door = "loc.godwars_dungeon_door_bandos",
        altar = "loc.godwars_dungeon_bandos_altar01",
        counter = "varbit.godwars_counter_bandos",
        god = "Bandos",
    ) {
    override fun settingsRow(): String = "dbrow.instance_graardor"

    override fun area(): InstanceArea = INSTANCE

    private companion object {
        private val INSTANCE =
            InstanceArea.copyRegions(
                regionIds = listOf(11347),
                level = 2,
                npcSpawns =
                    listOf(
                        InstanceNpc("npc.godwars_bandos_avatar", CoordGrid(2872, 5358, 2)),
                        InstanceNpc("npc.godwars_sergeant_goblin1", CoordGrid(2866, 5358, 2)),
                        InstanceNpc("npc.godwars_sergeant_goblin2", CoordGrid(2872, 5352, 2)),
                        InstanceNpc("npc.godwars_sergeant_goblin3", CoordGrid(2868, 5362, 2)),
                    ),
            )
    }
}
