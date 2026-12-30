package org.rsmod.content.quest.pack

import dev.openrune.pack.PluginPack
import java.io.File

class WitchsHousePluginPack : PluginPack() {
    // QuestPluginPack already packs this module's resources.
    override fun resourceRoot(): File? = null
}
