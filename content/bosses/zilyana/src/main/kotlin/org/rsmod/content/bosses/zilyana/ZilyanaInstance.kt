package org.rsmod.content.bosses.zilyana

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.content.areas.godwars.GodwarsRoom
import org.rsmod.map.CoordGrid

class ZilyanaInstance @Inject constructor(registry: BossInstanceRegistry) :
    GodwarsRoom(
        registry,
        door = "loc.godwars_dungeon_door_saradomin",
        altar = "loc.godwars_dungeon_saradomin_altar01",
        counter = "varbit.godwars_counter_saradomin",
        god = "Saradomin",
    ) {
    override fun settingsRow(): String = "dbrow.instance_zilyana"

    override fun area(): InstanceArea = INSTANCE

    private companion object {
        private val INSTANCE =
            InstanceArea.copyRegions(
                regionIds = listOf(11602),
                level = 0,
                npcSpawns =
                    listOf(
                        InstanceNpc("npc.godwars_saradomin_avatar", CoordGrid(2897, 5269, 0)),
                        InstanceNpc("npc.godwars_saradomin_unicorn", CoordGrid(2903, 5261, 0)),
                        InstanceNpc("npc.godwars_saradomin_lion", CoordGrid(2896, 5264, 0)),
                        InstanceNpc("npc.godwars_saradomin_centaur", CoordGrid(2902, 5274, 0)),
                    ),
            )
    }
}
