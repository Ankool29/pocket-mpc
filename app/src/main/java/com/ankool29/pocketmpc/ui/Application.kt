package com.ankool29.pocketmpc.ui

import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ankool29.pocketmpc.audio.Moteur
import com.ankool29.pocketmpc.modele.Decoupe
import com.ankool29.pocketmpc.modele.Projet
import com.ankool29.pocketmpc.modele.Quantif
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class EtatUi {
    var banque by mutableIntStateOf(0)
    var padChoisi by mutableIntStateOf(0)
    var fullLevel by mutableStateOf(false)
    var panneau by mutableIntStateOf(0) // -1 : panneau masqué, pads agrandis
    val allumes = mutableStateListOf(*Array(16) { false })
    var lecture by mutableStateOf(false)
    var enregistrement by mutableStateOf(false)
    var tick by mutableLongStateOf(0L)
    var noteRepeat by mutableStateOf(false)
    var repeatGrille by mutableIntStateOf(24)
    var niveaux by mutableIntStateOf(0) // 16 Levels : 0 = non, 1 = vélocité, 2 = accord
    var source16 by mutableIntStateOf(0)
    var octave16 by mutableIntStateOf(0)
    var seqJouee by mutableIntStateOf(0)
    var etapeJouee by mutableIntStateOf(0)
    var latence by mutableFloatStateOf(-1f)
    val qlinks = mutableStateListOf(0, 1, 2, 5) // cible de chaque Q-Link (indice dans CIBLES)
}

/** Ce qu'un Q-Link peut piloter : un réglage du pad choisi, ou un effet général. */
private data class Cible(val nom: String, val param: Int, val min: Float, val max: Float, val defaut: Float, val effet: Boolean = false)

private val CIBLES = listOf(
    Cible("Filtre", Moteur.FILTRE, 0f, 1f, 1f),
    Cible("Résonance", Moteur.RESO, 0f, 1f, 0f),
    Cible("Accord", Moteur.ACCORD, -24f, 24f, 0f),
    Cible("Volume", Moteur.VOLUME, 0f, 1.5f, 1f),
    Cible("Pan", Moteur.PAN, -1f, 1f, 0f),
    Cible("Réverbe", Moteur.ENV_REV, 0f, 1f, 0f),
    Cible("Délai", Moteur.ENV_DEL, 0f, 1f, 0f),
    Cible("Début", Moteur.DEBUT, 0f, 1f, 0f),
    Cible("Retour délai", Moteur.FX_DEL_RETOUR, 0f, 0.9f, 0.35f, effet = true),
    Cible("Taille réverbe", Moteur.FX_REV_TAILLE, 0f, 1f, 0.6f, effet = true),
    Cible("Volume général", Moteur.FX_VOLUME, 0f, 1.2f, 0.8f, effet = true),
)

private const val LETTRES = "ABCD"
private val PANNEAUX = listOf("SÉQ", "SONG", "PAD", "CHOP", "FX", "Q-LINK")

private fun pourcent(v: Float) = "${(v * 100).roundToInt()} %"

