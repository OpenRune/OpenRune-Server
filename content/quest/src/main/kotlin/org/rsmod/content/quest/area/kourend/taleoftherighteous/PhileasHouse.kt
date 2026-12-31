package org.rsmod.content.quest.area.kourend.taleoftherighteous

import jakarta.inject.Inject
import org.rsmod.api.script.onArea
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_FIND_PARCEL
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_HOUSE_RANSACKED
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PhileasHouse @Inject constructor(private val quest: TaleOfTheRighteousQuest) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onArea("area.phileas_rimor_house") {
            if (quest.stage(player) == STAGE_FIND_PARCEL) {
                quest.advance(player, STAGE_HOUSE_RANSACKED)
                startDialogue {
                    chatPlayer(
                        neutral,
                        "Err, this doesn't look good. I'd better tell Lord Shayzien.",
                    )
                }
            }
        }
    }
}
