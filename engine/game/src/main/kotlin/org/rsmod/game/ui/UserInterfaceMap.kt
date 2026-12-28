package org.rsmod.game.ui

import dev.openrune.ServerCacheManager
import dev.openrune.cache.filestore.definition.InterfaceType
import dev.openrune.definition.type.widget.ComponentType
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import it.unimi.dsi.fastutil.ints.Int2IntMap
import it.unimi.dsi.fastutil.ints.IntArraySet
import org.rsmod.annotations.InternalApi
import org.rsmod.game.ui.collection.ComponentEventMap
import org.rsmod.game.ui.collection.ComponentTargetMap
import org.rsmod.game.ui.collection.ComponentTranslationMap

public class UserInterfaceMap(
    public var topLevel: UserInterface = UserInterface.NULL,
    public val overlays: ComponentTargetMap = ComponentTargetMap(),
    public val modals: ComponentTargetMap = ComponentTargetMap(),
    public val events: ComponentEventMap = ComponentEventMap(),
    public val gameframe: ComponentTranslationMap = ComponentTranslationMap(),
    public val gameframeSources: ComponentTranslationMap = ComponentTranslationMap(),
    public val closeQueue: IntArraySet = IntArraySet(),
) {
    @InternalApi public var closeModal: Boolean = false

    public var frameResizable: Boolean = false

    public var clientPlatform: ClientPlatform = ClientPlatform.DESKTOP

    public var clientOs: ClientOs = ClientOs.UNKNOWN

    public var frameWidth: Int = 0
        private set

    public var frameHeight: Int = 0
        private set

    public fun queueClose(target: Component) {
        closeQueue.add(target.packed)
    }

    public fun removeQueuedCloseSub(target: ComponentType) {
        closeQueue.remove(target.packed)
    }

    public operator fun contains(type: String): Boolean {
        return containsModal(type) ||
            containsOverlay(type) ||
            containsTopLevel(type) ||
            containsGameframe(type)
    }

    public fun containsTopLevel(topLevel: InterfaceType): Boolean = this.topLevel.id == topLevel.id

    public fun containsTopLevel(topLevel: String): Boolean = this.topLevel.id == topLevel.asRSCM(RSCMType.INTERFACE)

    public fun containsOverlay(overlay: InterfaceType): Boolean =
        overlays.backing.containsValue(overlay.id)

    public fun containsOverlay(overlay: String): Boolean =
        overlays.backing.containsValue(overlay.asRSCM(RSCMType.INTERFACE))

    public fun containsModal(modal: InterfaceType): Boolean = modals.backing.containsValue(modal.id)

    public fun containsModal(modal: String): Boolean = modals.backing.containsValue(modal.asRSCM(RSCMType.INTERFACE))

    public fun containsGameframe(type: String): Boolean =
        gameframe.backing.containsValue(type.asRSCM(RSCMType.INTERFACE))

    public fun getOverlay(key: ComponentType): Component = overlays.backing.get(key)

    public fun getOverlayOrNull(key: ComponentType): Component? = getOverlay(key).orNull()

    public fun getModal(key: ComponentType): Component = modals.backing.get(key)

    public fun getModalOrNull(key: String): Component? = getModal(ServerCacheManager.fromComponent(key)).orNull()

    public fun getGameframe(key: ComponentType): Component = gameframe.backing.get(key)

    public fun getGameframeOrNull(key: ComponentType): Component? = getGameframe(key).orNull()

    public fun hasEvent(component: ComponentType, slot: Int, event: IfEvent): Boolean {
        val events = events[component, slot]
        return (events and event.bitmask) != 0L
    }

    private fun Component.orNull(): Component? = if (this == Component.NULL) null else this

    private fun Int2IntMap.get(key: ComponentType): Component {
        val packed = getOrDefault(key.packed, null) ?: return Component.NULL
        return Component(packed)
    }

    public fun setWindowStatus(width: Int, height: Int, resizable: Boolean) {
        this.frameWidth = width
        this.frameHeight = height
        this.frameResizable = resizable
    }
}
