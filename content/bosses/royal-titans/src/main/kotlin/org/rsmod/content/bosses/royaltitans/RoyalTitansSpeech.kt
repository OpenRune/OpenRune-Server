package org.rsmod.content.bosses.royaltitans

import org.rsmod.api.random.GameRandom

internal enum class TitanAttackChoice {
    Stomp,
    Wall,
    Elementals,
}

internal object RoyalTitansSpeech {
    private val TELEPORT =
        listOf(
            "Your time is up!",
            "The real battle begins now!",
            "Let's end this fight!",
            "Time to finish this!",
            "This is no game anymore!",
            "Time to meet your end!",
            "No more holding back!",
            "You'll regret provoking me!",
        )

    private val BLAST_CHARGE =
        listOf(
            "Face the force of my fury!",
            "Time to face your doom!",
            "Time to taste my wrath!",
            "Can you withstand this power?",
            "Let's see how you handle this!",
            "Behold the power of fire!",
            "Behold the power of ice!",
            "Feel the wrath of the ice!",
            "Time to feel my flames!",
            "Prepare to be scorched!",
            "Feel the heat of my wrath!",
            "Time to see the power of ice!",
            "Tremble before the strength of ice!",
        )

    private val FLAVOR =
        listOf(
            "You can't escape me!",
            "No more running, face me now!",
            "Ready to face my power!",
            "I'm coming for you!",
            "I'll crush you now!",
            "Here I come!",
            "Time to feel the strength of fire!",
            "Time to feel the strength of ice!",
            "Time to see the power of ice!",
            "Time to feel my strength!",
        )

    private val SURVIVOR =
        listOf(
            "No more holding back! Prepare to feel my full strength!",
            "Time to show you my full strength!",
            "The time has come to show you my true power!",
            "Now, there's nothing holding me back!",
        )

    private val ICE_WORD = Regex("\\bice\\b", RegexOption.IGNORE_CASE)

    private val FIRE_WORD =
        Regex("\\b(fire|flames|scorched|heat)\\b", RegexOption.IGNORE_CASE)

    fun teleport(random: GameRandom): String = TELEPORT[random.of(TELEPORT.size)]

    fun blastCharge(element: TitanElement, random: GameRandom): String =
        pick(element, BLAST_CHARGE, random)

    fun flavor(element: TitanElement, random: GameRandom): String =
        pick(element, FLAVOR, random)

    fun survivor(random: GameRandom): String = SURVIVOR[random.of(SURVIVOR.size)]

    private fun pick(element: TitanElement, pool: List<String>, random: GameRandom): String {
        val filtered =
            if (element == TitanElement.Fire) {
                pool.filterNot { ICE_WORD.containsMatchIn(it) }
            } else {
                pool.filterNot { FIRE_WORD.containsMatchIn(it) }
            }
        return filtered[random.of(filtered.size)]
    }
}
