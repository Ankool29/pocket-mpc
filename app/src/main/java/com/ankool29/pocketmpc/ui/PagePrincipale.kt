package com.ankool29.pocketmpc.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.DisposableEffect
import com.ankool29.pocketmpc.audio.Decodeur
import com.ankool29.pocketmpc.modele.Bibliotheque
import com.ankool29.pocketmpc.modele.EntreeFichier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import com.ankool29.pocketmpc.modele.Note
import com.ankool29.pocketmpc.modele.Inserts
import com.ankool29.pocketmpc.modele.Mod
import com.ankool29.pocketmpc.modele.Encodeur
import com.ankool29.pocketmpc.modele.Cible
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.text.style.TextOverflow
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import androidx.core.content.ContextCompat
import com.ankool29.pocketmpc.audio.Enregistreur
import com.ankool29.pocketmpc.audio.Traitement
import com.ankool29.pocketmpc.modele.Synthe
import com.ankool29.pocketmpc.modele.Gammes
import android.app.Activity
import com.ankool29.pocketmpc.modele.Projets
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import com.ankool29.pocketmpc.modele.Ligne
import com.ankool29.pocketmpc.modele.Sequenceur
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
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

// ---------- Page principale ----------

@Composable
internal fun ColumnScope.PagePrincipale(projet: Projet, etat: EtatUi) {
    projet.versionSeq // relit nom, longueur et tempo à chaque modification
    var dialogueSeq by remember { mutableStateOf(false) }
    var dialogueTrack by remember { mutableStateOf(false) }
    var editSeq by remember { mutableStateOf(false) }
    var editTrack by remember { mutableStateOf(false) }
    val track = projet.tracks[projet.trackActive]
    val s = projet.sequence
    val seqAffichee = if (etat.lecture) etat.seqJouee else projet.seqCourante

    BarreHaut(projet, etat)

    // Séquence : nom, longueur, tempo, édition
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f).clickable { dialogueSeq = true }) {
            Text("SÉQUENCE ${seqAffichee + 1}", color = Couleurs.Rouge, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(projet.nomSequence(seqAffichee), color = Couleurs.Texte, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        MenuValeur("${s.mesures} MES.", listOf(1, 2, 4, 8, 16).map { "$it mesure${if (it > 1) "s" else ""}" to it }, actif = false) { m ->
            projet.modifierSequence { mesures = m }
        }
        Column(Modifier.clickable { etat.page = Page.TEMPO }.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("BPM", color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${s.bpm.roundToInt()}", color = Couleurs.Texte, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Bouton("✎", Modifier.width(48.dp)) { editSeq = true }
    }

    // Track : nom, type, pad choisi et sa forme d'onde
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).clickable { dialogueTrack = true }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconeTrack(track.type, Modifier.size(38.dp))
                Column {
                    Text(track.nom, color = Couleurs.Texte, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("Track ${projet.tracksActives.indexOf(projet.trackActive) + 1}/${projet.tracksActives.size} · ${NOMS_TYPES[track.type]}", color = Couleurs.Texte2, fontSize = 13.sp)
                }
            }
            Bouton("◀", Modifier.width(46.dp)) { projet.changerTrack(-1) }
            Bouton("▶", Modifier.width(46.dp)) { projet.changerTrack(1) }
            Bouton("✎", Modifier.width(46.dp)) { editTrack = true }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuValeur("VÉL. ${(track.velocite * 100).roundToInt()} %", listOf(50, 75, 100, 125, 150, 200).map { "Vélocité $it %" to it }, actif = track.velocite != 1f) {
                track.velocite = it / 100f
                projet.appliquerMix()
            }
            val lt = s.longueursTracks[projet.trackActive]
            MenuValeur(
                if (lt == 0) "LONG. SEQ" else "LONG. $lt MES.",
                listOf("Suit la séquence" to 0) + listOf(1, 2, 4, 8, 16).map { "$it mesure${if (it > 1) "s" else ""}" to it }, actif = lt != 0,
            ) { m -> projet.modifierSequence { longueursTracks[projet.trackActive] = m } }
            if (track.type == 0) Box(Modifier.weight(1f)) { SelecteurPad(projet, etat) }
        }
        ApercuPad(projet, etat)
        LigneTemps(projet, etat)
    }

    // Fader et vumètre à gauche, commandes de la track à droite
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FaderVumetre(track.volume, etat.vu[projet.trackActive], Modifier.width(96.dp).fillMaxHeight()) {
            track.volume = it
            projet.appliquerMix()
            Mod.apprendre(projet, Cible(1, projet.trackActive, 0))
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choix("MUTE", track.mute, Modifier.weight(1f).fillMaxHeight(), couleur = Color(0xFFE0A020), taille = 14) { track.mute = !track.mute; projet.appliquerMix() }
                Choix("SOLO", track.solo, Modifier.weight(1f).fillMaxHeight(), couleur = Color(0xFF2F8FE0), taille = 14) { track.solo = !track.solo; projet.appliquerMix() }
                Choix("REC", track.arme, Modifier.weight(1f).fillMaxHeight(), taille = 14) { track.arme = !track.arme }
            }
            val boutons = listOf("PADS" to Page.PADS, "FX" to Page.FX, (if (projet.tracks[projet.trackActive].type == 1) "SYNTH" to Page.SYNTH else "PAD EDIT" to Page.PAD_EDIT), "PAD MIX" to Page.PAD_MIX)
            for (ligne in boutons.chunked(2)) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((nom, page) in ligne) {
                        Bouton(nom, Modifier.weight(1f).fillMaxHeight(), couleur = if (page == Page.PADS) Couleurs.RougeSombre else Couleurs.Pad, taille = 15) { etat.page = page }
                    }
                }
            }
        }
    }
    Transport(projet, etat)

    if (dialogueSeq) DialogueSequence(projet) { dialogueSeq = false }
    if (dialogueTrack) DialogueTrack(projet) { dialogueTrack = false }
    if (editSeq) DialogueEditSequence(projet) { editSeq = false }
    if (editTrack) DialogueEditTrack(projet) { editTrack = false }
}

