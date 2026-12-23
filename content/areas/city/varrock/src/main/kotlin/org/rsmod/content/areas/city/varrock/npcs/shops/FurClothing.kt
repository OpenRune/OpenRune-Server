package org.rsmod.content.areas.city.varrock.npcs.shops

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess

/**
 * Asyff's made-to-order clothing. Only the kebbit pieces are offered; the camouflage and big cat
 * outfits need furs from Hunter creatures that cannot be caught yet.
 */
internal object FurClothing {
    private const val FURS = 2
    private const val CANCEL = "Cancel"

    private class Garment(val name: String, val obj: String, val fur: String, val price: Int)

    private val GARMENTS =
        listOf(
            Garment("Spotted cape", "obj.hunting_light_cape", "obj.huntingbeast_speedy_fur", 400),
            Garment("Spottier cape", "obj.hunting_lighter_cape", "obj.huntingbeast_speedy2_fur", 800),
            Garment("Gloves of silence", "obj.hunting_silent_gloves", "obj.huntingbeast_silent_fur", 600),
        )

    suspend fun ProtectedAccess.chooseFurClothing() {
        val labels = GARMENTS.map { "${it.name} ($FURS furs, ${it.price} coins)" } + CANCEL
        val picked = menu("Custom Fur Clothing", hotkeys = true, choices = labels)
        val garment = GARMENTS.getOrNull(picked) ?: return
        if (inv.count(garment.fur) < FURS || inv.count("obj.coins") < garment.price) {
            mes("You need $FURS matching furs and ${garment.price} coins for that.")
            return
        }
        if (player.invExchange(mapOf(garment.fur to FURS, "obj.coins" to garment.price), garment.obj)) {
            publish(PlayerActivityEvent(player, "fur_clothing:${garment.name}"))
        }
    }
}
