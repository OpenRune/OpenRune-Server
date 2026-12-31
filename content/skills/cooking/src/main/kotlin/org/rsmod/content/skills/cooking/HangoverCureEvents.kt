package org.rsmod.content.skills.cooking

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeldU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HangoverCureEvents : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeldU("obj.chocolate_dust", "obj.bucket_milk") {
            mix("obj.chocolate_dust", "obj.bucket_milk", "obj.chocolaty_milk", "chocolate")
        }
        onOpHeldU("obj.snape_grass", "obj.chocolaty_milk") {
            mix("obj.snape_grass", "obj.chocolaty_milk", "obj.hangover_cure", "snape grass")
        }
    }

    private suspend fun ProtectedAccess.mix(
        added: String,
        bucket: String,
        result: String,
        name: String,
    ) {
        if (!invDel(inv, added, 1, bucket, 1).success) return
        invAdd(inv, result, 1)
        objbox(result, zoom = 400, "You mix the $name into the bucket.")
    }
}
