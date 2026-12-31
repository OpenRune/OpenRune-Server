package org.rsmod.content.skills.construction.games

/** The word of a hangman game, and which of its letters are found. */
internal class HangmanWord(private val word: String) {
    private val found = mutableSetOf<Char>()

    val shown: String
        get() = word.map { if (it in found) it else '_' }.joinToString("")

    val isSolved: Boolean
        get() = word.all(found::contains)

    /** How many wrong letters were picked. The same one counts every time. */
    var mistakes: Int = 0
        private set

    fun pick(letter: Char): Boolean {
        if (letter !in word) {
            mistakes++
            return false
        }
        found += letter
        return true
    }

    /** One letter that is not in the word makes the whole guess wrong. */
    fun guess(letters: String): Boolean {
        if (letters.isEmpty() || !letters.all(word::contains)) return false
        found += letters.toSet()
        return true
    }
}
