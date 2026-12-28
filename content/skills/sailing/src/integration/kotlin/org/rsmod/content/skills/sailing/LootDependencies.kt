package org.rsmod.content.skills.sailing

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver

/** What the drop tables and loot delivery need bound in a test. */
internal class LootDependencies : AbstractModule() {
    override fun configure() {
        bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
        Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
    }
}
