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
    PAD_MIX("Pad Mix"), MOD("Mod"), FX("FX"), EDIT("Édit"), BROWSER("Browser"), MUTE("Mute"), SEQUENCES("Séquences"), GRILLE("Séquenceur"), MIXER("Mixer"), SAMPLER("Sampler"), SYNTH("Synth"), PROJETS("Projets"),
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
    var posAbs by mutableLongStateOf(0L)
    var origine = 0L // départ des rangées du séquenceur pas à pas
    val vu = mutableStateListOf(*Array(Projet.NB_TRACKS) { 0f }) // niveaux affichés des vumètres
    val browser = EtatBrowser()
    var ongletMute by mutableIntStateOf(0)
    var ongletSeq by mutableIntStateOf(0)
    var ongletMixer by mutableIntStateOf(0)
    var ongletFx by mutableIntStateOf(0)
    var pageMod by mutableIntStateOf(0)
    var menuOuvert by mutableStateOf(false)
    val oxi = EtatOxi()
    val voiesLatch = mutableListOf<Int>() // voies d'arpège gardées par LATCH
    var etapeSong by mutableIntStateOf(0)
    var muteSolo by mutableStateOf(false) // la grille Mute met en solo au lieu de couper
    var muteSync by mutableStateOf(false) // changements à la mesure suivante
    val enAttente = mutableStateMapOf<String, () -> Unit>()
    var ongletPadEdit by mutableIntStateOf(0)
    var ongletPadMix by mutableIntStateOf(0)
}

private const val LETTRES = "ABCD"
private val NOMS_TYPES = listOf("Drum kit", "Keygroup")

private fun pourcent(v: Float) = "${(v * 100).roundToInt()} %"
private fun Projet.padChoisi(e: EtatUi) = trackActive * Projet.PADS_PAR_TRACK + e.padLocal

@Composable
fun Application(projet: Projet) {
    val etat = remember { EtatUi() }
    val ctxApp = LocalContext.current.applicationContext
    val bibliotheque = remember { Bibliotheque(ctxApp) }
    // Suit la tête de lecture, les vumètres et les frappes enregistrées.
    LaunchedEffect(Unit) {
        var n = 0
        while (true) {
            val pos = Moteur.position()
            etat.tick = pos[0]
            etat.lecture = pos[2] == 1L
            etat.seqJouee = pos[3].toInt()
            etat.etapeSong = pos[4].toInt()
            val mesure = pos[5] / Quantif.TICKS_MESURE
            if (etat.enAttente.isNotEmpty() && (!etat.lecture || mesure != etat.posAbs / Quantif.TICKS_MESURE)) {
                val actions = etat.enAttente.values.toList()
                etat.enAttente.clear()
                actions.forEach { it() }
            }
            etat.posAbs = pos[5]
            etat.origine = pos.getOrElse(6) { 0L }
            if (etat.lecture && pos[0] >= 0) Mod.rejouer(projet, etat.seqJouee, pos[0])
            if (n++ % 40 == 0) etat.latence = Moteur.latenceMs()
            val niv = Moteur.niveaux()
            for (t in niv.indices) etat.vu[t] = maxOf(niv[t], etat.vu[t] * 0.85f)
            val frappes = Moteur.lireEnregistrements()
            if (frappes.isNotEmpty()) {
                val decalage = (etat.latence.coerceAtLeast(0f) * projet.sequence.bpm * Quantif.PPQN / 60000f).roundToInt()
                val tk = projet.tracks[projet.trackActive]
                projet.integrerEnregistrements(frappes, decalage, if (tk.type == 1 && tk.arp) (tk.arpGrille * tk.arpDuree * 2).roundToInt() else etat.repeatGrille)
            }
            delay(25)
        }
    }
    BackHandler(enabled = etat.page != Page.PRINCIPALE) {
        etat.page = if (etat.page == Page.CHOP || etat.page == Page.BROWSER || etat.page == Page.SAMPLER) Page.PAD_EDIT else Page.PRINCIPALE
    }
    val ctxLearn = LocalContext.current
    DisposableEffect(Unit) {
        Mod.surAppris = { Toast.makeText(ctxLearn, it, Toast.LENGTH_LONG).show() }
        onDispose { Mod.surAppris = null }
    }
    val tiroir = rememberDrawerState(DrawerValue.Closed)
    val scopeTiroir = rememberCoroutineScope()
    LaunchedEffect(etat.menuOuvert) { if (etat.menuOuvert) tiroir.open() }
    LaunchedEffect(tiroir.currentValue) { if (tiroir.currentValue == DrawerValue.Closed) etat.menuOuvert = false }
    BackHandler(enabled = tiroir.isOpen) { scopeTiroir.launch { tiroir.close() } }
    ModalNavigationDrawer(
        drawerState = tiroir,
        gesturesEnabled = tiroir.isOpen, // fermeture au glisser ; l'ouverture passe par le bord gauche ou ☰
        scrimColor = Color.Black.copy(alpha = 0.55f),
        drawerContent = { MenuLateral(projet, etat) { page -> etat.page = page; scopeTiroir.launch { tiroir.close() } } },
    ) {
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().background(Couleurs.Fond).systemBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Mod.apprentissage?.let { (pg, enc) ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Jaune).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("LEARN · encodeur ${enc + 1} (page ${pg + 1}) : bouge un réglage", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Bouton("Annuler", taille = 13) { Mod.apprentissage = null }
            }
        }
        when (etat.page) {
            Page.PRINCIPALE -> PagePrincipale(projet, etat)
            Page.PADS -> PagePads(projet, etat)
            Page.GRILLE -> PageSequenceurOxi(projet, etat)
            else -> PageSecondaire(projet, etat, bibliotheque)
        }
    }
    // Bande invisible au bord gauche : glisser vers la droite ouvre le menu
    Box(
        Modifier.align(Alignment.CenterStart).fillMaxHeight(0.8f).width(18.dp).pointerInput(Unit) {
            var total = 0f
            detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = { total = 0f }) { c, dx ->
                total += dx
                if (total > 40.dp.toPx()) { c.consume(); total = -10000f; etat.menuOuvert = true }
            }
        },
    )
    }
    }
}