@Composable
fun Application(projet: Projet) {
    val etat = remember { EtatUi() }
    // Suit la tête de lecture et récupère les frappes enregistrées.
    LaunchedEffect(Unit) {
        var n = 0
        while (true) {
            val pos = Moteur.position()
            etat.tick = pos[0]
            etat.lecture = pos[2] == 1L
            etat.seqJouee = pos[3].toInt()
            etat.etapeJouee = pos[4].toInt()
            if (n++ % 40 == 0) etat.latence = Moteur.latenceMs()
            val frappes = Moteur.lireEnregistrements()
            if (frappes.isNotEmpty()) {
                val decalage = (etat.latence.coerceAtLeast(0f) * projet.sequence.bpm * Quantif.PPQN / 60000f).roundToInt()
                projet.integrerEnregistrements(frappes, decalage, etat.repeatGrille)
            }
            delay(25)
        }
    }
    Column(
        Modifier.fillMaxSize().background(Couleurs.Fond).systemBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Ecran(projet, etat)
        Transport(projet, etat)
        Modes(etat)
        Ligne { for (i in PANNEAUX.indices) Choix(PANNEAUX[i], etat.panneau == i, taille = 13) { etat.panneau = if (etat.panneau == i) -1 else i } }
        if (etat.panneau >= 0) {
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (etat.panneau) {
                        0 -> PanneauSequence(projet, etat)
                        1 -> PanneauSong(projet, etat)
                        2 -> PanneauPad(projet, etat)
                        3 -> PanneauChop(projet, etat)
                        4 -> PanneauFx(projet)
                        else -> PanneauQLinks(projet, etat)
                    }
                }
            }
            Banques(etat)
            GrillePads(projet, etat, Modifier.fillMaxWidth().aspectRatio(1.3f))
        } else {
            Banques(etat)
            GrillePads(projet, etat, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

// ---------- Écran ----------

@Composable
private fun Ecran(projet: Projet, etat: EtatUi) {
    projet.versionSeq // relit le tempo à chaque modification
    val s = projet.sequence
    val t = etat.tick
    val position = when {
        !etat.lecture -> "1.1"
        t < 0 -> "– –"
        else -> "${t / Quantif.TICKS_MESURE + 1}.${t % Quantif.TICKS_MESURE / Quantif.PPQN + 1}"
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau)
            .border(1.dp, Couleurs.Bord, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (projet.modeSong) "SONG · ÉTAPE ${if (etat.lecture) etat.etapeJouee + 1 else 1}"
                else "SÉQUENCE ${(if (etat.lecture) etat.seqJouee else projet.seqCourante) + 1}",
                color = Couleurs.Rouge, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            Text(
                when {
                    etat.enregistrement && t < 0 && etat.lecture -> "DÉCOMPTE"
                    etat.enregistrement -> "● ENREGISTREMENT"
                    etat.lecture -> "▶ LECTURE"
                    else -> "ARRÊT"
                },
                color = if (etat.enregistrement) Couleurs.Rouge else if (etat.lecture) Couleurs.Vert else Couleurs.Texte2,
                fontSize = 14.sp, fontWeight = FontWeight.Bold,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("MESURE.TEMPS", color = Couleurs.Texte2, fontSize = 12.sp)
                Text(position, color = Couleurs.Texte, fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Spacer(Modifier.weight(1f))
            Bouton("−", Modifier.width(52.dp)) { projet.modifierSequence { bpm = (bpm - 1).coerceAtLeast(40f) } }
            Column(Modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("BPM", color = Couleurs.Texte2, fontSize = 12.sp)
                Text("${s.bpm.roundToInt()}", color = Couleurs.Texte, fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Bouton("+", Modifier.width(52.dp)) { projet.modifierSequence { bpm = (bpm + 1).coerceAtMost(240f) } }
        }
        if (etat.latence >= 0) Text("Latence audio ${etat.latence.roundToInt()} ms", color = Couleurs.Texte2, fontSize = 12.sp)
    }
}

// ---------- Transport ----------

@Composable
private fun Transport(projet: Projet, etat: EtatUi) {
    val s = projet.sequence
    val taps = remember { mutableListOf<Long>() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton(
            "● REC", Modifier.weight(1f).height(56.dp),
            couleur = if (etat.enregistrement) Couleurs.Rouge else Couleurs.Pad,
            active = !projet.modeSong, // pas d'enregistrement en mode Song
        ) {
            val rec = !etat.enregistrement
            etat.enregistrement = rec
            Moteur.definirEnregistrement(rec)
            if (rec) {
                projet.memoriserPourAnnuler()
                if (!etat.lecture) {
                    Moteur.demarrerLecture(s.decompte)
                    etat.lecture = true
                }
            }
        }
        Bouton(
            if (etat.lecture) "■ STOP" else "▶ PLAY", Modifier.weight(1f).height(56.dp),
            couleur = if (etat.lecture) Couleurs.Vert else Couleurs.Pad,
        ) {
            if (etat.lecture) {
                Moteur.arreterLecture()
                etat.lecture = false
                etat.enregistrement = false
                Moteur.definirEnregistrement(false)
            } else {
                Moteur.demarrerLecture(false)
                etat.lecture = true
            }
        }
        Bouton("TAP", Modifier.weight(0.7f).height(56.dp)) {
            val maintenant = System.nanoTime()
            if (taps.isNotEmpty() && maintenant - taps.last() > 2_000_000_000L) taps.clear()
            taps.add(maintenant)
            if (taps.size > 5) taps.removeAt(0)
            if (taps.size >= 2) {
                val ecart = (taps.last() - taps.first()) / (taps.size - 1) / 1e9
                projet.modifierSequence { bpm = (60.0 / ecart).toFloat().coerceIn(40f, 240f).roundToInt().toFloat() }
            }
        }
    }
}

// ---------- Modes : Full Level, 16 Levels, Note Repeat ----------

@Composable
private fun Modes(etat: EtatUi) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("FULL LEVEL", etat.fullLevel, Modifier.weight(1f), taille = 13) { etat.fullLevel = !etat.fullLevel }
        Choix("16 LEVELS", etat.niveaux != 0, Modifier.weight(1f), taille = 13) {
            if (etat.niveaux == 0) {
                etat.source16 = etat.padChoisi // le pad choisi devient la source
                etat.niveaux = 1
            } else {
                etat.niveaux = 0
            }
        }
        Choix("NOTE REPEAT", etat.noteRepeat, Modifier.weight(1f), taille = 13) {
            etat.noteRepeat = !etat.noteRepeat
            if (!etat.noteRepeat) for (v in 0 until 10) Moteur.repeatFin(v)
        }
    }
    if (etat.noteRepeat) {
        Ligne {
            Text("Répétition", color = Couleurs.Texte2, fontSize = 14.sp)
            for ((g, nom) in listOf(96 to "1/4", 48 to "1/8", 32 to "1/8T", 24 to "1/16", 16 to "1/16T", 12 to "1/32")) {
                Choix(nom, etat.repeatGrille == g, taille = 14) { etat.repeatGrille = g; Moteur.definirRepeat(g) }
            }
        }
    }
    if (etat.niveaux != 0) {
        Ligne {
            Text("16 Levels sur ${Projet.nomPad(etat.source16)}", color = Couleurs.Texte2, fontSize = 14.sp)
            Choix("Vélocité", etat.niveaux == 1, taille = 14) { etat.niveaux = 1 }
            Choix("Accord", etat.niveaux == 2, taille = 14) { etat.niveaux = 2 }
            if (etat.niveaux == 2) {
                Bouton("−", Modifier.width(48.dp)) { etat.octave16 = (etat.octave16 - 1).coerceAtLeast(-2) }
                Text("Oct. ${etat.octave16}", color = Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Bouton("+", Modifier.width(48.dp)) { etat.octave16 = (etat.octave16 + 1).coerceAtMost(2) }
            }
        }
    }
}

@Composable
private fun Banques(etat: EtatUi) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("BANQUE", color = Couleurs.Texte2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        for (b in 0 until 4) Choix(LETTRES[b].toString(), etat.banque == b, Modifier.weight(1f)) { etat.banque = b }
    }
}

// ---------- Pads ----------

/** Grille 4x4 multitouch. Comme sur la MPC, le pad 1 est en bas à gauche. */
@Composable
private fun GrillePads(projet: Projet, etat: EtatUi, modifier: Modifier) {
    val vue = LocalView.current
    val doigts = remember { HashMap<Long, Int>() } // doigt -> pad joué
    val locaux = remember { HashMap<Long, Int>() } // doigt -> case allumée
    val voies = remember { HashMap<Long, Int>() } // doigt -> voie de Note Repeat
    Column(
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent()
                    for (c in ev.changes) {
                        if (c.pressed && !c.previousPressed) {
                            val lw = size.width / 4f
                            val lh = size.height / 4f
                            val col = (c.position.x / lw).toInt().coerceIn(0, 3)
                            val lig = (c.position.y / lh).toInt().coerceIn(0, 3)
                            val local = (3 - lig) * 4 + col
                            val pad = etat.banque * 16 + local
                            val fy = ((c.position.y - lig * lh) / lh).coerceIn(0f, 1f)
                            val vel = if (etat.fullLevel) 1f else 1f - 0.8f * fy
                            // 16 Levels : les 16 pads jouent le pad source avec une vélocité ou un accord différent.
                            val (cible, v, accord) = when (etat.niveaux) {
                                1 -> Triple(etat.source16, (local + 1) / 16f, 0f)
                                2 -> Triple(etat.source16, vel, (local + 12 * etat.octave16).toFloat())
                                else -> Triple(pad, vel, 0f)
                            }
                            Moteur.jouerAccord(cible, v, accord) // le son part avant tout le reste
                            val id = c.id.value
                            doigts[id] = cible
                            locaux[id] = local
                            if (etat.noteRepeat) {
                                (0 until 10).firstOrNull { it !in voies.values }?.let { voie ->
                                    voies[id] = voie
                                    Moteur.repeatDebut(voie, cible, v, accord)
                                }
                            }
                            etat.allumes[local] = true
                            if (etat.niveaux == 0) etat.padChoisi = pad
                            vue.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        } else if (!c.pressed && c.previousPressed) {
                            val id = c.id.value
                            doigts.remove(id)?.let { Moteur.relacher(it) }
                            voies.remove(id)?.let { Moteur.repeatFin(it) }
                            locaux.remove(id)?.let { etat.allumes[it] = false }
                        }
                        c.consume() // un doigt qui glisse sur les pads ne fait rien défiler
                    }
                }
            }
        },
    ) {
        for (lig in 0 until 4) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (col in 0 until 4) {
                    val local = (3 - lig) * 4 + col
                    val pad = etat.banque * 16 + local
                    val info = projet.pads[if (etat.niveaux != 0) etat.source16 else pad]
                    val allume = etat.allumes[local]
                    val choisi = etat.niveaux == 0 && etat.padChoisi == pad
                    val etiquette = when (etat.niveaux) {
                        1 -> "Vél. ${(local + 1) * 100 / 16} %"
                        2 -> "%+d".format(local + 12 * etat.octave16)
                        else -> info.nom
                    }
                    val forme = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.weight(1f).fillMaxHeight().padding(4.dp).clip(forme)
                            .background(if (allume) Couleurs.Rouge else if (info.source != null) Couleurs.Pad else Couleurs.PadVide)
                            .border(2.dp, if (choisi) Color.White else Couleurs.Bord, forme)
                            .padding(6.dp),
                    ) {
                        Text("${local + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (allume) Color.White else Couleurs.Texte2)
                        Text(
                            etiquette, fontSize = 13.sp, maxLines = 2, fontWeight = FontWeight.Medium, lineHeight = 15.sp,
                            color = Couleurs.Texte, modifier = Modifier.align(Alignment.BottomStart),
                        )
                    }
                }
            }
        }
    }
}

