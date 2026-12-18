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

// ---------- Séquences (Next Sequence) et Song ----------

@Composable
internal fun PageSequences(projet: Projet, etat: EtatUi) {
    if (etat.ongletSeq == 0) {
        Titre("Enchaîner la séquence choisie")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Fin de boucle", "Mesure", "Tout de suite").forEachIndexed { i, nom ->
                Choix(nom, projet.changement == i, Modifier.weight(1f), taille = 13) { projet.reglerChangement(i) }
            }
        }
        if (projet.modeSong) Aide("Le mode Song est actif : c'est lui qui choisit les séquences. Coupe-le dans l'onglet Song pour enchaîner à la main.")
        for (ligne in (0 until Projet.NB_SEQ).chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in ligne) {
                    val s = projet.sequences[i]
                    val jouee = if (etat.lecture) etat.seqJouee == i else projet.seqCourante == i
                    val attente = etat.lecture && !projet.modeSong && projet.seqCourante == i && etat.seqJouee != i
                    CaseMute(
                        projet.nomSequence(i), "${i + 1} · ${s.mesures} mes. · ${s.bpm.roundToInt()} BPM" + if (s.notes.isEmpty()) " · vide" else "",
                        jouee, false, attente, 0f, projet.seqCourante == i, Modifier.weight(1f), vumetre = false,
                    ) { projet.changerSequence(i) }
                }
            }
        }
        Aide("Pendant la lecture, touche une séquence : elle clignote, puis prend le relais selon le réglage du haut. La séquence choisie est aussi celle qu'on modifie sur la page principale.")
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Choix(if (projet.modeSong) "MODE SONG : OUI" else "MODE SONG : NON", projet.modeSong, Modifier.weight(1f), taille = 14) { projet.basculerModeSong() }
            val total = projet.song.sumOf { (s, r) -> projet.sequences[s].mesures * r }
            Text("$total mesures", color = Couleurs.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        if (projet.song.isEmpty()) Aide("Le Song est vide. Ajoute des étapes : chaque étape joue une séquence un certain nombre de fois.")
        projet.song.forEachIndexed { i, (s, r) ->
            val enCours = etat.lecture && projet.modeSong && etat.etapeSong == i
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (enCours) Couleurs.RougeSombre else Couleurs.Pad)
                    .border(2.dp, if (projet.boucleSong == i) Couleurs.Jaune else Color.Transparent, RoundedCornerShape(10.dp)).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${i + 1}", color = Couleurs.Texte2, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                    Bouton("◀", Modifier.width(44.dp)) { projet.changerSeqEtape(i, -1) }
                    Text("${s + 1} · ${projet.nomSequence(s)}", color = Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                    Bouton("▶", Modifier.width(44.dp)) { projet.changerSeqEtape(i, 1) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Bouton("−", Modifier.width(44.dp)) { projet.changerRepetitions(i, -1) }
                    Text("×$r", color = Couleurs.Cyan, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp))
                    Bouton("+", Modifier.width(44.dp)) { projet.changerRepetitions(i, 1) }
                    Spacer(Modifier.weight(1f))
                    Choix("↻", projet.boucleSong == i, Modifier.width(48.dp), taille = 16) { projet.reglerBoucleSong(if (projet.boucleSong == i) -1 else i) }
                    Bouton("↑", Modifier.width(44.dp), active = i > 0) { projet.deplacerEtape(i, -1) }
                    Bouton("↓", Modifier.width(44.dp), active = i < projet.song.lastIndex) { projet.deplacerEtape(i, 1) }
                    Bouton("✕", Modifier.width(44.dp), couleur = Couleurs.PadVide) { projet.retirerEtape(i) }
                }
            }
        }
        Bouton("+ Étape (séquence ${projet.seqCourante + 1})", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre) { projet.ajouterEtape(projet.seqCourante) }
        Aide("◀ ▶ change la séquence d'une étape, − + son nombre de passages. ↻ marque l'étape où le Song repart après la dernière (sinon il s'arrête). Avec le mode Song, PLAY joue le Song depuis le début ; l'export WAV du Song est dans FX.")
    }
}

// ---------- Mute (Track Mute / Pad Mute) ----------

/** Coupe ou rétablit tout de suite, ou à la prochaine mesure si « À LA MESURE » est actif pendant la lecture. */
internal fun programmer(etat: EtatUi, cle: String, action: () -> Unit) {
    if (etat.muteSync && etat.lecture) {
        if (etat.enAttente.remove(cle) == null) etat.enAttente[cle] = action
    } else action()
}