/** Menu latéral façon MPC : les écrans moins utilisés en jouant. */
@Composable
private fun MenuLateral(projet: Projet, etat: EtatUi, aller: (Page) -> Unit) {
    ModalDrawerSheet(drawerContainerColor = Color(0xFF141416), drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp), modifier = Modifier.width(270.dp)) {
        Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Entete).padding(12.dp)) {
                Text("POCKET MPC", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(projet.nom, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            @Composable
            fun Entree(icone: String, nom: String, detail: String, page: Page) {
                val ici = etat.page == page
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (ici) Couleurs.RougeSombre else Color.Transparent)
                        .clickable { aller(page) }.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)).background(Couleurs.Pad), contentAlignment = Alignment.Center) {
                        Text(icone, color = Couleurs.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text(nom, color = Couleurs.Texte, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(detail, color = Couleurs.Texte2, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            Entree("⌂", "Principal", "Séquence, track, transport", Page.PRINCIPALE)
            Titre("Écrans")
            Entree("≡", "Mixer", "Les 8 tracks côte à côte", Page.MIXER)
            Entree("M", "Mute", "Couper tracks et pads en grille", Page.MUTE)
            Entree("▤", "Song", "Séquences et Song", Page.SEQUENCES)
            Entree("◎", "Mod", "16 encodeurs façon E16", Page.MOD)
            Entree("✎", "Édit track", "Nom et type de la track", Page.EDIT)
            Entree("▦", "Séquenceur", "Pas à pas façon OXI One", Page.GRILLE)
            Entree("♩", "Tempo", "BPM, swing, métronome", Page.TEMPO)
            Titre("Sons")
            Entree("⌕", "Browser", "Charger un son dans le pad", Page.BROWSER)
            Entree("●", "Sampler", "Enregistrer au micro ou en USB", Page.SAMPLER)
            Titre("Fichiers")
            Entree("☰", "Projets", "Nouveau, ouvrir, enregistrer", Page.PROJETS)
        }
    }
}

// ---------- Page principale ----------

@Composable
private fun ColumnScope.PagePrincipale(projet: Projet, etat: EtatUi) {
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
private fun BarreHaut(projet: Projet, etat: EtatUi) {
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
private fun <T> MenuValeur(texte: String, options: List<Pair<String, T>>, actif: Boolean = true, modifier: Modifier = Modifier, choisir: (T) -> Unit) {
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
private fun ApercuPad(projet: Projet, etat: EtatUi) {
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
private fun LigneTemps(projet: Projet, etat: EtatUi) {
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
private fun DialogueEditSequence(projet: Projet, fermer: () -> Unit) {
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
private fun DialogueEditTrack(projet: Projet, fermer: () -> Unit) {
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
private fun DialogueTrack(projet: Projet, fermer: () -> Unit) {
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
private fun EnTete(projet: Projet, etat: EtatUi, titre: String, retour: Page = Page.PRINCIPALE, transport: Boolean = true) {
    val track = projet.tracks[projet.trackActive]
    // Barre d'en-tête cramoisie, comme les pages d'édition de la MPC
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Entete).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.25f)).clickable { etat.page = retour }, contentAlignment = Alignment.Center) {
            Text("←", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text("TRACK ${projet.trackActive + 1}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(track.nom, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Text(titre.uppercase(), color = Color.White, fontSize = if (transport) 15.sp else 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (transport) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { // transport compact : rond, triangle, carré
            for ((sym, actif, coul, action) in listOf(
                Quad("●", etat.enregistrement, Couleurs.Rouge) { actionRec(projet, etat) },
                Quad("▶", etat.lecture, Couleurs.Vert) { actionPlay(etat) },
                Quad("■", false, Color.White) { actionStop(etat) },
            )) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(if (actif) coul else Color.Black.copy(alpha = 0.3f)).clickable { action() }, contentAlignment = Alignment.Center) {
                    Text(sym, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else IconeTrack(track.type, Modifier.size(34.dp))
    }
}

@Composable
private fun ColumnScope.PagePads(projet: Projet, etat: EtatUi) {
    val keygroup = projet.tracks[projet.trackActive].type == 1
    EnTete(projet, etat, "Pads", transport = false)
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
                val trk = projet.tracks[projet.trackActive]
                MenuValeur(Gammes.NOMS[trk.gamme], Gammes.NOMS.mapIndexed { i, n -> n to i }) { trk.gamme = it }
                MenuValeur(Gammes.NOTES[trk.tonique], Gammes.NOTES.mapIndexed { i, n -> n to i }) { trk.tonique = it }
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
    if (keygroup) {
        val trk = projet.tracks[projet.trackActive]
        Ligne {
            Choix("NOTES", !trk.accords, taille = 13) { trk.accords = false }
            Choix("ACCORDS", trk.accords, taille = 13) { trk.accords = true }
            if (trk.accords) {
                val types = Gammes.typesAccord(trk.gamme)
                MenuValeur(types[trk.typeAccord.coerceIn(0, types.lastIndex)], types.mapIndexed { i, n -> n to i }) { trk.typeAccord = it }
                MenuValeur("Renv. ${trk.renversement}", listOf("Position fondamentale" to 0, "1er renversement" to 1, "2e renversement" to 2)) { trk.renversement = it }
            }
        }
        LaunchedEffect(trk.arp, trk.arpMode, trk.arpGrille, trk.arpOctaves, trk.arpDuree, projet.trackActive) {
            Moteur.definirArp(trk.arp, trk.arpMode, trk.arpGrille, trk.arpOctaves, trk.arpDuree)
        }
        Ligne {
            Choix("ARP", trk.arp, taille = 13) {
                trk.arp = !trk.arp
                for (v in 0 until 10) Moteur.repeatFin(v)
                etat.voiesLatch.clear()
            }
            if (trk.arp) {
                MenuValeur(listOf("Montant", "Descendant", "Aller-retour", "Aléatoire", "Ordre joué")[trk.arpMode], listOf("Montant", "Descendant", "Aller-retour", "Aléatoire", "Ordre joué").mapIndexed { i, n -> n to i }) { trk.arpMode = it }
                val vitesses = listOf(96 to "1/4", 48 to "1/8", 32 to "1/8T", 24 to "1/16", 16 to "1/16T", 12 to "1/32")
                MenuValeur(vitesses.firstOrNull { it.first == trk.arpGrille }?.second ?: "1/16", vitesses.map { it.second to it.first }) { trk.arpGrille = it }
                MenuValeur("${trk.arpOctaves} oct.", (1..4).map { "$it octave" + (if (it > 1) "s" else "") to it }) { trk.arpOctaves = it }
                MenuValeur("Durée ${(trk.arpDuree * 100).roundToInt()} %", listOf(10, 25, 50, 75, 100).map { "Durée $it %" to it }) { trk.arpDuree = it / 100f }
                Choix("LATCH", trk.arpLatch, taille = 13) {
                    trk.arpLatch = !trk.arpLatch
                    if (!trk.arpLatch) { etat.voiesLatch.forEach { Moteur.repeatFin(it) }; etat.voiesLatch.clear() }
                }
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
    val accordsDoigts = remember { HashMap<Long, FloatArray>() } // doigt -> notes jouées (keygroup : une note ou un accord)
    val locaux = remember { HashMap<Long, Int>() } // doigt -> case allumée
    val voies = remember { HashMap<Long, IntArray>() } // doigt -> voies de Note Repeat ou d'arpège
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
                                kg -> projet.tracks[projet.trackActive].let { trk -> Triple(b, vel, Gammes.accord(local, etat.octave, trk.gamme, trk.tonique)) }
                                etat.niveaux == 1 -> Triple(etat.source16, (local + 1) / 16f, 0f)
                                etat.niveaux == 2 -> Triple(etat.source16, vel, (local + 12 * etat.octave).toFloat())
                                else -> Triple(pad, vel, 0f)
                            }
                            val trk = projet.tracks[projet.trackActive]
                            val notes = if (kg && trk.accords) Gammes.accords(local, etat.octave, trk.gamme, trk.tonique, trk.typeAccord, trk.renversement) else floatArrayOf(accord)
                            val arp = kg && trk.arp && jouable
                            if (!arp) for (n in notes) Moteur.jouerAccord(cible, v, n) // le son part avant tout le reste
                            val id = c.id.value
                            doigts[id] = cible
                            accordsDoigts[id] = if (kg && !arp) notes else floatArrayOf()
                            locaux[id] = local
                            if (arp && trk.arpLatch && doigts.size == 1) { // nouvelle prise en LATCH : on lâche l'ancienne
                                etat.voiesLatch.forEach { Moteur.repeatFin(it) }
                                etat.voiesLatch.clear()
                            }
                            if ((etat.noteRepeat || arp) && jouable) {
                                val prises = voies.values.flatMap { it.toList() } + etat.voiesLatch
                                val libres = (0 until 10).filter { it !in prises }
                                val mes = notes.zip(libres).map { (n, voie) -> Moteur.repeatDebut(voie, cible, v, n); voie }
                                voies[id] = mes.toIntArray()
                            }
                            etat.allumes[local] = true
                            if (!kg && etat.niveaux == 0) etat.padLocal = pad - b
                            vue.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        } else if (!c.pressed && c.previousPressed) {
                            val id = c.id.value
                            val accs = accordsDoigts.remove(id)
                            doigts.remove(id)?.let { p -> if (accs == null || (accs.isEmpty() && !keygroup)) Moteur.relacher(p) else accs.forEach { Moteur.relacherAccord(p, it) } }
                            val trk = projet.tracks[projet.trackActive]
                            voies.remove(id)?.let { vs -> if (keygroup && trk.arp && trk.arpLatch) etat.voiesLatch.addAll(vs.toList()) else vs.forEach { Moteur.repeatFin(it) } }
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
                        keygroup -> projet.tracks[projet.trackActive].let { trk ->
                            if (trk.accords) Gammes.nomAccord(Gammes.accords(local, etat.octave, trk.gamme, trk.tonique, trk.typeAccord, trk.renversement))
                            else Gammes.nomNote(Gammes.accord(local, etat.octave, trk.gamme, trk.tonique))
                        }
                        etat.niveaux == 2 -> "%+d".format(local + 12 * etat.octave)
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
private fun ColumnScope.PageSecondaire(projet: Projet, etat: EtatUi, bib: Bibliotheque) {
    EnTete(projet, etat, etat.page.titre, if (etat.page == Page.CHOP || etat.page == Page.BROWSER || etat.page == Page.SAMPLER) Page.PAD_EDIT else Page.PRINCIPALE,
        transport = etat.page !in setOf(Page.MUTE, Page.SEQUENCES, Page.MIXER, Page.MOD))
    // Les pages qui travaillent sur un pad montrent le pad choisi en haut, avec un menu de tous les pads.
    if (etat.page == Page.PAD_EDIT || etat.page == Page.CHOP || etat.page == Page.BROWSER || etat.page == Page.SAMPLER) SelecteurPad(projet, etat)
    Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (etat.page) {
                Page.TEMPO -> PageTempo(projet)
                Page.PAD_EDIT -> PagePadEdit(projet, etat)
                Page.CHOP -> PageChop(projet, etat)
                Page.PAD_MIX -> PagePadMix(projet, etat)
                Page.FX -> PageFx(projet, etat)
                Page.EDIT -> PageEditTrack(projet)
                Page.BROWSER -> PageBrowser(projet, etat, bib)
                Page.SAMPLER -> PageSampler(projet, etat)
                Page.SYNTH -> PageSynth(projet, etat)
                Page.PROJETS -> PageProjets(projet)
                Page.MUTE -> PageMute(projet, etat)
                Page.SEQUENCES -> PageSequences(projet, etat)
                Page.MIXER -> PageMixer(projet, etat)
                Page.MOD -> PageMod(projet, etat)
                else -> Aide("Les modulations arriveront ici.")
            }
        }
    }
    when (etat.page) {
        Page.PAD_EDIT -> if (projet.pads[projet.padChoisi(etat)].source != null) Onglets(listOf("Son", "Lecture", "Env.", "Couches"), etat.ongletPadEdit) { etat.ongletPadEdit = it }
        Page.PAD_MIX -> Onglets(listOf("Mixage", "Envois", "Filtre"), etat.ongletPadMix) { etat.ongletPadMix = it }
        Page.BROWSER -> BarreBrowser(projet, etat)
        Page.MOD -> Transport(projet, etat)
        Page.FX -> Onglets(listOf("Inserts", "Général"), etat.ongletFx) { etat.ongletFx = it }
        Page.MIXER -> {
            Onglets(listOf("Mixage", "Envois"), etat.ongletMixer) { etat.ongletMixer = it }
            Transport(projet, etat)
        }
        Page.SEQUENCES -> {
            Onglets(listOf("Séquences", "Song"), etat.ongletSeq) { etat.ongletSeq = it }
            Transport(projet, etat)
        }
        Page.MUTE -> {
            Onglets(listOf("Tracks", "Pads"), etat.ongletMute) { etat.ongletMute = it }
            Transport(projet, etat)
        }
        else -> {}
    }
}

// ---------- Séquenceur pas à pas façon OXI One (paysage, sans défilement) ----------

private val PAS_OXI = listOf(12 to "1/32", 16 to "1/16T", 24 to "1/16", 32 to "1/8T", 48 to "1/8", 96 to "1/4")
private val SENS_OXI = listOf("AVANT", "ARRIÈRE", "ALLER-RETOUR", "ALÉATOIRE")
private val MODES_OXI = listOf("MULTITRACK", "MONO", "POLY", "CHORD")

/** État de l'écran du séquenceur, comme les modes de l'OXI : pas tenu, barres, réglages de piste, FIN, copie. */
class EtatOxi {
    var mode by mutableIntStateOf(2) // keygroup : 1 Mono, 2 Poly, 3 Chord
    var page by mutableIntStateOf(0)
    var groupe by mutableIntStateOf(0) // drum : groupe de 8 pads affiché (0..7 = A1-8, A9-16, B1-8…)
    var decal by mutableIntStateOf(0) // keygroup : défilement des rangées dans la gamme
    var rangee by mutableIntStateOf(0) // rangée choisie (0 = haut)
    var choisi by mutableStateOf<Pair<Int, Int>?>(null) // (pad de la rangée, pas) tenu
    var barre by mutableStateOf<Char?>(null) // édition en barres : 'p' proba, 'v' vélocité, 'g' durée, 'r' ratchet
    var shift by mutableStateOf(false)
    var piste by mutableStateOf(false) // réglages de la rangée / piste sur l'écran
    var ligneMenu by mutableIntStateOf(0)
    var fin by mutableStateOf(false) // FIN : le prochain pas touché devient le dernier
    var copie by mutableStateOf(false) // COPY : 1er pas touché = source, les suivants = destinations
    var init by mutableStateOf(false) // INIT : le pas touché devient le premier (rotation)
    var mute by mutableStateOf(false) // MUTE : les boutons 1-8 coupent les tracks, les rangées coupent les pads
    var suivre by mutableStateOf(true) // la page suit la lecture
    var pageEnc by mutableIntStateOf(0) // STEP : 0 = PROB VEL GATE REP, 1 = OCT DÉCAL SCROLL
    var fenetre by mutableIntStateOf(0) // petite fenêtre ouverte : 1 pas, 2 piste, 3 outils
    var lier by mutableStateOf(false) // LIER : le prochain pas touché termine la note tenue
    var presse: List<Note>? = null
    var effacer = 0L
    val angles = FloatArray(4)
    var versionLocale by mutableIntStateOf(0)
}

private fun actionRec(projet: Projet, etat: EtatUi) {
    val rec = !etat.enregistrement
    etat.enregistrement = rec
    Moteur.definirEnregistrement(rec)
    if (rec) {
        projet.memoriserPourAnnuler()
        if (!etat.lecture) { Moteur.demarrerLecture(projet.sequence.decompte); etat.lecture = true }
    }
}
private fun actionPlay(etat: EtatUi) { if (!etat.lecture) { Moteur.demarrerLecture(false); etat.lecture = true } }
private fun actionStop(etat: EtatUi) {
    Moteur.arreterLecture(); etat.lecture = false; etat.enregistrement = false; Moteur.definirEnregistrement(false)
}

private fun pasDe(tick: Int, pas: Int) = Math.floorDiv(tick + pas / 2, pas)

@Composable
private fun PageSequenceurOxi(projet: Projet, etat: EtatUi) {
    val act = LocalContext.current as? Activity
    DisposableEffect(Unit) {
        act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
    }
    val o = etat.oxi
    projet.versionSeq
    o.versionLocale
    val s = projet.sequence
    val t = projet.trackActive
    val tr = projet.tracks[t]
    val base = t * Projet.PADS_PAR_TRACK
    val kg = tr.type == 1
    val mode = if (kg) o.mode.coerceIn(1, 3) else 0
    val defaut = Ligne(24, (s.longueur / 24).coerceIn(1, 64), 0)
    fun ligneDe(pad: Int) = s.lignes[pad] ?: defaut
    fun rangee(r: Int): Pair<Int, Float> = if (!kg) base + (o.groupe * 8 + r).coerceIn(0, 63) to 0f
    else base to Gammes.accord(7 - r + o.decal, etat.octave, tr.gamme, tr.tonique)
    fun accordDe(r: Int) = Gammes.accords(7 - r + o.decal, etat.octave, tr.gamme, tr.tonique, tr.typeAccord, tr.renversement)
    fun maj(memo: Boolean = true, action: Sequenceur.() -> Unit) { projet.modifierSequence(memo, action); o.versionLocale++ }
    fun auPas(pad: Int, step: Int) = s.notes.filter { it.pad == pad && pasDe(it.tick, ligneDe(pad).pas) == step }
    val padRangee = rangee(o.rangee.coerceIn(0, 7)).first
    val lr = ligneDe(padRangee)
    /** Notes visées par les encodeurs : le pas tenu, sinon toute la rangée (ou la piste en keygroup). */
    fun cibles(): List<Note> = o.choisi?.let { (pad, st) -> auPas(pad, st) } ?: s.notes.filter { it.pad == padRangee && pasDe(it.tick, lr.pas) < lr.n }
    fun changer(memo: Boolean, f: (Note) -> Note) {
        val c = cibles()
        if (c.isEmpty()) return
        maj(memo) { val ids = c.toSet(); val vieux = notes.filter { n -> ids.any { it === n } }; notes.removeAll { n -> ids.any { it === n } }; notes.addAll(vieux.map(f)) }
    }
    fun reglerLigne(nouv: Ligne) = maj {
        if (nouv.pas != lr.pas) { // la taille du pas change : les notes se recalent sur la nouvelle grille
            val vieux = notes.filter { it.pad == padRangee }
            notes.removeAll { it.pad == padRangee }
            notes.addAll(vieux.map { n -> val st = pasDe(n.tick, lr.pas); n.copy(tick = st * nouv.pas + (n.tick - st * lr.pas) * nouv.pas / lr.pas, longueur = maxOf(1, n.longueur * nouv.pas / lr.pas)) })
        }
        if (nouv == defaut) lignes.remove(padRangee) else lignes[padRangee] = nouv
    }
    fun transformer(f: (Int) -> Int?) = maj {
        val vieux = notes.filter { it.pad == padRangee }
        notes.removeAll { it.pad == padRangee }
        notes.addAll(vieux.mapNotNull { n -> val st = pasDe(n.tick, lr.pas); f(st)?.let { ns -> n.copy(tick = ns * lr.pas + (n.tick - st * lr.pas), sauterTour = -1) } })
    }
    // Lignes du menu PISTE : nom, valeur, action quand on tourne (d = ±1)
    val menu: List<Triple<String, String, (Int) -> Unit>> = buildList {
        if (kg) add(Triple("MODE", MODES_OXI[mode], { d: Int -> o.mode = (mode - 1 + d).mod(3) + 1 }))
        add(Triple("LONGUEUR", "${lr.n} pas", { d: Int -> reglerLigne(lr.copy(n = (lr.n + d).coerceIn(1, 64))) }))
        add(Triple("PAS", PAS_OXI.firstOrNull { it.first == lr.pas }?.second ?: "1/16", { d: Int -> val i = PAS_OXI.indexOfFirst { it.first == lr.pas }.coerceAtLeast(0); reglerLigne(lr.copy(pas = PAS_OXI[(i + d).coerceIn(0, PAS_OXI.lastIndex)].first)) }))
        add(Triple("SENS", SENS_OXI[lr.sens.coerceIn(0, 3)], { d: Int -> reglerLigne(lr.copy(sens = (lr.sens + d).mod(4))) }))
        add(Triple("DÉCALER", "◀ tourne ▶", { d: Int -> transformer { Math.floorMod(it + d, lr.n) } }))
        add(Triple("INVERSER", "tourne", { _: Int -> transformer { if (it < lr.n) lr.n - 1 - it else null } }))
        if (kg) {
            add(Triple("GAMME", Gammes.NOMS[tr.gamme], { d: Int -> tr.gamme = (tr.gamme + d).mod(Gammes.NOMS.size) }))
            add(Triple("TONIQUE", Gammes.NOTES[tr.tonique], { d: Int -> tr.tonique = (tr.tonique + d).mod(12) }))
            add(Triple("ACCORD", Gammes.typesAccord(tr.gamme).let { it[tr.typeAccord.coerceIn(0, it.lastIndex)] }, { d: Int -> tr.typeAccord = (tr.typeAccord + d).mod(Gammes.typesAccord(tr.gamme).size) }))
        }
    }
    val encNoms = if (o.piste) listOf("LIGNE", "VALEUR", "VALEUR", "VALEUR") else if (o.pageEnc == 1) listOf("OCT", "DÉCAL", "SCROLL", "—") else listOf("PROB", "VEL", "GATE", "REP")
    fun tourner(e: Int, d: Int) {
        o.angles[e] += d * 18f
        if (o.piste) {
            if (e == 0) o.ligneMenu = (o.ligneMenu + d).coerceIn(0, menu.lastIndex)
            else menu[o.ligneMenu.coerceIn(0, menu.lastIndex)].third(d)
            o.versionLocale++
            return
        }
        if (o.pageEnc == 1) when (e) {
            2 -> if (kg) o.decal += d else o.groupe = (o.groupe - d).coerceIn(0, 7)
            0 -> if (o.choisi != null && kg) changer(false) { it.copy(accord = it.accord + 12f * d) } else if (kg) etat.octave = (etat.octave + d).coerceIn(-3, 3)
            1 -> o.choisi?.let { (pad, st) -> val p = ligneDe(pad).pas; changer(false) { n -> n.copy(tick = (n.tick + d * maxOf(1, p / 12)).coerceIn(st * p - p * 45 / 100, st * p + p * 45 / 100)) } }
        } else when (e) {
            0 -> changer(false) { it.copy(proba = (it.proba + 0.1f * d).coerceIn(0f, 1f)) }
            1 -> changer(false) { it.copy(velocite = (it.velocite + 4f / 127f * d).coerceIn(0.02f, 1f)) }
            2 -> changer(false) { n -> val p = ligneDe(n.pad).pas; n.copy(longueur = (n.longueur + d * maxOf(1, p / 8)).coerceIn(1, p * 8)) }
            3 -> changer(false) { it.copy(ratchet = (it.ratchet + d).coerceIn(1, 4)) }
        }
        o.versionLocale++
    }

    val ctxOxi = LocalContext.current
    fun info(txt: String) = Toast.makeText(ctxOxi, txt, Toast.LENGTH_SHORT).show()
    fun aleatoire() {
        val rnd = java.util.Random()
        maj {
            notes.removeAll { it.pad == padRangee && pasDe(it.tick, lr.pas) < lr.n }
            for (st in 0 until lr.n) {
                if (!kg) { if (rnd.nextFloat() < 0.3f) notes.add(Note(st * lr.pas, padRangee, 0.5f + 0.5f * rnd.nextFloat(), lr.pas)) }
                else if (rnd.nextFloat() < 0.5f) {
                    val r = rnd.nextInt(8)
                    if (mode == 3) accordDe(r).forEach { notes.add(Note(st * lr.pas, padRangee, 0.8f, lr.pas, -1, it)) }
                    else notes.add(Note(st * lr.pas, padRangee, 0.6f + 0.4f * rnd.nextFloat(), lr.pas, -1, rangee(r).second))
                }
            }
        }
    }
    /** Euclidien : un coup de plus, réparti régulièrement sur la rangée. */
    fun euclide() {
        val ici = s.notes.filter { it.pad == padRangee && pasDe(it.tick, lr.pas) < lr.n }
        val k = (ici.map { pasDe(it.tick, lr.pas) }.toSet().size + 1) % (lr.n + 1)
        val acc = ici.firstOrNull()?.accord ?: rangee(7).second
        maj {
            notes.removeAll { it.pad == padRangee && pasDe(it.tick, lr.pas) < lr.n }
            for (i in 0 until lr.n) if (k > 0 && (i * k) / lr.n != ((i - 1) * k).floorDiv(lr.n)) notes.add(Note(i * lr.pas, padRangee, 0.8f, lr.pas, -1, if (kg) acc else 0f))
        }
        info("Euclidien : $k coups sur ${lr.n} pas")
    }
    if (o.suivre && etat.lecture && etat.tick >= 0 && padRangee !in s.lignes) {
        val pj = (etat.tick / lr.pas / 16).toInt().coerceIn(0, 3)
        if (pj != o.page) o.page = pj
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // ===== Colonne de gauche : mini écran, transport, pages, rangées, fenêtres
        Column(Modifier.width(132.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color.Black).padding(horizontal = 6.dp, vertical = 4.dp)) {
                Text((if (kg) "${tr.nom} ${MODES_OXI[mode]}" else "${tr.nom} MULTI"), color = Couleurs.Cyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
                Text(
                    when {
                        o.lier -> "LIER : touche la fin"
                        o.copie -> "COLLER : touche les pas"
                        kg -> "Rangée ${Gammes.nomNote(rangee(o.rangee).second)}"
                        else -> "${Projet.nomPad(padRangee)} ${projet.pads[padRangee].nom}"
                    },
                    color = if (o.lier || o.copie) Couleurs.Jaune else Couleurs.Texte, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp,
                )
                Text("${lr.n} pas · ${PAS_OXI.firstOrNull { it.first == lr.pas }?.second ?: "1/16"}", color = Couleurs.Texte2, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, lineHeight = 13.sp)
            }
            val rang = Modifier.fillMaxWidth().weight(1f)
            @Composable
            fun RowScope.B(nom: String, actif: Boolean = false, couleur: Color = Color(0xFF2A2B30), onClick: () -> Unit) {
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(if (actif) Couleurs.Cyan.copy(alpha = 0.4f) else couleur)
                        .border(1.dp, Color(0xFF45464C), RoundedCornerShape(6.dp)).clickable { onClick() },
                    contentAlignment = Alignment.Center,
                ) { Text(nom, color = Couleurs.Texte, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                B("●", etat.enregistrement, if (etat.enregistrement) Couleurs.Rouge else Color(0xFF2A2B30)) { actionRec(projet, etat) }
                B("▶", etat.lecture, if (etat.lecture) Couleurs.Vert else Color(0xFF2A2B30)) { actionPlay(etat) }
                B("■") { actionStop(etat) }
            }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (p in 0..1) B("${(p + 1) * 16}", o.page == p) { o.page = p } }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (p in 2..3) B("${(p + 1) * 16}", o.page == p) { o.page = p } }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                B("▲") { if (kg) o.decal += 1 else o.groupe = (o.groupe - 1).coerceAtLeast(0) }
                B("▼") { if (kg) o.decal -= 1 else o.groupe = (o.groupe + 1).coerceAtMost(7) }
            }
            Row(rang) { B("PISTE", o.fenetre == 2) { o.fenetre = 2 } }
            Row(rang) { B("OUTILS", o.fenetre == 3) { o.fenetre = 3 } }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                B("UNDO") { if (projet.peutAnnuler) { projet.annuler(); o.versionLocale++ } else info("Rien à annuler") }
                B("←") { etat.page = Page.PRINCIPALE }
            }
        }

        // ===== Boutons 1-8 : les tracks
        Column(Modifier.width(34.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 0 until 8) {
                val tri = projet.tracks[i]
                Box(
                    Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(5.dp))
                        .background(if (!tri.active) Color(0xFF151517) else if (i == t) Couleurs.Cyan.copy(alpha = 0.45f) else Color(0xFF2A2B30))
                        .border(1.dp, if (tri.mute) Couleurs.Jaune else Color(0xFF45464C), RoundedCornerShape(5.dp))
                        .clickable(enabled = tri.active) { projet.trackActive = i; o.choisi = null; o.rangee = 0; o.lier = false },
                    contentAlignment = Alignment.Center,
                ) { Text("${i + 1}", color = if (tri.active) Couleurs.Texte else Couleurs.Texte2.copy(alpha = 0.3f), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }

        // ===== Grille 16 x 8
        val rangees = (0 until 8).map { rangee(it) }
        val choisiAct by rememberUpdatedState(o.choisi)
        Canvas(
            Modifier.weight(1f).fillMaxHeight().pointerInput(t, mode, o.groupe, o.decal, o.page, projet.seqCourante, tr.gamme, tr.tonique, etat.octave, tr.typeAccord, tr.renversement, o.copie, o.lier, o.rangee) {
                fun cellule(p: Offset) = ((p.y / (size.height / 8f)).toInt().coerceIn(0, 7)) to (o.page * 16 + (p.x / (size.width / 16f)).toInt().coerceIn(0, 15))
                detectTapGestures(
                    onTap = { p ->
                        val (r, step) = cellule(p)
                        val (pad, acc) = rangee(r)
                        val l = ligneDe(pad)
                        val debut = step * l.pas
                        val tenu = choisiAct
                        when {
                            o.lier && tenu != null -> { // liaison : la note du pas tenu dure jusqu'au pas touché
                                val (padT, stT) = tenu
                                if (padT == pad && step > stT) {
                                    maj {
                                        val tiees = notes.filter { it.pad == padT && pasDe(it.tick, l.pas) == stT }
                                        notes.removeAll { it.pad == padT && pasDe(it.tick, l.pas) in (stT + 1)..step }
                                        notes.removeAll { n -> tiees.any { it === n } }
                                        notes.addAll(tiees.map { it.copy(longueur = (step - stT + 1) * l.pas) })
                                    }
                                    info("Liaison du pas ${stT + 1} au pas ${step + 1}")
                                } else info("Touche un pas plus loin sur la même rangée")
                                o.lier = false
                                o.choisi = null
                            }
                            o.copie -> {
                                val src = o.presse ?: return@detectTapGestures
                                maj { notes.removeAll { it.pad == pad && pasDe(it.tick, l.pas) == step }; notes.addAll(src.map { it.copy(tick = debut + it.tick, pad = if (kg) it.pad else pad, sauterTour = -1) }) }
                            }
                            // Multitrack : toucher une autre rangée la choisit d'abord (sans poser de note)
                            mode == 0 && r != o.rangee -> { o.rangee = r; etat.padLocal = pad % Projet.PADS_PAR_TRACK; Moteur.jouerAccord(pad, 0.8f, 0f) }
                            step >= l.n -> {}
                            else -> {
                                o.rangee = r
                                val ici = auPas(pad, step)
                                when (mode) {
                                    0 -> maj { if (ici.isNotEmpty()) notes.removeAll { n -> ici.any { it === n } } else notes.add(Note(debut, pad, 0.8f, l.pas)) }
                                    1 -> { val meme = ici.any { kotlin.math.abs(it.accord - acc) < 0.01f }; maj { notes.removeAll { n -> ici.any { it === n } }; if (!meme) notes.add(Note(debut, pad, 0.8f, l.pas, -1, acc)) } }
                                    2 -> { val meme = ici.filter { kotlin.math.abs(it.accord - acc) < 0.01f }; maj { if (meme.isNotEmpty()) notes.removeAll { n -> meme.any { it === n } } else notes.add(Note(debut, pad, 0.8f, l.pas, -1, acc)) } }
                                    else -> { val acs = accordDe(r); val meme = ici.isNotEmpty() && kotlin.math.abs(ici.minOf { it.accord } - acs.min()) < 0.01f
                                        maj { notes.removeAll { n -> ici.any { it === n } }; if (!meme) acs.forEach { notes.add(Note(debut, pad, 0.8f, l.pas, -1, it)) } } }
                                }
                                if (!etat.lecture && ici.isEmpty()) { if (mode == 3) accordDe(r).forEach { Moteur.jouerAccord(pad, 0.8f, it) } else Moteur.jouerAccord(pad, 0.8f, acc) }
                            }
                        }
                    },
                    onLongPress = { p ->
                        val (r, step) = cellule(p)
                        val pad = rangee(r).first
                        o.rangee = r
                        if (auPas(pad, step).isNotEmpty()) { o.choisi = pad to step; o.fenetre = 1 }
                        else info("Pas vide : touche-le d'abord pour poser une note")
                    },
                )
            },
        ) {
            val w = size.width / 16f
            val h = size.height / 8f
            for (r in 0 until 8) {
                val (pad, acc) = rangees[r]
                val l = ligneDe(pad)
                val notesR = s.notes.filter { it.pad == pad }
                val tonique = kg && Math.floorMod(Math.round(acc) - tr.tonique, 12) == 0
                for (c in 0 until 16) {
                    val step = o.page * 16 + c
                    val x = c * w
                    val y = r * h
                    val dans = step < l.n
                    val fond = when { !dans -> Color(0xFF111113); tonique -> Color(0xFF1E3330); c % 4 == 0 -> Color(0xFF2C2D33); else -> Color(0xFF202125) }
                    drawRect(fond, Offset(x + 2f, y + 2f), Size(w - 4f, h - 4f))
                    if (r == o.rangee && dans) drawRect(if (mode == 0) Couleurs.Cyan.copy(alpha = 0.7f) else Color(0xFF55565C), Offset(x + 2f, y + 2f), Size(w - 4f, h - 4f), style = Stroke(if (mode == 0) 2.5f else 1.5f))
                    val ici = if (dans) notesR.filter { pasDe(it.tick, l.pas) == step } else emptyList()
                    val liee = notesR.any { n -> val st = pasDe(n.tick, l.pas); st < step && st + (n.longueur + l.pas / 2) / l.pas > step && (mode == 0 || mode == 3 || kotlin.math.abs(n.accord - acc) < 0.01f) }
                    if (liee && ici.isEmpty()) drawRect((if (kg) Couleurs.Cyan else Couleurs.Rouge).copy(alpha = 0.3f), Offset(x, y + h * 0.3f), Size(w, h * 0.4f))
                    val n = when (mode) {
                        0 -> ici.firstOrNull()
                        3 -> ici.takeIf { it.isNotEmpty() && kotlin.math.abs(it.minOf { a -> a.accord } - accordDe(r).min()) < 0.01f }?.first()
                        else -> ici.firstOrNull { kotlin.math.abs(it.accord - acc) < 0.01f }
                    } ?: continue
                    val a = 0.35f + 0.65f * n.velocite.coerceIn(0f, 1f)
                    drawRect((if (kg) Couleurs.Cyan else Couleurs.Rouge).copy(alpha = if (n.proba < 1f) a * 0.55f else a), Offset(x + 2f, y + 2f), Size(w - 4f, h - 4f))
                    if (n.proba < 1f) drawRect(Color.White.copy(alpha = 0.7f), Offset(x + 4f, y + 4f), Size((w - 8f) * n.proba, 3f))
                    for (k in 1 until n.ratchet.coerceAtMost(4)) drawCircle(Color.White, 2.5f, Offset(x + 6f + (k - 1) * 7f, y + h - 7f))
                    val micro = n.tick - step * l.pas
                    if (micro != 0) drawRect(Couleurs.Jaune, Offset(x + w / 2f + micro.toFloat() / l.pas * w - 1.5f, y + h - 4f), Size(3f, 3f))
                    if (choisiAct?.let { it.first == pad && it.second == step } == true) drawRect(Couleurs.Jaune, Offset(x + 2f, y + 2f), Size(w - 4f, h - 4f), style = Stroke(3f))
                }
                if (etat.lecture && etat.tick >= 0) {
                    val stepJoue = if (pad !in s.lignes) (etat.tick / l.pas).toInt() else {
                        val k = Math.floorDiv(etat.posAbs - etat.origine, l.pas.toLong()); val nn = l.n.toLong()
                        when (l.sens) { 0 -> Math.floorMod(k, nn).toInt(); 1 -> (nn - 1 - Math.floorMod(k, nn)).toInt(); 2 -> { val cc = maxOf(1L, 2 * nn - 2); val r2 = Math.floorMod(k, cc); (if (r2 < nn) r2 else cc - r2).toInt() }; else -> -1 }
                    }
                    if (stepJoue in (o.page * 16) until (o.page * 16 + 16)) drawRect(Color.White.copy(alpha = 0.22f), Offset((stepJoue - o.page * 16) * w, r * h), Size(w, h))
                }
            }
        }
    }

    // ===== Petites fenêtres par-dessus la grille
    if (o.fenetre != 0) {
        Dialog(onDismissRequest = { o.fenetre = 0; o.choisi = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                Modifier.width(600.dp).heightIn(max = 360.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1D21)).border(1.dp, Color(0xFF45464C), RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (o.fenetre) {
                    1 -> {
                        val sel = o.choisi
                        val ici = sel?.let { (pad, st) -> auPas(pad, st) }.orEmpty()
                        if (sel == null || ici.isEmpty()) { o.fenetre = 0; return@Column }
                        val (pad, st) = sel
                        val p = ligneDe(pad).pas
                        val n0 = ici.first()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("PAS ${st + 1} · ${if (kg) ici.sortedBy { it.accord }.joinToString(" ") { Gammes.nomNote(it.accord) } else Projet.nomPad(pad)}", color = Couleurs.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Bouton("✓", taille = 13) { o.fenetre = 0; o.choisi = null }
                        }
                        val debutModif = remember(sel) { mutableStateOf(true) }
                        fun ch(f: (Note) -> Note) { changer(debutModif.value, f); debutModif.value = false }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                MiniReglage("Vélocité", n0.velocite, 0.05f..1f, "${(n0.velocite * 127).roundToInt()}") { v -> ch { it.copy(velocite = v) } }
                                MiniReglage("Durée", n0.longueur.toFloat() / p, 0.1f..8f, "%.1f pas".format(n0.longueur.toFloat() / p)) { v -> ch { it.copy(longueur = maxOf(1, (v * p).roundToInt())) } }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                MiniReglage("Probabilité", n0.proba, 0f..1f, "${(n0.proba * 100).roundToInt()} %") { v -> ch { it.copy(proba = v) } }
                                val micro = (n0.tick - st * p).toFloat() / p
                                MiniReglage("Décalage", micro, -0.45f..0.45f, "${if (micro >= 0) "+" else ""}${(micro * 100).roundToInt()} %") { v -> ch { it.copy(tick = st * p + (v * p).roundToInt()) } }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("RATCHET", color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            for (k in 1..4) Choix("$k", n0.ratchet == k, Modifier.weight(1f), taille = 12) { ch { it.copy(ratchet = k) } }
                            if (kg) {
                                Text("  OCT", color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Bouton("−", Modifier.width(40.dp), taille = 13) { ch { it.copy(accord = it.accord - 12f) } }
                                Bouton("+", Modifier.width(40.dp), taille = 13) { ch { it.copy(accord = it.accord + 12f) } }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Bouton("Copier", Modifier.weight(1f), taille = 13) { o.presse = ici.map { it.copy(tick = it.tick - st * p) }; o.copie = true; o.fenetre = 0; o.choisi = null; info("Touche les pas où coller, puis OUTILS → Fin du collage") }
                            Bouton("Lier →", Modifier.weight(1f), taille = 13) { o.lier = true; o.fenetre = 0; info("Touche le dernier pas de la note") }
                            Bouton("Effacer", Modifier.weight(1f), couleur = Couleurs.PadVide, taille = 13) { maj { notes.removeAll { n -> ici.any { it === n } } }; o.fenetre = 0; o.choisi = null }
                        }
                    }
                    2 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (kg) "PISTE ${tr.nom}" else "RANGÉE ${Projet.nomPad(padRangee)} ${projet.pads[padRangee].nom}", color = Couleurs.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Bouton("✓", taille = 13) { o.fenetre = 0 }
                        }
                        if (kg) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (m in 1..3) Choix(MODES_OXI[m], mode == m, Modifier.weight(1f), taille = 12) { o.mode = m } }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("LONGUEUR", color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(76.dp))
                            Bouton("−", Modifier.width(40.dp), taille = 13) { reglerLigne(lr.copy(n = (lr.n - 1).coerceAtLeast(1))) }
                            Text("${lr.n}", color = Couleurs.Texte, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(30.dp), textAlign = TextAlign.Center)
                            Bouton("+", Modifier.width(40.dp), taille = 13) { reglerLigne(lr.copy(n = (lr.n + 1).coerceAtMost(64))) }
                            for (n in listOf(8, 16, 32, 64)) Choix("$n", lr.n == n, Modifier.weight(1f), taille = 11) { reglerLigne(lr.copy(n = n)) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("PAS", color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(76.dp))
                            for ((v, nom) in PAS_OXI) Choix(nom, lr.pas == v, Modifier.weight(1f), taille = 11) { reglerLigne(lr.copy(pas = v)) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("SENS", color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(76.dp))
                            listOf("→", "←", "↔", "?").forEachIndexed { i, nom -> Choix(nom, lr.sens == i, Modifier.weight(1f), taille = 13) { reglerLigne(lr.copy(sens = i)) } }
                        }
                        if (kg) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.weight(1f)) { MenuValeur(Gammes.NOMS[tr.gamme], Gammes.NOMS.mapIndexed { i, n -> n to i }, modifier = Modifier.fillMaxWidth()) { tr.gamme = it } }
                            Box(Modifier.weight(0.6f)) { MenuValeur(Gammes.NOTES[tr.tonique], Gammes.NOTES.mapIndexed { i, n -> n to i }, modifier = Modifier.fillMaxWidth()) { tr.tonique = it } }
                            if (mode == 3) Box(Modifier.weight(1f)) {
                                val types = Gammes.typesAccord(tr.gamme)
                                MenuValeur(types[tr.typeAccord.coerceIn(0, types.lastIndex)], types.mapIndexed { i, n -> n to i }, modifier = Modifier.fillMaxWidth()) { tr.typeAccord = it }
                            }
                        }
                        Choix(if (o.suivre) "La page suit la lecture" else "Page fixe pendant la lecture", o.suivre, Modifier.fillMaxWidth(), taille = 12) { o.suivre = !o.suivre }
                    }
                    else -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("OUTILS · ${if (kg) tr.nom else "rangée ${Projet.nomPad(padRangee)}"}", color = Couleurs.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Bouton("✓", taille = 13) { o.fenetre = 0 }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Bouton("Aléatoire", Modifier.weight(1f), taille = 13) { aleatoire() }
                            Bouton("Euclidien +1", Modifier.weight(1f), taille = 13) { euclide() }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Bouton("◀ Décaler", Modifier.weight(1f), taille = 13) { transformer { Math.floorMod(it - 1, lr.n) } }
                            Bouton("Décaler ▶", Modifier.weight(1f), taille = 13) { transformer { Math.floorMod(it + 1, lr.n) } }
                            Bouton("⇄ Inverser", Modifier.weight(1f), taille = 13) { transformer { if (it < lr.n) lr.n - 1 - it else null } }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (o.copie) Bouton("Fin du collage", Modifier.weight(1f), couleur = Couleurs.RougeSombre, taille = 13) { o.copie = false; o.fenetre = 0 }
                            Bouton("Effacer la rangée", Modifier.weight(1f), couleur = Couleurs.PadVide, taille = 13) {
                                val maintenant = System.currentTimeMillis()
                                if (maintenant - o.effacer > 1500) { o.effacer = maintenant; info("Touche encore pour effacer") }
                                else { o.effacer = 0; maj { notes.removeAll { it.pad == padRangee } }; o.fenetre = 0 }
                            }
                        }
                        Aide("Les outils agissent sur la rangée choisie (drum) ou sur toute la piste (keygroup).")
                    }
                }
            }
        }
    }
}

/** Réglage compact des fenêtres du séquenceur : glisser horizontalement. */
@Composable
private fun MiniReglage(titre: String, valeur: Float, plage: ClosedFloatingPointRange<Float>, texte: String, changer: (Float) -> Unit) {
    val v by rememberUpdatedState(valeur)
    val ch by rememberUpdatedState(changer)
    Column {
        Row { Text(titre.uppercase(), color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text(texte, color = Couleurs.Cyan, fontSize = 11.sp) }
        Canvas(
            Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(6.dp)).background(Couleurs.PadVide).pointerInput(Unit) {
                var courant = 0f
                detectHorizontalDragGestures(onDragStart = { courant = v }) { c, dx ->
                    c.consume()
                    courant = (courant + dx / size.width * (plage.endInclusive - plage.start)).coerceIn(plage.start, plage.endInclusive)
                    ch(courant)
                }
            },
        ) {
            val f = ((v - plage.start) / (plage.endInclusive - plage.start)).coerceIn(0f, 1f)
            drawRect(Couleurs.Cyan.copy(alpha = 0.55f), Offset.Zero, Size(size.width * f, size.height))
        }
    }
}

/** Encodeur de l'OXI : glisser pour tourner (crans), toucher pour son action. */
@Composable
private fun EncodeurOxi(nom: String, angle: Float, allume: Boolean, debut: () -> Unit, tourner: (Int) -> Unit, toucher: () -> Unit) {
    val tournerAct by rememberUpdatedState(tourner)
    val toucherAct by rememberUpdatedState(toucher)
    val debutAct by rememberUpdatedState(debut)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(62.dp)) {
        Canvas(
            Modifier.size(34.dp).pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val bas = awaitPointerEvent().changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                        bas.consume()
                        var cumul = 0f
                        var bouge = false
                        val cran = 12.dp.toPx()
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == bas.id } ?: break
                            if (!c.pressed) break
                            val d = (c.previousPosition.y - c.position.y) + (c.position.x - c.previousPosition.x)
                            cumul += d
                            if (!bouge && kotlin.math.abs(cumul) > viewConfiguration.touchSlop) { bouge = true; debutAct() }
                            if (bouge) while (kotlin.math.abs(cumul) >= cran) { val s = if (cumul > 0) 1 else -1; tournerAct(s); cumul -= s * cran }
                            c.consume()
                        }
                        if (!bouge) toucherAct()
                    }
                }
            },
        ) {
            val r = size.minDimension / 2f
            drawCircle(if (allume) Couleurs.Cyan else Color(0xFF3A3B40), r)
            drawCircle(Color(0xFF1B1C20), r - 4f)
            val a = Math.toRadians(angle.toDouble() - 90.0)
            drawLine(Color.White, center, center + Offset((r * 0.75f * kotlin.math.cos(a)).toFloat(), (r * 0.75f * kotlin.math.sin(a)).toFloat()), 4f, StrokeCap.Round)
        }
        Text(nom, color = if (allume) Couleurs.Cyan else Couleurs.Texte2, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 11.sp)
    }
}

