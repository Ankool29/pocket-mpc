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

// ---------- Page Pads ----------

@Composable
internal fun EnTete(projet: Projet, etat: EtatUi, titre: String, retour: Page = Page.PRINCIPALE, transport: Boolean = true) {
    val track = projet.tracks[projet.trackActive]
    // Barre d'en-tête cramoisie, comme les pages d'édition de la MPC
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Entete).border(1.dp, Couleurs.Bord, RoundedCornerShape(10.dp)).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)).background(Couleurs.PadVide).clickable { etat.page = retour }, contentAlignment = Alignment.Center) {
            Text("←", color = Couleurs.Texte, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text("TRACK ${projet.trackActive + 1}", color = Couleurs.Texte2, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(track.nom, color = Couleurs.Texte, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Text(titre.uppercase(), color = Couleurs.Texte, fontSize = if (transport) 13.sp else 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (transport) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { // transport compact : rond, triangle, carré
            for ((sym, actif, coul, action) in listOf(
                Quad("●", etat.enregistrement, Couleurs.Rec) { actionRec(projet, etat) },
                Quad("▶", etat.lecture, Couleurs.Vert) { actionPlay(etat) },
                Quad("■", false, Couleurs.Texte) { actionStop(etat) },
            )) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(if (actif) coul else Couleurs.PadVide).clickable { action() }, contentAlignment = Alignment.Center) {
                    Text(sym, color = if (actif) Color.White else Couleurs.Texte, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else IconeTrack(track.type, Modifier.size(34.dp))
    }
}

@Composable
internal fun ColumnScope.PagePads(projet: Projet, etat: EtatUi) {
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
internal fun Banques(etat: EtatUi) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("BANQUE", color = Couleurs.Texte2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        for (b in 0 until 4) Choix(LETTRES[b].toString(), etat.banque == b, Modifier.weight(1f)) { etat.banque = b }
    }
}

/** Grille 4x4 multitouch de la track active. Comme sur la MPC, le pad 1 est en bas à gauche. */
@Composable
internal fun GrillePads(projet: Projet, etat: EtatUi, modifier: Modifier, jouable: Boolean = true) {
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
                            .border(2.dp, if (choisi) Couleurs.Accent else Couleurs.Bord, forme)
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
