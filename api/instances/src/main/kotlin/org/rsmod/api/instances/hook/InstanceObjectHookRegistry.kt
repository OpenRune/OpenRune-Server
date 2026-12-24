package org.rsmod.api.instances.hook

import jakarta.inject.Singleton
import org.rsmod.api.instances.InstanceEnterTransition
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.loc.BoundLocInfo

public typealias InstanceEnterAction = suspend ProtectedAccess.() -> Unit

public typealias InstanceObjectAction = suspend ProtectedAccess.(BoundLocInfo) -> Unit

public typealias InstanceEnterPrelude =
    suspend ProtectedAccess.(InstanceManager.Result, InstanceEnterAction) -> Unit

@Singleton
internal class InstanceObjectHookRegistry {
    private val enterOverrides = HashMap<String, InstanceObjectAction>()
    private val exitOverrides = HashMap<String, InstanceObjectAction>()
    private val exitApproach2Overrides = HashMap<String, suspend ProtectedAccess.() -> Unit>()
    private val enterTransitions = HashMap<String, InstanceEnterTransition>()
    private val enterPreludes = HashMap<String, InstanceEnterPrelude>()

    fun registerEnter(key: String, action: InstanceObjectAction) {
        enterOverrides[key] = action
    }

    fun registerExit(key: String, action: InstanceObjectAction) {
        exitOverrides[key] = action
    }

    fun registerExitApproach2(key: String, action: suspend ProtectedAccess.() -> Unit) {
        exitApproach2Overrides[key] = action
    }

    fun registerEnterTransition(key: String, transition: InstanceEnterTransition) {
        enterTransitions[key] = transition
    }

    fun registerEnterPrelude(key: String, action: InstanceEnterPrelude) {
        enterPreludes[key] = action
    }

    fun getEnter(key: String): InstanceObjectAction? = enterOverrides[key]
    fun getExit(key: String): InstanceObjectAction? = exitOverrides[key]
    fun getExitApproach2(key: String): (suspend ProtectedAccess.() -> Unit)? =
        exitApproach2Overrides[key]
    fun getEnterTransition(key: String): InstanceEnterTransition? = enterTransitions[key]
    fun getEnterPrelude(key: String): InstanceEnterPrelude? = enterPreludes[key]
}
