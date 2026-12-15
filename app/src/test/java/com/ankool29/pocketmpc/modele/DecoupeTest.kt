package com.ankool29.pocketmpc.modele

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp

class DecoupeTest {
    @Test
    fun regionsEgales() {
        assertEquals(listOf(0f, 0.25f, 0.5f, 0.75f), Decoupe.regionsEgales(4))
        assertEquals(16, Decoupe.regionsEgales(40).size)
        assertEquals(listOf(0.5f, 0.75f), Decoupe.regionsEgales(2, 0.5f, 1f))
    }

    @Test
    fun transitoiresTrouveLesQuatreCoups() {
        val coups = listOf(100, 300, 500, 700)
        val env = FloatArray(1024) { i ->
            coups.filter { it <= i }.sumOf { exp(-(i - it) / 20.0) }.toFloat()
        }
        val debuts = Decoupe.transitoires(env, 0.5f)
        assertEquals(5, debuts.size)
        assertEquals(0f, debuts[0])
        coups.forEachIndexed { k, c -> assertEquals((c - 1) / 1024f, debuts[k + 1], 0.002f) }
    }

    @Test
    fun transitoiresSurSilence() {
        assertEquals(listOf(0.2f), Decoupe.transitoires(FloatArray(512), 1f, 0.2f, 0.8f))
    }

    @Test
    fun tranches() {
        val t = Decoupe.tranches(listOf(0.5f, 0f, 0.25f, 0.25f), 1f)
        assertEquals(listOf(0f to 0.25f, 0.25f to 0.5f, 0.5f to 1f), t)
        assertTrue(Decoupe.tranches(List(30) { it / 30f }, 1f).size <= Decoupe.MAX)
    }
}
