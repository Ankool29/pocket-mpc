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

// ---------- Mod : 16 encodeurs façon OXI E16 ----------

@Composable
internal fun PageMod(projet: Projet, etat: EtatUi) {
    val page = etat.pageMod
    var shift by remember { mutableStateOf(false) }
    var edite by remember { mutableIntStateOf(-1) }
    var dernier by remember { mutableIntStateOf(0) }
    var looper by remember { mutableStateOf(false) }
    var presets by remember { mutableStateOf(false) }
    val ctxMod = LocalContext.current
    fun info(t: String) = Toast.makeText(ctxMod, t, Toast.LENGTH_SHORT).show()
    projet.versionSeq
    val encs = projet.mod[page]
    val seqAuto = if (etat.lecture) etat.seqJouee else projet.seqCourante
    val pistes = projet.sequences[seqAuto].automation
    etat.tick // l'anneau suit l'automation pendant la lecture

    fun tourner(i: Int, v: Float, nouveau: Boolean) {
        val e = encs[i]
        Mod.tourner(projet, page, i, v)
        dernier = i
        if (etat.enregistrement && etat.lecture && etat.tick >= 0) Mod.enregistrer(projet, etat.seqJouee, Mod.cleAuto(page, i), etat.tick.toInt(), e.valeur, nouveau)
    }
    fun cliquer(i: Int) {
        dernier = i
        val e = encs[i]
        if (shift || e.vide()) { edite = if (edite == i) -1 else i; return }
        if (looper && e.boucle.isNotEmpty()) { e.boucle = emptyList(); return }
        when (e.clic) {
            4 -> if (e.cibles.size > 1) { e.actif = (e.actif + 1) % e.cibles.size; Mod.appliquer(projet, e, e.valeur) }
            1 -> tourner(i, e.defaut, true)
            2 -> tourner(i, if (Mod.position(projet, e) < 0.5f) 1f else 0f, true)
            3 -> e.fin = !e.fin
        }
    }

    // Boîtier : aluminium sombre, SHIFT et écran OLED en haut, 4 x 4 encodeurs
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Couleurs.Panneau).border(1.dp, Couleurs.Bord, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(58.dp).clip(CircleShape).background(if (shift) Couleurs.Rouge else Couleurs.PadVide).clickable { shift = !shift },
                contentAlignment = Alignment.Center,
            ) { Text("SHIFT", color = if (shift) Color.White else Couleurs.Texte, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            val e = encs[dernier]
            val c = e.cibles.firstOrNull()
            Column(Modifier.weight(1f).heightIn(min = 66.dp).clip(RoundedCornerShape(6.dp)).background(Couleurs.Ecran).padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("P${page + 1} · E${dernier + 1}", color = Couleurs.Cyan, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                    if (etat.enregistrement && etat.lecture) Text("● REC", color = Couleurs.Rec, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    else if (shift) Text("ÉDITION", color = Couleurs.Jaune, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Text(if (c == null) "— libre —" else Mod.nom(projet, c) + if (e.cibles.size > 1) " +${e.cibles.size - 1}" else "", color = Couleurs.Texte, fontSize = 13.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    val anime = Mod.anime(e)
                    EncodeurE16(
                        e, if (anime && !e.affiche.isNaN()) e.affiche else Mod.position(projet, e), pistes[Mod.cleAuto(page, i)]?.isNotEmpty() == true, edite == i,
                        (if (e.lfoForme > 0) "∿" else "") + (if (e.boucle.size >= 2) "↻" else "") + (Mod.ciblesActives(e).firstOrNull()?.let { Mod.nom(projet, it) } ?: "${i + 1}"), Modifier.weight(1f),
                        base = if (anime) e.valeur else null,
                        debut = { Mod.tenus.add(Mod.cleAuto(page, i)); if (looper) Mod.debutCapture(e) }, fin = { Mod.tenus.remove(Mod.cleAuto(page, i)); Mod.finCapture(e) },
                        tourner = { v, nouveau -> tourner(i, v, nouveau) }, cliquer = { cliquer(i) },
                    )
                }
            }
        }
        if (edite < 0) {
            // ----- Fonctions : looper, aléatoire, presets
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Choix("↻ LOOPER", looper, Modifier.weight(1f), taille = 12) { looper = !looper }
                Bouton("ALÉA", Modifier.weight(1f), taille = 12) { Mod.aleatoire(projet, page) }
                Bouton("PRESETS", Modifier.weight(1f), taille = 12) { presets = true }
            }
            if (looper) Aide("LOOPER : tourne un encodeur, son mouvement boucle dès que tu lâches. Toucher un encodeur qui boucle arrête sa boucle.")
            Reglage("Fondu ALÉA / presets", Mod.fondu, 0f..4f, "%.1f s".format(Mod.fondu), 0.5f) { Mod.fondu = it }
            // ----- Snapshot Morph
            val mp = projet.modPages[page]
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Choix("Mém. A", mp.snapA != null, Modifier.weight(1f), taille = 12) { Mod.memoriser(projet, page, false); info("Valeurs de la page en A") }
                Choix("Mém. B", mp.snapB != null, Modifier.weight(1f), taille = 12) { Mod.memoriser(projet, page, true); info("Valeurs de la page en B") }
                if (mp.snapA != null || mp.snapB != null) Bouton("✕", Modifier.width(44.dp), couleur = Couleurs.PadVide, taille = 12) { mp.snapA = null; mp.snapB = null; mp.morph = 0f }
            }
            if (mp.snapA != null && mp.snapB != null) Reglage("Morph A ↔ B", mp.morph, 0f..1f, "${(mp.morph * 100).roundToInt()} % B", 0f) { Mod.morpher(projet, page, it) }
        }
    }
    if (edite < 0) {
        Aide("Glisse un encodeur vers le haut ou le bas pour le tourner. Toucher = son action de clic. SHIFT puis toucher = assigner l'encodeur (cibles, plage, couleur, clic). Un encodeur libre s'assigne d'un simple toucher. En REC pendant la lecture, les mouvements s'enregistrent dans la séquence et sont rejoués en boucle (point rouge).")
    } else EditeurEncodeur(projet, etat, page, edite, seqAuto) { edite = -1 }
    if (presets) {
        var sauver by remember { mutableStateOf(false) }
        Dialog(onDismissRequest = { presets = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                Modifier.width(340.dp).clip(RoundedCornerShape(14.dp)).background(Couleurs.Panneau).border(1.dp, Couleurs.Bord, RoundedCornerShape(14.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("PRESETS DES ENCODEURS", color = Couleurs.Texte, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choix("Rappeler", !sauver, Modifier.weight(1f), taille = 12) { sauver = false }
                    Choix("Sauver", sauver, Modifier.weight(1f), couleur = Couleurs.Rec, taille = 12) { sauver = true }
                }
                for (lig in 0 until 4) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0 until 4) {
                        val n = lig * 4 + col
                        val plein = projet.modPresets[n] != null
                        Choix("${n + 1}", plein, Modifier.weight(1f).height(48.dp), active = sauver || plein, taille = 14) {
                            if (sauver) { Mod.sauverPreset(projet, n); info("Preset ${n + 1} sauvé"); sauver = false }
                            else { Mod.rappelerPreset(projet, n); presets = false }
                        }
                    }
                }
                Aide("Un preset garde la position de tous les encodeurs (12 pages). Le rappel glisse vers ces valeurs avec le temps de fondu.")
            }
        }
    }
}