// ---------- Forme d'onde ----------

@Composable
private fun FormeOnde(pad: Int, version: Int, debut: Float, fin: Float, marqueurs: List<Float>, gestes: Modifier) {
    val pics = remember(pad, version) { Moteur.apercu(pad, 300) }
    Canvas(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black).then(gestes)) {
        val n = pics.size / 2
        if (n == 0) return@Canvas
        val w = size.width
        val h = size.height
        val milieu = h / 2
        val largeur = w / n
        for (i in 0 until n) {
            val x = i * largeur + largeur / 2
            drawLine(Couleurs.Onde, Offset(x, milieu - pics[2 * i + 1] * milieu * 0.95f), Offset(x, milieu - pics[2 * i] * milieu * 0.95f + 1f), maxOf(1f, largeur * 0.8f))
        }
        drawRect(Color.Black.copy(alpha = 0.6f), Offset.Zero, Size(debut * w, h))
        drawRect(Color.Black.copy(alpha = 0.6f), Offset(fin * w, 0f), Size((1f - fin) * w, h))
        for (m in marqueurs) drawLine(Color(0xFFFFD54F), Offset(m * w, 0f), Offset(m * w, h), 3f)
        drawLine(Couleurs.Vert, Offset(debut * w, 0f), Offset(debut * w, h), 6f)
        drawLine(Couleurs.Rouge, Offset(fin * w, 0f), Offset(fin * w, h), 6f)
    }
}

