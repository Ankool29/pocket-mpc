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

// ---------- Sampler ----------

@Composable
internal fun PageSampler(projet: Projet, etat: EtatUi) {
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
internal fun ApercuDonnees(d: FloatArray) {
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

internal fun ecouterFichier(ctx: Context, b: EtatBrowser, scope: CoroutineScope, uri: Uri) {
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

internal fun chargerFichierBrowser(ctx: Context, projet: Projet, etat: EtatUi, scope: CoroutineScope, uri: Uri) {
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
internal fun PageBrowser(projet: Projet, etat: EtatUi, bib: Bibliotheque) {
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
internal fun BarreBrowser(projet: Projet, etat: EtatUi) {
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
internal fun PageTempo(projet: Projet) {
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
internal fun FormeOnde(pad: Int, version: Int, debut: Float, fin: Float, marqueurs: List<Float>, gestes: Modifier) {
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
internal fun SelecteurPad(projet: Projet, etat: EtatUi) {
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