// ---------- Séquences (Next Sequence) et Song ----------

@Composable
private fun PageSequences(projet: Projet, etat: EtatUi) {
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
private fun programmer(etat: EtatUi, cle: String, action: () -> Unit) {
    if (etat.muteSync && etat.lecture) {
        if (etat.enAttente.remove(cle) == null) etat.enAttente[cle] = action
    } else action()
}

@Composable
private fun PageMute(projet: Projet, etat: EtatUi) {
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
private fun CaseMute(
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
            .border(2.dp, if (attente) Couleurs.Jaune else if (active) Color.White else Couleurs.Bord, forme)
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

// ---------- Projets ----------

@Composable
private fun PageProjets(projet: Projet) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var liste by remember { mutableStateOf(Projets.liste(ctx)) }
    var dialogue by remember { mutableStateOf<Pair<String, String>?>(null) } // (action, projet visé)
    var menu by remember { mutableStateOf<String?>(null) }
    var aExporter by remember { mutableStateOf<String?>(null) }
    var occupe by remember { mutableStateOf(false) }
    fun rafraichir() { liste = Projets.liste(ctx) }
    fun message(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()
    /** Change de projet : l'actuel est enregistré, l'app se relance sur l'autre. */
    fun basculer(nom: String) {
        projet.enregistrer()
        projet.gele = true
        Projets.definirCourant(ctx, nom)
        (ctx as? Activity)?.recreate()
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val nom = aExporter ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            occupe = true
            scope.launch {
                projet.enregistrer()
                val r = withContext(Dispatchers.IO) { runCatching { Projets.exporter(ctx, nom, uri) } }
                occupe = false
                message(r.fold({ "« $nom » exporté" }, { "Export impossible : ${it.message}" }))
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            occupe = true
            scope.launch {
                val base = runCatching {
                    ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull()?.substringBeforeLast('.') ?: "Importé"
                val r = withContext(Dispatchers.IO) { runCatching { Projets.importer(ctx, uri, base) } }
                occupe = false
                r.fold({ rafraichir(); message("Projet « $it » importé") }, { message("Import impossible : ${it.message}") })
            }
        }
    }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black).padding(12.dp)) {
        Text("PROJET OUVERT", color = Couleurs.Texte2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(projet.nom, color = Couleurs.Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Enregistré tout seul en quittant l'app et en changeant de projet.", color = Couleurs.Texte2, fontSize = 12.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("Enregistrer", Modifier.weight(1f), couleur = Couleurs.RougeSombre) { projet.enregistrer(); rafraichir(); message("« ${projet.nom} » enregistré") }
        Bouton("Enregistrer sous…", Modifier.weight(1.2f)) { dialogue = "sous" to projet.nom }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("+ Nouveau projet", Modifier.weight(1.2f), couleur = Couleurs.RougeSombre) { dialogue = "nouveau" to "" }
        Bouton("Importer (.zip)", Modifier.weight(1f), active = !occupe) { importer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
    }
    if (occupe) Aide("Patiente…")
    Titre("Projets (${liste.size})")
    for (p in liste) {
        val ouvert = p.nom == projet.nom
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (ouvert) Couleurs.RougeSombre else Couleurs.Pad)
                .clickable { menu = if (menu == p.nom) null else p.nom }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.nom + if (ouvert) "  (ouvert)" else "", color = Couleurs.Texte, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        java.text.SimpleDateFormat("d MMM yyyy · HH:mm", java.util.Locale.FRANCE).format(java.util.Date(p.date)) + " · " + "%.1f Mo".format(p.octets / 1e6),
                        color = Couleurs.Texte2, fontSize = 12.sp,
                    )
                }
                Text(if (menu == p.nom) "▲" else "▼", color = Couleurs.Texte2, fontSize = 14.sp)
            }
            if (menu == p.nom) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!ouvert) Bouton("Ouvrir", Modifier.weight(1f), couleur = Couleurs.Rouge, taille = 13) { basculer(p.nom) }
                    Bouton("Renommer", Modifier.weight(1f), taille = 13) { dialogue = "renommer" to p.nom }
                    Bouton("Dupliquer", Modifier.weight(1f), taille = 13) { if (ouvert) projet.enregistrer(); Projets.dupliquer(ctx, p.nom, p.nom + " copie"); rafraichir() }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Bouton("Exporter (.zip)", Modifier.weight(1f), taille = 13, active = !occupe) { aExporter = p.nom; exporter.launch("${p.nom}.zip") }
                    if (!ouvert) Bouton("Supprimer", Modifier.weight(1f), couleur = Couleurs.PadVide, taille = 13) { dialogue = "supprimer" to p.nom }
                }
            }
        }
    }
    Aide("Les projets sont dans le stockage de l'app : ils disparaissent si tu la désinstalles. « Exporter » crée un .zip (projet + sons) dans le téléphone ou sur Drive, pour garder une copie ou le passer à un autre téléphone ; « Importer » le reprend.")

    dialogue?.let { (action, cible) ->
        if (action == "supprimer") {
            AlertDialog(
                onDismissRequest = { dialogue = null }, containerColor = Couleurs.Panneau,
                title = { Text("Supprimer « $cible » ?", color = Couleurs.Texte) },
                text = { Text("Le projet et ses sons seront effacés définitivement.", color = Couleurs.Texte2) },
                confirmButton = { TextButton(onClick = { Projets.supprimer(ctx, cible); dialogue = null; menu = null; rafraichir() }) { Text("Supprimer") } },
                dismissButton = { TextButton(onClick = { dialogue = null }) { Text("Annuler") } },
            )
        } else {
            var nom by remember(action, cible) { mutableStateOf(when (action) { "sous" -> "$cible copie"; "renommer" -> cible; else -> Projets.nomLibre(ctx, "Projet ${liste.size + 1}") }) }
            AlertDialog(
                onDismissRequest = { dialogue = null }, containerColor = Couleurs.Panneau,
                title = { Text(when (action) { "sous" -> "Enregistrer sous"; "renommer" -> "Renommer"; else -> "Nouveau projet" }, color = Couleurs.Texte) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = nom, onValueChange = { nom = it }, singleLine = true, label = { Text("Nom du projet") })
                        if (action == "nouveau") Aide("Le projet ouvert est enregistré, puis un projet vide s'ouvre (avec le kit d'usine sur la track 1).")
                        if (action == "sous") Aide("Une copie du projet est enregistrée sous ce nom, et c'est elle qui reste ouverte.")
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        dialogue = null
                        when (action) {
                            "nouveau" -> basculer(Projets.nouveau(ctx, nom))
                            "sous" -> { projet.enregistrer(); basculer(Projets.dupliquer(ctx, projet.nom, nom)) }
                            else -> {
                                if (cible == projet.nom) {
                                    projet.enregistrer()
                                    projet.gele = true // l'ancien dossier va changer de nom
                                    basculer(Projets.renommer(ctx, cible, nom))
                                } else { Projets.renommer(ctx, cible, nom); rafraichir() }
                            }
                        }
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { dialogue = null }) { Text("Annuler") } },
            )
        }
    }
}