@Composable
internal fun PageMute(projet: Projet, etat: EtatUi) {
    var versionPads by remember { mutableIntStateOf(0) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("MUTE", !etat.muteSolo, Modifier.weight(1f), couleur = Color(0xFFE0A020), taille = 14) { etat.muteSolo = false }
        Choix("SOLO", etat.muteSolo, Modifier.weight(1f), couleur = Color(0xFF2F8FE0), taille = 14) { etat.muteSolo = true }
        Choix("À LA MESURE", etat.muteSync, Modifier.weight(1.6f), taille = 13) { etat.muteSync = !etat.muteSync }
    }
    if (etat.ongletMute == 0) {
        val actives = projet.tracksActives
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bouton("Tout rétablir", Modifier.weight(1f), couleur = Couleurs.PadVide) {
                etat.enAttente.clear()
                projet.tracks.forEach { it.mute = false; it.solo = false }
                projet.appliquerMix()
            }
        }
        val solo = projet.tracks.any { it.solo }
        for (ligne in actives.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (t in ligne) {
                    val tr = projet.tracks[t]
                    val entendue = !tr.mute && (!solo || tr.solo)
                    val attente = etat.enAttente.containsKey("t$t")
                    CaseMute(
                        tr.nom, "Track ${t + 1}" + when { tr.solo -> " · SOLO"; tr.mute -> " · MUTE"; else -> "" },
                        entendue, tr.solo, attente, etat.vu[t], t == projet.trackActive, Modifier.weight(1f),
                    ) {
                        programmer(etat, "t$t") {
                            if (etat.muteSolo) tr.solo = !tr.solo else tr.mute = !tr.mute
                            projet.appliquerMix()
                        }
                    }
                }
                if (ligne.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Aide("Touche une track pour la couper ou la rétablir. Avec « À LA MESURE », le changement tombe au début de la mesure suivante (la case clignote en attendant).")
    } else {
        val t = projet.trackActive
        val base = t * Projet.PADS_PAR_TRACK
        if (projet.tracks[t].type == 1) {
            Aide("Une track keygroup n'a qu'un son : utilise l'onglet Tracks.")
            return
        }
        fun lire(i: Int, p: Int) = Moteur.lire(base + i, p) >= 0.5f
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bouton("Tout rétablir", Modifier.weight(1f), couleur = Couleurs.PadVide) {
                etat.enAttente.keys.removeAll { it.startsWith("p") }
                for (i in 0 until Projet.PADS_PAR_TRACK) {
                    Moteur.regler(base + i, Moteur.MUTE, 0f)
                    Moteur.regler(base + i, Moteur.SOLO, 0f)
                }
                projet.appliquerSoloPads(t)
                versionPads++
            }
        }
        Banques(etat)
        if (versionPads < 0) return // relit les pads quand on les change
        val soloPad = (0 until Projet.PADS_PAR_TRACK).any { lire(it, Moteur.SOLO) }
        for (lig in 0 until 4) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0 until 4) {
                    val local = etat.banque * 16 + (3 - lig) * 4 + col
                    val pad = base + local
                    val info = projet.pads[pad]
                    val mute = lire(local, Moteur.MUTE)
                    val so = lire(local, Moteur.SOLO)
                    val entendu = !mute && (!soloPad || so)
                    CaseMute(
                        info.nom, Projet.nomPad(pad) + when { so -> " · S"; mute -> " · M"; else -> "" },
                        entendu && info.source != null, so, etat.enAttente.containsKey("p$pad"), 0f, false, Modifier.weight(1f), petite = true,
                    ) {
                        programmer(etat, "p$pad") {
                            val p = if (etat.muteSolo) Moteur.SOLO else Moteur.MUTE
                            Moteur.regler(pad, p, if (Moteur.lire(pad, p) >= 0.5f) 0f else 1f)
                            if (p == Moteur.SOLO) projet.appliquerSoloPads(t)
                            versionPads++
                        }
                    }
                }
            }
        }
        Aide("Pads de la track active. Une case allumée est entendue, une case sombre est coupée.")
    }
}

/** Case de la grille Mute : allumée quand on l'entend, sombre quand elle est coupée, clignotante quand un changement attend la mesure. */
@Composable
internal fun CaseMute(
    nom: String, detail: String, entendue: Boolean, solo: Boolean, attente: Boolean, niveau: Float,
    active: Boolean, modifier: Modifier, petite: Boolean = false, vumetre: Boolean = !petite, onClick: () -> Unit,
) {
    val clignote = if (attente) {
        val anim = rememberInfiniteTransition(label = "attente")
        anim.animateFloat(0.3f, 1f, infiniteRepeatable(tween(250), RepeatMode.Reverse), label = "a").value
    } else 1f
    val forme = RoundedCornerShape(10.dp)
    val fond = when {
        solo -> Color(0xFF2F8FE0)
        entendue -> Couleurs.Rouge
        else -> Couleurs.PadVide
    }
    Box(
        modifier.height(if (petite) 76.dp else 92.dp).clip(forme)
            .background(fond.copy(alpha = if (attente) clignote else 1f))
            .border(2.dp, if (attente) Couleurs.Jaune else if (active) Couleurs.Accent else Couleurs.Bord, forme)
            .clickable(onClick = onClick).padding(8.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Text(nom, color = if (entendue || solo) Color.White else Couleurs.Texte2, fontSize = if (petite) 12.sp else 16.sp, fontWeight = FontWeight.Bold, maxLines = if (petite) 2 else 1)
            Spacer(Modifier.weight(1f))
            Text(detail, color = if (entendue || solo) Color.White.copy(alpha = 0.8f) else Couleurs.Texte2, fontSize = 11.sp, maxLines = 1)
            if (vumetre) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.Black.copy(alpha = 0.35f))) {
                    Box(Modifier.fillMaxWidth(niveau.coerceIn(0f, 1f)).fillMaxHeight().background(Couleurs.Vert))
                }
            }
        }
    }
}
