package com.ankool29.pocketmpc.ui

import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.log10
import kotlin.math.roundToInt

/** Pages de l'application. */
enum class Page(val titre: String) {
    PRINCIPALE(""), PADS("Pads"), TEMPO("Tempo"), PAD_EDIT("Pad Edit"), CHOP("Chop"),
    PAD_MIX("Pad Mix"), MOD("Mod"), FX("FX"), EDIT("Édit"),
}

class EtatUi {
    var page by mutableStateOf(Page.PRINCIPALE)
    var banque by mutableIntStateOf(0)
    var padLocal by mutableIntStateOf(0) // pad choisi dans la track active (0..63)
    var fullLevel by mutableStateOf(false)
    val allumes = mutableStateListOf(*Array(16) { false })
    var lecture by mutableStateOf(false)
    var enregistrement by mutableStateOf(false)
    var tick by mutableLongStateOf(0L)
    var noteRepeat by mutableStateOf(false)
    var repeatGrille by mutableIntStateOf(24)
    var niveaux by mutableIntStateOf(0) // 16 Levels : 0 = non, 1 = vélocité, 2 = accord
    var source16 by mutableIntStateOf(0)
    var octave by mutableIntStateOf(0)
    var seqJouee by mutableIntStateOf(0)
    var latence by mutableFloatStateOf(-1f)
    val vu = mutableStateListOf(*Array(Projet.NB_TRACKS) { 0f }) // niveaux affichés des vumètres
}

private const val LETTRES = "ABCD"
private val NOMS_TYPES = listOf("Drum kit", "Keygroup")

private fun pourcent(v: Float) = "${(v * 100).roundToInt()} %"
private fun Projet.padChoisi(e: EtatUi) = trackActive * Projet.PADS_PAR_TRACK + e.padLocal

@Composable
fun Application(projet: Projet) {
    val etat = remember { EtatUi() }
    // Suit la tête de lecture, les vumètres et les frappes enregistrées.
    LaunchedEffect(Unit) {
        var n = 0
        while (true) {
            val pos = Moteur.position()
            etat.tick = pos[0]
            etat.lecture = pos[2] == 1L
            etat.seqJouee = pos[3].toInt()
            if (n++ % 40 == 0) etat.latence = Moteur.latenceMs()
            val niv = Moteur.niveaux()
            for (t in niv.indices) etat.vu[t] = maxOf(niv[t], etat.vu[t] * 0.85f)
            val frappes = Moteur.lireEnregistrements()
            if (frappes.isNotEmpty()) {
                val decalage = (etat.latence.coerceAtLeast(0f) * projet.sequence.bpm * Quantif.PPQN / 60000f).roundToInt()
                projet.integrerEnregistrements(frappes, decalage, etat.repeatGrille)
            }
            delay(25)
        }
    }
    BackHandler(enabled = etat.page != Page.PRINCIPALE) {
        etat.page = if (etat.page == Page.CHOP) Page.PAD_EDIT else Page.PRINCIPALE
    }
    Column(
        Modifier.fillMaxSize().background(Couleurs.Fond).systemBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (etat.page) {
            Page.PRINCIPALE -> PagePrincipale(projet, etat)
            Page.PADS -> PagePads(projet, etat)
            else -> PageSecondaire(projet, etat)
        }
    }
}

// ---------- Page principale ----------