// ---------- Panneau Séquence ----------

@Composable
private fun PanneauSequence(projet: Projet, etat: EtatUi) {
    projet.versionSeq // relit la séquence à chaque modification
    val s = projet.sequence
    val pad = etat.padChoisi
    val ctx = LocalContext.current
    var page by remember { mutableIntStateOf(0) }
    if (page >= s.mesures) page = 0

    Titre("Séquence (change en fin de boucle)")
    Ligne {
        for (i in 0 until Projet.NB_SEQ) {
            Choix(if (projet.sequences[i].notes.isNotEmpty()) "${i + 1}•" else "${i + 1}", projet.seqCourante == i) { projet.changerSequence(i) }
        }
        Bouton("Dupliquer") {
            val c = projet.dupliquerSequence()
            Toast.makeText(ctx, if (c != null) "Copiée dans la séquence ${c + 1}" else "Aucune séquence vide", Toast.LENGTH_SHORT).show()
        }
    }
    Titre("Longueur (mesures)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (m in listOf(1, 2, 4, 8)) Choix("$m", s.mesures == m, Modifier.weight(1f)) { projet.modifierSequence { mesures = m } }
    }
    Titre("Timing Correct")
    Ligne { for ((g, nom) in Quantif.GRILLES) Choix(nom, s.grille == g) { projet.modifierSequence { grille = g } } }
    Reglage("Swing", s.swing.toFloat(), 50f..75f, "${s.swing} %", 50f, entier = true) { v -> projet.modifierSequence { swing = v.roundToInt() } }
    Aide("Le swing retarde les contretemps en double croches (en croches si Timing Correct est en 1/8), en direct sur toute la séquence.")
    Titre("Métronome")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((m, nom) in listOf(0 to "Non", 1 to "En REC", 2 to "Toujours")) Choix(nom, s.metronome == m, Modifier.weight(1f)) { projet.modifierSequence { metronome = m } }
    }
    Choix("Décompte d'une mesure avant REC", s.decompte, Modifier.fillMaxWidth()) { projet.modifierSequence { decompte = !decompte } }

    Titre("Pas à pas : pad ${Projet.nomPad(pad)} (${projet.pads[pad].nom.ifBlank { "vide" }})")
    if (s.mesures > 1) Ligne { for (m in 0 until s.mesures) Choix("Mesure ${m + 1}", page == m, taille = 14) { page = m } }
    val pasCourant = if (etat.lecture && etat.tick >= 0) (etat.tick / Quantif.PAS).toInt() - page * 16 else -1
    for (ligne in 0 until 2) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 0 until 8) {
                val k = ligne * 8 + i
                val pas = page * 16 + k
                val actif = s.pasActif(pad, pas)
                val forme = RoundedCornerShape(6.dp)
                Box(
                    Modifier.weight(1f).aspectRatio(0.75f).clip(forme)
                        .background(if (actif) Couleurs.Rouge else if (k % 4 == 0) Color(0xFF45454D) else Couleurs.Pad)
                        .border(2.dp, if (k == pasCourant) Color.White else Color.Transparent, forme)
                        .clickable { if (projet.basculerPas(pad, pas)) Moteur.jouer(pad, 0.8f) },
                    contentAlignment = Alignment.Center,
                ) { Text("${k + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Couleurs.Texte) }
            }
        }
    }
    Aide("Tape une case pour ajouter ou retirer un coup. Frappe un pad pour changer de pad.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("Quantifier tout", Modifier.weight(1f)) { projet.modifierSequence(memoriser = true) { quantifierTout() } }
        Bouton("Annuler", Modifier.weight(1f), active = projet.peutAnnuler) { projet.annuler() }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("Effacer ${Projet.nomPad(pad)}", Modifier.weight(1f)) { projet.modifierSequence(memoriser = true) { effacerPad(pad) } }
        Bouton("Tout effacer", Modifier.weight(1f)) { projet.modifierSequence(memoriser = true) { effacerTout() } }
    }
    Aide("${s.notes.size} coups dans la séquence.")
}

