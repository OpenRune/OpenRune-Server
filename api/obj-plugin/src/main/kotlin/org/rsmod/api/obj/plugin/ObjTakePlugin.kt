package org.rsmod.api.obj.plugin

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.hook.PlayerObjTakeValidator
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.advanced.onDefaultOpObj3
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.obj.Obj
import org.rsmod.objtx.TransactionResultList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class ObjTakePlugin
@Inject
constructor(
    private val repo: ObjRepository,
    private val takeValidator: PlayerObjTakeValidator,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onDefaultOpObj3 { triggerTake(it.obj) }
    }

    private suspend fun ProtectedAccess.triggerTake(obj: Obj) {
        val type = ServerCacheManager.getItem(obj.type) ?: return
        val denial = takeValidator.validate(player, obj, type)
        if (denial != null) {
            mes(denial)
            return
        }
        val internal = type.gameval
        if (!player.hasInvSpace(obj, internal)) {
            player.mes(Constants.dm_take_invspace)
            return
        }
        player.resetAnim()
        if (player.coords != obj.coords) {
            takeFar(obj, internal)
        } else {
            soundSynth("synth.pick2")
            player.takeClose(obj, internal)
        }
    }

    private suspend fun ProtectedAccess.takeFar(obj: Obj, internal: String) {
        delay(1)
        anim("seq.human_pickuptable")
        soundSynth("synth.pick2")
        player.takeClose(obj, internal)
    }

    private fun Player.takeClose(obj: Obj, internal: String) {
        val take = transaction(obj, internal)
        if (take.failure) {
            mes(Constants.dm_take_invspace)
            return
        }
        if (!repo.del(obj, actorCharacterId = characterId)) {
            mes(Constants.dm_take_taken)
            return
        }
        take.commitAll()
    }

    private fun Player.hasInvSpace(obj: Obj, internal: String): Boolean =
        transaction(obj, internal).success

    private fun Player.transaction(obj: Obj, internal: String): TransactionResultList<InvObj> =
        invAdd(inv, internal, obj.count, autoCommit = false)
}
