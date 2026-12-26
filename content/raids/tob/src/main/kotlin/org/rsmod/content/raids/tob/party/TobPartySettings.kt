package org.rsmod.content.raids.tob.party

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.content.raids.party.RaidPartyRegistry

class TobPartySettings(
    var preferredSize: Int = 0,
    var preferredCombat: Int = 0,
    var mode: TobMode = TobMode.Normal,
) {
    companion object {
        const val MAX_SIZE = 5
        const val MAX_COMBAT = 126
    }
}

/** The client's mode index (`script2323`): Normal 0, Entry 1, Hard 2. */
enum class TobMode(val index: Int, val label: String, val tag: String) {
    Normal(0, "Normal", "(Normal Mode)"),
    Entry(1, "Entry", "(Entry Mode)"),
    Hard(2, "Hard", "(Hard Mode)"),
}

@Singleton
class TobParties @Inject constructor() :
    RaidPartyRegistry<TobPartySettings>(MAX_LISTED, MAX_MEMBERS) {
    companion object {
        const val MAX_LISTED = 45
        const val MAX_MEMBERS = 5
        const val MAX_APPLICANTS = 10
    }
}
