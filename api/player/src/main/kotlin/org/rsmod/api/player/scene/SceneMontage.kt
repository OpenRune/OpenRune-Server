package org.rsmod.api.player.scene

import org.rsmod.api.repo.region.RegionTemplate

/**
 * [windows] packed side by side into one large region, so a cutscene can cut between places without
 * leaving it. Only terrain is registered on the server: the client builds the scenery from the
 * copied zones, and scripted movement may run straight through it.
 */
public class SceneMontage(public vararg val windows: SceneWindow) {
    public val template: RegionTemplate =
        RegionTemplate.createLarge {
            terrainOnly = true
            for (window in windows) {
                window.copyInto(this)
            }
        }
}