/** Un encodeur : anneau de LED sur 270°, bouton sombre, glisser verticalement pour tourner. */
@Composable
internal fun EncodeurE16(
    e: Encodeur, valeur: Float, automatise: Boolean, edite: Boolean, nom: String, modifier: Modifier,
    base: Float? = null, // position de départ du geste quand l'anneau affiche une valeur modulée (LFO, boucle)
    debut: () -> Unit, fin: () -> Unit, tourner: (Float, Boolean) -> Unit, cliquer: () -> Unit,
) {
    val couleur = Color(Mod.COULEURS[e.couleur % Mod.COULEURS.size])
    val actuelle by rememberUpdatedState(base ?: valeur)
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
            drawArc(Color(0xFFE4E4E0), 135f, 270f, false, haut, taille, style = Stroke(trait, cap = StrokeCap.Round))
            if (!e.vide()) drawArc(couleur, 135f, 270f * valeur, false, haut, taille, style = Stroke(trait, cap = StrokeCap.Round))
            val centre = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Couleurs.Pad, r - trait * 0.9f, centre)
            drawCircle(if (edite) Couleurs.Jaune else Couleurs.Bord, r - trait * 0.9f, centre, style = Stroke(2f))
            val ang = Math.toRadians((135.0 + 270.0 * valeur))
            val rr = r - trait * 1.6f
            if (!e.vide()) drawLine(Couleurs.Texte, centre + Offset((rr * 0.35f * cos(ang)).toFloat(), (rr * 0.35f * sin(ang)).toFloat()), centre + Offset((rr * cos(ang)).toFloat(), (rr * sin(ang)).toFloat()), 4f, StrokeCap.Round)
            if (e.fin) drawCircle(Couleurs.Texte, d * 0.05f, centre)
            if (automatise) drawCircle(Couleurs.Rec, d * 0.07f, Offset(size.width - d * 0.1f, d * 0.1f))
        }
        Text(nom, color = if (e.vide()) Couleurs.Texte2 else Couleurs.Texte, fontSize = 10.sp, maxLines = 1, fontFamily = FontFamily.Monospace)
    }
}