/** Barre du haut : compteur mesure.temps.tic, état, quantification (TC) et métronome. */
@Composable
internal fun BarreHaut(projet: Projet, etat: EtatUi) {
    val s = projet.sequence
    val t = etat.tick
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Couleurs.Pad).clickable { etat.menuOuvert = true }, contentAlignment = Alignment.Center) {
            Text("☰", color = Couleurs.Texte, fontSize = 20.sp)
        }
        Column {
            Text(
                when {
                    !etat.lecture -> "1.1.00"
                    t < 0 -> "– – –"
                    else -> "%d.%d.%02d".format(t / Quantif.TICKS_MESURE + 1, t % Quantif.TICKS_MESURE / Quantif.PPQN + 1, t % Quantif.PPQN)
                },
                color = if (etat.enregistrement) Couleurs.Rouge else if (etat.lecture) Couleurs.Vert else Couleurs.Texte,
                fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
            )
            Text(
                when {
                    etat.enregistrement && t < 0 && etat.lecture -> "DÉCOMPTE"
                    etat.enregistrement -> "● ENREGISTREMENT"
                    etat.lecture -> "▶ LECTURE"
                    else -> "ARRÊT"
                },
                color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.weight(1f))
        val nomGrille = Quantif.GRILLES.firstOrNull { it.first == s.grille }?.second ?: "?"
        MenuValeur("TC $nomGrille", Quantif.GRILLES.map { (g, nom) -> "Timing Correct $nom" to g }, actif = s.grille != 0) { g ->
            projet.modifierSequence { grille = g }
        }
        MenuValeur(
            when (s.metronome) { 0 -> "MÉTRO"; 1 -> "MÉTRO REC"; else -> "MÉTRO ●" },
            listOf("Métronome coupé" to 0, "Pendant REC et le décompte" to 1, "Toujours" to 2), actif = s.metronome != 0,
        ) { m -> projet.modifierSequence { metronome = m } }
    }
}

/** Bouton qui ouvre un menu de valeurs. */
@Composable
internal fun <T> MenuValeur(texte: String, options: List<Pair<String, T>>, actif: Boolean = true, modifier: Modifier = Modifier, choisir: (T) -> Unit) {
    var ouvert by remember { mutableStateOf(false) }
    Box(modifier) {
        Choix(texte, actif, if (modifier == Modifier) Modifier else Modifier.fillMaxWidth(), taille = 13) { ouvert = true }
        DropdownMenu(expanded = ouvert, onDismissRequest = { ouvert = false }, modifier = Modifier.background(Couleurs.Panneau)) {
            for ((nom, valeur) in options) {
                DropdownMenuItem(text = { Text(nom, color = Couleurs.Texte, fontSize = 16.sp) }, onClick = { ouvert = false; choisir(valeur) })
            }
        }
    }
}

