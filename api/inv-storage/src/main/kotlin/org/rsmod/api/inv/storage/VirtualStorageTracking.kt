package org.rsmod.api.inv.storage

import java.lang.reflect.Modifier
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scan.PluginClasspathScan

public fun interface VirtualStorageMutationListener {
    public fun onMoved(player: Player, store: String, itemId: Int, delta: Int)
}

public fun interface VirtualStorageSnapshotReader {
    public fun read(player: Player): Map<Int, Int>
}

public object VirtualStorageTracking {
    @Volatile public var listener: VirtualStorageMutationListener? = null

    private val snapshots = LinkedHashMap<String, VirtualStorageSnapshotReader>()

    private val lastByCharacter = HashMap<Int, Map<String, Map<Int, Int>>>()

    private val lock = Any()

    @Volatile private var discovered = false

    public fun register(storage: VirtualStorage) {
        synchronized(lock) {
            snapshots[storage.storeName] = VirtualStorageSnapshotReader(storage::snapshot)
        }
    }

    public fun discover() {
        if (discovered) {
            return
        }
        synchronized(lock) {
            if (discovered) {
                return
            }
            val types =
                PluginClasspathScan.scan.getClassesImplementing(VirtualStorage::class.java.name)
            for (classInfo in types) {
                val clazz = classInfo.loadClass()
                if (clazz.isInterface || Modifier.isAbstract(clazz.modifiers)) {
                    continue
                }
                if (clazz.isEnum) {
                    clazz.enumConstants?.forEach { constant ->
                        registerUnlocked(constant as VirtualStorage)
                    }
                    continue
                }
                val instance = objectInstance(clazz) ?: continue
                registerUnlocked(instance)
            }
            discovered = true
        }
    }

    public fun snapshot(player: Player): Map<String, Map<Int, Int>> {
        discover()
        return readSnapshots(player)
    }

    public fun capture(player: Player) {
        val current = snapshot(player)
        synchronized(lock) {
            lastByCharacter[player.characterId] = current
        }
    }

    public fun diff(player: Player) {
        val current = snapshot(player)
        val previous: Map<String, Map<Int, Int>>
        synchronized(lock) {
            previous = lastByCharacter.put(player.characterId, current) ?: return
        }
        emitDiff(player, previous, current)
    }

    public fun forget(characterId: Int) {
        synchronized(lock) {
            lastByCharacter.remove(characterId)
        }
    }

    private fun readSnapshots(player: Player): Map<String, Map<Int, Int>> {
        val readers: List<Pair<String, VirtualStorageSnapshotReader>>
        synchronized(lock) {
            readers = snapshots.entries.map { it.key to it.value }
        }
        val containers = LinkedHashMap<String, Map<Int, Int>>()
        for ((store, reader) in readers) {
            val counts = reader.read(player).filterValues { it != 0 }
            if (counts.isNotEmpty()) {
                containers[store] = counts
            }
        }
        return containers
    }

    private fun emitDiff(
        player: Player,
        previous: Map<String, Map<Int, Int>>,
        current: Map<String, Map<Int, Int>>,
    ) {
        val stores = LinkedHashSet<String>()
        stores += previous.keys
        stores += current.keys
        for (store in stores) {
            val before = previous[store].orEmpty()
            val after = current[store].orEmpty()
            val items = LinkedHashSet<Int>()
            items += before.keys
            items += after.keys
            for (itemId in items) {
                val delta = (after[itemId] ?: 0) - (before[itemId] ?: 0)
                if (delta != 0) {
                    listener?.onMoved(player, store, itemId, delta)
                }
            }
        }
    }

    private fun registerUnlocked(storage: VirtualStorage) {
        snapshots[storage.storeName] = VirtualStorageSnapshotReader(storage::snapshot)
    }

    private fun objectInstance(clazz: Class<*>): VirtualStorage? {
        val field =
            try {
                clazz.getDeclaredField("INSTANCE")
            } catch (_: NoSuchFieldException) {
                return null
            }
        return try {
            field.trySetAccessible()
            field.get(null) as? VirtualStorage
        } catch (_: ReflectiveOperationException) {
            null
        }
    }
}
