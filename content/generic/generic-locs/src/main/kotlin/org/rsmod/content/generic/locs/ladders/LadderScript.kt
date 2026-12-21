package org.rsmod.content.generic.locs.ladders

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.api.script.onOpContentLoc2
import org.rsmod.api.script.onOpContentLoc3
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LadderScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpContentLoc1("content.ladder_down") {
            arriveDelay()
            climbDown(it.loc, it.type)
        }
        onOpContentLoc1("content.ladder_up") {
            arriveDelay()
            climbUp(it.loc, it.type)
        }
        onOpContentLoc1("content.ladder_option") {
            arriveDelay()
            climbOption(it.loc, it.type)
        }
        onOpContentLoc2("content.ladder_option") {
            arriveDelay()
            climbUp(it.loc, it.type)
        }
        onOpContentLoc3("content.ladder_option") {
            arriveDelay()
            climbDown(it.loc, it.type)
        }
    }

    private suspend fun ProtectedAccess.climbUp(loc: BoundLocInfo, type: ObjectServerType): Unit =
        climb(loc, type, type.paramOrNull(params.translate_level) ?: 1)

    private suspend fun ProtectedAccess.climbDown(loc: BoundLocInfo, type: ObjectServerType): Unit =
        climb(loc, type, type.paramOrNull(params.translate_level) ?: -1)

    private suspend fun ProtectedAccess.climb(
        loc: BoundLocInfo,
        type: ObjectServerType,
        translateLevel: Int,
    ) {
        val landing = type.climbDest(loc, player.coords, descending = translateLevel < 0)
        val dest = landing.translateLevel(translateLevel)
        anim(type.climbAnim())
        delay(1)
        telejump(dest)
    }

    private suspend fun ProtectedAccess.climbOption(loc: BoundLocInfo, type: ObjectServerType) =
        startDialogue {
            val translate =
                choice2("Climb-up", 1, "Climb-down", -1, title = "Climb up or down the ladder?")
            val landing = type.climbDest(loc, player.coords, descending = translate < 0)
            val dest = landing.translateLevel(translate)
            anim(type.climbAnim())
            delay(2)
            telejump(dest)
        }

    private fun ObjectServerType.climbAnim(): String =
        RSCM.getReverseMapping(RSCMType.SEQ, param(params.climb_anim).id)
}
