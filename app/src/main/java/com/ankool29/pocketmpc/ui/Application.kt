package com.ankool29.pocketmpc.ui

import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.mutableLongStateOf
import com.ankool29.pocketmpc.modele.Quantif
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ankool29.pocketmpc.audio.Moteur
import com.ankool29.pocketmpc.modele.Decoupe
import com.ankool29.pocketmpc.modele.Projet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class EtatUi {
    var banque by mutableIntStateOf(0)
    var padChoisi by mutableIntStateOf(0)
    var fullLevel by mutableStateOf(false)
    var onglet by mutableIntStateOf(0)
    val allumes = mutableStateListOf(*Array(16) { false })
    var lecture by mutableStateOf(false)
    var enregistrement by mutableStateOf(false)
    var tick by mutableLongStateOf(0L)
    var noteRepeat by mutableStateOf(false)
    var repeatGrille by mutableIntStateOf(24)
    var niveaux by mutableIntStateOf(0) // 16 Levels : 0 = non, 1 = vélocité, 2 = accord
    var source16 by mutableIntStateOf(0)
    var octave16 by mutableIntStateOf(0)
}

private val Orange = Color(0xFFFF7A1A)
private val FondPad = Color(0xFF2A2C31)
private val FondPadVide = Color(0xFF1C1D21)
private const val LETTRES = "ABCD"

@Composable
fun Application(projet: Projet) {
    val etat = remember { EtatUi() }
    // Suit la tête de lecture et récupère les frappes enregistrées.
    LaunchedEffect(Unit) {
        while (true) {
            val pos = Moteur.position()
            etat.tick = pos[0]
            etat.lecture = pos[2] == 1L
            val frappes = Moteur.lireEnregistrements()
            if (frappes.isNotEmpty()) {
                val latence = Moteur.latenceMs().coerceAtLeast(0f)
                val decalage = (latence * projet.sequence.bpm * Quantif.PPQN / 60000f).roundToInt()
                projet.integrerEnregistrements(frappes, decalage, etat.repeatGrille)
            }
            delay(25)
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        EnTete(etat)
        Spacer(Modifier.height(8.dp))
        Transport(projet, etat)
        Spacer(Modifier.height(8.dp))
        BarreBanques(etat)
        Spacer(Modifier.height(8.dp))
        TabRow(selectedTabIndex = etat.onglet, containerColor = Color.Transparent) {
            listOf("Pads", "Séq.", "Édition", "Chop").forEachIndexed { i, t ->
                Tab(selected = etat.onglet == i, onClick = { etat.onglet = i }, text = { Text(t) })
            }
        }
        Spacer(Modifier.height(12.dp))
        when (etat.onglet) {
            0 -> EcranPads(projet, etat)
            1 -> EcranSequence(projet, etat)
            2 -> EcranEdition(projet, etat)
            else -> EcranChop(projet, etat)
        }
    }
}

// ---------- Transport ----------

private val Rouge = Color(0xFFE53935)

@Composable
private fun Transport(projet: Projet, etat: EtatUi) {
    projet.versionSeq // relit le tempo à chaque modification
    val s = projet.sequence
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = {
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
            },
            colors = ButtonDefaults.buttonColors(containerColor = if (etat.enregistrement) Rouge else FondPad, contentColor = Color.White),
        ) { Text("● REC") }
        Button(
            onClick = {
                if (etat.lecture) {
                    Moteur.arreterLecture()
                    etat.lecture = false
                    etat.enregistrement = false
                    Moteur.definirEnregistrement(false)
                } else {
                    Moteur.demarrerLecture(false)
                    etat.lecture = true
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = if (etat.lecture) Orange else FondPad, contentColor = if (etat.lecture) Color.Black else Color.White),
        ) { Text(if (etat.lecture) "■ STOP" else "▶ PLAY") }
        val t = etat.tick
        Text(
            when {
                !etat.lecture -> "1.1"
                t < 0 -> "Décompte"
                else -> "${t / Quantif.TICKS_MESURE + 1}.${t % Quantif.TICKS_MESURE / Quantif.PPQN + 1}"
            },
            fontWeight = FontWeight.Bold, fontSize = 18.sp,
            color = if (etat.enregistrement) Rouge else Color.White,
        )
        Spacer(Modifier.weight(1f))
        Text("${s.bpm.roundToInt()} BPM", color = Color.Gray, fontSize = 13.sp)
    }
}

