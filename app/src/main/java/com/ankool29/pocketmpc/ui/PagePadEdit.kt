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

// ---------- Pad Edit ----------

internal val NOMS_MODES = listOf("One-shot", "Note-on", "Toggle")

/** Forme d'onde zoomable : glisser déplace le marqueur S (vert) ou E (rouge) le plus proche. */
@Composable
internal fun FormeOndeZoom(pad: Int, version: Int, vue: Pair<Float, Float>, debut: Float, fin: Float, hauteur: Int = 170, couleur: Color = Couleurs.Onde, deplacer: (Int, Float) -> Unit) {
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
internal fun DessinEnveloppe(att: Float, dec: Float, sus: Float, rel: Float) {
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

internal fun secondes(s: Float) = if (s < 1f) "${(s * 1000).roundToInt()} ms" else "%.2f s".format(s)

@Composable
internal fun PagePadEdit(projet: Projet, etat: EtatUi) {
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
internal fun PageChop(projet: Projet, etat: EtatUi) {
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
internal fun BarreVerticale(titre: String, valeur: Float, plage: ClosedFloatingPointRange<Float>, texte: String, defaut: Float, modifier: Modifier, onChange: (Float) -> Unit) {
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
internal fun PanMini(valeur: Float, onChange: (Float) -> Unit) {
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
internal fun PagePadMix(projet: Projet, etat: EtatUi) {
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