// ---------- Façades des instruments (inspirées des modules, dessins originaux) ----------

private data class Quad(val a: String, val b: Boolean, val c: Color, val d: () -> Unit)

/** Bouton rotatif : glisser vers le haut ou la droite pour monter, double-toucher pour la valeur par défaut. */
@Composable
private fun Potard(
    nom: String, valeur: Float, plage: ClosedFloatingPointRange<Float>, defaut: Float, taille: androidx.compose.ui.unit.Dp,
    capuchon: Color, texte: Color, entier: Boolean = false, changer: (Float) -> Unit,
) {
    val v by rememberUpdatedState(valeur)
    val ch by rememberUpdatedState(changer)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(taille)
                .pointerInput("tap") { detectTapGestures(onDoubleTap = { ch(defaut) }) }
                .pointerInput("drag") {
                    var courant = 0f
                    detectDragGestures(onDragStart = { courant = v }) { c, d ->
                        c.consume()
                        courant = (courant + (d.x - d.y) / 220.dp.toPx() * (plage.endInclusive - plage.start)).coerceIn(plage.start, plage.endInclusive)
                        ch(if (entier) Math.round(courant).toFloat() else courant)
                    }
                },
        ) {
            val r = size.minDimension / 2f
            val f = ((v - plage.start) / (plage.endInclusive - plage.start)).coerceIn(0f, 1f)
            for (k in 0..10) { // graduations
                val a = Math.toRadians(135.0 + 27.0 * k)
                drawLine(texte.copy(alpha = 0.5f), center + Offset((r * 0.86f * kotlin.math.cos(a)).toFloat(), (r * 0.86f * kotlin.math.sin(a)).toFloat()), center + Offset((r * kotlin.math.cos(a)).toFloat(), (r * kotlin.math.sin(a)).toFloat()), 1.5f)
            }
            drawCircle(Color.Black.copy(alpha = 0.25f), r * 0.80f, center + Offset(0f, 3f))
            drawCircle(Color(0xFF1E1E20), r * 0.80f)
            drawCircle(capuchon, r * 0.62f)
            val a = Math.toRadians(135.0 + 270.0 * f)
            drawLine(if (capuchon.luminance() > 0.5f) Color.Black else Color.White, center + Offset((r * 0.15f * kotlin.math.cos(a)).toFloat(), (r * 0.15f * kotlin.math.sin(a)).toFloat()), center + Offset((r * 0.74f * kotlin.math.cos(a)).toFloat(), (r * 0.74f * kotlin.math.sin(a)).toFloat()), 4f, StrokeCap.Round)
        }
        Text(nom, color = texte, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 11.sp)
    }
}

/** Panneau de façade : fond, titre gravé. */
@Composable
private fun Facade(titre: String, fond: Color, encre: Color, contenu: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(fond).border(1.dp, Color.Black.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(encre.copy(alpha = 0.6f)))
            Text(titre, color = encre, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.weight(1f).padding(horizontal = 8.dp), textAlign = TextAlign.Center)
            Box(Modifier.size(7.dp).clip(CircleShape).background(encre.copy(alpha = 0.6f)))
        }
        contenu()
    }
}

@Composable
private fun Led(allumee: Boolean, couleur: Color, taille: androidx.compose.ui.unit.Dp = 12.dp, onClick: (() -> Unit)? = null) {
    Box(
        Modifier.size(taille).clip(CircleShape).background(if (allumee) couleur else Color(0xFF3A3A3A)).border(1.dp, Color.Black.copy(alpha = 0.5f), CircleShape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
    )
}

/** Bouton poussoir de façade. */
@Composable
private fun Poussoir(texte: String, encre: Color, onClick: () -> Unit) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF2B2B2D)).border(2.dp, Color(0xFF8A8A8A), CircleShape).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Text(texte, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

private val COULEURS_BANQUES = listOf(Color(0xFFFFB020), Color(0xFF39D353), Color(0xFFFF4040))

/** Façade du macro-oscillateur (moteur Plaits). */
@Composable
private fun FacadePlaits(s: List<Float>, regler: (Int, Float) -> Unit) {
    val encre = Color(0xFF26272A)
    val m = s[Synthe.MOTEUR].roundToInt().coerceIn(0, 23)
    val banque = m / 8
    Facade("MACRO OSCILLATEUR", Color(0xFFE4E4E0), encre) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Poussoir("◀", encre) { regler(Synthe.MOTEUR, ((m + 23) % 24).toFloat()) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { for (i in 0 until 8) Led(i == m % 8, COULEURS_BANQUES[banque], 14.dp) { regler(Synthe.MOTEUR, (banque * 8 + i).toFloat()) } }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (b in 0 until 3) Box(Modifier.size(width = 26.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(if (b == banque) COULEURS_BANQUES[b] else COULEURS_BANQUES[b].copy(alpha = 0.25f)).clickable { regler(Synthe.MOTEUR, (b * 8 + m % 8).toFloat()) })
                }
                Text(Synthe.MOTEURS[m].first, color = encre, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Poussoir("▶", encre) { regler(Synthe.MOTEUR, ((m + 1) % 24).toFloat()) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("FRÉQUENCE", s[Synthe.TRANSPO], -24f..24f, 0f, 84.dp, Color(0xFFF2F2F2), encre, entier = true) { regler(Synthe.TRANSPO, it) }
            Potard("HARMONIQUES", s[Synthe.HARMO], 0f..1f, 0.5f, 84.dp, Color(0xFFF2F2F2), encre) { regler(Synthe.HARMO, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("TIMBRE", s[Synthe.TIMBRE], 0f..1f, 0.5f, 62.dp, Color(0xFFE85A4F), encre) { regler(Synthe.TIMBRE, it) }
            Potard("MORPH", s[Synthe.MORPH], 0f..1f, 0.5f, 62.dp, Color(0xFFE85A4F), encre) { regler(Synthe.MORPH, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("DÉCLIN", s[Synthe.DECLIN], 0f..1f, 0.5f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.DECLIN, it) }
            Potard("COULEUR", s[Synthe.COULEUR], 0f..1f, 0.5f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.COULEUR, it) }
            Potard("OUT/AUX", s[Synthe.AUX], 0f..1f, 0f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.AUX, it) }
            Potard("VOLUME", s[Synthe.VOLUME], 0f..1f, 0.8f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.VOLUME, it) }
        }
        Text(Synthe.MOTEURS[m].second, color = encre.copy(alpha = 0.7f), fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

private val COULEURS_MODELES = listOf(Color(0xFF39D353), Color(0xFFFFB020), Color(0xFFFF4040), Color(0xFF4FB3FF), Color(0xFFC77DFF), Color(0xFFF2F2F2))

/** Façade du résonateur (moteur Rings). */
@Composable
private fun FacadeRings(s: List<Float>, regler: (Int, Float) -> Unit) {
    val encre = Color(0xFF26272A)
    val mr = s[Synthe.MODELE_RINGS].roundToInt().coerceIn(0, 5)
    val poly = s[Synthe.POLY_RINGS].roundToInt().coerceIn(0, 2)
    Facade("RÉSONATEUR", Color(0xFFDADAD5), encre) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (i in 0 until 3) Led(i <= poly, Color(0xFF39D353), 10.dp) }
                Poussoir("${listOf(1, 2, 4)[poly]}", encre) { regler(Synthe.POLY_RINGS, ((poly + 1) % 3).toFloat()) }
                Text("POLYPHONIE", color = encre, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Led(true, COULEURS_MODELES[mr], 12.dp)
                Poussoir("M", encre) { regler(Synthe.MODELE_RINGS, ((mr + 1) % 6).toFloat()) }
                Text(Synthe.MODELES_RINGS[mr].first.uppercase(), color = encre, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("FRÉQUENCE", s[Synthe.TRANSPO], -24f..24f, 0f, 80.dp, Color(0xFFF2F2F2), encre, entier = true) { regler(Synthe.TRANSPO, it) }
            Potard("STRUCTURE", s[Synthe.HARMO], 0f..1f, 0.3f, 80.dp, Color(0xFFF2F2F2), encre) { regler(Synthe.HARMO, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("BRILLANCE", s[Synthe.TIMBRE], 0f..1f, 0.6f, 58.dp, Color(0xFF4FB3FF), encre) { regler(Synthe.TIMBRE, it) }
            Potard("AMORTISS.", s[Synthe.MORPH], 0f..1f, 0.55f, 58.dp, Color(0xFF4FB3FF), encre) { regler(Synthe.MORPH, it) }
            Potard("POSITION", s[Synthe.DECLIN], 0f..1f, 0.3f, 58.dp, Color(0xFF4FB3FF), encre) { regler(Synthe.DECLIN, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("LARGEUR", s[Synthe.AUX], 0f..1f, 0.6f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.AUX, it) }
            Potard("VÉL→BRILL.", s[Synthe.VEL_TIMBRE], 0f..1f, 0.3f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.VEL_TIMBRE, it) }
            Potard("VOLUME", s[Synthe.VOLUME], 0f..1f, 0.8f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.VOLUME, it) }
        }
        Text(Synthe.MODELES_RINGS[mr].second, color = encre.copy(alpha = 0.7f), fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

/** Façade de l'Acid 303 : panneau argenté, boutons noirs en ligne. */
@Composable
private fun FacadeAcid(s: List<Float>, regler: (Int, Float) -> Unit) {
    val encre = Color(0xFF1B1B1D)
    Facade("ACID 303", Color(0xFFC8C9CC), encre) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF2A2A2C)))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Potard("TUNING", s[Synthe.TRANSPO], -24f..24f, 0f, 50.dp, Color(0xFF151517), encre, entier = true) { regler(Synthe.TRANSPO, it) }
            Potard("CUT OFF", s[Synthe.HARMO], 0f..1f, 0.35f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.HARMO, it) }
            Potard("RESO", s[Synthe.TIMBRE], 0f..1f, 0.7f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.TIMBRE, it) }
            Potard("ENV MOD", s[Synthe.MORPH], 0f..1f, 0.6f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.MORPH, it) }
            Potard("DECAY", s[Synthe.DECLIN], 0f..1f, 0.25f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.DECLIN, it) }
            Potard("ACCENT", s[Synthe.COULEUR], 0f..1f, 0.6f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.COULEUR, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            // Inverseur de forme d'onde
            val carre = s[Synthe.AUX] >= 0.5f
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("⩘", color = encre, fontSize = 14.sp)
                    Box(Modifier.size(width = 44.dp, height = 22.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF2A2A2C)).clickable { regler(Synthe.AUX, if (carre) 0f else 1f) }, contentAlignment = if (carre) Alignment.CenterEnd else Alignment.CenterStart) {
                        Box(Modifier.padding(3.dp).size(16.dp).clip(CircleShape).background(Color(0xFFE6E6E6)))
                    }
                    Text("⊓", color = encre, fontSize = 14.sp)
                }
                Text("WAVEFORM", color = encre, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Potard("SLIDE", s[Synthe.GLISSE], 0f..1f, 0.3f, 44.dp, Color(0xFF151517), encre) { regler(Synthe.GLISSE, it) }
            Potard("VOLUME", s[Synthe.VOLUME], 0f..1f, 0.8f, 44.dp, Color(0xFF151517), encre) { regler(Synthe.VOLUME, it) }
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF2A2A2C)))
    }
}