// ---------- Séquence ----------

@Composable
private fun EcranSequence(projet: Projet, etat: EtatUi) {
    projet.versionSeq // relit la séquence à chaque modification
    val s = projet.sequence
    val pad = etat.padChoisi
    var page by remember { mutableIntStateOf(0) }
    if (page >= s.mesures) page = 0
    val taps = remember { mutableListOf<Long>() }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Tempo", Modifier.weight(1f))
            OutlinedButton(
                onClick = { projet.modifierSequence { bpm = (bpm - 1).coerceAtLeast(40f) } },
                contentPadding = PaddingValues(0.dp), modifier = Modifier.width(44.dp),
            ) { Text("−") }
            Text("${s.bpm.roundToInt()} BPM", fontWeight = FontWeight.Bold)
            OutlinedButton(
                onClick = { projet.modifierSequence { bpm = (bpm + 1).coerceAtMost(240f) } },
                contentPadding = PaddingValues(0.dp), modifier = Modifier.width(44.dp),
            ) { Text("+") }
            Button(onClick = {
                val maintenant = System.nanoTime()
                if (taps.isNotEmpty() && maintenant - taps.last() > 2_000_000_000L) taps.clear()
                taps.add(maintenant)
                if (taps.size > 5) taps.removeAt(0)
                if (taps.size >= 2) {
                    val ecart = (taps.last() - taps.first()) / (taps.size - 1) / 1e9
                    projet.modifierSequence { bpm = (60.0 / ecart).toFloat().coerceIn(40f, 240f).roundToInt().toFloat() }
                }
            }) { Text("Tap") }
        }
        Slider(value = s.bpm, onValueChange = { v -> projet.modifierSequence { bpm = v.roundToInt().toFloat() } }, valueRange = 40f..240f)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Mesures")
            for (m in listOf(1, 2, 4, 8)) FilterChip(selected = s.mesures == m, onClick = { projet.modifierSequence { mesures = m } }, label = { Text("$m") })
        }
        Text("Timing Correct (quantification)")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((g, nom) in Quantif.GRILLES) FilterChip(selected = s.grille == g, onClick = { projet.modifierSequence { grille = g } }, label = { Text(nom) })
        }
        Curseur("Swing", s.swing.toFloat(), 50f..75f, "${s.swing} %", pas = 24) { v -> projet.modifierSequence { swing = v.roundToInt() } }
        Text(
            "Le swing retarde les contretemps en double croches (en croches si Timing Correct est en 1/8). " +
                "Il s'applique en direct à toute la séquence.",
            color = Color.Gray, fontSize = 12.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = s.metronome, onClick = { projet.modifierSequence { metronome = !metronome } }, label = { Text("Métronome") })
            FilterChip(selected = s.decompte, onClick = { projet.modifierSequence { decompte = !decompte } }, label = { Text("Décompte avant REC") })
        }

        Spacer(Modifier.height(4.dp))
        Text("Pas à pas : pad ${Projet.nomPad(pad)} (${projet.pads[pad].nom.ifBlank { "vide" }})", fontWeight = FontWeight.Bold)
        if (s.mesures > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (m in 0 until s.mesures) FilterChip(selected = page == m, onClick = { page = m }, label = { Text("Mesure ${m + 1}") })
            }
        }
        val pasCourant = if (etat.lecture && etat.tick >= 0) (etat.tick / Quantif.PAS).toInt() - page * 16 else -1
        for (ligne in 0 until 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0 until 8) {
                    val k = ligne * 8 + i
                    val pas = page * 16 + k
                    val actif = s.pasActif(pad, pas)
                    val forme = RoundedCornerShape(6.dp)
                    Box(
                        Modifier.weight(1f).aspectRatio(0.8f).clip(forme)
                            .background(if (actif) Orange else if (k % 4 == 0) Color(0xFF3A3C43) else FondPad)
                            .border(2.dp, if (k == pasCourant) Color.White else Color.Transparent, forme)
                            .clickable { if (projet.basculerPas(pad, pas)) Moteur.jouer(pad, 0.8f) },
                        contentAlignment = Alignment.Center,
                    ) { Text("${k + 1}", fontSize = 11.sp, color = if (actif) Color.Black else Color.Gray) }
                }
            }
        }
        Text("Tape une case pour ajouter ou retirer un coup. Pour changer de pad, frappe-le dans l'onglet Pads.", color = Color.Gray, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { projet.modifierSequence(memoriser = true) { quantifierTout() } }) { Text("Quantifier tout") }
            OutlinedButton(onClick = { projet.annuler() }, enabled = projet.peutAnnuler) { Text("Annuler") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { projet.modifierSequence(memoriser = true) { effacerPad(pad) } }) { Text("Effacer ${Projet.nomPad(pad)}") }
            TextButton(onClick = { projet.modifierSequence(memoriser = true) { effacerTout() } }) { Text("Tout effacer") }
        }
        Text("${s.notes.size} coups dans la séquence.", color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
private fun EnTete(etat: EtatUi) {
    var latence by remember { mutableFloatStateOf(-1f) }
    LaunchedEffect(Unit) {
        while (true) {
            latence = Moteur.latenceMs()
            delay(2000)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("POCKET MPC", color = Orange, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.weight(1f))
        Text(if (latence >= 0) "Latence ${latence.roundToInt()} ms" else "Audio…", color = Color.Gray, fontSize = 12.sp)
        Spacer(Modifier.width(8.dp))
        FilterChip(selected = etat.fullLevel, onClick = { etat.fullLevel = !etat.fullLevel }, label = { Text("Full Level") })
    }
}

@Composable
private fun BarreBanques(etat: EtatUi) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Banque", color = Color.Gray, fontSize = 13.sp)
        for (b in 0 until 4) {
            val choisi = etat.banque == b
            Button(
                onClick = { etat.banque = b },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (choisi) Orange else FondPad,
                    contentColor = if (choisi) Color.Black else Color.White,
                ),
            ) { Text(LETTRES[b].toString(), fontWeight = FontWeight.Bold) }
        }
    }
}

