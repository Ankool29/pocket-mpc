package com.ankool29.pocketmpc.modele

import kotlin.math.abs
import kotlin.math.max

/** Logique du chop. Positions en fraction du son entier (0..1). Sans dépendance Android (testable). */
object Decoupe {
    const val MAX = 16

    /** Débuts de [n] régions égales entre [debut] et [fin]. */
    fun regionsEgales(n: Int, debut: Float = 0f, fin: Float = 1f): List<Float> {
        val k = n.coerceIn(1, MAX)
        return (0 until k).map { debut + (fin - debut) * it / k }
    }

    /**
     * Détecte les attaques dans [env] (énergie par bloc).
     * [sensibilite] 0 = seulement les attaques les plus fortes, 1 = toutes.
     * Le premier début est toujours [debut].
     */
    fun transitoires(env: FloatArray, sensibilite: Float, debut: Float = 0f, fin: Float = 1f, ecartMin: Int = 8): List<Float> {
        val n = env.size
        if (n < 3) return listOf(debut)
        val i0 = (debut * n).toInt().coerceIn(0, n - 2)
        val i1 = (fin * n).toInt().coerceIn(i0 + 2, n)
        val flux = FloatArray(n)
        for (i in i0 + 1 until i1) flux[i] = max(0f, env[i] - env[i - 1])
        val maxF = (i0 + 1 until i1).maxOf { flux[it] }
        if (maxF <= 0f) return listOf(debut)
        val seuil = maxF * (0.9f - 0.85f * sensibilite.coerceIn(0f, 1f))
        val candidats = (i0 + 1 until i1).filter { i ->
            flux[i] >= seuil && flux[i] >= flux[i - 1] && (i + 1 >= n || flux[i] >= flux[i + 1])
        }.sortedByDescending { flux[it] }
        val gardes = mutableListOf<Int>()
        for (c in candidats) {
            if (gardes.size >= MAX - 1) break
            if (c - i0 >= ecartMin && gardes.all { abs(it - c) >= ecartMin }) gardes.add(c)
        }
        // On coupe un bloc avant la montée d'énergie pour ne pas rogner l'attaque.
        return listOf(debut) + gardes.sorted().map { (it - 1).toFloat() / n }
    }

    /** Transforme une liste de débuts en tranches (début, fin), au plus [MAX]. */
    fun tranches(debuts: List<Float>, fin: Float): List<Pair<Float, Float>> {
        val s = debuts.distinct().sorted().filter { it < fin }.take(MAX)
        return s.mapIndexed { i, d -> d to (s.getOrNull(i + 1) ?: fin) }
    }
}