// ---------- Synthé Plaits (tracks keygroup) ----------

@Composable
private fun PageSynth(projet: Projet, etat: EtatUi) {
    val t = projet.trackActive
    val tr = projet.tracks[t]
    if (tr.type != 1) { Aide("Cette page sert aux tracks keygroup. Crée une track « + Keygroup » depuis la page principale."); return }
    var grille by remember { mutableStateOf(false) }
    fun regler(k: Int, v: Float) {
        tr.synth[k] = v
        projet.appliquerSynth(t)
        Mod.apprendre(projet, Cible(4, t, k))
    }
    val s = tr.synth
    val src = s[Synthe.SOURCE].roundToInt()
    Titre("Moteur de son")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (k in listOf(Synthe.SRC_PLAITS, Synthe.SRC_303, Synthe.SRC_RINGS, Synthe.SRC_SAMPLE)) {
            Choix(Synthe.SOURCES[k], src == k, Modifier.weight(1f), taille = 13) {
                if (k != src) {
                    Synthe.preReglages(k).forEach { (i, v) -> tr.synth[i] = v }
                    tr.synth[Synthe.SOURCE] = k.toFloat()
                    projet.appliquerSynth(t)
                }
            }
        }
    }
    if (src == Synthe.SRC_SAMPLE) {
        Aide("La track joue le son du pad A1 en gamme sur les pads. Charge-le et règle-le dans Pad Edit (bouton ci-dessous).")
        Bouton("Ouvrir Pad Edit (pad A1)", Modifier.fillMaxWidth()) { etat.padLocal = 0; etat.banque = 0; etat.page = Page.PAD_EDIT }
        return
    }
    if (src == Synthe.SRC_303) {
        FacadeAcid(s) { k, v -> regler(k, v) }
        Aide("Glisse un bouton vers le haut ou la droite pour le tourner, double-touche pour revenir au réglage de départ. Accent : frappe forte (vélocité 100 sur 127 ou plus). Slide : une note jouée en tenant la précédente, ou deux notes qui se chevauchent en séquence.")
        Bouton("Jouer aux pads", Modifier.fillMaxWidth().height(54.dp), couleur = Couleurs.RougeSombre) { etat.page = Page.PADS }
        return
    }
    if (src == Synthe.SRC_RINGS) {
        FacadeRings(s) { k, v -> regler(k, v) }
        Aide("Chaque note pince le résonateur. POLYPHONIE et M (modèle) se changent en touchant les poussoirs. Double-touche un bouton pour revenir au réglage de départ.")
        Bouton("Jouer aux pads", Modifier.fillMaxWidth().height(54.dp), couleur = Couleurs.RougeSombre) { etat.page = Page.PADS }
        return
    }
    FacadePlaits(s) { k, v -> regler(k, v) }
    Titre("Enveloppe")
    val adsr = s[Synthe.MODE_ENV] >= 0.5f
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("ADSR (notes tenues)", adsr, Modifier.weight(1.2f), taille = 13) { regler(Synthe.MODE_ENV, 1f) }
        Choix("LPG (percussif)", !adsr, Modifier.weight(1f), taille = 13) { regler(Synthe.MODE_ENV, 0f) }
    }
    if (adsr) {
        Reglage("Attaque", s[Synthe.ATT], 0.001f..3f, "%.3f s".format(s[Synthe.ATT]), 0.005f) { regler(Synthe.ATT, it) }
        Reglage("Déclin", s[Synthe.DEC], 0.01f..3f, "%.2f s".format(s[Synthe.DEC]), 0.3f) { regler(Synthe.DEC, it) }
        Reglage("Maintien", s[Synthe.SUS], 0f..1f, pourcent(s[Synthe.SUS]), 0.7f) { regler(Synthe.SUS, it) }
        Reglage("Relâchement", s[Synthe.REL], 0.005f..5f, "%.2f s".format(s[Synthe.REL]), 0.3f) { regler(Synthe.REL, it) }
    } else {
        Reglage("Déclin", s[Synthe.DECLIN], 0f..1f, pourcent(s[Synthe.DECLIN]), 0.5f) { regler(Synthe.DECLIN, it) }
        Reglage("Couleur du LPG", s[Synthe.COULEUR], 0f..1f, pourcent(s[Synthe.COULEUR]), 0.5f) { regler(Synthe.COULEUR, it) }
        Aide("Le LPG de Plaits : chaque note frappe un filtre-ampli qui retombe tout seul (déclin). La couleur va d'un simple VCA à un filtre qui s'assombrit.")
    }
    Titre("Jeu")
    Reglage("Volume", s[Synthe.VOLUME], 0f..1f, pourcent(s[Synthe.VOLUME]), 0.8f) { regler(Synthe.VOLUME, it) }
    Reglage("Transposition", s[Synthe.TRANSPO], -24f..24f, "%+d dt".format(s[Synthe.TRANSPO].roundToInt()), 0f, entier = true) { regler(Synthe.TRANSPO, it) }
    Reglage("Vélocité → timbre", s[Synthe.VEL_TIMBRE], 0f..1f, pourcent(s[Synthe.VEL_TIMBRE]), 0.3f) { regler(Synthe.VEL_TIMBRE, it) }
    Reglage("Sortie OUT ↔ AUX", s[Synthe.AUX], 0f..1f, if (s[Synthe.AUX] < 0.02f) "OUT" else if (s[Synthe.AUX] > 0.98f) "AUX" else pourcent(s[Synthe.AUX]), 0f) { regler(Synthe.AUX, it) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("Poly (8 voix)", s[Synthe.MONO] < 0.5f, Modifier.weight(1f), taille = 13) { regler(Synthe.MONO, 0f) }
        Choix("Mono", s[Synthe.MONO] >= 0.5f, Modifier.weight(1f), taille = 13) { regler(Synthe.MONO, 1f) }
    }
    Aide("AUX est la deuxième sortie de Plaits : une variante du son (sous-oscillateur, autre forme d'onde, bruit…). Les inserts, le Mixer et la page Mod (cible « Synth ») s'appliquent à cette track comme aux autres.")
    Bouton("Jouer aux pads", Modifier.fillMaxWidth().height(54.dp), couleur = Couleurs.RougeSombre) { etat.page = Page.PADS }
}

// ---------- Sampler ----------

@Composable
private fun PageSampler(projet: Projet, etat: EtatUi) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val rec = remember { Enregistreur() }
    var permis by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permis = it }
    val entrees = remember(permis) { if (permis) rec.entrees(ctx) else emptyList() }
    var entree by remember { mutableStateOf<AudioDeviceInfo?>(null) }
    var seuilDb by remember { mutableStateOf(-40f) }
    var avecSeuil by remember { mutableStateOf(true) }
    var maxS by remember { mutableIntStateOf(30) }
    var normaliser by remember { mutableStateOf(true) }
    var couper by remember { mutableStateOf(true) }
    var occupe by remember { mutableStateOf(false) }
    LaunchedEffect(permis, entree) { if (permis) rec.ecouter(entree) }
    DisposableEffect(Unit) { onDispose { rec.arreterEcoute(); Moteur.arreterEcoute() } }
    val pad = projet.padChoisi(etat)
    val seuilLin = Math.pow(10.0, seuilDb / 20.0).toFloat()

    if (!permis) {
        Aide("Le Sampler a besoin du micro pour enregistrer (micro du téléphone ou interface audio USB).")
        Bouton("Autoriser le micro", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre) { demande.launch(Manifest.permission.RECORD_AUDIO) }
        return
    }
    rec.erreur?.let { Aide("Erreur : $it") }
    Titre("Entrée")
    Ligne {
        Choix("Par défaut", entree == null, taille = 13) { entree = null }
        for (d in entrees) Choix(rec.nomEntree(d), entree?.id == d.id, taille = 13) { entree = d }
    }
    // Vumètre d'entrée avec le seuil
    val db = if (rec.niveau < 1e-5f) -80f else (20 * log10(rec.niveau)).coerceAtLeast(-80f)
    Canvas(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black)) {
        val w = size.width
        fun x(d: Float) = ((d + 60f) / 60f).coerceIn(0f, 1f) * w
        val segs = 30
        for (k in 0 until segs) {
            val d = -60f + 60f * k / segs
            val allume = db >= d
            val c = when { d > -6f -> Couleurs.Rouge; d > -18f -> Couleurs.Jaune; else -> Couleurs.Vert }
            drawRect(if (allume) c else c.copy(alpha = 0.15f), Offset(x(d) + 1f, 6f), Size(w / segs - 2f, size.height - 12f))
        }
        if (avecSeuil) drawLine(Color.White, Offset(x(seuilDb), 0f), Offset(x(seuilDb), size.height), 4f)
    }
    Text("Entrée : ${if (db <= -79f) "-∞" else "%.0f".format(db)} dB", color = Couleurs.Texte2, fontSize = 13.sp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("Seuil", avecSeuil, Modifier.weight(1f), taille = 13) { avecSeuil = true }
        Choix("Tout de suite", !avecSeuil, Modifier.weight(1f), taille = 13) { avecSeuil = false }
    }
    if (avecSeuil) Reglage("Seuil", seuilDb, -60f..0f, "%.0f dB".format(seuilDb), -40f) { seuilDb = it }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("DURÉE MAX", color = Couleurs.Texte2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        for (s in listOf(5, 10, 30, 60, 120)) Choix("$s s", maxS == s, Modifier.weight(1f), taille = 12) { maxS = s }
    }

    // État et commande principale
    val (texte, couleur) = when (rec.etat) {
        Enregistreur.ARME -> "EN ATTENTE DU SEUIL…" to Couleurs.Jaune
        Enregistreur.ENREGISTRE -> "● ENREGISTREMENT  %.1f s".format(rec.secondes) to Couleurs.Rouge
        Enregistreur.FINI -> "Enregistré : %.1f s".format(rec.secondes) to Couleurs.Vert
        else -> "Prêt · destination ${Projet.nomPad(pad)}" to Couleurs.Texte2
    }
    Text(texte, color = couleur, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    when (rec.etat) {
        Enregistreur.ARRETE -> Bouton("● ARMER", Modifier.fillMaxWidth().height(64.dp), couleur = Couleurs.Rouge) { rec.armer(if (avecSeuil) seuilLin else 0f, maxS) }
        Enregistreur.ARME, Enregistreur.ENREGISTRE -> Bouton("■ STOP", Modifier.fillMaxWidth().height(64.dp), couleur = Couleurs.RougeSombre) { rec.stop() }
        else -> {
            val brut = rec.resultat
            if (brut != null) {
                val d = remember(brut, normaliser, couper) {
                    var x = brut
                    if (couper) x = Traitement.couperFin(x, if (avecSeuil) seuilLin * 0.5f else 0.003f)
                    if (normaliser) x = Traitement.normaliser(x)
                    x
                }
                ApercuDonnees(d)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choix("Normaliser", normaliser, Modifier.weight(1f), taille = 13) { normaliser = !normaliser }
                    Choix("Couper le silence final", couper, Modifier.weight(1.4f), taille = 13) { couper = !couper }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bouton("▶ Écouter", Modifier.weight(1f)) { Moteur.ecouter(d, Enregistreur.FREQ.toFloat()) }
                    Bouton("Recommencer", Modifier.weight(1f)) { Moteur.arreterEcoute(); rec.recommencer() }
                }
                Bouton(if (occupe) "…" else "GARDER → ${Projet.nomPad(pad)}", Modifier.fillMaxWidth().height(60.dp), couleur = Couleurs.Rouge, active = !occupe) {
                    occupe = true
                    scope.launch {
                        val nom = projet.nomSample()
                        projet.chargerEchantillon(pad, d, Enregistreur.FREQ, nom)
                        Toast.makeText(ctx, "$nom dans ${Projet.nomPad(pad)}", Toast.LENGTH_SHORT).show()
                        occupe = false
                        Moteur.arreterEcoute()
                        rec.recommencer()
                        etat.page = Page.PAD_EDIT
                    }
                }
            }
        }
    }
    Aide("Arme, puis joue : l'enregistrement part quand le son dépasse le seuil (avec un petit pré-roulement), ou tout de suite. Il s'arrête sur STOP ou à la durée max. Ensuite, écoute, garde dans le pad choisi en haut, puis découpe dans Pad Edit (début/fin, Chop). Branche une interface USB-C pour enregistrer une MPC, un synthé ou ton rack.")
}

/** Forme d'onde d'un son pas encore chargé. */
@Composable
private fun ApercuDonnees(d: FloatArray) {
    val pics = remember(d) {
        val n = 300
        val images = d.size / 2
        FloatArray(n) { k ->
            val a = (k.toLong() * images / n).toInt()
            val b = maxOf(a + 1, ((k + 1).toLong() * images / n).toInt())
            var m = 0f
            for (i in a until minOf(b, images)) m = maxOf(m, abs(d[2 * i]), abs(d[2 * i + 1]))
            m
        }
    }
    Canvas(Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black)) {
        val w = size.width / pics.size
        val mid = size.height / 2
        pics.forEachIndexed { k, p -> drawLine(Couleurs.Jaune, Offset(k * w, mid - p * mid), Offset(k * w, mid + p * mid), maxOf(1f, w * 0.8f)) }
    }
}

// ---------- Browser ----------

class EtatBrowser {
    var arbre by mutableStateOf<Uri?>(null)
    val pile = mutableStateListOf<Pair<String, String>>() // (docId, nom) du dossier racine au dossier courant
    val entrees = mutableStateListOf<EntreeFichier>()
    var choisi by mutableStateOf<EntreeFichier?>(null)
    var auto by mutableStateOf(true) // pré-écoute dès qu'on touche un son
    var suivant by mutableStateOf(false) // après chargement, passe au pad suivant
    var couche by mutableIntStateOf(-1) // -1 : son du pad ; 0..2 : couche 2 à 4
    var occupe by mutableStateOf(false)
    var lecture: Job? = null
}

private fun ecouterFichier(ctx: Context, b: EtatBrowser, scope: CoroutineScope, uri: Uri) {
    b.lecture?.cancel()
    b.lecture = scope.launch(Dispatchers.IO) {
        try {
            val (d, f) = Decodeur.decoder(ctx, uri, maxSecondes = 30)
            if (isActive) Moteur.ecouter(d, f.toFloat())
        } catch (e: Exception) {
            // son illisible : pas de pré-écoute
        }
    }
}

private fun chargerFichierBrowser(ctx: Context, projet: Projet, etat: EtatUi, scope: CoroutineScope, uri: Uri) {
    val b = etat.browser
    val pad = projet.padChoisi(etat)
    b.occupe = true
    scope.launch {
        try {
            if (b.couche >= 0) projet.chargerCouche(pad, b.couche, uri) else projet.chargerFichier(pad, uri)
            Toast.makeText(ctx, "Chargé dans ${Projet.nomPad(pad)}" + if (b.couche >= 0) ", couche ${b.couche + 2}" else "", Toast.LENGTH_SHORT).show()
            if (b.couche < 0 && b.suivant && etat.padLocal < Projet.PADS_PAR_TRACK - 1) {
                etat.padLocal += 1
                etat.banque = etat.padLocal / 16
            }
        } catch (e: Exception) {
            Toast.makeText(ctx, "Impossible de lire ce son : ${e.message}", Toast.LENGTH_LONG).show()
        }
        b.occupe = false
    }
}