@Composable
private fun ColumnScope.PagePrincipale(projet: Projet, etat: EtatUi) {
    projet.versionSeq // relit nom et tempo à chaque modification
    var dialogueSeq by remember { mutableStateOf(false) }
    var dialogueTrack by remember { mutableStateOf(false) }
    val track = projet.tracks[projet.trackActive]
    val seqAffichee = if (etat.lecture) etat.seqJouee else projet.seqCourante

    // Séquence et tempo
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).clickable { dialogueSeq = true }.padding(12.dp)) {
            Titre("Séquence ${seqAffichee + 1}")
            Text(projet.nomSequence(seqAffichee), color = Couleurs.Texte, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Column(
            Modifier.clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).clickable { etat.page = Page.TEMPO }.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Titre("Tempo")
            Text("${projet.sequence.bpm.roundToInt()}", color = Couleurs.Texte, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
    }

    // Track active
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.weight(1f).clickable { dialogueTrack = true }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconeTrack(track.type, Modifier.size(44.dp))
            Column {
                Text(track.nom, color = Couleurs.Texte, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("Track ${projet.trackActive + 1}/${Projet.NB_TRACKS} · ${NOMS_TYPES[track.type]}", color = Couleurs.Texte2, fontSize = 14.sp)
            }
        }
        Bouton("◀", Modifier.width(50.dp)) { projet.trackActive = (projet.trackActive + Projet.NB_TRACKS - 1) % Projet.NB_TRACKS }
        Bouton("▶", Modifier.width(50.dp)) { projet.trackActive = (projet.trackActive + 1) % Projet.NB_TRACKS }
    }

    // Fader et vumètre à gauche, commandes de la track à droite
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FaderVumetre(
            track.volume, etat.vu[projet.trackActive],
            Modifier.width(104.dp).fillMaxHeight(),
        ) { track.volume = it; projet.appliquerMix() }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choix("MUTE", track.mute, Modifier.weight(1f).height(56.dp), couleur = Color(0xFFE0A020), taille = 14) { track.mute = !track.mute; projet.appliquerMix() }
                Choix("SOLO", track.solo, Modifier.weight(1f).height(56.dp), couleur = Color(0xFF2F8FE0), taille = 14) { track.solo = !track.solo; projet.appliquerMix() }
                Choix("REC", track.arme, Modifier.weight(1f).height(56.dp), taille = 14) { track.arme = !track.arme }
            }
            Position(etat)
            val boutons = listOf("PADS" to Page.PADS, "PAD EDIT" to Page.PAD_EDIT, "PAD MIX" to Page.PAD_MIX, "MOD" to Page.MOD, "FX" to Page.FX, "ÉDIT" to Page.EDIT)
            for (ligne in boutons.chunked(2)) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((nom, page) in ligne) {
                        Bouton(nom, Modifier.weight(1f).fillMaxHeight(), couleur = if (page == Page.PADS) Couleurs.RougeSombre else Couleurs.Pad) { etat.page = page }
                    }
                }
            }
        }
    }
    Transport(projet, etat)

    if (dialogueSeq) DialogueSequence(projet) { dialogueSeq = false }
    if (dialogueTrack) DialogueTrack(projet) { dialogueTrack = false }
}

@Composable
private fun Position(etat: EtatUi) {
    val t = etat.tick
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            when {
                !etat.lecture -> "1.1"
                t < 0 -> "– –"
                else -> "${t / Quantif.TICKS_MESURE + 1}.${t % Quantif.TICKS_MESURE / Quantif.PPQN + 1}"
            },
            color = Couleurs.Texte, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
        )
        Spacer(Modifier.weight(1f))
        Text(
            when {
                etat.enregistrement && t < 0 && etat.lecture -> "DÉCOMPTE"
                etat.enregistrement -> "● REC"
                etat.lecture -> "▶ LECTURE"
                else -> "ARRÊT"
            },
            color = if (etat.enregistrement) Couleurs.Rouge else if (etat.lecture) Couleurs.Vert else Couleurs.Texte2,
            fontSize = 15.sp, fontWeight = FontWeight.Bold,
        )
    }
}

