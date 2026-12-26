package org.rsmod.content.raids.tob.party

internal object TobPartyFormat {
    private const val FIELD = '|'
    private const val NBSP = ' '

    /** The lobby HUD's names, one per line; names keep their spaces as non-breaking ones. */
    fun hudNames(names: List<String>): String = names.joinToString("<br>") { it.replace(' ', NBSP) }

    /** `member1..member5|size|preferredSize|preferredCombat|mode|age`, as `tob_partylist_addline` reads it. */
    fun row(names: List<String>, size: Int, settings: TobPartySettings, age: Int): String =
        buildString {
            for (slot in 0 until TobParties.MAX_MEMBERS) {
                append(names.getOrNull(slot).orEmpty()).append(FIELD)
            }
            append(size).append(FIELD)
            append(settings.preferredSize).append(FIELD)
            append(settings.preferredCombat).append(FIELD)
            append(settings.mode.label).append(FIELD)
            append(age)
        }

    /** `name|combat|attack|strength|ranged|magic|defence|hitpoints|prayer|completions` */
    fun member(name: String, combat: Int, skills: List<Int>, completions: Int): String =
        buildString {
            append(name).append(FIELD).append(combat).append(FIELD)
            for (level in skills) append(level).append(FIELD)
            append(completions)
        }
}
