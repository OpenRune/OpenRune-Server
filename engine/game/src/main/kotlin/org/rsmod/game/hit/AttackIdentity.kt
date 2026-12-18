package org.rsmod.game.hit

import java.util.concurrent.atomic.AtomicInteger
import org.rsmod.game.entity.Player

private val NEXT_ATTACK_ID = AtomicInteger()

public fun nextAttackId(): Int {
    while (true) {
        val id = NEXT_ATTACK_ID.incrementAndGet()
        if (id != 0) {
            return id
        }
    }
}

public fun Player.resolveAttackId(): Int =
    currentAttackId.takeIf { it != 0 } ?: nextAttackId()

public fun Player.startAttackId() {
    currentAttackId = nextAttackId()
}

public fun Player.clearAttackId() {
    currentAttackId = 0
}

/**
 * Every hit [this] player queues during [action] carries the same attack id, including hits queued
 * inside a weapon's own attack handler.
 */
public inline fun <T> Player.withAttackId(action: () -> T): T {
    val previous = currentAttackId
    currentAttackId = nextAttackId()
    try {
        return action()
    } finally {
        currentAttackId = previous
    }
}
