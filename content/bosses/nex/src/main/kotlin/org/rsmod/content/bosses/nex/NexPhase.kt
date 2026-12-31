package org.rsmod.content.bosses.nex

enum class NexPhase(val key: String, val rowSymbol: String) {
    SMOKE("smoke", "dbrow.nex_phase_smoke"),
    SHADOW("shadow", "dbrow.nex_phase_shadow"),
    BLOOD("blood", "dbrow.nex_phase_blood"),
    ICE("ice", "dbrow.nex_phase_ice"),
    ZAROS("zaros", "dbrow.nex_phase_zaros");

    val next: NexPhase?
        get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun byKey(key: String): NexPhase? = entries.firstOrNull { it.key == key }
    }
}