/** Assignation d'un encodeur : couleur, clic, cibles avec plage, automation. */
@Composable
internal fun EditeurEncodeur(projet: Projet, etat: EtatUi, page: Int, i: Int, seqAuto: Int, fermer: () -> Unit) {
    val e = projet.mod[page][i]
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Pad).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ENCODEUR ${i + 1} · PAGE ${page + 1}", color = Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            Bouton("✓ Terminé", couleur = Couleurs.RougeSombre, taille = 13) { fermer() }
        }
        Bouton(if (e.vide()) "LEARN : bouger un réglage pour l'assigner" else "LEARN : ajouter une cible", Modifier.fillMaxWidth().height(44.dp), couleur = Color(0xFF8A7A10)) {
            Mod.apprentissage = page to i
            fermer()
        }
        Aide("Après LEARN, va sur n'importe quelle page (Pad Edit, Pad Mix, Mixer, FX…) et bouge un réglage : il est assigné à cet encodeur. Ou choisis une cible à la main plus bas.")
        Titre("Couleur de l'anneau")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Mod.COULEURS.forEachIndexed { k, c ->
                Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(c)).border(3.dp, if (e.couleur == k) Couleurs.Texte else Color.Transparent, RoundedCornerShape(8.dp)).clickable { e.couleur = k })
            }
        }
        Titre("Clic de l'encodeur")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Mod.CLICS.forEachIndexed { k, n -> Choix(n, e.clic == k, Modifier.weight(1f), taille = 11) { e.clic = k } }
        }
        Aide(when (e.clic) {
            0 -> "Le clic ne fait rien."
            1 -> "Le clic remet la valeur par défaut (${(e.defaut * 100).roundToInt()} %)."
            2 -> "Le clic bascule entre le minimum et le maximum."
            3 -> "Le clic active le réglage fin (point au centre) : il faut tourner 7 fois plus pour la même course."
            else -> "Échange : une seule cible est jouée à la fois, le clic passe à la suivante (${e.cibles.size} cibles)."
        })
        if (e.clic == 1) Bouton("Valeur par défaut = position actuelle", Modifier.fillMaxWidth(), taille = 13) { e.defaut = Mod.position(projet, e) }
        Titre("LFO")
        Ligne { Mod.FORMES_LFO.forEachIndexed { k, n -> Choix(n, e.lfoForme == k, taille = 12) { e.lfoForme = k } } }
        if (e.lfoForme > 0) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Choix("Synchro tempo", e.lfoSync, Modifier.weight(1f), taille = 12) { e.lfoSync = true }
                Choix("Libre", !e.lfoSync, Modifier.weight(1f), taille = 12) { e.lfoSync = false }
            }
            if (e.lfoSync) Ligne { Mod.DIVS_LFO.forEachIndexed { k, (n, _) -> Choix(n, e.lfoDiv == k, taille = 12) { e.lfoDiv = k } } }
            else Reglage("Vitesse", e.lfoHz, 0.02f..8f, "%.2f Hz".format(e.lfoHz), 1f) { e.lfoHz = it }
            Reglage("Profondeur", e.lfoProf, 0f..1f, "${(e.lfoProf * 100).roundToInt()} %", 0.5f) { e.lfoProf = it }
            Aide("Le LFO oscille autour de la position de l'encodeur, que tu peux toujours tourner.")
        }
        Titre("Looper")
        Choix("Boucle synchro tempo (arrondie au temps)", e.boucleSync, Modifier.fillMaxWidth(), taille = 12) { e.boucleSync = !e.boucleSync; e.boucle = emptyList() }
        if (e.boucle.size >= 2) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (e.boucleSync) "Boucle de ${(e.boucleLong / 96).roundToInt()} temps" else "Boucle de %.1f s".format(e.boucleLong), color = Couleurs.Texte, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Bouton("Effacer la boucle", taille = 12) { e.boucle = emptyList() }
        } else Aide("Pour enregistrer une boucle : active ↻ LOOPER sur la page, puis tourne l'encodeur.")
        Titre("Groupe")
        MenuValeur(
            if (e.meneur < 0) "Aucun meneur" else "Suit l'encodeur ${e.meneur + 1}",
            listOf("Aucun meneur" to -1) + (0 until 16).filter { it != i && !projet.mod[page][it].vide() && projet.mod[page][it].meneur != i }.map { k ->
                "Suit l'encodeur ${k + 1} · ${projet.mod[page][k].cibles.firstOrNull()?.let { Mod.nom(projet, it) } ?: ""}" to k
            },
            modifier = Modifier.fillMaxWidth(),
        ) { e.meneur = it }
        Aide("Quand le meneur tourne, cet encodeur bouge du même écart.")
        Choix("Concerné par ALÉA", e.aleatoire, Modifier.fillMaxWidth(), taille = 12) { e.aleatoire = !e.aleatoire }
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
            e.lfoForme = 0; e.boucle = emptyList(); e.meneur = -1; e.actif = 0
            projet.sequences.forEach { it.automation.remove(Mod.cleAuto(page, i)) }
            projet.signalerAutomation()
            fermer()
        }
    }
}

@Composable
internal fun EditeurCible(projet: Projet, etat: EtatUi, c: Cible, changer: (Cible) -> Unit, retirer: () -> Unit) {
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
                Champ("RÉGLAGE", noms[c.c].ifBlank { "Param. ${c.c + 1}" }, (0 until 6).filter { noms[it].isNotBlank() }.map { noms[it] to it }) { changer(c.copy(c = it)) }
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
