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

/** Pages de l'application. */
enum class Page(val titre: String) {
    PRINCIPALE(""), PADS("Pads"), TEMPO("Tempo"), PAD_EDIT("Pad Edit"), CHOP("Chop"),
    PAD_MIX("Pad Mix"), MOD("Mod"), FX("FX"), EDIT("Édit"), BROWSER("Browser"), MUTE("Mute"), SEQUENCES("Séquences"), GRILLE("Séquenceur"), MIXER("Mixer"), SAMPLER("Sampler"), LOOPER("Looper"), SYNTH("Synth"), PROJETS("Projets"),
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

internal const val LETTRES = "ABCD"
internal val NOMS_TYPES = listOf("Drum kit", "Keygroup")

internal fun pourcent(v: Float) = "${(v * 100).roundToInt()} %"
internal fun Projet.padChoisi(e: EtatUi) = trackActive * Projet.PADS_PAR_TRACK + e.padLocal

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
            if (n++ % 40 == 0) etat.latence = Moteur.latenceMs()
            if (n % 20 == 0) launch { projet.suivreBoucles() } // une boucle terminée est gardée dans le projet
            if (n % 1200 == 0) launch { projet.enregistrerEnFond() } // toutes les 30 s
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
    // Automation rejouée à chaque image (120 par seconde sur le S25), séparée de la boucle ci-dessus.
    LaunchedEffect(Unit) {
        while (true) {
            val nanos = withFrameNanos { it }
            val pos = Moteur.position()
            if (pos[2] == 1L && pos[0] >= 0) Mod.rejouer(projet, pos[3].toInt(), pos[0])
            Mod.animer(projet, nanos, pos[2] == 1L, pos[5], projet.sequences[pos[3].toInt().coerceIn(0, projet.sequences.lastIndex)].bpm) // LFO, boucles, fondus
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
                Text("LEARN · encodeur ${enc + 1} (page ${pg + 1}) : bouge un réglage", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Bouton("Annuler", taille = 13) { Mod.apprentissage = null }
            }
        }
        when (etat.page) {
            Page.PRINCIPALE -> PagePrincipale(projet, etat)
            Page.PADS -> PagePads(projet, etat)
            Page.GRILLE -> PageSequenceurOxi(projet, etat)
            Page.LOOPER -> PageLooper(projet, etat)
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
internal fun MenuLateral(projet: Projet, etat: EtatUi, aller: (Page) -> Unit) {
    ModalDrawerSheet(drawerContainerColor = Couleurs.Fond, drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp), modifier = Modifier.width(270.dp)) {
        Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Entete).padding(12.dp)) {
                Text("POCKET MPC", color = Couleurs.Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(projet.nom, color = Couleurs.Texte2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            @Composable
            fun Entree(icone: String, nom: String, detail: String, page: Page) {
                val ici = etat.page == page
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (ici) Couleurs.AccentClair else Color.Transparent)
                        .clickable { aller(page) }.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Couleurs.PadVide), contentAlignment = Alignment.Center) {
                        Text(icone, color = Couleurs.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text(nom, color = Couleurs.Texte, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
            Entree("↻", "Looper", "4 boucles à superposer en direct", Page.LOOPER)
            Titre("Fichiers")
            Entree("☰", "Projets", "Nouveau, ouvrir, enregistrer", Page.PROJETS)
        }
    }
}