/** Logo du type de track : batterie (drum kit) ou clavier (keygroup). */
@Composable
private fun IconeTrack(type: Int, modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(8.dp)).background(Couleurs.Pad).padding(6.dp)) {
        val w = size.width
        val h = size.height
        if (type == 0) {
            // caisse vue de face et deux baguettes
            drawOval(Couleurs.Texte, Offset(w * 0.1f, h * 0.35f), Size(w * 0.8f, h * 0.3f), style = Stroke(3f))
            drawLine(Couleurs.Texte, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.1f, h * 0.85f), 3f)
            drawLine(Couleurs.Texte, Offset(w * 0.9f, h * 0.5f), Offset(w * 0.9f, h * 0.85f), 3f)
            drawLine(Couleurs.Texte, Offset(w * 0.1f, h * 0.85f), Offset(w * 0.9f, h * 0.85f), 3f)
            drawLine(Couleurs.Rouge, Offset(w * 0.25f, h * 0.05f), Offset(w * 0.5f, h * 0.45f), 4f)
            drawLine(Couleurs.Rouge, Offset(w * 0.75f, h * 0.05f), Offset(w * 0.5f, h * 0.45f), 4f)
        } else {
            // clavier : touches blanches et noires
            drawRoundRect(Couleurs.Texte, Offset(0f, h * 0.2f), Size(w, h * 0.6f), CornerRadius(4f))
            for (k in 1 until 5) drawLine(Couleurs.Pad, Offset(w * k / 5, h * 0.2f), Offset(w * k / 5, h * 0.8f), 2f)
            for (k in listOf(1, 2, 4)) drawRect(Color.Black, Offset(w * k / 5 - w * 0.06f, h * 0.2f), Size(w * 0.12f, h * 0.35f))
        }
    }
}

/**
 * Fader de volume vertical avec vumètre. Glisser vers le haut ou le bas (toute la hauteur = toute la course),
 * double-tape pour revenir à 0 dB.
 */
@Composable
private fun FaderVumetre(volume: Float, niveau: Float, modifier: Modifier, onChange: (Float) -> Unit) {
    val max = 1.25f
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (volume <= 0.001f) "-∞" else "%+.1f".format(20 * log10(volume)), color = Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text("dB", color = Couleurs.Texte2, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        var brut by remember { mutableFloatStateOf(volume) }
        val actuel by rememberUpdatedState(volume)
        val changer by rememberUpdatedState(onChange)
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Fader
            Canvas(
                Modifier.weight(1f).fillMaxHeight()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(onDragStart = { brut = actuel }) { c, d ->
                            c.consume()
                            brut = (brut - d / size.height * max).coerceIn(0f, max)
                            changer(brut)
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { changer(1f) }) },
            ) {
                val w = size.width
                val h = size.height
                drawRoundRect(Couleurs.PadVide, Offset(w * 0.4f, 0f), Size(w * 0.2f, h), CornerRadius(6f))
                val y0 = h * (1f - 1f / max)
                drawLine(Couleurs.Texte2, Offset(0f, y0), Offset(w, y0), 2f) // repère 0 dB
                val y = h * (1f - volume / max)
                drawRoundRect(Couleurs.Texte, Offset(0f, y - 14f), Size(w, 28f), CornerRadius(6f))
                drawLine(Couleurs.Rouge, Offset(0f, y), Offset(w, y), 4f)
            }
            // Vumètre (échelle en dB, de -48 à +3)
            Canvas(Modifier.width(16.dp).fillMaxHeight()) {
                val h = size.height
                drawRect(Couleurs.PadVide, Offset.Zero, size)
                val db = if (niveau <= 0.00001f) -60f else 20 * log10(niveau)
                val frac = ((db + 48f) / 51f).coerceIn(0f, 1f)
                val segments = 24
                for (k in 0 until (frac * segments).toInt()) {
                    val couleur = when {
                        k >= segments - 2 -> Couleurs.Rouge
                        k >= segments - 6 -> Color(0xFFE0C020)
                        else -> Couleurs.Vert
                    }
                    val hs = h / segments
                    drawRect(couleur, Offset(0f, h - (k + 1) * hs + 1f), Size(size.width, hs - 2f))
                }
            }
        }
        Text("VOLUME", color = Couleurs.Texte2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DialogueSequence(projet: Projet, fermer: () -> Unit) {
    var nom by remember { mutableStateOf(projet.sequence.nom) }
    AlertDialog(
        onDismissRequest = fermer,
        containerColor = Couleurs.Panneau,
        title = { Text("Séquences", color = Couleurs.Texte) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (ligne in (0 until Projet.NB_SEQ).chunked(4)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (i in ligne) {
                            Choix(if (projet.sequences[i].notes.isNotEmpty()) "${i + 1}•" else "${i + 1}", projet.seqCourante == i, Modifier.weight(1f)) {
                                projet.changerSequence(i)
                                nom = projet.sequence.nom
                            }
                        }
                    }
                }
                Aide("• = contient des coups. Le changement se fait en fin de boucle.")
                OutlinedTextField(
                    value = nom, onValueChange = { nom = it }, singleLine = true,
                    label = { Text("Nom de la séquence ${projet.seqCourante + 1}") },
                    placeholder = { Text("Séquence ${projet.seqCourante + 1}") },
                )
            }
        },
        confirmButton = { TextButton(onClick = { projet.renommerSequence(projet.seqCourante, nom); fermer() }) { Text("OK") } },
    )
}