/** Forme d'onde du pad choisi (keygroup : pad A1). Glisser déplace S/E, double-tape ouvre Pad Edit. */
@Composable
internal fun ApercuPad(projet: Projet, etat: EtatUi) {
    val keygroup = projet.tracks[projet.trackActive].type == 1
    val pad = if (keygroup) projet.trackActive * Projet.PADS_PAR_TRACK else projet.padChoisi(etat)
    val v = projet.version
    if (projet.pads[pad].source == null) {
        Box(
            Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black).clickable { etat.page = Page.PAD_EDIT },
            contentAlignment = Alignment.Center,
        ) { Text("Pad vide · touche pour charger un son", color = Couleurs.Texte2, fontSize = 15.sp) }
        return
    }
    var debut by remember(pad, v) { mutableFloatStateOf(Moteur.lire(pad, Moteur.DEBUT)) }
    var fin by remember(pad, v) { mutableFloatStateOf(Moteur.lire(pad, Moteur.FIN)) }
    Box(Modifier.pointerInput(pad) { detectTapGestures(onDoubleTap = { etat.page = Page.PAD_EDIT }) }) {
        FormeOndeZoom(pad, v, 0f to 1f, debut, fin, hauteur = 90, couleur = Couleurs.Jaune) { quel, x ->
            if (quel == 0) {
                debut = minOf(x, fin - 0.0005f)
                Moteur.regler(pad, Moteur.DEBUT, debut)
            } else {
                fin = maxOf(x, debut + 0.0005f)
                Moteur.regler(pad, Moteur.FIN, fin)
            }
        }
    }
}

/** Mini-ligne de temps : les coups de la track active (le pad choisi en rouge) et la tête de lecture. */
@Composable
internal fun LigneTemps(projet: Projet, etat: EtatUi) {
    projet.versionSeq
    val s = projet.sequence
    val t = projet.trackActive
    val l = s.longueurTrack(t)
    val padChoisi = projet.padChoisi(etat)
    val notes = s.notes.filter { it.pad / Projet.PADS_PAR_TRACK == t && it.tick < l }
    val tete = when {
        !etat.lecture || etat.tick < 0 -> -1L
        s.longueursTracks[t] > 0 -> Math.floorMod(etat.posAbs, l.toLong())
        else -> etat.tick
    }
    Canvas(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black).clickable { etat.page = Page.GRILLE }) {
        val w = size.width
        val h = size.height
        var temps = 0
        while (temps * Quantif.PPQN < l) {
            val x = temps * Quantif.PPQN.toFloat() / l * w
            drawLine(if (temps % 4 == 0) Couleurs.Texte2 else Couleurs.Bord, Offset(x, 0f), Offset(x, h), if (temps % 4 == 0) 2f else 1f)
            temps++
        }
        val hl = h / 16f
        for (n in notes) {
            val x = n.tick.toFloat() / l * w
            val ligne = n.pad % 16
            drawRect(if (n.pad == padChoisi) Couleurs.Rouge else Couleurs.Onde, Offset(x, h - (ligne + 1) * hl), Size(5f, hl.coerceAtLeast(3f)))
        }
        if (tete >= 0) {
            val x = tete.toFloat() / l * w
            drawLine(Couleurs.Vert, Offset(x, 0f), Offset(x, h), 3f)
        }
    }
}

@Composable
internal fun DialogueEditSequence(projet: Projet, fermer: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = fermer,
        containerColor = Couleurs.Panneau,
        title = { Text("Édition · ${projet.nomSequence(projet.seqCourante)}", color = Couleurs.Texte) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Bouton("Doubler la longueur (copie les coups)", Modifier.fillMaxWidth()) { projet.modifierSequence(memoriser = true) { doublerLongueur() }; fermer() }
                Bouton("Diviser la longueur par deux", Modifier.fillMaxWidth()) { projet.modifierSequence(memoriser = true) { diviserLongueur() }; fermer() }
                Bouton("Effacer tous les coups", Modifier.fillMaxWidth()) { projet.modifierSequence(memoriser = true) { effacerTout() }; fermer() }
                Bouton("Annuler la dernière opération", Modifier.fillMaxWidth(), active = projet.peutAnnuler) { projet.annuler(); fermer() }
                Titre("Copier vers la séquence")
                for (ligne in (0 until Projet.NB_SEQ).chunked(4)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (i in ligne) {
                            Choix("${i + 1}", false, Modifier.weight(1f), active = i != projet.seqCourante) {
                                projet.copierSequence(projet.seqCourante, i)
                                Toast.makeText(ctx, "Copiée dans la séquence ${i + 1}", Toast.LENGTH_SHORT).show()
                                fermer()
                            }
                        }
                    }
                }
                Aide("La copie remplace le contenu de la séquence choisie.")
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Text("Fermer") } },
    )
}