// ---------- Panneau Song ----------

@Composable
private fun PanneauSong(projet: Projet, etat: EtatUi) {
    var choix by remember { mutableIntStateOf(0) }
    Choix(if (projet.modeSong) "MODE SONG ACTIF" else "ACTIVER LE MODE SONG", projet.modeSong, Modifier.fillMaxWidth()) { projet.basculerModeSong() }
    Aide(if (projet.modeSong) "PLAY joue les étapes dans l'ordre puis s'arrête. REC est désactivé." else "En mode Song, PLAY joue les étapes ci-dessous.")
    if (projet.song.isEmpty()) Aide("Aucune étape pour l'instant.")
    projet.song.forEachIndexed { i, (seq, rep) ->
        val enCours = projet.modeSong && etat.lecture && etat.etapeJouee == i
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (enCours) Couleurs.RougeSombre else Couleurs.Pad).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${i + 1}.", color = Couleurs.Texte2, fontSize = 15.sp)
            Text("Séquence ${seq + 1}", color = Couleurs.Texte, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Bouton("−", Modifier.width(46.dp)) { projet.changerRepetitions(i, -1) }
            Text("×$rep", color = Couleurs.Texte, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Bouton("+", Modifier.width(46.dp)) { projet.changerRepetitions(i, 1) }
            Bouton("✕", Modifier.width(46.dp)) { projet.retirerEtape(i) }
        }
    }
    Titre("Ajouter une étape")
    Ligne { for (i in 0 until Projet.NB_SEQ) Choix(if (projet.sequences[i].notes.isNotEmpty()) "${i + 1}•" else "${i + 1}", choix == i) { choix = i } }
    Bouton("Ajouter la séquence ${choix + 1}", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre) { projet.ajouterEtape(choix) }
    Aide("• = séquence qui contient des coups.")
}

// ---------- Panneau Pad (édition du son) ----------