// ---------- Pads ----------

@Composable
private fun EcranPads(projet: Projet, etat: EtatUi) {
    Column {
        ModesPads(etat)
        Spacer(Modifier.height(6.dp))
        GrillePads(projet, etat, Modifier.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.height(12.dp))
        val p = etat.padChoisi
        if (etat.niveaux != 0) {
            Text(
                "16 Levels (${if (etat.niveaux == 1) "vélocité" else "accord"}) sur ${Projet.nomPad(etat.source16)} : " +
                    projet.pads[etat.source16].nom.ifBlank { "vide" },
                color = Orange,
            )
        } else {
            Text("Pad ${Projet.nomPad(p)} : ${projet.pads[p].nom.ifBlank { "vide" }}", color = Color.LightGray)
        }
        Text(
            if (etat.fullLevel) "Full Level : chaque coup est joué à fond."
            else "Vélocité : frappe le haut d'un pad pour un coup fort, le bas pour un coup doux.",
            color = Color.Gray, fontSize = 12.sp,
        )
    }
}

/** Boutons Note Repeat et 16 Levels, au-dessus des pads. */
@Composable
private fun ModesPads(etat: EtatUi) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = etat.noteRepeat,
            onClick = {
                etat.noteRepeat = !etat.noteRepeat
                if (!etat.noteRepeat) for (v in 0 until 10) Moteur.repeatFin(v)
            },
            label = { Text("Note Repeat") },
        )
        if (etat.noteRepeat) {
            for ((g, nom) in listOf(96 to "1/4", 48 to "1/8", 32 to "1/8T", 24 to "1/16", 16 to "1/16T", 12 to "1/32")) {
                FilterChip(selected = etat.repeatGrille == g, onClick = { etat.repeatGrille = g; Moteur.definirRepeat(g) }, label = { Text(nom) })
            }
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = etat.niveaux != 0,
            onClick = {
                if (etat.niveaux == 0) {
                    etat.source16 = etat.padChoisi // le pad choisi devient la source
                    etat.niveaux = 1
                } else {
                    etat.niveaux = 0
                }
            },
            label = { Text("16 Levels") },
        )
        if (etat.niveaux != 0) {
            FilterChip(selected = etat.niveaux == 1, onClick = { etat.niveaux = 1 }, label = { Text("Vélocité") })
            FilterChip(selected = etat.niveaux == 2, onClick = { etat.niveaux = 2 }, label = { Text("Accord") })
            if (etat.niveaux == 2) {
                OutlinedButton(
                    onClick = { etat.octave16 = (etat.octave16 - 1).coerceAtLeast(-2) },
                    contentPadding = PaddingValues(0.dp), modifier = Modifier.width(40.dp),
                ) { Text("−") }
                Text("Oct. ${etat.octave16}")
                OutlinedButton(
                    onClick = { etat.octave16 = (etat.octave16 + 1).coerceAtMost(2) },
                    contentPadding = PaddingValues(0.dp), modifier = Modifier.width(40.dp),
                ) { Text("+") }
            }
        }
    }
}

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
                            c.consume()
                        } else if (!c.pressed && c.previousPressed) {
                            val id = c.id.value
                            doigts.remove(id)?.let { Moteur.relacher(it) }
                            voies.remove(id)?.let { Moteur.repeatFin(it) }
                            locaux.remove(id)?.let { etat.allumes[it] = false }
                            c.consume()
                        }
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
                    val etiquette = when (etat.niveaux) {
                        1 -> "Vél. ${(local + 1) * 100 / 16} %"
                        2 -> "%+d".format(local + 12 * etat.octave16)
                        else -> info.nom
                    }
                    val choisi = etat.padChoisi == pad
                    val forme = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.weight(1f).fillMaxHeight().padding(4.dp).clip(forme)
                            .background(if (allume) Orange else if (info.source != null) FondPad else FondPadVide)
                            .border(2.dp, if (choisi) Orange else Color.Transparent, forme)
                            .padding(6.dp),
                    ) {
                        Text("${local + 1}", fontSize = 11.sp, color = if (allume) Color.Black else Color.Gray)
                        Text(
                            etiquette, fontSize = 11.sp, maxLines = 2,
                            color = if (allume) Color.Black else Color.White,
                            modifier = Modifier.align(Alignment.BottomStart),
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
    Canvas(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1A1B1F)).then(gestes)) {
        val n = pics.size / 2
        if (n == 0) return@Canvas
        val w = size.width
        val h = size.height
        val milieu = h / 2
        val largeur = w / n
        for (i in 0 until n) {
            val x = i * largeur + largeur / 2
            drawLine(Color(0xFF4FC3F7), Offset(x, milieu - pics[2 * i + 1] * milieu * 0.95f), Offset(x, milieu - pics[2 * i] * milieu * 0.95f + 1f), maxOf(1f, largeur * 0.8f))
        }
        drawRect(Color.Black.copy(alpha = 0.55f), Offset.Zero, Size(debut * w, h))
        drawRect(Color.Black.copy(alpha = 0.55f), Offset(fin * w, 0f), Size((1f - fin) * w, h))
        for (m in marqueurs) drawLine(Color(0xFFFFD54F), Offset(m * w, 0f), Offset(m * w, h), 3f)
        drawLine(Color(0xFF66BB6A), Offset(debut * w, 0f), Offset(debut * w, h), 5f)
        drawLine(Color(0xFFEF5350), Offset(fin * w, 0f), Offset(fin * w, h), 5f)
    }
}