@Composable
private fun PageBrowser(projet: Projet, etat: EtatUi, bib: Bibliotheque) {
    val b = etat.browser
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    fun ouvrir() {
        val arbre = b.arbre ?: return
        val dossier = b.pile.lastOrNull()?.first ?: return
        scope.launch {
            val liste = withContext(Dispatchers.IO) { bib.lister(arbre, dossier) }
            b.entrees.clear()
            b.entrees.addAll(liste)
        }
    }
    fun choisirDossier(arbre: Uri) {
        b.arbre = arbre
        b.pile.clear()
        b.pile.add(bib.racine(arbre) to bib.nom(arbre))
        b.choisi = null
        ouvrir()
    }
    LaunchedEffect(Unit) {
        if (b.arbre == null || b.arbre !in bib.dossiers) bib.dossiers.firstOrNull()?.let { choisirDossier(it) } else ouvrir()
    }
    DisposableEffect(Unit) { onDispose { Moteur.arreterEcoute() } }
    val lanceurDossier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            bib.ajouter(uri)
            choisirDossier(uri)
        }
    }
    val lanceurFichier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) chargerFichierBrowser(ctx, projet, etat, scope, uri)
    }

    Titre("Dossiers")
    Ligne {
        bib.dossiers.forEachIndexed { i, d ->
            Choix("${i + 1} · ${bib.nom(d)}", d == b.arbre, taille = 14) { choisirDossier(d) }
        }
        if (bib.dossiers.size < 5) Bouton("+ Dossier") { lanceurDossier.launch(null) }
        Bouton("Fichier…") { lanceurFichier.launch(arrayOf("audio/*")) }
    }
    if (bib.dossiers.isEmpty()) {
        Aide("Ajoute un dossier de sons de ton téléphone (par exemple Download ou Samples) avec « + Dossier ». L'app s'en souviendra. « Fichier… » ouvre le sélecteur d'Android pour un son isolé (Drive, etc.).")
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("↑", Modifier.width(52.dp), active = b.pile.size > 1) {
            b.pile.removeAt(b.pile.lastIndex)
            ouvrir()
        }
        Text(b.pile.joinToString(" / ") { it.second }, color = Couleurs.Texte2, fontSize = 14.sp, maxLines = 2, modifier = Modifier.weight(1f))
        b.arbre?.let { a -> Bouton("Retirer", couleur = Couleurs.PadVide) { bib.retirer(a); b.arbre = null; bib.dossiers.firstOrNull()?.let { choisirDossier(it) } } }
    }
    if (b.entrees.isEmpty()) Aide("Aucun son ni dossier ici.")
    for (e in b.entrees.take(500)) {
        val choisi = b.choisi?.docId == e.docId
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (choisi) Couleurs.RougeSombre else Couleurs.Pad)
                .clickable {
                    if (e.dossier) {
                        b.pile.add(e.docId to e.nom)
                        b.choisi = null
                        ouvrir()
                    } else {
                        b.choisi = e
                        if (b.auto) ecouterFichier(ctx, b, scope, e.uri)
                    }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (e.dossier) "▸" else "♪", color = if (e.dossier) Couleurs.Jaune else Couleurs.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(e.nom, color = Couleurs.Texte, fontSize = 15.sp, maxLines = 1)
        }
    }
    if (b.entrees.size > 500) Aide("Seuls les 500 premiers éléments sont affichés.")
}

/** Barre du bas du Browser : écouter, options, charger dans le pad choisi. */
@Composable
private fun BarreBrowser(projet: Projet, etat: EtatUi) {
    val b = etat.browser
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("▶", Modifier.width(56.dp).height(56.dp), active = b.choisi != null) { b.choisi?.let { ecouterFichier(ctx, b, scope, it.uri) } }
        Choix("AUTO", b.auto, Modifier.height(56.dp), taille = 13) { b.auto = !b.auto }
        Choix("PAD +1", b.suivant, Modifier.height(56.dp), taille = 13) { b.suivant = !b.suivant }
        Bouton(
            if (b.occupe) "Chargement…" else "CHARGER → ${Projet.nomPad(projet.padChoisi(etat))}" + if (b.couche >= 0) " · C${b.couche + 2}" else "",
            Modifier.weight(1f).height(56.dp), couleur = Couleurs.Rouge, active = b.choisi != null && !b.occupe,
        ) { b.choisi?.let { chargerFichierBrowser(ctx, projet, etat, scope, it.uri) } }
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
            Text("${s.bpm.roundToInt()}", color = Couleurs.Cyan, fontSize = 52.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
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

// ---------- Choix du pad (menu déroulant avec pré-écoute) ----------

@Composable
private fun SelecteurPad(projet: Projet, etat: EtatUi) {
    var ouvert by remember { mutableStateOf(false) }
    val base = projet.trackActive * Projet.PADS_PAR_TRACK
    val pad = projet.padChoisi(etat)
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Pad)
                .border(1.dp, Couleurs.Bord, RoundedCornerShape(12.dp)).clickable { ouvert = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(Projet.nomPad(pad), color = Couleurs.Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text(projet.pads[pad].nom.ifBlank { "Pad vide" }, color = Couleurs.Texte, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            Text("▾", color = Couleurs.Texte, fontSize = 22.sp)
        }
        DropdownMenu(expanded = ouvert, onDismissRequest = { ouvert = false }, modifier = Modifier.background(Couleurs.Panneau).heightIn(max = 520.dp)) {
            for (b in 0 until 4) {
                Text("BANQUE ${LETTRES[b]}", color = Couleurs.Rouge, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                for (i in 0 until 16) {
                    val p = base + b * 16 + i
                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(Projet.nomPad(p), color = if (p == pad) Couleurs.Rouge else Couleurs.Texte, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.width(44.dp))
                                Text(projet.pads[p].nom.ifBlank { "—" }, color = if (projet.pads[p].source != null) Couleurs.Texte else Couleurs.Texte2, fontSize = 16.sp)
                            }
                        },
                        onClick = {
                            etat.padLocal = b * 16 + i
                            etat.banque = b
                            ouvert = false
                            Moteur.jouer(p, 1f) // pré-écoute
                        },
                    )
                }
            }
        }
    }
}

// ---------- Pad Edit ----------

private val NOMS_MODES = listOf("One-shot", "Note-on", "Toggle")

/** Forme d'onde zoomable : glisser déplace le marqueur S (vert) ou E (rouge) le plus proche. */
@Composable
private fun FormeOndeZoom(pad: Int, version: Int, vue: Pair<Float, Float>, debut: Float, fin: Float, hauteur: Int = 170, couleur: Color = Couleurs.Onde, deplacer: (Int, Float) -> Unit) {
    val pics = remember(pad, version, vue) { Moteur.apercuPlage(pad, 300, vue.first, vue.second) }
    val deb by rememberUpdatedState(debut)
    val fn by rememberUpdatedState(fin)
    val vueActuelle by rememberUpdatedState(vue)
    val dep by rememberUpdatedState(deplacer)
    Canvas(
        Modifier.fillMaxWidth().height(hauteur.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black)
            .pointerInput(pad, version) {
                var poignee = 0
                detectDragGestures(
                    onDragStart = { o ->
                        val (a, b) = vueActuelle
                        val x = a + o.x / size.width * (b - a)
                        poignee = if (abs(x - deb) < abs(x - fn)) 0 else 1
                    },
                    onDragEnd = { Moteur.jouer(pad, 1f) },
                    onDrag = { c, _ ->
                        val (a, b) = vueActuelle
                        dep(poignee, (a + c.position.x / size.width * (b - a)).coerceIn(0f, 1f))
                        c.consume()
                    },
                )
            },
    ) {
        val n = pics.size / 2
        if (n == 0) return@Canvas
        val w = size.width
        val h = size.height
        val (a, b) = vue
        fun x(f: Float) = (f - a) / (b - a) * w
        val milieu = h / 2
        val largeur = w / n
        for (i in 0 until n) {
            val xi = i * largeur + largeur / 2
            drawLine(couleur, Offset(xi, milieu - pics[2 * i + 1] * milieu * 0.9f), Offset(xi, milieu - pics[2 * i] * milieu * 0.9f + 1f), maxOf(1f, largeur * 0.8f))
        }
        val xs = x(debut)
        val xe = x(fin)
        if (xs > 0f) drawRect(Color.Black.copy(alpha = 0.6f), Offset.Zero, Size(xs.coerceAtMost(w), h))
        if (xe < w) drawRect(Color.Black.copy(alpha = 0.6f), Offset(xe.coerceAtLeast(0f), 0f), Size(w - xe.coerceAtLeast(0f), h))
        // Marqueurs façon MPC : drapeau vert en haut (S), rouge en bas (E)
        drawLine(Couleurs.Vert, Offset(xs, 0f), Offset(xs, h), 4f)
        drawRect(Couleurs.Vert, Offset(xs, 0f), Size(36f, 36f))
        drawLine(Couleurs.Rouge, Offset(xe, 0f), Offset(xe, h), 4f)
        drawRect(Couleurs.Rouge, Offset(xe - 36f, h - 36f), Size(36f, 36f))
    }
}

/** Dessin de l'enveloppe de volume (attaque, déclin, maintien, relâchement). */
@Composable
private fun DessinEnveloppe(att: Float, dec: Float, sus: Float, rel: Float) {
    Canvas(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black).padding(8.dp)) {
        val tenue = 0.4f
        val total = (att + dec + tenue + rel).coerceAtLeast(0.01f)
        val w = size.width
        val h = size.height
        val x1 = att / total * w
        val x2 = x1 + dec / total * w
        val x3 = x2 + tenue / total * w
        val ys = h * (1f - sus)
        val pts = listOf(Offset(0f, h), Offset(x1, 0f), Offset(x2, ys), Offset(x3, ys), Offset(w, h))
        for (i in 0 until pts.size - 1) drawLine(Couleurs.Rouge, pts[i], pts[i + 1], 5f)
        for (p in pts.subList(1, 4)) drawCircle(Couleurs.Texte, 8f, p)
    }
}

private fun secondes(s: Float) = if (s < 1f) "${(s * 1000).roundToInt()} ms" else "%.2f s".format(s)

@Composable
private fun PagePadEdit(projet: Projet, etat: EtatUi) {
    val pad = projet.padChoisi(etat)
    val v = projet.version
    val p = remember(pad, v) { mutableStateListOf(*Array(Moteur.NB_PARAMS) { Moteur.lire(pad, it) }) }
    fun regler(i: Int, x: Float) {
        p[i] = x
        Moteur.regler(pad, i, x)
        Mod.apprendre(projet, Cible(0, pad, i))
    }
    val onglet = etat.ongletPadEdit
    var vue by remember(pad, v) { mutableStateOf(0f to 1f) }
    val duree = Moteur.duree(pad)
    val vide = projet.pads[pad].source == null
    fun fenetre(m: Float): Pair<Float, Float> {
        val a = (m - 0.02f).coerceIn(0f, 0.96f)
        return a to a + 0.04f
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton(if (vide) "Charger" else "Remplacer", Modifier.weight(1.2f), couleur = Couleurs.RougeSombre, taille = 14) { etat.browser.couche = -1; etat.page = Page.BROWSER }
        Bouton("● Sampler", Modifier.weight(1.1f), couleur = Couleurs.RougeSombre, taille = 14) { etat.page = Page.SAMPLER }
        Bouton("Chop", Modifier.weight(0.8f), active = !vide, taille = 14) { etat.page = Page.CHOP }
        Bouton("Vider", Modifier.weight(0.8f), active = !vide, taille = 14) { projet.vider(pad) }
    }
    if (vide) {
        Aide("Ce pad est vide. « Charger » ouvre le Browser pour prendre un son du téléphone, « ● Sampler » enregistre au micro ou depuis une entrée USB.")
        return
    }
    FormeOndeZoom(pad, v, vue, p[Moteur.DEBUT], p[Moteur.FIN]) { quel, x ->
        if (quel == 0) regler(Moteur.DEBUT, minOf(x, p[Moteur.FIN] - 0.0005f)) else regler(Moteur.FIN, maxOf(x, p[Moteur.DEBUT] + 0.0005f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("Tout", vue == 0f to 1f, Modifier.weight(1f), taille = 14) { vue = 0f to 1f }
        Choix("Zoom S", false, Modifier.weight(1f), couleur = Couleurs.Vert, taille = 14) { vue = fenetre(p[Moteur.DEBUT]) }
        Choix("Zoom E", false, Modifier.weight(1f), taille = 14) { vue = fenetre(p[Moteur.FIN]) }
        Bouton("▶", Modifier.width(56.dp), couleur = Couleurs.RougeSombre) { Moteur.jouer(pad, 1f) }
    }
    when (onglet) {
        0 -> {
            // Les barres Début/Fin couvrent la zone affichée : zoomer rend le réglage plus fin.
            val plage = vue.first..vue.second
            Reglage("Début (S)", p[Moteur.DEBUT].coerceIn(plage), plage, "%.3f s".format(p[Moteur.DEBUT] * duree), vue.first) {
                regler(Moteur.DEBUT, minOf(it, p[Moteur.FIN] - 0.0005f))
            }
            Reglage("Fin (E)", p[Moteur.FIN].coerceIn(plage), plage, "%.3f s".format(p[Moteur.FIN] * duree), vue.second) {
                regler(Moteur.FIN, maxOf(it, p[Moteur.DEBUT] + 0.0005f))
            }
            Reglage("Accord", p[Moteur.ACCORD], -36f..36f, "%+d demi-tons".format(p[Moteur.ACCORD].roundToInt()), 0f, entier = true) { regler(Moteur.ACCORD, it) }
            Reglage("Accord fin", p[Moteur.FIN_ACCORD], -100f..100f, "%+d ct".format(p[Moteur.FIN_ACCORD].roundToInt()), 0f, entier = true) { regler(Moteur.FIN_ACCORD, it) }
            Choix("◀ Lecture inversée", p[Moteur.INVERSE] >= 0.5f, Modifier.fillMaxWidth()) { regler(Moteur.INVERSE, if (p[Moteur.INVERSE] >= 0.5f) 0f else 1f) }
            Aide("Durée du son : %.2f s. Glisse sur la forme d'onde ou sur les barres ; double-tape une barre pour sa valeur par défaut.".format(duree))
        }
        1 -> {
            Titre("Façon de jouer")
            val mode = p[Moteur.MODE].roundToInt()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NOMS_MODES.forEachIndexed { i, nom -> Choix(nom, mode == i, Modifier.weight(1f), taille = 14) { regler(Moteur.MODE, i.toFloat()) } }
            }
            Aide(
                when (mode) {
                    0 -> "One-shot : le son se joue en entier, même si tu lâches le pad."
                    1 -> "Note-on : le son joue tant que tu tiens le pad, puis s'éteint (relâchement)."
                    else -> "Toggle : une frappe lance le son, la frappe suivante l'arrête."
                },
            )
            Titre("Polyphonie du pad")
            val mono = p[Moteur.POLY] >= 0.5f
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choix("Poly", !mono, Modifier.weight(1f)) { regler(Moteur.POLY, 0f) }
                Choix("Mono", mono, Modifier.weight(1f)) { regler(Moteur.POLY, 1f) }
            }
            Aide(if (mono) "Mono : une nouvelle frappe coupe le son précédent de ce pad." else "Poly : les frappes se superposent.")
            Titre("Groupe mute")
            val groupe = p[Moteur.GROUPE].roundToInt()
            Ligne {
                Choix("Aucun", groupe == 0, taille = 14) { regler(Moteur.GROUPE, 0f) }
                for (g in 1..8) Choix("$g", groupe == g, taille = 14) { regler(Moteur.GROUPE, g.toFloat()) }
            }
            Aide("Les pads d'un même groupe se coupent entre eux, par exemple charley fermé et charley ouvert.")
            Titre("Boucle")
            val boucle = p[Moteur.BOUCLE] >= 0.5f
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choix("Sans boucle", !boucle, Modifier.weight(1f), taille = 14) { regler(Moteur.BOUCLE, 0f) }
                Choix("Boucle", boucle, Modifier.weight(1f), taille = 14) {
                    regler(Moteur.BOUCLE, 1f)
                    if (p[Moteur.DEBUT_BOUCLE] !in p[Moteur.DEBUT]..p[Moteur.FIN]) regler(Moteur.DEBUT_BOUCLE, p[Moteur.DEBUT])
                    if (mode == 0) regler(Moteur.MODE, 1f)
                }
            }
            if (boucle) {
                val pb = p[Moteur.DEBUT_BOUCLE].coerceIn(p[Moteur.DEBUT], p[Moteur.FIN])
                Reglage("Point de boucle", pb, p[Moteur.DEBUT]..maxOf(p[Moteur.FIN], p[Moteur.DEBUT] + 0.001f), "%.3f s".format(pb * duree), p[Moteur.DEBUT]) { regler(Moteur.DEBUT_BOUCLE, it) }
            }
            Aide("En boucle, le son repart du point de boucle à chaque fois qu'il arrive à la fin, tant que le pad est tenu (Note-on) ou jusqu'à la frappe suivante (Toggle). Activer la boucle passe un pad One-shot en Note-on.")
            Titre("Lecture simultanée")
            val base = pad / Projet.PADS_PAR_TRACK * Projet.PADS_PAR_TRACK
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (k in 0 until 4) {
                    val cible = p[Moteur.SIM1 + k].roundToInt() - 1
                    Box(Modifier.weight(1f)) {
                        MenuValeur(if (cible >= 0) Projet.nomPad(base + cible) else "—", listOf("Aucun" to -1) + (0 until Projet.PADS_PAR_TRACK).filter { base + it != pad }.map { i ->
                            "${Projet.nomPad(base + i)} ${projet.pads[base + i].nom}".trim() to i
                        }, actif = cible >= 0) { i -> regler(Moteur.SIM1 + k, (i + 1).toFloat()) }
                    }
                }
            }
            Aide("Ce pad déclenche aussi jusqu'à 4 autres pads de la track, au même moment et à la même vélocité (par exemple un kick et une basse ensemble).")
        }
        2 -> {
            DessinEnveloppe(p[Moteur.ATT], p[Moteur.DEC], p[Moteur.SUS], p[Moteur.REL])
            Reglage("Attaque", p[Moteur.ATT], 0f..2f, secondes(p[Moteur.ATT]), 0f) { regler(Moteur.ATT, it) }
            Reglage("Déclin", p[Moteur.DEC], 0f..2f, secondes(p[Moteur.DEC]), 0f) { regler(Moteur.DEC, it) }
            Reglage("Maintien", p[Moteur.SUS], 0f..1f, pourcent(p[Moteur.SUS]), 1f) { regler(Moteur.SUS, it) }
            Reglage("Relâchement", p[Moteur.REL], 0.005f..3f, secondes(p[Moteur.REL]), 0.02f) { regler(Moteur.REL, it) }
            Aide("Astuce : maintien à 0 % avec un déclin court raccourcit un son (grosse caisse plus sèche). Le relâchement sert en Note-on et en Toggle.")
        }
        else -> {
            val info = projet.pads[pad]
            Titre("Mode des couches")
            val mc = p[Moteur.MODE_COUCHES].roundToInt()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Simultané", "Vélocité", "Cycle", "Aléatoire").forEachIndexed { i, nom ->
                    Choix(nom, mc == i, Modifier.weight(1f), taille = 12) { regler(Moteur.MODE_COUCHES, i.toFloat()) }
                }
            }
            Aide(
                when (mc) {
                    0 -> "Simultané : toutes les couches jouent ensemble (pour épaissir un son)."
                    1 -> "Vélocité : chaque couche joue dans sa plage de vélocité (frappe douce, frappe forte)."
                    2 -> "Cycle : une couche à chaque frappe, l'une après l'autre (round robin)."
                    else -> "Aléatoire : une couche au hasard à chaque frappe."
                },
            )
            @Composable
            fun Plage(mn: Int, mx: Int) {
                Reglage("Vél. min", p[mn], 0f..1f, "${(p[mn] * 127).roundToInt()}", 0f) { regler(mn, minOf(it, p[mx])) }
                Reglage("Vél. max", p[mx], 0f..1f, "${(p[mx] * 127).roundToInt()}", 1f) { regler(mx, maxOf(it, p[mn])) }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Pad).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("1 · ${info.nom.ifBlank { "Son du pad" }}", color = Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Aide("Le son du pad, avec tous les réglages des autres onglets.")
                if (mc == 1) Plage(Moteur.VMIN0, Moteur.VMAX0)
            }
            for (c in 1..3) {
                val src = info.couches[c - 1]
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Pad).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${c + 1} · ${if (src == null) "Vide" else info.nomsCouches[c - 1]}", color = if (src == null) Couleurs.Texte2 else Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                        Bouton(if (src == null) "Charger" else "Remplacer", couleur = Couleurs.RougeSombre, taille = 13) { etat.browser.couche = c - 1; etat.page = Page.BROWSER }
                        if (src != null) Bouton("✕", Modifier.width(44.dp), couleur = Couleurs.PadVide) { projet.viderCouche(pad, c - 1) }
                    }
                    if (src != null) {
                        val vol = Moteur.paramCouche(c, 0)
                        val acc = Moteur.paramCouche(c, 1)
                        Reglage("Volume", p[vol], 0f..1f, pourcent(p[vol]), 1f) { regler(vol, it) }
                        Reglage("Accord", p[acc], -24f..24f, "%+d".format(p[acc].roundToInt()), 0f, entier = true) { regler(acc, it) }
                        if (mc == 1) Plage(Moteur.paramCouche(c, 2), Moteur.paramCouche(c, 3))
                    }
                }
            }
            Aide("Les couches jouent le son en entier. Enveloppe, filtre, inversion et boucle du pad s'appliquent à toutes.")
        }
    }
}