@Composable
private fun PanneauPad(projet: Projet, etat: EtatUi) {
    val pad = etat.padChoisi
    val v = projet.version
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var chargement by remember { mutableStateOf(false) }
    val lanceur = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            chargement = true
            scope.launch {
                try {
                    projet.chargerFichier(pad, uri)
                } catch (e: Exception) {
                    Toast.makeText(ctx, "Impossible de lire ce son : ${e.message}", Toast.LENGTH_LONG).show()
                }
                chargement = false
            }
        }
    }
    val debut = remember(pad, v) { mutableFloatStateOf(Moteur.lire(pad, Moteur.DEBUT)) }
    val fin = remember(pad, v) { mutableFloatStateOf(Moteur.lire(pad, Moteur.FIN)) }
    // Valeurs affichées des réglages (relues quand on change de pad)
    val valeurs = remember(pad, v) { mutableStateListOf(*Array(10) { Moteur.lire(pad, it) }) }
    fun regler(p: Int, x: Float) {
        valeurs[p] = x
        Moteur.regler(pad, p, x)
    }

    Text("PAD ${Projet.nomPad(pad)} · ${projet.pads[pad].nom.ifBlank { "vide" }}", color = Couleurs.Texte, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    Aide("Durée %.2f s. Frappe un pad pour le choisir.".format(Moteur.duree(pad)))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton(if (chargement) "Chargement…" else "Charger un son", Modifier.weight(1.4f), couleur = Couleurs.RougeSombre, active = !chargement) {
            lanceur.launch(arrayOf("audio/*"))
        }
        Bouton("Écouter", Modifier.weight(1f)) { Moteur.jouer(pad, 1f) }
        Bouton("Vider", Modifier.weight(0.8f)) { projet.vider(pad) }
    }
    FormeOnde(
        pad, v, debut.floatValue, fin.floatValue, emptyList(),
        Modifier.pointerInput(pad, v) {
            var poignee = 0
            detectDragGestures(
                onDragStart = { o ->
                    val x = o.x / size.width
                    poignee = if (abs(x - debut.floatValue) < abs(x - fin.floatValue)) 0 else 1
                },
                onDragEnd = { Moteur.jouer(pad, 1f) },
                onDrag = { c, _ ->
                    val x = (c.position.x / size.width).coerceIn(0f, 1f)
                    if (poignee == 0) {
                        debut.floatValue = minOf(x, fin.floatValue - 0.001f).coerceAtLeast(0f)
                        Moteur.regler(pad, Moteur.DEBUT, debut.floatValue)
                    } else {
                        fin.floatValue = maxOf(x, debut.floatValue + 0.001f).coerceAtMost(1f)
                        Moteur.regler(pad, Moteur.FIN, fin.floatValue)
                    }
                    c.consume()
                },
            )
        },
    )
    Aide("Glisse le début (vert) ou la fin (rouge) ; le son est rejoué quand tu lâches. Double-tape un réglage pour le remettre à zéro.")
    Reglage("Volume", valeurs[Moteur.VOLUME], 0f..1.5f, pourcent(valeurs[Moteur.VOLUME]), 1f) { regler(Moteur.VOLUME, it) }
    val pan = valeurs[Moteur.PAN]
    Reglage("Panoramique", pan, -1f..1f, if (abs(pan) < 0.02f) "Centre" else if (pan < 0) "G ${pourcent(-pan)}" else "D ${pourcent(pan)}", 0f) { regler(Moteur.PAN, it) }
    Reglage("Accord", valeurs[Moteur.ACCORD], -24f..24f, "%+d".format(valeurs[Moteur.ACCORD].roundToInt()), 0f, entier = true) { regler(Moteur.ACCORD, it) }
    val filtre = valeurs[Moteur.FILTRE]
    Reglage("Filtre", filtre, 0f..1f, if (filtre >= 0.999f) "Ouvert" else "${(20 * Math.pow(1000.0, filtre.toDouble())).roundToInt()} Hz", 1f) { regler(Moteur.FILTRE, it) }
    Reglage("Résonance", valeurs[Moteur.RESO], 0f..1f, pourcent(valeurs[Moteur.RESO]), 0f) { regler(Moteur.RESO, it) }
    Reglage("Envoi réverbe", valeurs[Moteur.ENV_REV], 0f..1f, pourcent(valeurs[Moteur.ENV_REV]), 0f) { regler(Moteur.ENV_REV, it) }
    Reglage("Envoi délai", valeurs[Moteur.ENV_DEL], 0f..1f, pourcent(valeurs[Moteur.ENV_DEL]), 0f) { regler(Moteur.ENV_DEL, it) }
    Titre("Lecture")
    val mode = valeurs[Moteur.MODE].roundToInt()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("One-shot", mode == 0, Modifier.weight(1f)) { regler(Moteur.MODE, 0f) }
        Choix("Note-on", mode == 1, Modifier.weight(1f)) { regler(Moteur.MODE, 1f) }
    }
    Aide(if (mode == 0) "One-shot : le son se joue en entier." else "Note-on : le son s'arrête quand tu lèves le doigt.")
}