@Composable
private fun Curseur(titre: String, valeur: Float, plage: ClosedFloatingPointRange<Float>, texte: String, pas: Int = 0, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(titre)
            Spacer(Modifier.weight(1f))
            Text(texte, color = Color.Gray)
        }
        Slider(value = valeur, onValueChange = onChange, valueRange = plage, steps = pas)
    }
}

// ---------- Édition ----------

@Composable
private fun EcranEdition(projet: Projet, etat: EtatUi) {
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
    var volume by remember(pad, v) { mutableFloatStateOf(Moteur.lire(pad, Moteur.VOLUME)) }
    var pan by remember(pad, v) { mutableFloatStateOf(Moteur.lire(pad, Moteur.PAN)) }
    var accord by remember(pad, v) { mutableFloatStateOf(Moteur.lire(pad, Moteur.ACCORD)) }
    var mode by remember(pad, v) { mutableIntStateOf(Moteur.lire(pad, Moteur.MODE).roundToInt()) }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pad ${Projet.nomPad(pad)} : ${projet.pads[pad].nom.ifBlank { "vide" }}", fontWeight = FontWeight.Bold)
        Text("Durée : %.2f s. Tape un pad dans l'onglet Pads pour le choisir.".format(Moteur.duree(pad)), color = Color.Gray, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { lanceur.launch(arrayOf("audio/*")) }, enabled = !chargement) {
                Text(if (chargement) "Chargement…" else "Charger un son")
            }
            OutlinedButton(onClick = { Moteur.jouer(pad, 1f) }) { Text("Écouter") }
            TextButton(onClick = { projet.vider(pad) }) { Text("Vider") }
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
        Text("Glisse le début (vert) ou la fin (rouge) ; le son est rejoué quand tu lâches.", color = Color.Gray, fontSize = 12.sp)
        Curseur("Volume", volume, 0f..1.5f, "${(volume * 100).roundToInt()} %") { volume = it; Moteur.regler(pad, Moteur.VOLUME, it) }
        val texteePan = when {
            abs(pan) < 0.02f -> "Centre"
            pan < 0 -> "Gauche ${(-pan * 100).roundToInt()} %"
            else -> "Droite ${(pan * 100).roundToInt()} %"
        }
        Curseur("Panoramique", pan, -1f..1f, texteePan) { pan = it; Moteur.regler(pad, Moteur.PAN, it) }
        Curseur("Accord", accord, -24f..24f, "%+d demi-tons".format(accord.roundToInt()), pas = 47) {
            accord = it.roundToInt().toFloat(); Moteur.regler(pad, Moteur.ACCORD, accord)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Lecture")
            FilterChip(selected = mode == 0, onClick = { mode = 0; Moteur.regler(pad, Moteur.MODE, 0f) }, label = { Text("One-shot") })
            FilterChip(selected = mode == 1, onClick = { mode = 1; Moteur.regler(pad, Moteur.MODE, 1f) }, label = { Text("Note-on") })
        }
        Text(
            if (mode == 0) "One-shot : le son se joue en entier." else "Note-on : le son s'arrête quand tu lèves le doigt.",
            color = Color.Gray, fontSize = 12.sp,
        )
    }
}