// ---------- Chop ----------

@Composable
private fun PageChop(projet: Projet, etat: EtatUi) {
    val pad = projet.padChoisi(etat)
    val v = projet.version
    if (projet.pads[pad].source == null) {
        Aide("Choisis d'abord un pad qui contient un son.")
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

// ---------- Pad Mix (tranches de console, une par pad) ----------

/** Barre verticale : glisser vers le haut ou le bas, double-tape pour la valeur par défaut. */
@Composable
private fun BarreVerticale(titre: String, valeur: Float, plage: ClosedFloatingPointRange<Float>, texte: String, defaut: Float, modifier: Modifier, onChange: (Float) -> Unit) {
    val actuelle by rememberUpdatedState(valeur)
    val changer by rememberUpdatedState(onChange)
    val etendue = plage.endInclusive - plage.start
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(texte, color = Couleurs.Texte, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(8.dp)).background(Couleurs.PadVide)
                .pointerInput(plage) {
                    var brut = 0f
                    detectVerticalDragGestures(onDragStart = { brut = actuelle }) { c, d ->
                        c.consume()
                        brut = (brut - d / size.height * etendue).coerceIn(plage.start, plage.endInclusive)
                        changer(brut)
                    }
                }
                .pointerInput(defaut) { detectTapGestures(onDoubleTap = { changer(defaut) }) },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(((valeur - plage.start) / etendue).coerceIn(0f, 1f)).background(Couleurs.RougeSombre))
        }
        Text(titre, color = Couleurs.Texte2, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Panoramique compact : glisser à gauche ou à droite, double-tape pour centrer. */
@Composable
private fun PanMini(valeur: Float, onChange: (Float) -> Unit) {
    val actuelle by rememberUpdatedState(valeur)
    val changer by rememberUpdatedState(onChange)
    Box(
        Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(8.dp)).background(Couleurs.PadVide)
            .pointerInput(Unit) {
                var brut = 0f
                detectHorizontalDragGestures(onDragStart = { brut = actuelle }) { c, d ->
                    c.consume()
                    brut = (brut + d / size.width * 2f).coerceIn(-1f, 1f)
                    changer(brut)
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { changer(0f) }) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            drawLine(Couleurs.Bord, Offset(w / 2, 0f), Offset(w / 2, size.height), 2f)
            val x = w / 2 + valeur * w / 2
            drawLine(Couleurs.Rouge, Offset(w / 2, size.height / 2), Offset(x, size.height / 2), 8f)
        }
        Text(
            if (abs(valeur) < 0.02f) "C" else if (valeur < 0) "G${(-valeur * 100).roundToInt()}" else "D${(valeur * 100).roundToInt()}",
            color = Couleurs.Texte, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PagePadMix(projet: Projet, etat: EtatUi) {
    val t = projet.trackActive
    val base = t * Projet.PADS_PAR_TRACK
    val v = projet.version
    val onglet = etat.ongletPadMix
    var avecSon by remember { mutableStateOf(true) }
    // Réglages des 64 pads de la track, relus quand la track ou les sons changent
    val p = remember(t, v) { List(Projet.PADS_PAR_TRACK) { i -> mutableStateListOf(*Array(Moteur.NB_PARAMS) { Moteur.lire(base + i, it) }) } }
    fun regler(i: Int, param: Int, x: Float) {
        p[i][param] = x
        Moteur.regler(base + i, param, x)
        Mod.apprendre(projet, Cible(0, base + i, param))
        if (param == Moteur.SOLO) projet.appliquerSoloPads(t)
    }
    // Vumètres des pads
    val niveaux = remember(t) { mutableStateListOf(*Array(Projet.PADS_PAR_TRACK) { 0f }) }
    LaunchedEffect(t) {
        while (true) {
            val n = Moteur.niveauxPads(t)
            for (i in n.indices) niveaux[i] = maxOf(n[i], niveaux[i] * 0.85f)
            delay(40)
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        for (b in 0 until 4) Choix(LETTRES[b].toString(), etat.banque == b, Modifier.weight(1f)) { etat.banque = b }
        Choix("Avec son", avecSon, taille = 13) { avecSon = !avecSon }
    }
    val locaux = (0 until 16).map { etat.banque * 16 + it }.filter { !avecSon || projet.pads[base + it].source != null }
    if (locaux.isEmpty()) {
        Aide("Aucun pad avec un son dans cette banque.")
        return
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in locaux) {
            val choisi = etat.padLocal == i
            val forme = RoundedCornerShape(10.dp)
            Column(
                Modifier.width(88.dp).height(400.dp).clip(forme).background(if (choisi) Color(0xFF26262C) else Couleurs.Pad)
                    .border(2.dp, if (choisi) Color.White else Couleurs.Bord, forme).padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // En-tête : touche pour choisir le pad (avec pré-écoute)
                Column(
                    Modifier.fillMaxWidth().clickable { etat.padLocal = i; Moteur.jouer(base + i, 1f) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(Projet.nomPad(base + i), color = Couleurs.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text(projet.pads[base + i].nom.ifBlank { "—" }, color = Couleurs.Texte, fontSize = 12.sp, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Choix("M", p[i][Moteur.MUTE] >= 0.5f, Modifier.weight(1f), couleur = Color(0xFFE0A020), taille = 14) {
                        regler(i, Moteur.MUTE, if (p[i][Moteur.MUTE] >= 0.5f) 0f else 1f)
                    }
                    Choix("S", p[i][Moteur.SOLO] >= 0.5f, Modifier.weight(1f), couleur = Color(0xFF2F8FE0), taille = 14) {
                        regler(i, Moteur.SOLO, if (p[i][Moteur.SOLO] >= 0.5f) 0f else 1f)
                    }
                }
                when (onglet) {
                    0 -> {
                        PanMini(p[i][Moteur.PAN]) { regler(i, Moteur.PAN, it) }
                        FaderVumetre(p[i][Moteur.VOLUME], niveaux[i], Modifier.fillMaxWidth().weight(1f)) { regler(i, Moteur.VOLUME, it) }
                    }
                    1 -> Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BarreVerticale("RÉV.", p[i][Moteur.ENV_REV], 0f..1f, pourcent(p[i][Moteur.ENV_REV]), 0f, Modifier.weight(1f).fillMaxHeight()) { regler(i, Moteur.ENV_REV, it) }
                        BarreVerticale("DÉL.", p[i][Moteur.ENV_DEL], 0f..1f, pourcent(p[i][Moteur.ENV_DEL]), 0f, Modifier.weight(1f).fillMaxHeight()) { regler(i, Moteur.ENV_DEL, it) }
                    }
                    else -> Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val f = p[i][Moteur.FILTRE]
                        BarreVerticale("FILTRE", f, 0f..1f, if (f >= 0.999f) "Ouv." else "${(20 * Math.pow(1000.0, f.toDouble()) / 1000).let { if (it >= 1) "%.1fk".format(it) else "${(it * 1000).roundToInt()}" }}", 1f, Modifier.weight(1f).fillMaxHeight()) { regler(i, Moteur.FILTRE, it) }
                        BarreVerticale("RÉSO", p[i][Moteur.RESO], 0f..1f, pourcent(p[i][Moteur.RESO]), 0f, Modifier.weight(1f).fillMaxHeight()) { regler(i, Moteur.RESO, it) }
                    }
                }
            }
        }
    }
    Aide("Glisse pour régler, double-tape pour la valeur par défaut. Touche le nom d'un pad pour le choisir et l'écouter. Fais défiler les tranches à gauche ou à droite.")
}

// ---------- Mod : 16 encodeurs façon OXI E16 ----------

@Composable
private fun PageMod(projet: Projet, etat: EtatUi) {
    val page = etat.pageMod
    var shift by remember { mutableStateOf(false) }
    var edite by remember { mutableIntStateOf(-1) }
    var dernier by remember { mutableIntStateOf(0) }
    projet.versionSeq
    val encs = projet.mod[page]
    val seqAuto = if (etat.lecture) etat.seqJouee else projet.seqCourante
    val pistes = projet.sequences[seqAuto].automation
    etat.tick // l'anneau suit l'automation pendant la lecture

    fun tourner(i: Int, v: Float, nouveau: Boolean) {
        val e = encs[i]
        Mod.appliquer(projet, e, v)
        dernier = i
        if (etat.enregistrement && etat.lecture && etat.tick >= 0) Mod.enregistrer(projet, etat.seqJouee, Mod.cleAuto(page, i), etat.tick.toInt(), e.valeur, nouveau)
    }
    fun cliquer(i: Int) {
        dernier = i
        val e = encs[i]
        if (shift || e.vide()) { edite = if (edite == i) -1 else i; return }
        when (e.clic) {
            1 -> tourner(i, e.defaut, true)
            2 -> tourner(i, if (Mod.position(projet, e) < 0.5f) 1f else 0f, true)
            3 -> e.fin = !e.fin
        }
    }

    // Boîtier : aluminium sombre, SHIFT et écran OLED en haut, 4 x 4 encodeurs
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF2C2D31)).border(1.dp, Color(0xFF45464C), RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(58.dp).clip(CircleShape).background(if (shift) Couleurs.Rouge else Color(0xFF3B3C42)).clickable { shift = !shift },
                contentAlignment = Alignment.Center,
            ) { Text("SHIFT", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            val e = encs[dernier]
            val c = e.cibles.firstOrNull()
            Column(Modifier.weight(1f).heightIn(min = 66.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black).padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("P${page + 1} · E${dernier + 1}", color = Couleurs.Cyan, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                    if (etat.enregistrement && etat.lecture) Text("● REC", color = Couleurs.Rouge, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    else if (shift) Text("ÉDITION", color = Couleurs.Jaune, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Text(if (c == null) "— libre —" else Mod.nom(projet, c) + if (e.cibles.size > 1) " +${e.cibles.size - 1}" else "", color = Color.White, fontSize = 13.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (c == null) "SHIFT + toucher : assigner" else Mod.texte(projet, c, Mod.lire(projet, c)), color = Couleurs.Jaune, fontSize = 13.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Bouton("◀", Modifier.width(52.dp), active = page > 0) { etat.pageMod = page - 1; edite = -1 }
            Box(Modifier.weight(1f)) {
                MenuValeur("PAGE ${page + 1} / ${Mod.NB_PAGES}", (0 until Mod.NB_PAGES).map { p ->
                    "Page ${p + 1}" + projet.mod[p].count { !it.vide() }.let { if (it > 0) " · $it encodeurs" else "" } to p
                }) { etat.pageMod = it; edite = -1 }
            }
            Bouton("▶", Modifier.width(52.dp), active = page < Mod.NB_PAGES - 1) { etat.pageMod = page + 1; edite = -1 }
        }
        if (edite < 0) for (lig in 0 until 4) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0 until 4) {
                    val i = lig * 4 + col
                    val e = encs[i]
                    EncodeurE16(
                        e, Mod.position(projet, e), pistes[Mod.cleAuto(page, i)]?.isNotEmpty() == true, edite == i,
                        e.cibles.firstOrNull()?.let { Mod.nom(projet, it) } ?: "${i + 1}", Modifier.weight(1f),
                        debut = { Mod.tenus.add(Mod.cleAuto(page, i)) }, fin = { Mod.tenus.remove(Mod.cleAuto(page, i)) },
                        tourner = { v, nouveau -> tourner(i, v, nouveau) }, cliquer = { cliquer(i) },
                    )
                }
            }
        }
    }
    if (edite < 0) {
        Aide("Glisse un encodeur vers le haut ou le bas pour le tourner. Toucher = son action de clic. SHIFT puis toucher = assigner l'encodeur (cibles, plage, couleur, clic). Un encodeur libre s'assigne d'un simple toucher. En REC pendant la lecture, les mouvements s'enregistrent dans la séquence et sont rejoués en boucle (point rouge).")
    } else EditeurEncodeur(projet, etat, page, edite, seqAuto) { edite = -1 }
}

/** Un encodeur : anneau de LED sur 270°, bouton sombre, glisser verticalement pour tourner. */
@Composable
private fun EncodeurE16(
    e: Encodeur, valeur: Float, automatise: Boolean, edite: Boolean, nom: String, modifier: Modifier,
    debut: () -> Unit, fin: () -> Unit, tourner: (Float, Boolean) -> Unit, cliquer: () -> Unit,
) {
    val couleur = Color(Mod.COULEURS[e.couleur % Mod.COULEURS.size])
    val actuelle by rememberUpdatedState(valeur)
    val finAct by rememberUpdatedState(e.fin)
    val videAct by rememberUpdatedState(e.vide())
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val bas = awaitPointerEvent().changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                        bas.consume()
                        var bouge = false
                        var nouveauTour = true
                        var v = actuelle
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == bas.id } ?: break
                            if (!c.pressed) break
                            val dy = c.position.y - bas.position.y
                            if (!bouge && abs(dy) > viewConfiguration.touchSlop && !videAct) { bouge = true; debut() }
                            if (bouge) {
                                val course = (if (finAct) 1500.dp else 220.dp).toPx()
                                v = (v - (c.position.y - c.previousPosition.y) / course).coerceIn(0f, 1f)
                                tourner(v, nouveauTour).also { nouveauTour = false }
                            }
                            c.consume()
                        }
                        if (bouge) fin() else cliquer()
                    }
                }
            },
        ) {
            val d = size.minDimension
            val trait = d * 0.09f
            val r = d / 2f - trait
            val haut = Offset(size.width / 2f - r, size.height / 2f - r)
            val taille = Size(2 * r, 2 * r)
            drawArc(Color(0xFF17181B), 135f, 270f, false, haut, taille, style = Stroke(trait, cap = StrokeCap.Round))
            if (!e.vide()) drawArc(couleur, 135f, 270f * valeur, false, haut, taille, style = Stroke(trait, cap = StrokeCap.Round))
            val centre = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color(0xFF111114), r - trait * 0.9f, centre)
            drawCircle(if (edite) Couleurs.Jaune else Color(0xFF3A3B40), r - trait * 0.9f, centre, style = Stroke(2f))
            val ang = Math.toRadians((135.0 + 270.0 * valeur))
            val rr = r - trait * 1.6f
            if (!e.vide()) drawLine(Color.White, centre + Offset((rr * 0.35f * cos(ang)).toFloat(), (rr * 0.35f * sin(ang)).toFloat()), centre + Offset((rr * cos(ang)).toFloat(), (rr * sin(ang)).toFloat()), 4f, StrokeCap.Round)
            if (e.fin) drawCircle(Color.White, d * 0.05f, centre)
            if (automatise) drawCircle(Couleurs.Rouge, d * 0.07f, Offset(size.width - d * 0.1f, d * 0.1f))
        }
        Text(nom, color = if (e.vide()) Couleurs.Texte2 else Couleurs.Texte, fontSize = 10.sp, maxLines = 1, fontFamily = FontFamily.Monospace)
    }
}

