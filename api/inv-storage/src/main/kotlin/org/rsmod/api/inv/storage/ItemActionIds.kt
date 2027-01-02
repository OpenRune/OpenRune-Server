package org.rsmod.api.inv.storage

import java.util.concurrent.atomic.AtomicLong

public object ItemActionIds {
    private val next = AtomicLong(1)

    public fun next(): Long = next.getAndIncrement()
}