// ---------- Panneau Chop ----------

@Composable
private fun PanneauChop(projet: Projet, etat: EtatUi) {
    val pad = etat.padChoisi
    val v = projet.version
    if (projet.pads[pad].source == null) {
        Aide("Frappe d'abord un pad qui contient un son.")
        return
    }
    var mode by remember { mutableIntStateOf(0) }
    var sensibilite by remember { mutableFloatStateOf(0.5f) }
    var nbRegions by remember { mutableFloatStateOf(8f) }
    var banqueCible by remember { mutableIntStateOf((etat.banque + 1) % 4) }
    val manuels = remember(pad, v) { mutableStateListOf<Float>() }
    val env = remember(pad, v) { Moteur.enveloppe(pad, 1024) }
    val debutPad = remember(pad, v) { Moteur.lire(pad, Moteur.DEBUT) }
    val finPad = remember(pad, v) { Moteur.lire(pad, Moteur.FIN) }
    val debuts = when (mode) {
        0 -> Decoupe.transitoires(env, sensibilite, debutPad, finPad)
        1 -> Decoupe.regionsEgales(nbRegions.roundToInt(), debutPad, finPad)
        else -> listOf(debutPad) + manuels
    }
    val tranches = Decoupe.tranches(debuts, finPad)

    Text("DÉCOUPE DE ${Projet.nomPad(pad)} · ${projet.pads[pad].nom}", color = Couleurs.Texte, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Attaques", "Régions", "Manuel").forEachIndexed { i, t -> Choix(t, mode == i, Modifier.weight(1f)) { mode = i } }
    }
    FormeOnde(
        pad, v, debutPad, finPad, tranches.map { it.first },
        if (mode == 2) Modifier.pointerInput(pad, v) {
            detectTapGestures(
                onTap = { o ->
                    val x = (o.x / size.width).coerceIn(debutPad, finPad)
                    if (manuels.size < Decoupe.MAX - 1) manuels.add(x)
                },
                onLongPress = { o ->
                    val x = o.x / size.width
                    manuels.minByOrNull { abs(it - x) }?.let { manuels.remove(it) }
                },
            )
        } else Modifier,
    )
    when (mode) {
        0 -> Reglage("Sensibilité", sensibilite, 0f..1f, pourcent(sensibilite), 0.5f) { sensibilite = it }
        1 -> Reglage("Régions", nbRegions, 2f..16f, "${nbRegions.roundToInt()}", 8f, entier = true) { nbRegions = it }
        else -> Aide("Tape sur la forme d'onde pour ajouter une coupe, appui long pour retirer la plus proche.")
    }
    Titre("${tranches.size} tranches · tape pour écouter")
    tranches.chunked(4).forEachIndexed { ligne, groupe ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            groupe.forEachIndexed { j, (a, b) -> Bouton("${ligne * 4 + j + 1}", Modifier.weight(1f)) { Moteur.jouerTranche(pad, 1f, a, b) } }
            repeat(4 - groupe.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Vers", color = Couleurs.Texte2, fontSize = 14.sp)
        for (b in 0 until 4) Choix(LETTRES[b].toString(), banqueCible == b, Modifier.weight(1f)) { banqueCible = b }
    }
    Bouton("Créer ${tranches.size} pads dans la banque ${LETTRES[banqueCible]}", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre) {
        projet.decouperVers(pad, tranches, banqueCible)
        etat.banque = banqueCible
    }
    Aide("Les pads ${LETTRES[banqueCible]}1 à ${LETTRES[banqueCible]}${tranches.size} seront remplacés.")
}

// ---------- Panneau Effets et export ----------

@Composable
private fun PanneauFx(projet: Projet) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var occupe by remember { mutableStateOf(false) }
    var tours by remember { mutableIntStateOf(2) }
    var exportSong by remember { mutableStateOf(false) }
    var banque by remember { mutableIntStateOf(0) }
    fun message(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_LONG).show()
    val lanceurWav = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        if (uri != null) {
            occupe = true
            scope.launch {
                val ok = projet.exporterWav(uri, exportSong, tours)
                occupe = false
                message(if (ok) "Export terminé." else "Export impossible.")
            }
        }
    }
    val lanceurDossier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            occupe = true
            scope.launch {
                val n = projet.exporterBanque(uri, banque)
                occupe = false
                message("$n sons exportés.")
            }
        }
    }
    val fx = projet.fx
    Titre("Réverbe")
    Reglage("Taille", fx[Moteur.FX_REV_TAILLE], 0f..1f, pourcent(fx[Moteur.FX_REV_TAILLE]), 0.6f) { projet.reglerFx(Moteur.FX_REV_TAILLE, it) }
    Reglage("Amorti", fx[Moteur.FX_REV_AMORTI], 0f..1f, pourcent(fx[Moteur.FX_REV_AMORTI]), 0.5f) { projet.reglerFx(Moteur.FX_REV_AMORTI, it) }
    Titre("Délai (calé sur le tempo)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((t, nom) in listOf(96f to "1/4", 72f to "1/8.", 48f to "1/8", 24f to "1/16")) {
            Choix(nom, fx[Moteur.FX_DEL_TICKS] == t, Modifier.weight(1f)) { projet.reglerFx(Moteur.FX_DEL_TICKS, t) }
        }
    }
    Reglage("Retour", fx[Moteur.FX_DEL_RETOUR], 0f..0.9f, pourcent(fx[Moteur.FX_DEL_RETOUR]), 0.35f) { projet.reglerFx(Moteur.FX_DEL_RETOUR, it) }
    Titre("Sortie")
    Reglage("Volume général", fx[Moteur.FX_VOLUME], 0f..1.2f, pourcent(fx[Moteur.FX_VOLUME]), 0.8f) { projet.reglerFx(Moteur.FX_VOLUME, it) }
    Aide("Le dosage par pad se règle dans le panneau PAD (envois réverbe et délai).")

    Titre("Export WAV (48 kHz, 16 bits)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Boucles", color = Couleurs.Texte2, fontSize = 14.sp)
        for (t in listOf(1, 2, 4, 8)) Choix("$t", tours == t, Modifier.weight(1f)) { tours = t }
    }
    Bouton("Exporter la séquence ${projet.seqCourante + 1}", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre, active = !occupe) {
        exportSong = false
        lanceurWav.launch("Sequence ${projet.seqCourante + 1}.wav")
    }
    Bouton("Exporter le Song", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre, active = !occupe && projet.song.isNotEmpty()) {
        exportSong = true
        lanceurWav.launch("Song.wav")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Banque", color = Couleurs.Texte2, fontSize = 14.sp)
        for (b in 0 until 4) Choix(LETTRES[b].toString(), banque == b, Modifier.weight(1f)) { banque = b }
    }
    Bouton("Exporter les pads de la banque ${LETTRES[banque]}", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre, active = !occupe) {
        lanceurDossier.launch(null)
    }
    Aide(if (occupe) "Export en cours…" else "Un WAV par pad (A01, A02…), avec ses réglages, à charger sur ta MPC One+.")
}

