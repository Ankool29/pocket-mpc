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

// ---------- Séquenceur pas à pas façon OXI One (paysage, sans défilement) ----------

internal val PAS_OXI = listOf(12 to "1/32", 16 to "1/16T", 24 to "1/16", 32 to "1/8T", 48 to "1/8", 96 to "1/4")
internal val SENS_OXI = listOf("AVANT", "ARRIÈRE", "ALLER-RETOUR", "ALÉATOIRE")
internal val MODES_OXI = listOf("MULTITRACK", "MONO", "POLY", "CHORD")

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

internal fun actionRec(projet: Projet, etat: EtatUi) {
    val rec = !etat.enregistrement
    etat.enregistrement = rec
    Moteur.definirEnregistrement(rec)
    if (rec) {
        projet.memoriserPourAnnuler()
        if (!etat.lecture) { Moteur.demarrerLecture(projet.sequence.decompte); etat.lecture = true }
    }
}
internal fun actionPlay(etat: EtatUi) { if (!etat.lecture) { Moteur.demarrerLecture(false); etat.lecture = true } }
internal fun actionStop(etat: EtatUi) {
    Moteur.arreterLecture(); etat.lecture = false; etat.enregistrement = false; Moteur.definirEnregistrement(false)
}

internal fun pasDe(tick: Int, pas: Int) = Math.floorDiv(tick + pas / 2, pas)

@Composable
internal fun PageSequenceurOxi(projet: Projet, etat: EtatUi) {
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
            2 -> if (kg) o.decal = (o.decal + d).coerceIn(-21, 28) else o.groupe = (o.groupe - d).coerceIn(0, 7)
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
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Couleurs.Ecran).padding(horizontal = 6.dp, vertical = 4.dp)) {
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
            fun RowScope.B(nom: String, actif: Boolean = false, couleur: Color = Couleurs.Pad, onClick: () -> Unit) {
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(if (actif) Couleurs.Cyan.copy(alpha = 0.4f) else couleur)
                        .border(1.dp, Couleurs.Bord, RoundedCornerShape(6.dp)).clickable { onClick() },
                    contentAlignment = Alignment.Center,
                ) { Text(nom, color = Couleurs.Texte, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                B("●", etat.enregistrement, if (etat.enregistrement) Couleurs.Rec else Couleurs.Pad) { actionRec(projet, etat) }
                B("▶", etat.lecture, if (etat.lecture) Couleurs.Vert else Couleurs.Pad) { actionPlay(etat) }
                B("■") { actionStop(etat) }
            }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (p in 0..1) B("${(p + 1) * 16}", o.page == p) { o.page = p } }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (p in 2..3) B("${(p + 1) * 16}", o.page == p) { o.page = p } }
            Row(rang, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                B("▲") { if (kg) o.decal = (o.decal + 1).coerceAtMost(28) else o.groupe = (o.groupe - 1).coerceAtLeast(0) }
                B("▼") { if (kg) o.decal = (o.decal - 1).coerceAtLeast(-21) else o.groupe = (o.groupe + 1).coerceAtMost(7) }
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
                        .background(if (!tri.active) Couleurs.PadVide else if (i == t) Couleurs.Cyan.copy(alpha = 0.45f) else Couleurs.Pad)
                        .border(1.dp, if (tri.mute) Couleurs.Jaune else Couleurs.Bord, RoundedCornerShape(5.dp))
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
                    val fond = when { !dans -> Color(0xFFE4E4E0); tonique -> Couleurs.AccentClair; c % 4 == 0 -> Color(0xFFF1F1EE); else -> Couleurs.Pad }
                    drawRect(fond, Offset(x + 2f, y + 2f), Size(w - 4f, h - 4f))
                    if (r == o.rangee && dans) drawRect(if (mode == 0) Couleurs.Cyan.copy(alpha = 0.7f) else Couleurs.Texte2, Offset(x + 2f, y + 2f), Size(w - 4f, h - 4f), style = Stroke(if (mode == 0) 2.5f else 1.5f))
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
                    if (stepJoue in (o.page * 16) until (o.page * 16 + 16)) drawRect(Couleurs.Texte.copy(alpha = 0.12f), Offset((stepJoue - o.page * 16) * w, r * h), Size(w, h))
                }
            }
        }
    }

    // ===== Petites fenêtres par-dessus la grille
    if (o.fenetre != 0) {
        Dialog(onDismissRequest = { o.fenetre = 0; o.choisi = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                Modifier.width(600.dp).heightIn(max = 360.dp).clip(RoundedCornerShape(14.dp)).background(Couleurs.Panneau).border(1.dp, Couleurs.Bord, RoundedCornerShape(14.dp))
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
internal fun MiniReglage(titre: String, valeur: Float, plage: ClosedFloatingPointRange<Float>, texte: String, changer: (Float) -> Unit) {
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
internal fun EncodeurOxi(nom: String, angle: Float, allume: Boolean, debut: () -> Unit, tourner: (Int) -> Unit, toucher: () -> Unit) {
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
            drawCircle(if (allume) Couleurs.Cyan else Couleurs.Bord, r)
            drawCircle(Couleurs.Pad, r - 4f)
            val a = Math.toRadians(angle.toDouble() - 90.0)
            drawLine(Couleurs.Texte, center, center + Offset((r * 0.75f * kotlin.math.cos(a)).toFloat(), (r * 0.75f * kotlin.math.sin(a)).toFloat()), 4f, StrokeCap.Round)
        }
        Text(nom, color = if (allume) Couleurs.Cyan else Couleurs.Texte2, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 11.sp)
    }
}