@Composable
private fun DialogueTrack(projet: Projet, fermer: () -> Unit) {
    AlertDialog(
        onDismissRequest = fermer,
        containerColor = Couleurs.Panneau,
        title = { Text("Tracks", color = Couleurs.Texte) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                projet.tracks.forEachIndexed { t, tr ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (projet.trackActive == t) Couleurs.RougeSombre else Couleurs.Pad)
                            .clickable { projet.trackActive = t; fermer() }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IconeTrack(tr.type, Modifier.size(32.dp))
                        Text("${t + 1}. ${tr.nom}", color = Couleurs.Texte, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (tr.mute) Text("M", color = Color(0xFFE0A020), fontWeight = FontWeight.Bold)
                        if (tr.solo) Text("S", color = Color(0xFF2F8FE0), fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Text("Fermer") } },
    )
}

// ---------- Transport (en bas de l'écran) ----------

@Composable
private fun Transport(projet: Projet, etat: EtatUi) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("● REC", Modifier.weight(1f).height(60.dp), couleur = if (etat.enregistrement) Couleurs.Rouge else Couleurs.Pad, active = !projet.modeSong) {
            val rec = !etat.enregistrement
            etat.enregistrement = rec
            Moteur.definirEnregistrement(rec)
            if (rec) {
                projet.memoriserPourAnnuler()
                if (!etat.lecture) {
                    Moteur.demarrerLecture(projet.sequence.decompte)
                    etat.lecture = true
                }
            }
        }
        Bouton("▶ PLAY", Modifier.weight(1f).height(60.dp), couleur = if (etat.lecture) Couleurs.Vert else Couleurs.Pad) {
            if (!etat.lecture) {
                Moteur.demarrerLecture(false)
                etat.lecture = true
            }
        }
        Bouton("■ STOP", Modifier.weight(1f).height(60.dp)) {
            Moteur.arreterLecture()
            etat.lecture = false
            etat.enregistrement = false
            Moteur.definirEnregistrement(false)
        }
    }
}

// ---------- Page Pads ----------

@Composable
private fun EnTete(projet: Projet, etat: EtatUi, titre: String, retour: Page = Page.PRINCIPALE) {
    val track = projet.tracks[projet.trackActive]
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Bouton("←", Modifier.width(56.dp)) { etat.page = retour }
        Text(titre.uppercase(), color = Couleurs.Texte, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        IconeTrack(track.type, Modifier.size(30.dp))
        Text(track.nom, color = Couleurs.Texte2, fontSize = 15.sp, maxLines = 1)
    }
}

