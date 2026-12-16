package com.ankool29.pocketmpc.modele

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SequenceurTest {
    @Test
    fun quantification() {
        assertEquals(24L, Quantif.quantifier(23, 24, 50))
        assertEquals(24L, Quantif.quantifier(35, 24, 50))
        assertEquals(48L, Quantif.quantifier(37, 24, 50))
        assertEquals(40L, Quantif.quantifier(40, 0, 50))
        assertEquals(32L, Quantif.quantifier(40, 32, 50))
        assertEquals(48L, Quantif.quantifier(50, 24, 66))
        // Frappe jouée « swinguée » (36 = contretemps à 75 %) : rangée sur le contretemps droit, pas sur le temps.
        assertEquals(24L, Quantif.quantifier(36, 24, 75))
    }

    @Test
    fun swingEnDirect() {
        assertEquals(31L, Quantif.swinguer(24, 24, 66)) // contretemps de double croche retardé
        assertEquals(48L, Quantif.swinguer(48, 24, 66)) // temps non décalé
        assertEquals(24L, Quantif.swinguer(24, 24, 50)) // 50 % = droit
        assertEquals(72L, Quantif.swinguer(48, 48, 75)) // en 1/8 : contretemps de croche
    }

    @Test
    fun frappeEnDirect() {
        val s = Sequenceur() // 2 mesures = 768 ticks, grille 1/16
        assertEquals(Note(0, 1, 1f, 0, -1), s.ajouterFrappe(10, 3, 1, 1f))
        assertEquals(Note(24, 2, 1f, 0, 3), s.ajouterFrappe(20, 3, 2, 1f)) // en avance : pas rejouée à ce tour
        assertEquals(Note(0, 3, 1f, 0, 4), s.ajouterFrappe(760, 3, 3, 1f)) // fin de boucle -> début du tour suivant
        assertEquals(Note(24, 4, 1f, 0, -1), s.ajouterFrappe(30, 0, 4, 1f, decalage = 10)) // latence retranchée
    }

    @Test
    fun noteRepeatExacte() {
        assertEquals(24L, Quantif.deswinguer(31, 24, 66))
        assertEquals(48L, Quantif.deswinguer(48, 24, 66))
        val s = Sequenceur().apply { swing = 66 }
        assertEquals(Note(24, 3, 0.9f, 12, -1, 5f), s.ajouterFrappeExacte(31, 3, 0.9f, 5f, 12))
    }

    @Test
    fun dureeAuRelachement() {
        val s = Sequenceur()
        val n = s.ajouterFrappe(0, 0, 1, 1f)
        s.relacher(48, 0, 1)
        assertEquals(48, n.longueur)
    }

    @Test
    fun pasAPas() {
        val s = Sequenceur().apply { swing = 66 }
        assertTrue(s.basculerPas(5, 1))
        assertEquals(24, s.notes.single().tick) // stockée droite, le swing s'applique à la lecture
        assertTrue(s.pasActif(5, 1))
        assertFalse(s.pasActif(5, 0))
        assertFalse(s.pasActif(5, 2))
        assertFalse(s.basculerPas(5, 1))
        assertTrue(s.notes.isEmpty())
    }

    @Test
    fun operationsDeSequence() {
        val s = Sequenceur() // 2 mesures = 768 ticks
        s.notes.add(Note(0, 1, 1f))
        s.notes.add(Note(100, 65, 1f)) // pad 1 de la track 2
        s.doublerLongueur()
        assertEquals(4, s.mesures)
        assertEquals(listOf(0, 100, 768, 868), s.notes.map { it.tick })
        s.diviserLongueur()
        assertEquals(2, s.mesures)
        s.copierCoupsTrack(1, 2)
        assertEquals(2, s.notes.count { it.pad == 129 })
        s.effacerTrack(1)
        assertTrue(s.notes.none { it.pad / 64 == 1 })
    }

    @Test
    fun quantifierTout() {
        val s = Sequenceur()
        s.notes.add(Note(23, 0, 1f))
        s.notes.add(Note(766, 0, 1f))
        s.quantifierTout()
        assertEquals(listOf(24, 0), s.notes.map { it.tick })
    }
}
