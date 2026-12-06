package de.example.sudoku.logic.murdoku.generator

/**
 * Deterministischer, seedbarer Zufallszahlengenerator (Splitmix64).
 * Gleicher Seed ⇒ gleiche Zahlenfolge ⇒ reproduzierbare Level.
 */
internal class MurdokuRng(seed: Long) {

    private var state: Long = seed

    fun nextLong(): Long {
        // Splitmix64-Konstanten als signed Long (Hex-Werte > Long.MAX_VALUE)
        state += -7046029254386353131L
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    /** Int in [0, bound). */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        return ((nextLong() and Long.MAX_VALUE) % bound).toInt()
    }

    /** Float in [0, 1). */
    fun nextDouble(): Double = (nextLong() ushr 11) * (1.0 / (1L shl 53))

    fun chance(probability: Double): Boolean = nextDouble() < probability

    fun <T> pick(items: List<T>): T = items[nextInt(items.size)]

    /** Fisher-Yates-Shuffle (in place). */
    fun <T> shuffle(items: MutableList<T>): MutableList<T> {
        for (i in items.indices.reversed()) {
            val j = nextInt(i + 1)
            val tmp = items[i]
            items[i] = items[j]
            items[j] = tmp
        }
        return items
    }

    fun <T> shuffled(items: List<T>): List<T> = shuffle(items.toMutableList())
}