@Composable
private fun ColumnScope.PagePads(projet: Projet, etat: EtatUi) {
    val keygroup = projet.tracks[projet.trackActive].type == 1
    EnTete(projet, etat, "Pads")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("FULL LEVEL", etat.fullLevel, Modifier.weight(1f), taille = 13) { etat.fullLevel = !etat.fullLevel }
        if (!keygroup) {
            Choix("16 LEVELS", etat.niveaux != 0, Modifier.weight(1f), taille = 13) {
                if (etat.niveaux == 0) {
                    etat.source16 = projet.padChoisi(etat)
                    etat.niveaux = 1
                } else {
                    etat.niveaux = 0
                }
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
    if (keygroup || etat.niveaux != 0) {
        Ligne {
            if (keygroup) {
                Text("Keygroup : le son du pad A1, joué en gamme chromatique", color = Couleurs.Texte2, fontSize = 14.sp)
            } else {
                Text("16 Levels sur ${Projet.nomPad(etat.source16)}", color = Couleurs.Texte2, fontSize = 14.sp)
                Choix("Vélocité", etat.niveaux == 1, taille = 14) { etat.niveaux = 1 }
                Choix("Accord", etat.niveaux == 2, taille = 14) { etat.niveaux = 2 }
            }
            if (keygroup || etat.niveaux == 2) {
                Bouton("−", Modifier.width(48.dp)) { etat.octave = (etat.octave - 1).coerceAtLeast(-3) }
                Text("Oct. ${etat.octave}", color = Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Bouton("+", Modifier.width(48.dp)) { etat.octave = (etat.octave + 1).coerceAtMost(3) }
            }
        }
    }
    if (!keygroup) Banques(etat)
    GrillePads(projet, etat, Modifier.fillMaxWidth().weight(1f))
    Transport(projet, etat)
}

@Composable
private fun Banques(etat: EtatUi) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("BANQUE", color = Couleurs.Texte2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        for (b in 0 until 4) Choix(LETTRES[b].toString(), etat.banque == b, Modifier.weight(1f)) { etat.banque = b }
    }
}

/** Grille 4x4 multitouch de la track active. Comme sur la MPC, le pad 1 est en bas à gauche. */
@Composable
private fun GrillePads(projet: Projet, etat: EtatUi, modifier: Modifier, jouable: Boolean = true) {
    val vue = LocalView.current
    val doigts = remember { HashMap<Long, Int>() } // doigt -> pad joué
    val locaux = remember { HashMap<Long, Int>() } // doigt -> case allumée
    val voies = remember { HashMap<Long, Int>() } // doigt -> voie de Note Repeat
    val base = projet.trackActive * Projet.PADS_PAR_TRACK
    val keygroup = projet.tracks[projet.trackActive].type == 1
    Column(
        modifier.pointerInput(jouable) {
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
                            val b = projet.trackActive * Projet.PADS_PAR_TRACK
                            val kg = projet.tracks[projet.trackActive].type == 1
                            val pad = b + etat.banque * 16 + local
                            val fy = ((c.position.y - lig * lh) / lh).coerceIn(0f, 1f)
                            val vel = if (etat.fullLevel) 1f else 1f - 0.8f * fy
                            // Keygroup : pad A1 en gamme chromatique. 16 Levels : le pad source avec 16 vélocités ou accords.
                            val (cible, v, accord) = when {
                                kg -> Triple(b, vel, (local + 12 * etat.octave).toFloat())
                                etat.niveaux == 1 -> Triple(etat.source16, (local + 1) / 16f, 0f)
                                etat.niveaux == 2 -> Triple(etat.source16, vel, (local + 12 * etat.octave).toFloat())
                                else -> Triple(pad, vel, 0f)
                            }
                            Moteur.jouerAccord(cible, v, accord) // le son part avant tout le reste
                            val id = c.id.value
                            doigts[id] = cible
                            locaux[id] = local
                            if (etat.noteRepeat && jouable) {
                                (0 until 10).firstOrNull { it !in voies.values }?.let { voie ->
                                    voies[id] = voie
                                    Moteur.repeatDebut(voie, cible, v, accord)
                                }
                            }
                            etat.allumes[local] = true
                            if (!kg && etat.niveaux == 0) etat.padLocal = pad - b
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
                    val pad = base + etat.banque * 16 + local
                    val info = projet.pads[if (keygroup) base else if (etat.niveaux != 0) etat.source16 else pad]
                    val allume = etat.allumes[local]
                    val choisi = !keygroup && etat.niveaux == 0 && projet.padChoisi(etat) == pad
                    val etiquette = when {
                        keygroup || etat.niveaux == 2 -> "%+d".format(local + 12 * etat.octave)
                        etat.niveaux == 1 -> "Vél. ${(local + 1) * 100 / 16} %"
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

// ---------- Pages secondaires ----------

@Composable
private fun ColumnScope.PageSecondaire(projet: Projet, etat: EtatUi) {
    EnTete(projet, etat, etat.page.titre, if (etat.page == Page.CHOP) Page.PAD_EDIT else Page.PRINCIPALE)
    // Les pages qui travaillent sur un pad montrent une petite grille pour le choisir.
    val avecPads = etat.page == Page.PAD_EDIT || etat.page == Page.PAD_MIX || etat.page == Page.CHOP
    Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (etat.page) {
                Page.TEMPO -> PageTempo(projet)
                Page.PAD_EDIT -> PagePadEdit(projet, etat)
                Page.CHOP -> PageChop(projet, etat)
                Page.PAD_MIX -> PagePadMix(projet, etat)
                Page.FX -> PageFx(projet)
                Page.EDIT -> PageEditTrack(projet)
                else -> Aide("Les modulations arriveront ici.")
            }
        }
    }
    if (avecPads) {
        if (projet.tracks[projet.trackActive].type == 0) Banques(etat)
        GrillePads(projet, etat, Modifier.fillMaxWidth().aspectRatio(2f), jouable = false)
    }
}

// ---------- Tempo ----------

@Composable
private fun PageTempo(projet: Projet) {
    projet.versionSeq
    val s = projet.sequence
    val taps = remember { mutableListOf<Long>() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Bouton("−", Modifier.width(64.dp).height(64.dp)) { projet.modifierSequence { bpm = (bpm - 1).coerceAtLeast(40f) } }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${s.bpm.roundToInt()}", color = Couleurs.Texte, fontSize = 52.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text("BPM · ${projet.nomSequence(projet.seqCourante)}", color = Couleurs.Texte2, fontSize = 14.sp)
        }
        Bouton("+", Modifier.width(64.dp).height(64.dp)) { projet.modifierSequence { bpm = (bpm + 1).coerceAtMost(240f) } }
    }
    Reglage("Tempo", s.bpm, 40f..240f, "${s.bpm.roundToInt()} BPM", 120f, entier = true) { v -> projet.modifierSequence { bpm = v } }
    Bouton("TAP TEMPO", Modifier.fillMaxWidth().height(64.dp), couleur = Couleurs.RougeSombre) {
        val maintenant = System.nanoTime()
        if (taps.isNotEmpty() && maintenant - taps.last() > 2_000_000_000L) taps.clear()
        taps.add(maintenant)
        if (taps.size > 5) taps.removeAt(0)
        if (taps.size >= 2) {
            val ecart = (taps.last() - taps.first()) / (taps.size - 1) / 1e9
            projet.modifierSequence { bpm = (60.0 / ecart).toFloat().coerceIn(40f, 240f).roundToInt().toFloat() }
        }
    }
    Titre("Quantification (Timing Correct)")
    Ligne { for ((g, nom) in Quantif.GRILLES) Choix(nom, s.grille == g) { projet.modifierSequence { grille = g } } }
    Reglage("Swing", s.swing.toFloat(), 50f..75f, "${s.swing} %", 50f, entier = true) { v -> projet.modifierSequence { swing = v.roundToInt() } }
    Aide("Le swing retarde les contretemps en double croches (en croches si la quantification est en 1/8), en direct. Double-tape un réglage pour le remettre par défaut.")
    Titre("Longueur de la séquence (mesures)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (m in listOf(1, 2, 4, 8)) Choix("$m", s.mesures == m, Modifier.weight(1f)) { projet.modifierSequence { mesures = m } }
    }
    Titre("Métronome")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((m, nom) in listOf(0 to "Non", 1 to "En REC", 2 to "Toujours")) Choix(nom, s.metronome == m, Modifier.weight(1f)) { projet.modifierSequence { metronome = m } }
    }
    Choix("Décompte d'une mesure avant REC", s.decompte, Modifier.fillMaxWidth()) { projet.modifierSequence { decompte = !decompte } }
}

// ---------- Forme d'onde ----------

@Composable
private fun FormeOnde(pad: Int, version: Int, debut: Float, fin: Float, marqueurs: List<Float>, gestes: Modifier) {
    val pics = remember(pad, version) { Moteur.apercu(pad, 300) }
    Canvas(Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black).then(gestes)) {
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

// ---------- Pad Edit (provisoire : reprend l'édition existante) ----------

@Composable
private fun PagePadEdit(projet: Projet, etat: EtatUi) {
    val pad = projet.padChoisi(etat)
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
    var mode by remember(pad, v) { mutableIntStateOf(Moteur.lire(pad, Moteur.MODE).roundToInt()) }

    Text("PAD ${Projet.nomPad(pad)} · ${projet.pads[pad].nom.ifBlank { "vide" }}", color = Couleurs.Texte, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    Aide("Durée %.2f s. Touche un pad en bas pour le choisir.".format(Moteur.duree(pad)))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton(if (chargement) "Chargement…" else "Charger un son", Modifier.weight(1.4f), couleur = Couleurs.RougeSombre, active = !chargement) {
            lanceur.launch(arrayOf("audio/*"))
        }
        Bouton("Chop", Modifier.weight(0.8f), active = projet.pads[pad].source != null) { etat.page = Page.CHOP }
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
    Aide("Glisse le début (vert) ou la fin (rouge) ; le son est rejoué quand tu lâches.")
    Titre("Façon de jouer")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("One-shot", mode == 0, Modifier.weight(1f)) { mode = 0; Moteur.regler(pad, Moteur.MODE, 0f) }
        Choix("Note-on", mode == 1, Modifier.weight(1f)) { mode = 1; Moteur.regler(pad, Moteur.MODE, 1f) }
    }
    Aide(if (mode == 0) "One-shot : le son se joue en entier." else "Note-on : le son s'arrête quand tu lèves le doigt.")
}

// ---------- Chop ----------

@Composable
private fun PageChop(projet: Projet, etat: EtatUi) {
    val pad = projet.padChoisi(etat)
    val v = projet.version
    if (projet.pads[pad].source == null) {
        Aide("Touche d'abord un pad qui contient un son.")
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
    Aide("Les pads ${LETTRES[banqueCible]}1 à ${LETTRES[banqueCible]}${tranches.size} de cette track seront remplacés.")
}

// ---------- Pad Mix (provisoire : réglages existants du pad) ----------

@Composable
private fun PagePadMix(projet: Projet, etat: EtatUi) {
    val pad = projet.padChoisi(etat)
    val v = projet.version
    val valeurs = remember(pad, v) { mutableStateListOf(*Array(10) { Moteur.lire(pad, it) }) }
    fun regler(p: Int, x: Float) {
        valeurs[p] = x
        Moteur.regler(pad, p, x)
    }
    Text("PAD ${Projet.nomPad(pad)} · ${projet.pads[pad].nom.ifBlank { "vide" }}", color = Couleurs.Texte, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    Reglage("Volume", valeurs[Moteur.VOLUME], 0f..1.5f, pourcent(valeurs[Moteur.VOLUME]), 1f) { regler(Moteur.VOLUME, it) }
    val pan = valeurs[Moteur.PAN]
    Reglage("Panoramique", pan, -1f..1f, if (abs(pan) < 0.02f) "Centre" else if (pan < 0) "G ${pourcent(-pan)}" else "D ${pourcent(pan)}", 0f) { regler(Moteur.PAN, it) }
    Reglage("Accord", valeurs[Moteur.ACCORD], -24f..24f, "%+d".format(valeurs[Moteur.ACCORD].roundToInt()), 0f, entier = true) { regler(Moteur.ACCORD, it) }
    val filtre = valeurs[Moteur.FILTRE]
    Reglage("Filtre", filtre, 0f..1f, if (filtre >= 0.999f) "Ouvert" else "${(20 * Math.pow(1000.0, filtre.toDouble())).roundToInt()} Hz", 1f) { regler(Moteur.FILTRE, it) }
    Reglage("Résonance", valeurs[Moteur.RESO], 0f..1f, pourcent(valeurs[Moteur.RESO]), 0f) { regler(Moteur.RESO, it) }
    Reglage("Envoi réverbe", valeurs[Moteur.ENV_REV], 0f..1f, pourcent(valeurs[Moteur.ENV_REV]), 0f) { regler(Moteur.ENV_REV, it) }
    Reglage("Envoi délai", valeurs[Moteur.ENV_DEL], 0f..1f, pourcent(valeurs[Moteur.ENV_DEL]), 0f) { regler(Moteur.ENV_DEL, it) }
    Aide("Glisse sur une barre pour régler, double-tape pour la valeur par défaut.")
}

// ---------- FX (provisoire : effets généraux et export) ----------

@Composable
private fun PageFx(projet: Projet) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var occupe by remember { mutableStateOf(false) }
    var tours by remember { mutableIntStateOf(2) }
    var banque by remember { mutableIntStateOf(0) }
    fun message(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_LONG).show()
    val lanceurWav = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        if (uri != null) {
            occupe = true
            scope.launch {
                val ok = projet.exporterWav(uri, false, tours)
                occupe = false
                message(if (ok) "Export terminé." else "Export impossible.")
            }
        }
    }
    val lanceurDossier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            occupe = true
            scope.launch {
                val n = projet.exporterBanque(uri, projet.trackActive, banque)
                occupe = false
                message("$n sons exportés.")
            }
        }
    }
    val fx = projet.fx
    Aide("Pour l'instant, ces effets sont communs à toutes les tracks.")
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
    Reglage("Volume général", fx[Moteur.FX_VOLUME], 0f..1.2f, pourcent(fx[Moteur.FX_VOLUME]), 0.8f) { projet.reglerFx(Moteur.FX_VOLUME, it) }
    Titre("Export WAV (48 kHz, 16 bits)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Boucles", color = Couleurs.Texte2, fontSize = 14.sp)
        for (t in listOf(1, 2, 4, 8)) Choix("$t", tours == t, Modifier.weight(1f)) { tours = t }
    }
    Bouton("Exporter ${projet.nomSequence(projet.seqCourante)}", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre, active = !occupe) {
        lanceurWav.launch("${projet.nomSequence(projet.seqCourante)}.wav")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Banque", color = Couleurs.Texte2, fontSize = 14.sp)
        for (b in 0 until 4) Choix(LETTRES[b].toString(), banque == b, Modifier.weight(1f)) { banque = b }
    }
    Bouton("Exporter les pads de la banque ${LETTRES[banque]}", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre, active = !occupe) {
        lanceurDossier.launch(null)
    }
    Aide(if (occupe) "Export en cours…" else "Un WAV par pad de la track active, avec ses réglages, à charger sur ta MPC One+.")
}

// ---------- Édit (paramètres de la track) ----------

@Composable
private fun PageEditTrack(projet: Projet) {
    val track = projet.tracks[projet.trackActive]
    var nom by remember(projet.trackActive) { mutableStateOf(track.nom) }
    Titre("Nom de la track")
    OutlinedTextField(
        value = nom, singleLine = true, modifier = Modifier.fillMaxWidth(),
        onValueChange = { nom = it; if (it.isNotBlank()) track.nom = it.trim() },
    )
    Titre("Type de track")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NOMS_TYPES.forEachIndexed { i, t -> Choix(t, track.type == i, Modifier.weight(1f)) { track.type = i } }
    }
    Aide(
        if (track.type == 0) "Drum kit : 64 pads (4 banques), chacun avec son propre son."
        else "Keygroup : en attendant les moteurs de synthèse, les pads jouent le son du pad A1 en gamme chromatique.",
    )
}