// ---------- Chop ----------

@Composable
private fun EcranChop(projet: Projet, etat: EtatUi) {
    val pad = etat.padChoisi
    val v = projet.version
    if (projet.pads[pad].source == null) {
        Text("Choisis d'abord un pad qui contient un son (onglet Pads).", color = Color.Gray)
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

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Découpe de ${Projet.nomPad(pad)} : ${projet.pads[pad].nom}", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Transitoires", "Régions", "Manuel").forEachIndexed { i, t ->
                FilterChip(selected = mode == i, onClick = { mode = i }, label = { Text(t) })
            }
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
            0 -> Curseur("Sensibilité", sensibilite, 0f..1f, "${(sensibilite * 100).roundToInt()} %") { sensibilite = it }
            1 -> Curseur("Nombre de régions", nbRegions, 2f..16f, "${nbRegions.roundToInt()}", pas = 13) { nbRegions = it }
            else -> Text("Tape sur la forme d'onde pour ajouter une coupe, appui long pour retirer la plus proche.", color = Color.Gray, fontSize = 12.sp)
        }
        Text("${tranches.size} tranches : tape un numéro pour l'écouter.")
        tranches.chunked(4).forEachIndexed { ligne, groupe ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                groupe.forEachIndexed { j, (a, b) ->
                    OutlinedButton(
                        onClick = { Moteur.jouerTranche(pad, 1f, a, b) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(0.dp),
                    ) { Text("${ligne * 4 + j + 1}") }
                }
                repeat(4 - groupe.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Vers la banque")
            for (b in 0 until 4) FilterChip(selected = banqueCible == b, onClick = { banqueCible = b }, label = { Text(LETTRES[b].toString()) })
        }
        Button(
            onClick = {
                projet.decouperVers(pad, tranches, banqueCible)
                etat.banque = banqueCible
                etat.onglet = 0 // retour aux pads
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Créer ${tranches.size} pads dans la banque ${LETTRES[banqueCible]}") }
        Text("Les pads ${LETTRES[banqueCible]}1 à ${LETTRES[banqueCible]}${tranches.size} seront remplacés.", color = Color.Gray, fontSize = 12.sp)
    }
}
