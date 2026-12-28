package org.rsmod.api.combat.manager.bolts

public enum class BoltEffectType(public val key: String) {
    Opal("opal"),
    Jade("jade"),
    Pearl("pearl"),
    Topaz("topaz"),
    Sapphire("sapphire"),
    Emerald("emerald"),
    Ruby("ruby"),
    Diamond("diamond"),
    Dragonstone("dragonstone"),
    Onyx("onyx");

    /** Rolls its chance and applies regardless of whether the shot passed its accuracy roll. */
    public val ignoresAccuracy: Boolean
        get() =
            when (this) {
                Opal,
                Jade,
                Pearl,
                Topaz,
                Ruby,
                Diamond -> true
                Sapphire,
                Emerald,
                Dragonstone,
                Onyx -> false
            }

    public companion object {
        public fun byKey(key: String): BoltEffectType? = entries.firstOrNull { it.key == key }
    }
}