@Composable
internal fun DialogueEditTrack(projet: Projet, fermer: () -> Unit) {
    val ctx = LocalContext.current
    val t = projet.trackActive
    var cible by remember { mutableIntStateOf((t + 1) % Projet.NB_TRACKS) }
    fun message(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()
    AlertDialog(
        onDismissRequest = fermer,
        containerColor = Couleurs.Panneau,
        title = { Text("Édition · ${projet.tracks[t].nom}", color = Couleurs.Texte) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Bouton("Effacer les coups de la track", Modifier.fillMaxWidth()) {
                    projet.modifierSequence(memoriser = true) { effacerTrack(t) }
                    fermer()
                }
                Titre("Vers la track")
                for (ligne in (0 until Projet.NB_TRACKS).chunked(4)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (i in ligne) Choix("${i + 1}", cible == i, Modifier.weight(1f), active = i != t) { cible = i }
                    }
                }
                val nomCible = projet.tracks[cible].nom
                Bouton("Copier les coups vers $nomCible", Modifier.fillMaxWidth()) {
                    projet.modifierSequence(memoriser = true) { copierCoupsTrack(t, cible) }
                    projet.tracks[cible].active = true
                    message("Coups copiés vers $nomCible")
                    fermer()
                }
                Bouton("Copier le kit vers $nomCible", Modifier.fillMaxWidth()) {
                    projet.copierKit(t, cible)
                    message("Kit copié vers $nomCible")
                    fermer()
                }
                Bouton("Dupliquer (kit + coups) vers $nomCible", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre) {
                    projet.copierKit(t, cible)
                    projet.modifierSequence(memoriser = true) { copierCoupsTrack(t, cible) }
                    message("Track dupliquée vers $nomCible")
                    fermer()
                }
                Aide("Le kit copié remplace les sons de la track choisie. Les coups copiés s'ajoutent à ceux de la séquence courante.")
                Bouton("Supprimer la track", Modifier.fillMaxWidth(), active = projet.tracksActives.size > 1) {
                    projet.supprimerTrack(t)
                    message("Track supprimée")
                    fermer()
                }
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Text("Fermer") } },
    )
}

/** Logo du type de track : batterie (drum kit) ou clavier (keygroup). */
@Composable
internal fun IconeTrack(type: Int, modifier: Modifier) {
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
internal fun FaderVumetre(volume: Float, niveau: Float, modifier: Modifier, onChange: (Float) -> Unit) {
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
internal fun DialogueSequence(projet: Projet, fermer: () -> Unit) {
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
                Aide("• = contient des coups. Pendant la lecture, le changement suit le réglage de la page Séq. / Song.")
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
internal fun DialogueTrack(projet: Projet, fermer: () -> Unit) {
    AlertDialog(
        onDismissRequest = fermer,
        containerColor = Couleurs.Panneau,
        title = { Text("Tracks", color = Couleurs.Texte) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                projet.tracks.forEachIndexed { t, tr ->
                    if (!tr.active) return@forEachIndexed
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
                if (projet.tracksActives.size < Projet.NB_TRACKS) {
                    Titre("Nouvelle track")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Bouton("+ Drum kit", Modifier.weight(1f), couleur = Couleurs.RougeSombre) { projet.nouvelleTrack(0); fermer() }
                        Bouton("+ Keygroup", Modifier.weight(1f), couleur = Couleurs.RougeSombre) { projet.nouvelleTrack(1); fermer() }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Text("Fermer") } },
    )
}

// ---------- Transport (en bas de l'écran) ----------

@Composable
internal fun Transport(projet: Projet, etat: EtatUi) {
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