// ---------- Panneau Q-Link ----------

/** 4 Q-Links : « Changer » choisit ce qu'ils pilotent. Ils agissent sur le pad choisi (ou la source des 16 Levels). */
@Composable
private fun PanneauQLinks(projet: Projet, etat: EtatUi) {
    val pad = if (etat.niveaux != 0) etat.source16 else etat.padChoisi
    val v = projet.version
    Aide("Pad ${Projet.nomPad(pad)} · ${projet.pads[pad].nom.ifBlank { "vide" }}. Glisse sur une barre en jouant ; double-tape pour remettre à zéro.")
    for (q in 0 until 4) {
        val cible = CIBLES[etat.qlinks[q]]
        var valeur by remember(pad, v, etat.qlinks[q]) {
            mutableFloatStateOf(if (cible.effet) projet.fx[cible.param] else Moteur.lire(pad, cible.param))
        }
        val accord = cible.param == Moteur.ACCORD && !cible.effet
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Q${q + 1}", color = Couleurs.Rouge, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.weight(1f)) {
                Reglage(
                    cible.nom, valeur.coerceIn(cible.min, cible.max), cible.min..cible.max,
                    if (accord) "%+d".format(valeur.roundToInt()) else pourcent((valeur - cible.min) / (cible.max - cible.min)),
                    cible.defaut, entier = accord,
                ) {
                    valeur = it
                    if (cible.effet) projet.reglerFx(cible.param, it) else Moteur.regler(pad, cible.param, it)
                }
            }
            Bouton("Changer") { etat.qlinks[q] = (etat.qlinks[q] + 1) % CIBLES.size }
        }
    }
}