/** Assignation d'un encodeur : couleur, clic, cibles avec plage, automation. */
@Composable
private fun EditeurEncodeur(projet: Projet, etat: EtatUi, page: Int, i: Int, seqAuto: Int, fermer: () -> Unit) {
    val e = projet.mod[page][i]
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Pad).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ENCODEUR ${i + 1} · PAGE ${page + 1}", color = Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            Bouton("✓ Terminé", couleur = Couleurs.RougeSombre, taille = 13) { fermer() }
        }
        Bouton(if (e.vide()) "LEARN : bouger un réglage pour l'assigner" else "LEARN : ajouter une cible", Modifier.fillMaxWidth().height(54.dp), couleur = Color(0xFF8A7A10)) {
            Mod.apprentissage = page to i
            fermer()
        }
        Aide("Après LEARN, va sur n'importe quelle page (Pad Edit, Pad Mix, Mixer, FX…) et bouge un réglage : il est assigné à cet encodeur. Ou choisis une cible à la main plus bas.")
        Titre("Couleur de l'anneau")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Mod.COULEURS.forEachIndexed { k, c ->
                Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(c)).border(3.dp, if (e.couleur == k) Color.White else Color.Transparent, RoundedCornerShape(8.dp)).clickable { e.couleur = k })
            }
        }
        Titre("Clic de l'encodeur")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Mod.CLICS.forEachIndexed { k, n -> Choix(n, e.clic == k, Modifier.weight(1f), taille = 12) { e.clic = k } }
        }
        Aide(when (e.clic) {
            0 -> "Le clic ne fait rien."
            1 -> "Le clic remet la valeur par défaut (${(e.defaut * 100).roundToInt()} %)."
            2 -> "Le clic bascule entre le minimum et le maximum."
            else -> "Le clic active le réglage fin (point blanc au centre) : il faut tourner 7 fois plus pour la même course."
        })
        if (e.clic == 1) Bouton("Valeur par défaut = position actuelle", Modifier.fillMaxWidth(), taille = 13) { e.defaut = Mod.position(projet, e) }
        Titre("Cibles (${e.cibles.size} / 4)")
        e.cibles.forEachIndexed { k, c -> EditeurCible(projet, etat, c, { e.cibles[k] = it }) { e.cibles.removeAt(k) } }
        if (e.cibles.size < 4) Bouton("+ Cible", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre) {
            val c = Cible(0, projet.padChoisi(etat), Moteur.FILTRE)
            e.cibles.add(c)
            if (e.cibles.size == 1) { e.valeur = Mod.position(projet, e); e.defaut = e.valeur }
        }
        val piste = projet.sequences[seqAuto].automation[Mod.cleAuto(page, i)]
        if (piste?.isNotEmpty() == true) Bouton("Effacer l'automation (${projet.nomSequence(seqAuto)})", Modifier.fillMaxWidth(), taille = 13) {
            projet.sequences[seqAuto].automation.remove(Mod.cleAuto(page, i))
            projet.signalerAutomation()
        }
        if (!e.vide()) Bouton("Libérer l'encodeur", Modifier.fillMaxWidth(), couleur = Couleurs.PadVide, taille = 13) {
            e.cibles.clear()
            projet.sequences.forEach { it.automation.remove(Mod.cleAuto(page, i)) }
            projet.signalerAutomation()
            fermer()
        }
    }
}

@Composable
private fun EditeurCible(projet: Projet, etat: EtatUi, c: Cible, changer: (Cible) -> Unit, retirer: () -> Unit) {
    val tracks = projet.tracksActives
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Panneau).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(Mod.nom(projet, c), color = Couleurs.Cyan, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            Bouton("✕", Modifier.width(44.dp), couleur = Couleurs.PadVide) { retirer() }
        }
        @Composable
        fun <T> Champ(etiquette: String, texte: String, options: List<Pair<String, T>>, choisir: (T) -> Unit) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(etiquette, color = Couleurs.Texte2, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(72.dp))
                MenuValeur(texte, options, modifier = Modifier.weight(1f), choisir = choisir)
            }
        }
        Champ("TYPE", Mod.TYPES[c.type], Mod.TYPES.mapIndexed { k, n -> n to k }) { k ->
            if (k != c.type) changer(
                when (k) {
                    0 -> Cible(0, projet.padChoisi(etat), Moteur.FILTRE)
                    1 -> Cible(1, projet.trackActive, 0)
                    2 -> Cible(2, projet.trackActive, 0, 0)
                    4 -> Cible(4, (tracks.firstOrNull { projet.tracks[it].type == 1 } ?: projet.trackActive), Synthe.TIMBRE)
                    else -> Cible(3, 0)
                },
            )
        }
        val t = if (c.type == 0) c.a / Projet.PADS_PAR_TRACK else c.a
        if (c.type in 0..2 || c.type == 4) Champ("TRACK", "${t + 1} · ${projet.tracks[t].nom}", tracks.map { "${it + 1} · ${projet.tracks[it].nom}" to it }) { nt ->
            changer(if (c.type == 0) c.copy(a = nt * Projet.PADS_PAR_TRACK + c.a % Projet.PADS_PAR_TRACK) else c.copy(a = nt))
        }
        when (c.type) {
            0 -> {
                val base = t * Projet.PADS_PAR_TRACK
                Champ("PAD", "${Projet.nomPad(c.a)} ${projet.pads[c.a].nom}".trim(), (0 until Projet.PADS_PAR_TRACK).map { "${Projet.nomPad(base + it)} ${projet.pads[base + it].nom}".trim() to base + it }) { changer(c.copy(a = it)) }
                Champ("RÉGLAGE", Mod.PARAMS_PAD.firstOrNull { it.first == c.b }?.second ?: "?", Mod.PARAMS_PAD.map { it.second to it.first }) { changer(c.copy(b = it)) }
            }
            1 -> Champ("RÉGLAGE", Mod.PARAMS_TRACK[c.b], Mod.PARAMS_TRACK.mapIndexed { k, n -> n to k }) { changer(c.copy(b = it)) }
            2 -> {
                val ins = projet.tracks[c.a].inserts
                Champ("INSERT", "${c.b + 1} · ${Inserts.NOMS[ins[c.b].type]}", (0 until 4).map { "${it + 1} · ${Inserts.NOMS[ins[it].type]}" to it }) { changer(c.copy(b = it)) }
                val noms = Inserts.PARAMS[ins[c.b].type]
                Champ("RÉGLAGE", noms[c.c].ifBlank { "Param. ${c.c + 1}" }, (0 until 4).map { noms[it].ifBlank { "Param. ${it + 1}" } to it }) { changer(c.copy(c = it)) }
            }
            4 -> Champ("RÉGLAGE", Mod.PARAMS_SYNTH.firstOrNull { it.first == c.b }?.second ?: "?", Mod.PARAMS_SYNTH.map { it.second to it.first }) { changer(c.copy(b = it)) }
            else -> Champ("RÉGLAGE", Mod.PARAMS_GENERAL[c.a], Mod.PARAMS_GENERAL.mapIndexed { k, n -> n to k }) { changer(c.copy(a = it)) }
        }
        if (c.type == 2 && projet.tracks[c.a].inserts[c.b].type == 0) Aide("Cet emplacement n'a pas encore d'effet : choisis-en un dans FX → Inserts.")
        val pl = Mod.plage(c)
        fun reel(n: Float) = pl.start + n * (pl.endInclusive - pl.start)
        Reglage("Min", c.min, 0f..1f, Mod.texte(projet, c, reel(c.min)), 0f) { changer(c.copy(min = it)) }
        Reglage("Max", c.max, 0f..1f, Mod.texte(projet, c, reel(c.max)), 1f) { changer(c.copy(max = it)) }
    }
}

// ---------- Mixer des tracks ----------

@Composable
private fun PageMixer(projet: Projet, etat: EtatUi) {
    val onglet = etat.ongletMixer
    val solo = projet.tracks.any { it.solo }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (t in projet.tracksActives) {
            val tr = projet.tracks[t]
            val choisie = t == projet.trackActive
            val forme = RoundedCornerShape(10.dp)
            Column(
                Modifier.width(88.dp).height(420.dp).clip(forme).background(if (choisie) Color(0xFF26262C) else Couleurs.Pad)
                    .border(2.dp, if (choisie) Color.White else Couleurs.Bord, forme).padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // En-tête : touche pour rendre la track active
                Column(Modifier.fillMaxWidth().clickable { projet.trackActive = t }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconeTrack(tr.type, Modifier.size(16.dp))
                        Text("${t + 1}", color = Couleurs.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(tr.nom, color = if (!tr.mute && (!solo || tr.solo)) Couleurs.Texte else Couleurs.Texte2, fontSize = 12.sp, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Choix("M", tr.mute, Modifier.weight(1f), couleur = Color(0xFFE0A020), taille = 13) { tr.mute = !tr.mute; projet.appliquerMix() }
                    Choix("S", tr.solo, Modifier.weight(1f), couleur = Color(0xFF2F8FE0), taille = 13) { tr.solo = !tr.solo; projet.appliquerMix() }
                }
                Choix("REC", tr.arme, Modifier.fillMaxWidth(), taille = 12) { tr.arme = !tr.arme }
                when (onglet) {
                    0 -> {
                        PanMini(tr.pan) { tr.pan = it; projet.appliquerMix(); Mod.apprendre(projet, Cible(1, t, 1)) }
                        FaderVumetre(tr.volume, etat.vu[t], Modifier.fillMaxWidth().weight(1f)) { tr.volume = it; projet.appliquerMix(); Mod.apprendre(projet, Cible(1, t, 0)) }
                    }
                    else -> Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BarreVerticale("RÉV.", tr.envRev, 0f..1f, pourcent(tr.envRev), 0f, Modifier.weight(1f).fillMaxHeight()) { tr.envRev = it; projet.appliquerMix(); Mod.apprendre(projet, Cible(1, t, 2)) }
                        BarreVerticale("DÉL.", tr.envDel, 0f..1f, pourcent(tr.envDel), 0f, Modifier.weight(1f).fillMaxHeight()) { tr.envDel = it; projet.appliquerMix(); Mod.apprendre(projet, Cible(1, t, 3)) }
                    }
                }
            }
        }
        // Tranche générale
        val forme = RoundedCornerShape(10.dp)
        Column(
            Modifier.width(88.dp).height(420.dp).clip(forme).background(Couleurs.Entete.copy(alpha = 0.35f)).border(2.dp, Couleurs.Entete, forme).padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("MASTER", color = Couleurs.Texte, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Général", color = Couleurs.Texte2, fontSize = 12.sp)
            if (onglet == 0) {
                val vol = projet.fx[Moteur.FX_VOLUME]
                FaderVumetre(vol / 0.8f, projet.tracksActives.maxOfOrNull { etat.vu[it] } ?: 0f, Modifier.fillMaxWidth().weight(1f)) { projet.reglerFx(Moteur.FX_VOLUME, it * 0.8f); Mod.apprendre(projet, Cible(3, 3)) }
            } else Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BarreVerticale("RÉV.", projet.fx[Moteur.FX_REV_TAILLE], 0f..1f, pourcent(projet.fx[Moteur.FX_REV_TAILLE]), 0.6f, Modifier.weight(1f).fillMaxHeight()) { projet.reglerFx(Moteur.FX_REV_TAILLE, it); Mod.apprendre(projet, Cible(3, 0)) }
                BarreVerticale("RET.", projet.fx[Moteur.FX_DEL_RETOUR], 0f..0.95f, pourcent(projet.fx[Moteur.FX_DEL_RETOUR]), 0.35f, Modifier.weight(1f).fillMaxHeight()) { projet.reglerFx(Moteur.FX_DEL_RETOUR, it); Mod.apprendre(projet, Cible(3, 2)) }
            }
        }
    }
    Aide(if (onglet == 0) "Une tranche par track : balance, volume et vumètre. Touche le nom pour rendre la track active. Le fader MASTER règle le volume général (0 dB = réglage d'origine)." else "Envois de la track vers la réverbe et le délai, ajoutés aux envois de chaque pad (Pad Mix). Sur MASTER : taille de la réverbe et retour du délai.")
}

// ---------- FX (provisoire : effets généraux et export) ----------

@Composable
private fun PageFx(projet: Projet, etat: EtatUi) {
    if (etat.ongletFx == 1) { PageFxGeneral(projet); return }
    val t = projet.trackActive
    val tr = projet.tracks[t]
    Aide("Effets d'insert de ${tr.nom}, appliqués dans l'ordre 1 → 4, avant le fader. Les envois des pads partent avant les inserts, ceux de la track (Mixer) après.")
    tr.inserts.forEachIndexed { k, ins ->
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Pad).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${k + 1}", color = Couleurs.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                Box(Modifier.weight(1f)) {
                    MenuValeur(Inserts.NOMS[ins.type], Inserts.NOMS.mapIndexed { i, n -> n to i }, actif = ins.type != 0) { i ->
                        ins.choisir(i)
                        projet.appliquerInserts(t)
                    }
                }
                if (ins.type != 0) {
                    Choix(if (ins.actif) "ON" else "OFF", ins.actif, Modifier.width(64.dp), couleur = Couleurs.Vert, taille = 13) { ins.actif = !ins.actif; projet.appliquerInserts(t) }
                    Bouton("↑", Modifier.width(44.dp), active = k > 0) { echangerInserts(projet, t, k, k - 1) }
                }
            }
            if (ins.type != 0) {
                for (j in 0 until 4) {
                    Reglage(Inserts.PARAMS[ins.type][j], ins.p[j], 0f..1f, Inserts.texte(ins.type, j, ins.p[j]), Inserts.DEFAUTS[ins.type][j]) {
                        ins.p[j] = it
                        Mod.apprendre(projet, Cible(2, t, k, j))
                        projet.appliquerInserts(t)
                    }
                }
            }
        }
    }
}

/** Échange deux inserts de la track (pour changer l'ordre). */
private fun echangerInserts(projet: Projet, t: Int, a: Int, b: Int) {
    val ia = projet.tracks[t].inserts[a]
    val ib = projet.tracks[t].inserts[b]
    val type = ia.type; val actif = ia.actif; val p = ia.p.toList()
    ia.type = ib.type; ia.actif = ib.actif; for (j in 0 until 4) ia.p[j] = ib.p[j]
    ib.type = type; ib.actif = actif; for (j in 0 until 4) ib.p[j] = p[j]
    projet.appliquerInserts(t)
}

@Composable
private fun PageFxGeneral(projet: Projet) {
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
    Aide("Réverbe et délai communs, alimentés par les envois des pads et des tracks.")
    Titre("Réverbe")
    Reglage("Taille", fx[Moteur.FX_REV_TAILLE], 0f..1f, pourcent(fx[Moteur.FX_REV_TAILLE]), 0.6f) { projet.reglerFx(Moteur.FX_REV_TAILLE, it); Mod.apprendre(projet, Cible(3, 0)) }
    Reglage("Amorti", fx[Moteur.FX_REV_AMORTI], 0f..1f, pourcent(fx[Moteur.FX_REV_AMORTI]), 0.5f) { projet.reglerFx(Moteur.FX_REV_AMORTI, it); Mod.apprendre(projet, Cible(3, 1)) }
    Titre("Délai (calé sur le tempo)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((t, nom) in listOf(96f to "1/4", 72f to "1/8.", 48f to "1/8", 24f to "1/16")) {
            Choix(nom, fx[Moteur.FX_DEL_TICKS] == t, Modifier.weight(1f)) { projet.reglerFx(Moteur.FX_DEL_TICKS, t) }
        }
    }
    Reglage("Retour", fx[Moteur.FX_DEL_RETOUR], 0f..0.9f, pourcent(fx[Moteur.FX_DEL_RETOUR]), 0.35f) { projet.reglerFx(Moteur.FX_DEL_RETOUR, it); Mod.apprendre(projet, Cible(3, 2)) }
    Reglage("Volume général", fx[Moteur.FX_VOLUME], 0f..1.2f, pourcent(fx[Moteur.FX_VOLUME]), 0.8f) { projet.reglerFx(Moteur.FX_VOLUME, it); Mod.apprendre(projet, Cible(3, 3)) }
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
